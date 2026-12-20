---
name: test-coverage
description: >
  Every change in Messages Minus ships with a JUnit test, and untested logic
  nearby gets one when it is cheap: what counts as easy, the source-parsing
  tests and their traps, and how to run only what you touched.
---

# Tests

Every code change ships with a JUnit test under `app/src/test/java/...` that covers the changed logic. For a bug fix the test must fail before the fix and pass after it. The full suite (about 2,100 tests) must stay green.

## Kinds of tests here

- **Pure logic**: policies and parsers kept as plain Kotlin objects so they test without Android (`SenderCleanupPolicy`, `SpamArrival`, `RetentionPolicy`, `MmsSupport`). Prefer this: move a decision out of a composable or the repository into such an object and test that.
- **Source-parsing tests**: about a dozen tests read `src/main` as text and anchor on declarations (`ArchivedInboundTest`, `BlockedBadgeDismissTest`, `PreviewCoverageTest`, `SettingsScrollStateTest`, `NavTransitionDepthTest`). When a rename breaks one, fix the anchor to be visibility-agnostic (`Regex("(?:private|internal|public)?\\s*fun Name\\(")`), don't revert the change.
- **Resource tests**: `TranslationParityTest`, `PersianLocaleTest`, `BlockedFolderLabelTest` check the 14 locales (`.agents/skills/translations`).
- **Preview coverage**: every visual composable in `src/main` needs a preview (`.agents/skills/compose-previews`).

## Cheap tests on the way (do them)

When you touch code and notice untested logic nearby, add a test if all of these hold: it is logic, not layout; it fits in one test file; it needs no app change beyond widening `private` to `internal`; it takes well under 30 minutes. Priority: messages arrive and are stored > nothing is lost (backup, trash, cleanup) > notifications > everything else.

## Skip

UI-only code, tests that only raise a number without checking behaviour, anything that needs a real device.

## How

1. While fixing, re-run only what failed: `./gradlew testDebugUnitTest --tests '<class or pattern>'`.
2. Before a commit, run the full suite once (`./gradlew testDebugUnitTest --continue`), and find failures in `app/build/test-results/testDebugUnitTest/*.xml`.
3. Never skip, disable or loosen a test to get green.

## A test finds a bug

Don't fix it silently inside the test commit. Tell the user what is wrong and where, and fix it after the user's ok in its own commit.

## Regression scripts

`AGENTS.md` of the upstream project also asks for a `scripts/test-*.sh` emulator script per change. Those live in the upstream `scripts/` submodule, which this fork can't reach and the cloud can't run. Write one only when the submodule is checked out and an emulator is available, and say so when you skip it.
