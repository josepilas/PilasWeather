# Building Pilas Weather

## Standard setup (Android Studio)

1. Android Studio (Ladybug or newer), JDK 17 bundled.
2. File → Open → the `PilasWeather` directory. Gradle sync pulls everything.
3. Run `:app` on a device/emulator with API 26+.

## CLI-only (headless / CI)

Requirements: JDK 17+, Android SDK with platform 36 + build-tools 36.

```bash
export ANDROID_HOME=/opt/android-sdk   # your SDK root
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
```

If the SDK is missing, provision it without Android Studio:

```bash
sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

### Sandbox recipe (this exact environment)

Used when there is no system Java/SDK (see also `.toolchain/` in the dev
sandbox — the steps are reproducible anywhere):

```bash
# JDK 17 (Temurin)
curl -L -o jdk17.tar.gz "https://api.adoptium.net/v3/bundle/..." # or the GitHub release URL
mkdir .toolchain/jdk17 && tar -xzf jdk17.tar.gz -C .toolchain/jdk17 --strip-components=1

# Android cmdline-tools
curl -L -o cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
mkdir -p .toolchain/android-sdk/cmdline-tools
unzip cmdtools.zip -d .toolchain/android-sdk/cmdline-tools/
mv .toolchain/android-sdk/cmdline-tools/cmdline-tools .toolchain/android-sdk/cmdline-tools/latest

# SDK packages + licenses
yes | .toolchain/android-sdk/cmdline-tools/latest/bin/sdkmanager \
    --sdk_root=$PWD/.toolchain/android-sdk "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

`local.properties` points Gradle at both:

```properties
sdk.dir=/absolute/path/to/.toolchain/android-sdk
org.gradle.java.home=/absolute/path/to/.toolchain/jdk17
```

The first Gradle invocation downloads the wrapper distribution and all
Maven/AndroidX artifacts (~5–10 min on a fast link).

## Toolchain versions (verified 2026-12)

| Component | Version |
| --- | --- |
| AGP | 8.13.2 |
| Gradle | 8.14.9 |
| Kotlin / KSP | 2.5.0 / 2.3.15 |
| Compose BOM | 2026.12.00 (ui 1.13.1, Material3 1.5.0) |
| Glance | 1.2.0 |
| Room / DataStore / Work | 2.8.5 / 1.3.0 / 2.12.0 |
| Hilt | 2.59.2 (+ androidx.hilt 1.4.0) |
| Retrofit / OkHttp | 3.0.0 / 5.5.1 |
| Vico (charts) | 2.1.0 |
| osmdroid | 6.1.20 |
| Go (tools only) | 1.27.x |

## Tests

```bash
./gradlew testDebugUnitTest                  # all Android/Kotlin unit tests
cd tools/langcheck && go test ./...          # pack validator
cd tools/forecast-fixtures && go test ./...  # fixture tooling
go run ./tools/langcheck languages/*.xml     # validate shipped packs
```

Instrumented tests (device/emulator): `./gradlew connectedDebugAndroidTest`.

## Release

`./gradlew :app:assembleRelease` — set `signingConfigs` in
`app/build.gradle.kts` (keep keystore data in `key.properties`, which is
gitignored; use the existing debug keystore for local testing).
