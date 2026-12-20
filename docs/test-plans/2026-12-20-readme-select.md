# Test plan: README link, licences, select button

Debug build "Messages⁻ Debug". Installs next to the real app.

## About
1. Settings › About. The row "Star on GitHub" is gone; "README on GitHub" is there.
2. Tap it. The browser opens the README on the **development** branch (this is a beta build).
3. Tap "Open-source licences". The text names Messages⁻, GNU GPL v3 and an1ndra.
   Two groups: Apache License 2.0 (AndroidX, Coil, libphonenumber, coroutines)
   and SIL Open Font License 1.1 (DM Sans, Figtree).
4. Switch the phone to German: the README row and the licence text are German.

## Select button
1. Inbox top bar: a dotted-square button sits left of Archive, Search, Settings.
2. Tap it. The bar changes to "✕ Select chats" with Delete, Archive, Select all.
3. Tap two chats: the bar shows "2 selected". Tap one again: "1 selected".
4. Archive: both leave the inbox, Undo brings them back. Selection ends.
5. Start again, tap ✕ or Back: selection ends without changes.
6. Start, tap Select all, Delete: all go to Trash (or are deleted if permanent delete is on).
7. Long-press a chat: the menu shows Pin, Archive, Auto-cleanup, Delete,
   Mark as spam, and **no** "Select more".
8. Open Archived: the same select button is in its top bar and works the same way.

## GitHub (no app needed)
- New issue on GitHub offers the "Bug report" and "Feature request" forms; 0.9.0-beta is in the version list.
- Insights › Dependency graph › Dependabot lists gradle and github-actions, next run Friday.
