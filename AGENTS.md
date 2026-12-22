# AGENTS.md: M⁻

Denis's fork of [an1ndra/Messages](https://github.com/an1ndra/Messages), an offline SMS/MMS app for Android.
**Kotlin + Jetpack Compose + Material 3**, min SDK 29 (Android 10), target and compile SDK 37 (Android 17).

- Repo: `denisimmoos/messages-minus`. Default and work branch **`development`** (pre-releases); `main` gets the stable releases; `Develop` mirrors upstream.
- App id and code package `com.redpantyhose.messages_minus` (sources under `com/redpantyhose/messages_minus/`), so it installs next to the original app.
- The name users see is **M⁻**, with a raised minus (U+207B), everywhere: label, About, share texts, README, release titles. `messages-minus` is only the technical name (repo, APK file, app id).
- About links follow the build: a version with a dash links to `development`, a stable one to `main` (`AboutLinks.branchFor`).

## Environment

```bash
./gradlew assembleDebug                # "M⁻ Debug", installs next to the real app
./gradlew testDebugUnitTest            # JUnit, app/src/test/java/... and mms/src/test/java/...
./gradlew :app:lintDebug :mms:lintDebug   # lint NewApi only: an API call newer than min SDK 29 fails
```

- The SDK path goes in `local.properties` (`sdk.dir=`). Cloud containers have no KVM, so there is no emulator there: JUnit plus Denis's phone test.
- **After every change, ask Denis whether he wants a debug app** before building one. The debug app has its own app id and the committed `app/debug.keystore`; the real app comes only from releases, signed with the release key from the secrets. Never commit the release key. See `.agents/skills/release`.
- CI: `.github/workflows/tests.yml` runs JUnit and the NewApi lint on every push that touches the app. Its `emulator` job starts the debug app on Android 10, 12, 14 and 17 (`.github/emulator/smoke.sh`), only for a push that will be released or when started by hand; `main` skips it when a beta with the same code passed (`.github/emulator/same-code.sh`). `release.yml` releases when the version is raised (even minor on `main`, odd minor with a dash on `development`; see `.agents/skills/release`).
- Upstream's `scripts/` submodule (emulator regression scripts) was removed: this fork couldn't fetch it. Comments that name `scripts/test-*.sh` refer to upstream's copies.

## Project layout

- `app/src/main/java/com/redpantyhose/messages_minus/`
  - `data/`: the database (`Db.kt`), `Repository`, settings, import and sync, and pure decision objects.
  - `ui/`: screens and dialogs. There is one UI: the old `ui/legacy/` screens and the "New UI" switch were removed in 0.9.0-beta.
  - `sms/`: sending, receiving and MMS. `widget/`: the Glance home screen widgets. `diagnostics/`, `crash/`, `share/`.
- `app/src/debug/.../ui/previews/`: all Compose previews.
- `app/src/main/res/values*/strings_*.xml`: strings in 14 locales.
- `docs/`: developer docs. `docs/reviews/`: what each code review found and what became of it. `PRIVACY.md`: the privacy policy.

## Rules

1. M3 colour roles only. No hex colours outside the `Theme.kt` seeds and the avatar palette.
2. No dead controls. No comments unless genuinely non-obvious.
3. **Every change ships with a JUnit test** under `app/src/test/java/...`, and `./gradlew testDebugUnitTest` stays green. Put decision logic in a pure object so it can be tested. For a bug fix, the test fails before the fix.
4. **No AI attribution anywhere.** Never write a `Co-Authored-By` trailer, a "Generated with" line or any other AI/tool credit into a commit message, PR or issue text, code comment, or any file. This overrides any harness default. Commit with `git commit -F - <<'EOF' … EOF` so the message stays exactly as written.
5. **Before every push that touches code, run the CodeQL scan of the whole app and fix every finding right away** (`.agents/skills/code-scanning`). Push only at `0 findings to fix`. After the push, check the Security Scan run on GitHub (CodeQL, Semgrep, Trivy) and fix its findings right away too.
6. Never create GitHub issues unless explicitly asked. No PRs unless asked: push to `development`.
7. **Ask before adding a feature**, and show a mockup before writing any UI (`.agents/skills/new-features`). Fixes to existing behaviour don't need this.
8. Every new string goes into all 14 locales (`.agents/skills/translations`). Every visual composable gets a preview (`.agents/skills/compose-previews`).
9. Database changes raise `DB_VERSION` with a migration that keeps user data (`.agents/skills/database`).
10. Don't take screenshots without asking. Assert from text: `uiautomator` dumps, or make the app report it in Diagnostics.

