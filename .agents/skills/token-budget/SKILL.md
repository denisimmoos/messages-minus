---
name: token-budget
description: >
  Work token-efficiently in Messages⁻: search before reading, read only
  the needed lines, trim command output, short answers. A rule for every
  task, not only on request.
---

# Token budget

This applies to every task.

## Reading

- Search first (grep for the id, string key or function), then read only the lines around the hit. Read a whole file only when it is short or fully needed.
- The big files are never read whole: `data/Repository.kt` (about 5,400 lines), `ui/ChatScreen.kt` (about 4,100), `MainActivity.kt` (about 2,800), `ui/ConversationsScreen.kt` (about 1,500), `data/Db.kt` (about 600). Grep, then read a window.
- Read a file once per task. Note what matters instead of reading it again.
- Never read generated or binary files: `build/`, `app/build/`, `.gradle/`, `*.jar`, `*.apk`, fonts, images.
- String files are split by screen (`values/strings_*.xml`) and exist in 14 locales: grep the key, never read a whole file.

## Commands

- Trim output: `gh api … -q …`, `| head`, `| tail -30` for Gradle.
- Gradle: `--quiet --console=plain`. On failure, read only the first `e:` line and the failed test's report (`app/build/test-results/testDebugUnitTest/*.xml`).
- Combine independent lookups in one command instead of many small calls.
- Gradle only in the foreground, with a timeout. A Gradle run in the background hangs the next one: stop it with `./gradlew --stop`.
- Don't poll: no sleep loops, no repeated status calls.

## Answers

- Lead with the result. Short drafts and answers.
- No restating, no summary of what was just shown.
- Show a long draft once; for a change, show only the changed part.

## Larger work

- Many independent items (issues, files): handle one group at a time and keep only the result in the conversation.
