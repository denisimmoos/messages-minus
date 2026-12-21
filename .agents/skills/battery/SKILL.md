---
name: battery
description: >
  Find and fix battery and performance hogs in Messages⁻ without losing
  any function: the patterns that waste work in an SMS app, and how to prove
  a fix. Use for a battery review and for changes to receivers, sync, the
  widget, alarms or background work.
---

# Battery hogs

Never drop a feature or delay message delivery to save battery. Make each run cheap instead.

## What to look for

1. **One refresh per item instead of one per burst.** A loop that calls `notifyChanged()`, a widget refresh or a notification update per message. Refresh once at the end; `notifyChanged()` is already debounced (100 ms) on purpose.
2. **The same result computed again.** Contact names, conversation lists or category rules read several times in one pass. Read once and pass it down.
3. **Work on every process start.** `MessagesApplication.onCreate` runs for every SMS, alarm and widget broadcast. Retention purges, provider syncs and cleanup passes there must check first whether anything is due.
4. **Full provider scans.** The MMS import skips rows whose parts are all stored (`skippableMmsIds`); new import code must do the same, not re-read the whole provider.
5. **Needless exact wakes.** Arm `SenderCleanupAlarm` or a scheduled-send alarm only while a rule or message needs it, for the next due time only.
6. **Main-thread work.** Database reads in composables or receivers' main thread: use the repository's `dbExecutor` (`runOnIo`, `runOnIoAsync`).
7. **Queries rebuilt on every redraw.** A `Flow` from the repository built inside a composable without `remember(vm) { … }` starts a new query on each recomposition.
8. **Repairs that never stop.** A one-time cleanup or backfill (old WorkManager jobs, provider ids) runs on every start or sync unless a flag or a cheap check says it is done.
9. **Writes that wake observers for nothing.** Writing a setting or a row with the value it already has still fires listeners and syncs: compare first.

## How to check

- For each hot path (receivers, `syncFromSystem`, `importProviderMmsOnce`, `applySenderCleanupBlocking`, widget updates): how often does it run a day, and does it repeat work an earlier step did?
- Prove the fix with a JUnit test that counts (queries, refreshes, alarms armed) before and after, plus a test that the visible result is unchanged.
- Not measured on a phone: say so.
