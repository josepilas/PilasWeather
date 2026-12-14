# Pilas Weather

**Open weather. Open source. Built for everyone.**

Pilas Weather is a free, open-source weather app for Android. No ads. No
accounts. No trackers. No paid tiers or artificial feature restrictions.
Everything runs on your device, and the source code is available under the
[Mozilla Public License 2.0](LICENSE).

[![Download the latest release](https://img.shields.io/github/v/release/josepilas/PilasWeather?label=download&logo=github)](https://github.com/josepilas/PilasWeather/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-MPL--2.0-orange)

## Download & install

1. Open the [**Releases**](https://github.com/josepilas/PilasWeather/releases/latest)
   page and download the latest `.apk` file.
2. On your phone, allow your browser or file manager to install unknown apps
   when prompted.
3. Open the downloaded APK and install it.
4. Launch **Pilas Weather** — there is nothing to sign up for.

**Requirements:** Android 8.0 (API 26) or newer. The app works on phones and
tablets; home-screen widgets are supported on any launcher that implements
Android's widget API.

**Package ID:** `com.josepilas.weather`

> **Early release:** version 0.1.0 is the first public build. The core weather
> experience, widgets, notifications and Forecast Tracking are implemented;
> some advanced map layers and official alert feeds are still on the
> [roadmap](docs/ROADMAP.md).

## Features

### Current conditions and forecasts
- Current temperature and apparent temperature, condition, humidity, wind
  (speed, gusts, direction, Beaufort scale), pressure, UV index,
  precipitation, cloud cover, sunrise and sunset.
- A 24-hour hourly strip and a 7-day daily forecast.
- Interactive charts for temperature, precipitation, wind and humidity.
- Missing data is shown honestly as “–” or “no data” — values are never
  invented.

### Forecast Tracking
Pick a future date and Pilas Weather watches how the forecast for that date
changes over time. When something meaningful moves — a temperature drop, rain
appearing, a new thunderstorm risk — you get a notification explaining exactly
what changed. Every forecast version is kept in a timeline so you can compare
them.

### Five home-screen widgets
- **Compact** (2×2) — the essentials at a glance.
- **Horizontal** (4×2) — a wide layout for the home screen.
- **Detailed** (4×3) — current weather plus more detail.
- **Minimalist** — fully configurable appearance.
- **Forecast Tracking** — the latest snapshot for a monitored date, with a
  change badge.

Each widget can show a different city and follows the app language.

### Radar, air quality and alerts
- Live RainViewer rain radar over OpenStreetMap.
- Air quality where available: PM2.5, PM10, US AQI and European AQI.
- An alerts hub with notification history. Official government alerts are not
  integrated yet — the app says so instead of presenting predictions as
  official warnings.

### Notifications that respect you
- Daily summaries, imminent precipitation, temperature shifts, strong wind
  and forecast-tracking updates.
- Per-category switches and configurable thresholds.
- Quiet hours, de-duplication and cooldowns so you are not spammed.
- No channels you did not ask for, and no notification ads.

### Offline-first
Everything you have seen once is cached on the device. The app remains usable
without a network and clearly marks data that may be out of date.

### Your language
- Ships with English (en-US), Brazilian Portuguese (pt-BR) and Spanish (es-ES).
- Languages are community-maintained XML packs. You can import a new language
  from a file — no app update required.
- RTL layouts are supported at the architecture level.

### Accessible by design
TalkBack semantics, scalable text and a contrast-checked palette are part of
the design system, not an afterthought.

## Privacy

- **No accounts. No analytics. No advertising. No device identifiers.**
- **Location is strictly opt-in per action.** You can use the app entirely
  with manual city search. When you choose “use my location”, the coordinates
  are sent to the weather provider only to fetch that location's forecast.
- **Your data stays on your device.** Favorites, settings, cached forecasts,
  language packs and forecast snapshots live in the app's private storage.

Permissions the app may request, and why:

| Permission | Why it exists |
| --- | --- |
| Internet | Fetch weather, air quality, geocoding and radar tiles |
| Approximate / precise location | Only when you tap “use my location”; optional |
| Notifications | Weather alerts and forecast-tracking updates you enable |
| Receive boot completed | Re-arm the background widget sync after a restart |
| Read sync settings | Let widgets read the shared cache without launching the app |

## Where the data comes from

- Weather forecasts, air quality and geocoding:
  [Open-Meteo](https://open-meteo.com/) (CC BY 4.0).
- Rain radar: [RainViewer](https://rainviewer.com/).
- Map tiles: © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

The provider sits behind a `WeatherProvider` abstraction, so additional
sources can be added without touching the UI or storage layers. See
[NOTICE](NOTICE) for the complete attribution list.

## Build from source

**Requirements:** JDK 17 or newer and the Android SDK with platform 36 and
build-tools 36. Android Studio is the easiest path: open the project and press
Run.

From a terminal:

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew testDebugUnitTest         # unit tests for all modules
./gradlew :app:assembleRelease      # optimized release build
```

The debug APK is written to `app/build/outputs/apk/debug/`. A release build
needs a signing configuration — see [docs/BUILDING.md](docs/BUILDING.md) for
headless/CI setups and signing notes.

### Test

```bash
./gradlew testDebugUnitTest                  # Kotlin/Android unit tests
cd tools/langcheck && go test ./...          # language-pack validator
cd tools/forecast-fixtures && go test ./...  # fixture tooling
```

## Project layout

| Path | What lives there |
| --- | --- |
| `app/` | Application entry point, manifest, DI wiring and navigation |
| `feature/` | Compose screens: weather, forecast, alerts, tracking, maps, air quality, locations, settings |
| `widgets/` | Five Jetpack Glance home-screen widgets |
| `data/` | APIs, provider abstraction, cache-first repositories and serialization |
| `core/` | Domain models, Room, networking, design system, location, localization, notifications |
| `languages/` | Built-in XML language packs and the translation template |
| `docs/` | Architecture, building, localization, roadmap and progress |
| `tools/` | Go utilities for validating language packs and forecast fixtures |

Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the modules fit
together.

## Translate

Localization is community-driven and file-based:

1. Copy `languages/example.xml` to `languages/<your-tag>.xml`.
2. Translate the `<string>` bodies, keeping ids, sections and `%1$s`
   placeholders intact.
3. Validate with `go run ./tools/langcheck languages/<your-tag>.xml`.
4. Open a pull request — or import the file directly on your phone from
   **Settings → Language → Import language pack**.

See [docs/LOCALIZATION.md](docs/LOCALIZATION.md) for the full schema.

## Contributing

Bug reports, feature ideas, translations and code are welcome. Start with
[CONTRIBUTING.md](CONTRIBUTING.md) for the workflow and code style, and check
[docs/ROADMAP.md](docs/ROADMAP.md) for what is planned. Development status is
tracked in [docs/PROGRESS.md](docs/PROGRESS.md).

## License

Pilas Weather is licensed under the **Mozilla Public License 2.0**. Each source
file is licensed under MPL-2.0; see [LICENSE](LICENSE). Third-party notices and
data-source attribution are in [NOTICE](NOTICE).
