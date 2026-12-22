---
name: release
description: >
  Build an APK for the user's phone or publish a release of M⁻:
  the debug build, the release key, version numbers, release notes,
  release.yml, and the known traps.
---

# Phone build or release

Ask the user which one. Never release without an explicit ok.

## Debug build for the phone

- **After every change, ask Denis whether he wants a debug app.** Build and hand it over only when he says yes.
- `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` (not shrunk).
- It installs next to the real app: app id `com.redpantyhose.messages_minus.debug`, launcher name "M⁻ Debug", an orange icon, version `<name>-debug-<short commit>`. It has its own data. It receives SMS only while it is the default SMS app.
- It is signed with the committed `app/debug.keystore` (passwords `android`, alias `androiddebugkey`, not secret), so every debug build from any machine installs over the last one.
- Build it after committing, so the commit in its version is the one pushed.
- The user has no cable. Hand it over as a file:
  - In a Claude project thread: copy it to the shared files folder as `messages-cleanup/messages-minus-debug-<short commit>.apk` and attach it, with its test plan (`.agents/skills/test-plans`).
  - Locally: give the user the path.

The real app (`com.redpantyhose.messages_minus`, "M⁻") comes only from releases.

## Versions

Even minor = stable on `main` (1.2.0, 1.2.1), no dash. Odd minor = pre-release on `development` (1.1.0-beta, 1.3.0-rc1), always with a dash. When a pre-release line is good, it goes to `main` as the next even minor `.0` (the 1.1.x betas become 1.2.0), never a stable 1.1.0. The version code follows from the name: `(major*10000 + minor*100 + patch)*100 + stage`, stage 10+n alpha, 30+n beta, 50+n rc, 90 final (1.1.0-beta → 1010030, 1.2.0 → 1020090). The build stops and names the right code when they don't match.

## Release

**A release on `main` needs the thorough review first, always: `.agents/skills/main-release-review`.** It ends with a beta Denis has used on the phone and his go. Its notes link that review (`blob/main/docs/reviews/...`; ReleaseReviewTest checks it).

0. Review and clean up first, every time: read the whole diff since the last release and
   - review it for bugs and inconsistencies (14 locales, settings, backup, `.agents/skills/android-review`) and fix them;
   - remove dead code, duplicates and stale comments (`.agents/skills/duplicate-code`);
   - write tests for the changed logic (`.agents/skills/test-coverage`);
   - run the **full** unit suite and build the release APK once: `CI=1 ./gradlew :app:assembleRelease` (unsigned) or with `RELEASE_KEYSTORE`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`, `KEY_ALIAS=sideload` set. R8 shrinks only the release build: a missing keep rule in `app/proguard-rules.pro` crashes it at launch while debug builds work.
1. Raise `versionName` and `versionCode` in `app/build.gradle.kts` (literal values; F-Droid reads them).
2. Optional release notes in `docs/release-notes/v<version>.md`; without them GitHub lists the changes.
   **Links follow the release's branch.** A release on `main` links only to `main` (`blob/main/...`, `tree/main/...`, `?branch=main`); a pre-release links only to `development`. Never link a release to a `claude/` or other work branch. The app does the same (`AboutLinks.branchFor`: a version with a dash opens development, without opens main), and the README shows one Tests badge per branch. ReleaseLinksTest checks the notes, the README and AboutLinks.
   A release on `main` (a version without a dash) **must** have release notes, and they open with a new limerick about M⁻ and what this release brings: five lines, rhyme AABBA, then a blank line and the notes. Write a fresh one every time, never reuse one, and keep names and personal data out of it. Pre-releases on `development` get no limerick. ReleaseLimerickTest checks it.
   Add the version on top of the `app-version` list in both `.github/ISSUE_TEMPLATE/*.yml` (IssueTemplatesTest checks it).
3. One commit, push after the user's ok (`.agents/skills/branches`).
4. `.github/workflows/tests.yml` runs; after it is green on `development` or `main`, `.github/workflows/release.yml` creates the tag and the release with the signed APK (`messages-minus-v<version>.apk`). A version on the wrong branch is skipped with a notice. It needs the repository secret `SIDELOAD_KEYSTORE_BASE64` (`SIDELOAD_PASSWORD` optional, default `sideload`) and checks the signer is `CN=Messages sideload` (the release key's historic name; its file is `messages-signing/sideload.keystore` in the shared files, never committed), so every release installs over the last.
5. Never upload R8's `mapping.txt` anywhere.

## Traps

- A test that passes alone can fail in the full run: source-parsing tests read `src/main` as text and break on renames (see `AGENTS.md`).
- Lint checks only `NewApi` and fails the build (`.agents/skills/test-coverage`); CI runs it with the tests. Other lint checks have many old upstream findings and are off.
- A release push also runs the emulator job on Android 10, 12, 14 and 17 (`.agents/skills/emulator-testing`). If it fails or is cancelled, Tests is not green and nothing is released.
- **`main` always follows a tested beta.** A push to `main` skips the emulator check on an Android version when a beta on `development` passed it with the same code. Only the version name and code and files that are not part of the app may differ: `docs/`, `.agents/`, the Markdown files at the top, `.github/ISSUE_TEMPLATE/`, the unit tests and the comparing script itself (`.github/emulator/same-code.sh`). So the release commit on `main` changes nothing else; any other change, or an API error, runs the emulators.
- Never reuse or move a tag. A failed release gets a new version.
- Play Protect blocks a downloaded SMS app on install ("harmful app blocked"). That is not a signing problem: **More details > Install anyway**. Say so in the test plan.
- From a Claude cloud session the GitHub proxy can push and read Actions runs, but can't change repository settings (default branch, rename) or read or set secrets. Ask the user to do those, with the exact name (`SIDELOAD_KEYSTORE_BASE64`) and the file to paste (`messages-signing/` in the shared files).
- The first release after adding the secret needs a manual **Run workflow** of Tests; release.yml then runs after it.
