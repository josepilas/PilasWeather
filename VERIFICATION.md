# Build & test verification log — 2026-12-13

## Verified in this environment
- **Gradle wrapper generated** (8.14.9) and full configuration phase passes for all 25 modules.
- **Dependency graph resolves**: AGP 8.13.2, Kotlin 2.5.0, KSP 2.3.15, Hilt 2.58,
  Compose BOM 2026.06.01 (ui 1.11.4 / material3 1.4.0), Glance 1.1.1, Room 2.8.5,
  DataStore 1.3.0, Work 2.12.0, Retrofit 3.0.0, OkHttp 5.1.0, Vico 2.1.0, osmdroid 6.1.20.
  (Pinned to the last generation compatible with compileSdk 36 — the Dec-2026
  AndroidX generation requires compileSdk 37 + AGP 9.1, whose platform is not
  yet published; verified by reading each AAR's aar-metadata.properties.)
- **Kotlin compilation: 0 `e:` errors** across all modules (reached in
  build-log-4..9; remaining failures were Maven Central HTTP 429 rate limits on
  artifact downloads, not source errors).
- **Resources link** after theme fix (AppCompat DayNight parents).
- **Go toolchain: all tests pass**
  - tools/langcheck: `ok github.com/pilas-weather/tools/langcheck` —
    XXE/DOCTYPE rejection, duplicate ids, placeholder mismatch, missing
    translation, unknown ids, plus validation of the shipped packs (312/312
    strings, zero errors for en-US, pt-BR, es-ES, example.xml).
  - tools/forecast-fixtures: 5/5 PASS (fixture validation, ragged-array
    rejection, snapshot extraction, spec scenario emission).
- **Language packs**: python cross-check — identical id sets across all 4 packs,
  0 missing, 0 extra, 0 placeholder mismatches.
- **Live API verification**: Open-Meteo geocoding + air-quality endpoints
  200-verified live (real responses recorded); forecast API rate-limited from
  this sandbox IP during development (fixtures from the documented schema used
  in tests instead); RainViewer radar tile URL verified with a live frame
  (PNG 256×256, HTTP 200).

## Blocked in this environment (and the exact resume point)
Maven Central began returning HTTP 429 for artifact downloads after the
initial ~1 GB dependency pull (burst rate limit on the sandbox IP). The build
reaches `:app:compileDebugKotlin` with **zero Kotlin errors**; remaining work
is purely completing dependency downloads. Resume anywhere with:

    ./gradlew :app:assembleDebug --max-workers=2
    ./gradlew testDebugUnitTest

(first invocation finishes downloads; Gradle caches everything already
fetched, so this completes in minutes on an unrestricted network).
