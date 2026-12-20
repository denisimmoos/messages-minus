---
name: release
description: >
  Build an APK for the user's phone or publish a release of Messages Minus:
  the sideload build and its fixed key, version numbers, release notes,
  release.yml, and the known traps.
---

# Phone build or release

Ask the user which one. Never release without an explicit ok.

## Phone build (sideload)

- `./gradlew assembleSideload -PsideloadKeystore=<path>` → `app/build/outputs/apk/sideload/app-sideload.apk` (about 8 MB: R8 and resource shrinking like release, not debuggable).
- The fixed key is in the project's shared files: `messages-signing/sideload.keystore` (store and key password `sideload`, alias `sideload`). Copy it outside `/tmp` before building. Never commit it. Without the property the build falls back to the machine's debug key, and the phone then refuses to update ("App not installed").
- The app ID is `claude.redpantyhose.messages_minus` and the name "Messages Minus", so it installs next to the original Messages app. It does not share data with it.
- The user has no cable. Hand over the file, never a GitHub release or tag:
  - In a Claude project thread: copy it to the shared files folder (`messages-cleanup/messages-minus-sideload.apk`) and attach it, with its test plan (`.agents/skills/test-plans`).
  - Locally: give the user the path.
- `assembleDebug` (about 50 MB, debuggable) is only for local debugging, never for the phone.

## GitHub build

`.github/workflows/sideload-build.yml` builds the same signed APK on every push to `development` and replaces the `sideload-latest` pre-release with it (asset `messages-minus-sideload.apk`). It needs the repository secret `SIDELOAD_KEYSTORE_BASE64` (the keystore, base64) and fails without it rather than sign with another key. `SIDELOAD_PASSWORD` is optional; the default is `sideload`.

## Release

0. Review and clean up first, every time: read the whole diff since the last release and
   - review it for bugs and inconsistencies (14 locales, settings, backup, `.agents/skills/android-review`) and fix them;
   - remove dead code, duplicates and stale comments (`.agents/skills/duplicate-code`);
   - write tests for the changed logic (`.agents/skills/test-coverage`);
   - run the **full** unit suite (`./gradlew testDebugUnitTest`) and `./gradlew assembleRelease`. R8 shrinks only the minified builds: a missing keep rule in `app/proguard-rules.pro` crashes them at launch while debug builds work, so test the sideload build on the phone.
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`. Both stay literal values (F-Droid reads them).
2. Release notes and `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (max 500 characters).
3. One commit, push after ok (`.agents/skills/branches`).
4. `.github/workflows/release.yml` runs on a pushed tag `v*` and signs with the repository secrets. This fork has no signing secrets yet: until the user adds them, a release is the sideload APK handed over by hand.
5. Never upload R8's `mapping.txt` anywhere.

## Traps

- A test that passes alone can fail in the full run: source-parsing tests read `src/main` as text and break on renames (see `AGENTS.md`).
- `lintDebug` has many old errors from upstream; CI does not run it. Don't add new ones.
- Never reuse or move a tag. A failed release gets a new version.
