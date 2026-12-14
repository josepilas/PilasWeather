# Roadmap

The five-phase plan from the specification, mapped to reality.

## Phase 1 — Foundation ✅ (complete)
Architecture, toolchain, provider abstraction, localization engine + 3 packs,
Room/DataStore/network layers, navigation, themes.

## Phase 2 — Core weather ✅ (complete)
Current conditions, hourly + daily forecasts, charts, multiple locations,
caching, offline display, error/loading states, weather icons.

## Phase 3 — Widgets & notifications ✅ (complete)
Five widget styles, configuration, localization, refresh handling, cached
fallbacks, notification channels, categories, dedup/cooldown, background
scheduling.

## Phase 4 — Forecast Tracking ✅ (complete)
Monitors, immutable snapshots, change detection with sensitivities,
change notifications, timeline UI, tracking widget, horizon guards.

## Phase 5 — Advanced meteorological features (in progress)
| Feature | Status | Notes |
| --- | --- | --- |
| Radar map | ✅ | RainViewer tiles over OSM (osmdroid) |
| Air quality (PM2.5/PM10/AQI) | ✅ | Open-Meteo air-quality API |
| Accessibility improvements | ✅ | TalkBack semantics, scalable text, contrast |
| Cloud visualization | ⬜ | needs vetted open tile source |
| Wind maps | ⬜ | needs vetted open tile source |
| Temperature/precipitation layers | ⬜ | needs vetted open tile source |
| Official met alerts ingestion | ⬜ | no free global source vetted; abstraction ready |
| Expanded weather history | ⬜ | Open-Meteo historical endpoint |
| Additional providers | ⬜ | `WeatherProvider` seam ready |
| Widget customization (all styles) | ⬜ | minimalist done; extend pattern |
| Performance profiling pass | ⬜ | startup, memory, battery measurements |
| Play/F-Droid release automation | ⬜ | CI signing, screenshots |

## Post-1.0 ideas
- Per-monitor custom thresholds UI (engine already accepts them).
- Radar animation loop (frames endpoint already consumed).
- Wear OS companion widget.
- Opt-in sync/backup of settings (explicitly opt-in, off by default).
