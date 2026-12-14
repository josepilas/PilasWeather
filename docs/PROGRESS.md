# Development progress

Living document. Update at the end of every phase (spec §18).

## Status: Phases 1–4 implemented; Phase 5 partially (radar + air quality)

### PHASE 1 — Foundation ✅
- Project scaffold: 25 Gradle modules, version catalog (all versions
  verified against Google Maven / Maven Central metadata).
- Material 3 hybrid identity: Pilas palette + Dynamic Color + light/dark/system.
- Room (6 entities, 6 DAOs), DataStore preferences, Retrofit/OkHttp network layer.
- `WeatherProvider` abstraction + Open-Meteo provider (forecast, geocoding,
  air quality) with canonical units and null-preserving parsing.
- XML localization engine: XXE-safe parser, duplicate/placeholder/schema
  validation, en-US fallback chain, SAF import/export, Room persistence.
- Language packs en-US, pt-BR, es-ES, example.xml (312 strings, full parity,
  validated by Go langcheck + tests).
- Location: optional platform geolocation + manual search; favorites with
  primary location; default city seeded on first run.
- Go tools: langcheck (validates packs, CLI + tests), forecast-fixtures
  (fixture validation, snapshot extraction, spec scenario).

### PHASE 2 — Core weather experience ✅
- Weather screen: hero temperature + condition, details card (feels-like,
  humidity, wind + Beaufort + direction, gusts, pressure, precipitation,
  UV band, high/low, sunrise/sunset, last-update), stale-data banner.
- Forecast screen: 24 h strip, 7-day list, four interactive Vico charts
  (temperature/precipitation/wind/humidity), tabbed.
- Offline: cache-first repository (30-min freshness, per-location mutex),
  cached weather displayed with source+time, explicit "may be outdated".
- Error/loading states for all screens; missing data rendered as "–" and
  "no data", never invented.

### PHASE 3 — Widgets & notifications ✅
- Five Glance widgets: compact 2×2, horizontal 4×2, detailed 4×3,
  minimalist (configurable transparency/labels), tracking.
- Per-widget location (config activity, APPWIDGET_CONFIGURE), per-widget
  appearance for minimalist (DataStore).
- Widgets read Room cache only; localization via the shared engine;
  last-update line; graceful empty state.
- WorkManager sync (≥60 min, network+battery-not-low constraints,
  UPDATE policy); boot receiver re-arms via scheduler bridge.
- Notification channels (5), per-category toggles, thresholds (temp,
  precip %, gusts), quiet hours (midnight-wrapping), dedup via
  notification_log unique key + per-monitor cooldown; localized content.

### PHASE 4 — Forecast Tracking ✅
- Monitors (location + target date + sensitivity LOW/NORMAL/HIGH/CUSTOM).
- Immutable snapshot versioning per check; 14-snapshot retention; first
  snapshot stored at monitor creation.
- Change detection: temperature deltas, condition class change,
  new-thunderstorm, precipitation probability/volume, wind — the spec's
  Sunday→Thursday scenario is a passing unit test.
- Notifications with human-explainable per-change sentences + tap-through;
  dedup + quiet-hours integrated.
- Timeline UI per monitor with per-version retrieval timestamps and
  explicit historical-forecast-data labeling.
- Horizon guard (no monitoring beyond provider max days), pause/resume/stop,
  tracking widget showing latest snapshot + change badge.

### PHASE 5 — Advanced features (partial, in progress)
✅ Radar map (RainViewer tiles over osmdroid, live URL scheme verified)
✅ Air quality (PM2.5/PM10/US AQI/EU AQI, honest "unavailable" state)
✅ Accessibility pass: TalkBack semantics, scalable type, contrast-checked palette
⬜ Cloud/wind/temperature map layers (need a vetted open provider)
⬜ Official government alert ingestion (no free global source vetted yet)
⬜ Expanded weather history (Open-Meteo historical endpoint)
⬜ Additional providers behind the existing abstraction
⬜ Widget customization beyond minimalist (fonts/colors on other styles)

### Known limitations
- Official weather alerts not yet integrated; UI states this explicitly and
  never presents internal predictions as official warnings.
- "Use my location" labels the coordinate "GPS" (no reverse-geocoding
  endpoint in Open-Meteo); coordinates are exact, label is honest.
- The main Open-Meteo forecast API was IP-rate-limited during development;
  parsing tests use fixture files captured from the documented live schema
  (structure verified against api.open-meteo.com docs and live geocoding /
  air-quality responses).
