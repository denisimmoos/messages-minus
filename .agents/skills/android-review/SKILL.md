---
name: android-review
description: >
  Checklist of Android behaviours that break an SMS app (default SMS role,
  receivers, notifications, background limits, exact alarms, providers) on
  Android 10 to 17. Use for code reviews, new features and bug causes.
---

# Android review checklist

For each point: does the change touch it, and is it handled from minSdk 29 (Android 10) to the target, 37 (Android 17)?

- **Default SMS role**: only the default SMS app gets `SMS_DELIVER`/`WAP_PUSH_DELIVER` and may write the SMS/MMS provider. Every write path checks the role and degrades without it.
- **Receivers**: `SmsReceiver` and the MMS download receiver run with a short time budget. Store first, then notify; no network, no long work on the main thread (repository work goes through its single `dbExecutor`).
- **Nothing lost**: an inbound message is stored before anything else can fail. A blocked or filtered message follows the user's choice exactly (Spam folder or dropped), never silently somewhere else.
- **Provider and local database agree**: a permanent delete removes the provider row first (`purgeProviderMessages`, `message_provider_ids`), or the next sync re-imports it.
- **Notifications (13+)**: `POST_NOTIFICATIONS` can be denied; receiving must still work. Blocked senders never notify and never add to the launcher badge.
- **Exact alarms (12+)**: scheduled messages use `setAlarmClock`, per-sender cleanup `setExactAndAllowWhileIdle`; both need `SCHEDULE_EXACT_ALARM`, which can be refused. Fall back to `setAndAllowWhileIdle` and say the time may drift.
- **Run a timed job once**: the alarm, the boot receiver and app start can all reach a due scheduled message. Each sender claims the row first (`Repository.claimScheduledMessage` deletes it and returns true for exactly one caller) and sends only if it won.
- **Android 17**: a non-default SMS app no longer gets one-time codes right away; widget bitmaps have a size cap; a background app can't start an activity from an `IntentSender`. Test version-dependent code on the emulator job (`.agents/skills/emulator-testing`).
- **Doze**: work that must happen at a time runs from an alarm receiver, not a coroutine that waits.
- **Foreground services (14+)**: type declared; started only while allowed.
- **Process start**: `MessagesApplication.onCreate` runs for every receiver. Anything there must be cheap or check first whether it is needed (`.agents/skills/battery`).
- **Exported components**: a receiver for the app's own actions is `android:exported="false"`.
- **Multi-SIM**: a message carries its subscription id; replies and notification actions keep it.
- **RTL and other scripts**: numbers in RTL lines are isolated (`BidiText`); test with Arabic and Persian.
- **Large screens**: the list and the chat sit side by side at expanded width; routes must work in both layouts.

## Saving a review

A review of the whole code is saved as `docs/reviews/<date>-<topic>.md` and listed in `docs/reviews/README.md`: what was found, how it was checked, and what became of each finding (issue and release). The repo is public: plain words, no names, no links to private pages.

## Code structure

- A bug fix comes with a test of the path it broke.
- A new feature with its own job (screen, receiver, rules) gets its own file instead of growing `Repository.kt`, `ChatScreen.kt` or `MainActivity.kt`.
- Decisions live once (theme selection in `Theme.kt`, spam routing in `SpamArrival`); code that reports state calls the code that decides it.
- M3 colour roles only: no hex colours outside the theme seeds and the avatar palette.
- No dead controls. No comments unless genuinely non-obvious.

## Project rules

The rules in `AGENTS.md` apply to every change.
