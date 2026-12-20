---
name: duplicate-code
description: >
  Find copied code in Messages Minus and remove it without changing
  behaviour, and avoid new copies: the duplicate scripts, what may stay
  copied, the legacy UI, and the traps of scripted edits. Use for a cleanup
  or "duplicate code" request, before adding code that looks like code
  elsewhere, and in reviews.
---

# Duplicate code

One copy per behaviour: a fix then lands once and can't be missed in a forgotten copy.

## Find

From the repo root:

- `python3 .agents/skills/duplicate-code/scripts/dups.py`: every file pair with 10+ equal lines.
- `python3 .agents/skills/duplicate-code/scripts/dupranges.py <a.kt> <b.kt>`: each block of one pair with its line ranges (paths relative to `app/src/main/java/com/redpantyhose/messages_minus/`).

## The legacy UI

Most copies are between the redesigned screens and `ui/legacy/` (Settings, Conversations, Advanced settings, Accessibility). The app keeps both: "New UI" is a setting. So:

- A change to one screen is made in its legacy twin too (the long-press sheet, the settings rows). Grep both before committing.
- Shared logic moves into a helper both call (`SheetActionRow`, `SenderCleanupDialog`, `MarkAsSpamDialog` are shared this way). Layout may stay copied.

## Avoid new copies

Before writing a second dialog, row or screen of the same kind, search for the first one and reuse it: `SettingsRow`, `SheetActionRow`, `ExpressiveTabs`, `EmptyFolder`, `RetentionControls`, `AutoDeleteDurationAction`.

## Remove a copy

1. A pinning test first, committed alone, that passes on the old code.
2. Then the helper, in the package of the code it serves. Only move code: no change to texts, keys, values or order of visible effects.
3. Delete what got unused: imports, fields, wrappers.
4. Run the touched tests, then the scripts: the pair must be gone.

## Unused code

- A quick finder: count every identifier in `src/main` (plus manifest and resources) and list declarations that appear only once. Check each by hand: data class fields, delegates and reflection are false positives.
- Code used only by its own tests is dead too: remove it with those tests.
- Never remove an import of `getValue`/`setValue`: Kotlin's `by` delegates use them invisibly.

## Traps of scripted edits

- Assert one match per file, and write nothing if any match fails. Check `git diff --stat` for sizes you did not expect.
- `open(p, 'w').write(open(p).read() ...)` empties the file before reading it: read first, then write.
- An interrupted command may have done half of its edits: check the files before running it again.
