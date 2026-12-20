# Developer guide

Messages⁻ builds from the command line; Android Studio is optional.

## You need

- JDK 21
- The Android SDK (the version `compileSdk` in `app/build.gradle.kts` names), with its path in `local.properties`:

```
sdk.dir=/path/to/android-sdk
```

## Build and test

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # JUnit tests in app/src/test and mms/src/test
```

Every push to `development` runs the tests in GitHub Actions (`.github/workflows/tests.yml`).

## Layout

- `app/`: the app. Code in `app/src/main/java/com/redpantyhose/messages_minus/`, Compose previews in `app/src/debug/`, strings in 14 locales under `app/src/main/res/values*/`.
- `mms/`: the MMS library (PDU parsing and composing, transports, the MMS store). How the wire format works is in `docs/Mms/`.
- `tools/add-material-icon.sh`: copies a Material icon into the app instead of pulling in the whole icon library.

Rules for changes, branches and releases are in [AGENTS.md](../AGENTS.md) and `.agents/skills/`.
