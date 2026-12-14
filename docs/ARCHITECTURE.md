# Architecture

Pilas Weather is a modular Android application. Every Gradle module has a
single responsibility, and the dependency direction always points inward:
UI → data → core. Widgets and notifications read the *same* repositories and
the *same* localization engine as the app UI — one source of truth.

```
app/                     composition root: manifest, MainActivity, DI wiring, AppBootstrap
│
├── feature/            Compose UI per navigation section
│   ├── weather/        current conditions (hero + details card)
│   ├── forecast/       hourly strip, daily list, Vico charts
│   ├── alerts/         alerts hub + notification history
│   ├── tracking/       Forecast Tracking UI + change detection engine
│   ├── maps/           osmdroid map + RainViewer radar overlay
│   ├── airquality/     AQ panel from cached bundle
│   ├── locations/      search, favorites, optional geolocation
│   └── settings/       appearance, language, units, notifications, about
│
├── widgets/            Jetpack Glance home-screen widgets
│   ├── compact/  (2×2)  + shared: WidgetData/StateStore/SyncWorker/theme
│   ├── horizontal/ (4×2)
│   ├── detailed/ (4×3)
│   ├── minimalist/    + per-widget appearance (transparency, labels)
│   └── tracking/     monitored-date widget with change badge
│
├── data/
│   ├── weather/       Open-Meteo forecast Retrofit API + DTOs
│   ├── geocoding/     Open-Meteo geocoding API
│   ├── providers/     WeatherProvider abstraction + OpenMeteoProvider + registry
│   └── repositories/  cache-first WeatherRepository, LocationsRepository,
│                      SettingsRepository (DataStore), cache DTO codecs
│
├── core/
│   ├── common/        domain models (WeatherBundle…), units, WMO codes, time
│   ├── database/      Room: locations, weather cache, language packs,
│   │                  forecast monitors, snapshots, notification log
│   ├── network/       OkHttp/Retrofit factory + shared Json config
│   ├── designsystem/  Material 3 theme (hybrid identity + dynamic color),
│   │                  typography, cards, vector weather icons
│   ├── location/      opt-in platform geolocation helper
│   ├── localization/  XML pack parser (XXE-safe), validation, fallback engine,
│   │                  SAF import/export, Compose bridge
│   └── notifications/ channels, dedup/cooldown, quiet hours, boot receiver
│
├── languages/         en-US (base), pt-BR, es-ES, example.xml template
├── tools/              Go: langcheck (pack validator), forecast-fixtures
└── docs/               these documents
```

## Key decisions

**Provider abstraction (spec §4).** All weather enters through
`WeatherProvider` (`data/providers/WeatherProvider.kt`). Open-Meteo lives
behind `OpenMeteoProvider` alone; the UI and Room never see provider DTOs.
Internal canonical units: °C, km/h, mm, hPa; conversion happens at render.
Missing values stay `null` — the UI degrades gracefully and never invents
data. `WeatherBundle.fetchedAt` + `providerId` tag every cached bundle so
"source and update time" is always displayable.

**Cache-first repository (spec §11).** `WeatherRepository.getBundle()` serves
the Room cache within a 30-minute freshness window and otherwise refreshes
under a per-location mutex (one in-flight fetch even if screen + widgets +
worker ask simultaneously). Network failure falls back to cache and reports
`WeatherResult.Cached` — the UI shows the may-be-outdated banner from
`fetchedAt`. Widgets read the cache only (`peekCached`-style direct Room
access) and never touch the network on the render path.

**XML localization (spec §5).** `LanguagePackParser` uses XmlPullParser with
DTD processing and validation disabled and rejects DOCTYPE — the canonical
XXE-safe configuration — plus explicit duplicate/placeholder/schema checks.
`LocalizationEngine` resolves `section.id` through selected → en-US →
safe-key fallback; the same engine instance is used by Compose
(`LocalStrings`), Glance widgets (`WidgetLocales`), and notifications.
Dates/numbers are formatted by `java.time` with the pack's locale tag —
language files contain no hardcoded dates or separators. RTL is architecture
level: the pack carries `direction` and the theme maps it to Compose's
`LayoutDirection`.

**Forecast Tracking (spec §9).** Monitors are rows in `forecast_monitors`;
every check appends an immutable snapshot version to `forecast_snapshots`
(never overwrites). `ChangeDetection` is a pure function over two snapshots
with sensitivity presets (LOW/NORMAL/HIGH/CUSTOM thresholds); the spec's
example (28→22 °C, partly cloudy→rain+thunder) is a unit test. Notifications
are deduplicated twice: per-monitor cooldown (6 h) plus a unique `dedupKey`
in `notification_log` (Room unique index), and suppressed in quiet hours.
Snapshots are forecast versions — they are never compared with observed
weather.

**Widgets (spec §7).** One `GlanceAppWidget` per style; shared
`WidgetStateStore` resolves the per-widget location (DataStore key), loads
the bundle from Room, and renders. `SyncWorker` (WorkManager, ≥60 min,
network+battery constraints) refreshes caches and calls `updateAll()`; no
exact update times are promised. Language changes are picked up because
widget render re-reads the selected pack.

**Background work.** WorkManager periodic work named `pilas-widget-sync`
persists across reboots; `BootCompletedReceiver` re-arms it defensively via
the `SyncSchedulerBridge` (core cannot depend on widgets — the bridge keeps
the dependency direction legal).

**Hybrid identity (spec §3).** `PilasPalette` is the app's own Material 3
scheme; Dynamic Color replaces it on Android 12+ when enabled. Theme, type
scale, spacing and components live in `core/designsystem` so every screen
stays consistent.

**Go tools (spec §2/§5.8).** `tools/langcheck` re-implements the pack
validator for contributors (same rules as the Kotlin parser); its test suite
also validates the shipped packs. `tools/forecast-fixtures` validates
captured API fixtures and extracts snapshot rows for change-detection tests.
Go is a development-time toolchain here: no JNI, no gomobile — integrating
it at runtime would add complexity without benefit, which the spec forbids.

## Data flow (one refresh)

```
SyncWorker (or screen pull-refresh)
  → WidgetRefresher bridge → WeatherRepository.getBundle(location)
      → freshness window hit? serve Room cache
      → else OpenMeteoProvider.fetchWeather + fetchAirQuality
          → Room upsert (JSON blob) → emit Fresh/Cached/Error
  → Glance updateAll() re-renders widgets from cache
  → TrackingViewModel.checkMonitor() stores snapshot,
      ChangeDetection compares with previous → WeatherNotifier (dedup,
      quiet hours, channels) → notification log
```

## Known limitations

- Official government weather alerts: not integrated yet (Phase 5) — no
  free global source is currently vetted; the Alerts screen states this
  explicitly and never presents internal predictions as official warnings.
- Cloud/wind/temperature map layers: Phase 5; radar is live today.
- Reverse geocoding for "use my location" names the point "GPS" — the
  Open-Meteo geocoding API has no reverse endpoint; coordinates are
  correct, the label is honest rather than invented.
