---
name: release
description: >
  Build an APK for the user's phone or publish a release of Messages⁻:
  the sideload build and its fixed key, version numbers, release notes,
  release.yml, and the known traps.
---

# Phone build or release

Ask the user which one. Never release without an explicit ok.

## Phone build (sideload)

- `./gradlew assembleSideload -PsideloadKeystore=<path>` → `app/build/outputs/apk/sideload/app-sideload.apk` (about 4.6 MB: R8, resource shrinking, `localeFilters` for the 14 locales and compressed dex; not debuggable).
- The fixed key is in the project's shared files: `messages-signing/sideload.keystore` (store and key password `sideload`, alias `sideload`). Copy it outside `/tmp` before building. Never commit it. Without the property the build falls back to the machine's debug key, and the phone then refuses to update ("App not installed").
- The app ID is `com.redpantyhose.messages_minus` and the name "Messages⁻", so it installs next to the original Messages app. It does not share data with it.
- The user has no cable. A test build between releases is handed over as a file, not as a tag:
  - In a Claude project thread: copy it to the shared files folder (`messages-cleanup/messages-minus-sideload.apk`) and attach it, with its test plan (`.agents/skills/test-plans`).
  - Locally: give the user the path.
- `assembleDebug` (about 50 MB, debuggable) is only for local debugging, never for the phone.

## Versions

Even minor = stable on `main` (1.2.0, 1.2.1), no dash. Odd minor = pre-release on `development` (1.1.0-beta, 1.3.0-rc1), always with a dash. When a pre-release line is good, it goes to `main` as the next even minor `.0` (the 1.1.x betas become 1.2.0), never a stable 1.1.0. The version code follows from the name: `(major*10000 + minor*100 + patch)*100 + stage`, stage 10+n alpha, 30+n beta, 50+n rc, 90 final (1.1.0-beta → 1010030, 1.2.0 → 1020090). The build stops and names the right code when they don't match.

## Release

0. Review and clean up first, every time: read the whole diff since the last release and
   - review it for bugs and inconsistencies (14 locales, settings, backup, `.agents/skills/android-review`) and fix them;
   - remove dead code, duplicates and stale comments (`.agents/skills/duplicate-code`);
   - write tests for the changed logic (`.agents/skills/test-coverage`);
   - run the **full** unit suite and build the sideload APK. R8 shrinks only the minified builds: a missing keep rule in `app/proguard-rules.pro` crashes them at launch while debug builds work, so test the sideload build on the phone.
1. Raise `versionName` and `versionCode` in `app/build.gradle.kts` (literal values; F-Droid reads them).
2. Optional release notes in `docs/release-notes/v<version>.md`; without them GitHub lists the changes.
3. One commit, push after the user's ok (`.agents/skills/branches`).
4. `.github/workflows/tests.yml` runs; after it is green on `development` or `main`, `.github/workflows/release.yml` creates the tag and the release with the signed APK (`messages-minus-v<version>.apk`). A version on the wrong branch is skipped with a notice. It needs the repository secret `SIDELOAD_KEYSTORE_BASE64` (`SIDELOAD_PASSWORD` optional, default `sideload`) and checks the signer is `CN=Messages sideload`, so every release installs over the sideload builds.
5. Never upload R8's `mapping.txt` anywhere.

## Traps

- A test that passes alone can fail in the full run: source-parsing tests read `src/main` as text and break on renames (see `AGENTS.md`).
- `lintDebug` has many old errors from upstream; CI does not run it. Don't add new ones.
- Never reuse or move a tag. A failed release gets a new version.
- Play Protect blocks a sideloaded SMS app on install ("harmful app blocked"). That is not a signing problem: **More details > Install anyway**. Say so in the test plan.
- From a Claude cloud session the GitHub proxy can push and read Actions runs, but can't change repository settings (default branch, rename) or read or set secrets. Ask the user to do those, with the exact name (`SIDELOAD_KEYSTORE_BASE64`) and the file to paste (`messages-signing/` in the shared files).
- The first release after adding the secret needs a manual **Run workflow** of Tests; release.yml then runs after it.
