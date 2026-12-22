---
name: duplicate-code
description: >
  Find copied code in M⁻ and remove it without changing
  behaviour, and avoid new copies: the duplicate scripts, what may stay
  copied, removing a whole UI, and the traps of scripted edits. Use for a cleanup
  or "duplicate code" request, before adding code that looks like code
  elsewhere, and in reviews.
---

# Duplicate code

One copy per behaviour: a fix then lands once and can't be missed in a forgotten copy.

## Find

From the repo root:

- `python3 .agents/skills/duplicate-code/scripts/dups.py`: every file pair with 10+ equal lines.
- `python3 .agents/skills/duplicate-code/scripts/dupranges.py <a.kt> <b.kt>`: each block of one pair with its line ranges (paths relative to `app/src/main/java/com/redpantyhose/messages_minus/`).

## Removing a whole surface (how `ui/legacy` went)

The old UI and its "New UI" switch were removed in 0.9.0-beta. What that took, for the next removal:

- Collapse every `if (switch) New(...) else Old(...)` call site first, then `git rm` the package and its previews.
- Retire the setting: delete the property, put its key into `SettingsStore.RETIRED_KEYS`, delete its strings in all 14 locales.
- Tests that counted both copies ("expected 2") now expect 1. Tests that only covered the old copy go.
- A preview of the removed code may have been the only one calling a shared composable (`ScheduledRow`, `ChatSchedulePicker`): `PreviewCoverageTest` then fails. Add a real preview, don't drop the check.
- Grep the comments too: "shared by the redesigned and the legacy list" goes stale.

Shared logic lives in one helper (`SheetActionRow`, `SenderCleanupDialog`, `MarkAsSpamDialog`).

## Avoid new copies

Before writing a second dialog, row or screen of the same kind, search for the first one and reuse it: `SettingsRow`, `SheetActionRow`, `FolderTabs`, `FolderThreadView`, `FolderChatList`, `EmptyFolder`, `DeleteChatsDialog`, `RetentionControls`, `AutoDeleteDurationAction`, `SettingsTopBar`, and everything in `ui/SharedControls.kt` (back button, search field, choice row, delete dialog). Receivers use `finishInBackground`, queries use `data/CursorReads.kt`. `SharedCodeTest` guards some of these.

## Remove a copy

1. A pinning test first, committed alone, that passes on the old code.
2. Then the helper, in the package of the code it serves. Only move code: no change to texts, keys, values or order of visible effects.
3. Delete what got unused: imports, fields, wrappers.
4. Run the touched tests, then the scripts: the pair must be gone.

## Unused code

- `UnusedCodeTest` (`app/src/test/.../ci/`) runs with the suite: it fails on any `fun`, `class`, `object` or `interface` in `app/src/main`, `app/src/debug` or `mms/src/main` whose name appears only once. Delete the declaration; only real entry points (delegate operators, test hooks) go into its `ENTRY_POINTS` list.
- It doesn't see properties, constants or enum entries: for those, count the identifier by hand (plus manifest and resources). Data class fields, delegates and reflection are false positives.
- Code used only by its own tests is dead too: remove it with those tests.
- Never remove an import of `getValue`/`setValue`: Kotlin's `by` delegates use them invisibly.

## Traps of scripted edits

- Assert one match per file, and write nothing if any match fails. Check `git diff --stat` for sizes you did not expect.
- `open(p, 'w').write(open(p).read() ...)` empties the file before reading it: read first, then write.
- An interrupted command may have done half of its edits: check the files before running it again.
- A regex that deletes "the test about X" from many files over-deletes: brace matching by regex breaks Kotlin. Restore with `git checkout HEAD -- <file>` and edit by hand.