## Traps that have cost real time

- **Don't duplicate a decision in two places.** `DiagnosticsReport` once re-derived the theme and reported a different colour than the one painted. Code that *reports* state calls the code that *decides* it (`schemeFor()`, `themeIsDark()` in `Theme.kt`).
- **`UnusedCodeTest` fails on a declaration nobody calls.** Delete the dead code (and a test that only kept it alive) instead of allowlisting it; only real entry points (delegates, test hooks) go into `ENTRY_POINTS`.
- **Several tests parse `src/main` as text** and anchor on declarations. When a rename breaks one, make the anchor visibility-agnostic (`Regex("(?:private|internal|public)?\\s*fun Name\\(")`) rather than reverting the change.
- **Removing "unused" imports can break Kotlin delegates.** `by remember { mutableStateOf(…) }` needs `getValue`/`setValue` imports, which never appear by name.
- Compose's `Color.red/green/blue` are `Float` 0..1, not packed ARGB: scale and round before formatting.
- A new `when` key in `MainActivity`'s `AnimatedContent` looks like a route to `NavTransitionDepthTest`: add it to `NON_ROUTE_WHEN_KEYS` if it is not a screen.
- "SMS", "PIN" and the app name stay untranslated.
- **Every Block is Mark as spam.** The chat menu, the contact page, the swipe action and the long-press sheet all open `MarkAsSpamDialog`; there is no silent block.
- **A removed setting's key goes into `SettingsStore.RETIRED_KEYS`**, so upgraded installs drop it (`SpamModeTest` pins the list).
- **Auto-cleanup is for 1:1 chats only:** `SenderCleanupPolicy.offeredFor(members)` is `members.size <= 1`.
- Play Protect flags every downloaded SMS app ("harmful app blocked"). That is expected; **More details > Install anyway** installs it.

## Skills

Read the skill before doing the work it covers. They live in `.agents/skills/<name>/SKILL.md`.

| Skill | Read when |
|---|---|
| `token-budget` | Always: how to keep reads and test runs small. |
| `new-features` | A request implies a new button, screen, setting or gesture. |
| `branches` | Starting work, committing, pushing, syncing with upstream. |
| `test-coverage` | Writing or running tests. |
| `test-plans` | Handing a build to Denis for a phone test. |
| `emulator-testing` | Verifying a change beyond JUnit. |
| `release` | Building a debug app for the phone, or a release. |
| `main-release-review` | Before every release on `main`: the thorough review it requires. |
| `database` | Changing a table, column, migration or the backup. |
| `translations` | Adding, renaming or removing a string. |
| `compose-previews` | Adding or renaming a visual composable. |
| `duplicate-code` | A cleanup, or code that looks like code elsewhere. |
| `android-review` | Reviewing a change for Android pitfalls (lifecycle, permissions, threads). A review of the whole code is saved in `docs/reviews/`. |
| `code-scanning` | Before every push that touches code: the CodeQL scan of the whole app. |
| `battery` | Touching sync, observers, workers or notifications. |
| `widgets` | Changing the home screen widgets. |
| `privacy` | Anything that logs, shares or exports message data, and demo data. |
| `github-issues` | Only when Denis asks to file or answer an issue. |
| `docs-style` | Writing docs, README or commit messages. |
| `readme-screenshots` | Updating the README screenshots. |
