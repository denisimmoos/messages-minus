---
name: main-release-review
description: >
  The thorough review of the whole code that comes before every release on
  main: rounds by area, fixes with tests, a review of the fixes, the write-up
  and a beta tried on a phone. Use before preparing any stable version.
---

# Review before a main release

**No release goes to `main` without this review, however small it is.** It is done on `development`, before the last beta, because `main` gets the same code as a tested beta. `ReleaseReviewTest` fails when the notes of a stable version don't link its own review.

## 1. Review everything

Read all the code, not only the changes since the last release, split into areas:

- **Picture messages**: `mms/`, downloading, sending, storing and reading them.
- **Data**: `Repository`, `Db`, sync, spam and cleanup rules, scheduled messages, backup and restore.
- **System side**: `sms/`, notifications, widgets, the manifest, release build rules, workflows.
- **Chat**: `MainActivity`, `ChatScreen`, sharing, drafts and attachments.
- **Other screens**: lists, settings, contacts, and the strings in 14 locales.

Use `android-review` as the checklist. Ask in every area what the tests tend to miss:

- a **group** where the code was made for one person;
- a **double tap**, two things at once, or a sync at that moment;
- the phone turned, the chat left or the app killed **halfway**;
- a damaged, foreign or very old file, and full storage;
- a SIM whose carrier has **switched MMS off**, for everything that is sent (the carrier settings often don't say so);
- **two SIMs**, one of them removed, no contact, a sender with a text name or none;
- what stays visible with app lock, privacy mode or a locked message;
- a failure that nobody is told about.

A finding names the place, what triggers it and what the user loses. Confirm it in the code before fixing it. Tell Denis what was found, in plain words, before the fixes start.

## 2. Fix

- Fix everything, each with a test that fails without the fix. A test that only reads the source is the last resort.
- Ask Denis only when a fix changes how a feature is meant to work.

## 3. Review again

Start with the fixes and the code around them, then read everything once more. New fixes break things too. **Repeat until a round finds nothing serious** and only small gaps in the last fixes. A round that found something serious is never the last one.

## 4. Check

The full unit suite, lint, and the shrunk release build (`release`, step 0).

## 5. Write it up

- `docs/reviews/<date>-<topic>.md`, listed in its README: what each round found, how it was checked, what became of it, and what was left as it is and why (`android-review`, Saving a review).
- File the bugs as GitHub issues, grouped by topic, and close them when the fixes are released (`github-issues`).

## 6. Beta, then main

1. Release the result as a beta from `development`, with a test plan (`release`, `test-plans`).
2. Denis uses that beta on the phone for a while. **He decides when it is good.** Fixes found meanwhile are reviewed (steps 2 to 4) and go out as another beta.
3. When he says go, show him the version and the notes with the limerick and the link to the review. Then release on `main` with nothing changed but the version, notes and docs.
