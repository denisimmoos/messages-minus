# Developer guide

M⁻ builds from the command line; Android Studio is optional.

## You need

- JDK 21
- The Android SDK (the version `compileSdk` in `app/build.gradle.kts` names), with its path in `local.properties`:

```
sdk.dir=/path/to/android-sdk
```

## Build and test

```bash
./gradlew assembleDebug                      # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest                  # JUnit tests in app/src/test and mms/src/test
./gradlew :app:lintDebug :mms:lintDebug      # Android API level check (lint NewApi)
```

The app targets Android 17 (API 37) and runs on Android 10 (API 29) and newer.

## CI

- `.github/workflows/tests.yml` runs the unit tests and the NewApi lint on every push to any branch that changes the app, the `mms` module, the Gradle files or the CI files. A change to README, docs or skills starts no run.
- The same workflow starts the debug app on emulators with Android 10, 12, 14 and 17 (`.github/emulator/smoke.sh`): install, default SMS app, receive an SMS, no crash. This runs only for a push that will be released, or when started by hand (**Actions > Tests > Run workflow**). A push to `main` skips an Android version that a beta on `development` passed with the same code: `.github/emulator/same-code.sh` compares them and allows only another version and files that are not part of the app to differ (docs, skills, issue templates, unit tests). In any doubt the check runs.
- A green run on `development` or `main` starts `.github/workflows/release.yml`, which tags and publishes a new version. How versions and releases work is in `.agents/skills/release/SKILL.md`.

## Layout

- `app/`: the app. Code in `app/src/main/java/com/redpantyhose/messages_minus/`, Compose previews in `app/src/debug/`, strings in 14 locales under `app/src/main/res/values*/`.
- `mms/`: the MMS library (PDU parsing and composing, transports, the MMS store). How the wire format works is in `docs/Mms/`.
- `tools/add-material-icon.sh`: copies a Material icon into the app instead of pulling in the whole icon library.

Rules for changes, branches and releases are in [AGENTS.md](../AGENTS.md) and `.agents/skills/`.
