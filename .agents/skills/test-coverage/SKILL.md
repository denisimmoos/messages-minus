---
name: test-coverage
description: >
  Every change in Messages⁻ ships with a JUnit test, and untested logic
  nearby gets one when it is cheap: what counts as easy, the source-parsing
  tests and their traps, and how to run only what you touched.
---

# Tests

Every code change ships with a JUnit test under `app/src/test/java/...` that covers the changed logic. For a bug fix the test must fail before the fix and pass after it. The full suite (about 2,450 tests in `app` and `mms`) must stay green.

## Kinds of tests here

- **Pure logic**: policies and parsers kept as plain Kotlin objects so they test without Android (`SenderCleanupPolicy`, `SpamArrival`, `RetentionPolicy`, `MmsSupport`). Prefer this: move a decision out of a composable or the repository into such an object and test that.
- **Source-parsing tests**: about a dozen tests read `src/main` as text and anchor on declarations (`ArchivedInboundTest`, `BlockedBadgeDismissTest`, `PreviewCoverageTest`, `SettingsScrollStateTest`, `NavTransitionDepthTest`). When a rename breaks one, fix the anchor to be visibility-agnostic (`Regex("(?:private|internal|public)?\\s*fun Name\\(")`), don't revert the change.
- **Resource tests**: `TranslationParityTest`, `PersianLocaleTest`, `BlockedFolderLabelTest` check the 14 locales (`.agents/skills/translations`).
- **Preview coverage**: every visual composable in `src/main` needs a preview (`.agents/skills/compose-previews`).
- **Repository checks** in `ci/`: `UnusedCodeTest` (no declaration nobody calls), `SdkLevelsTest` (min 29, target and compile 37), `EmulatorSmokeTest`, `ReleasePipelineTest`, `SecurityWorkflowTest`, `IssueTemplatesTest`. They read workflow, Gradle and doc files at run time.
- **Lint**: `./gradlew :app:lintDebug :mms:lintDebug` checks only `NewApi` (an API newer than min SDK 29 without a version check) and fails the build. CI runs it with the tests. For a helper that checks the SDK level itself, annotate it with `@ChecksSdkIntAtLeast` instead of suppressing.

## Cheap tests on the way (do them)

When you touch code and notice untested logic nearby, add a test if all of these hold: it is logic, not layout; it fits in one test file; it needs no app change beyond widening `private` to `internal`; it takes well under 30 minutes. Priority: messages arrive and are stored > nothing is lost (backup, trash, cleanup) > notifications > everything else.

## Skip

UI-only code, tests that only raise a number without checking behaviour, anything that needs a real device.

## How

1. While fixing, re-run only what failed: `./gradlew :app:testDebugUnitTest --tests '<class or pattern>'`.
2. Before a commit, run the full suite once (`./gradlew :app:testDebugUnitTest :mms:testDebugUnitTest --continue`), and find failures in `*/build/test-results/testDebugUnitTest/*.xml`. A test that reads a file outside `src/` may come back from the build cache after only that file changed: add `--rerun-tasks` then.
3. Never skip, disable or loosen a test to get green.

## A test finds a bug

Don't fix it silently inside the test commit. Tell the user what is wrong and where, and fix it after the user's ok in its own commit.

## Regression scripts

Upstream also asks for a `scripts/test-*.sh` emulator script per change. Its `scripts/` submodule was removed from this fork, which couldn't fetch it, and the cloud has no emulator. JUnit plus Denis's phone test cover changes here.
