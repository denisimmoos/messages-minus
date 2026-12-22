# Fixes from the code review, and the standard date picker

APK: `messages-minus-debug-<commit>.apk` ("M⁻ Debug"). It installs over the last debug app and keeps its data. To receive texts it must be the default SMS app. You need a second phone, or a friend, for steps 1, 2 and 5.

1. **Date picker.** Write a text and long press Send. Android's own calendar opens, past days are grey. Pick today, tap Next: the clock starts five minutes from now. Set a time that has passed: **Schedule** turns grey. Set one 3 minutes ahead and tap Schedule. In **Settings > Scheduled messages** change the text. It arrives once, on time, with the **new** text. Attach a picture and try to schedule: the app says only text can be scheduled.
2. **Delete.** Schedule a text, then move its chat to Trash: nothing is sent, and restoring the chat does not bring the schedule back. Swipe a single message to Trash, open Trash and delete it forever. Close and open the app: it stays gone.
3. **Drafts.** Type something in one chat, then open another from a notification: its message box is empty, and your text is still in the first chat. With **Settings > Chats > Sending > Delayed sending** on, send a text and leave the chat: it still goes out.
4. **Locked messages and SIM.** Lock a picture message: it is hidden in the chat, and Forward and Save refuse it until you unlock it. With two SIMs, open a chat and check that **Settings** still says system default, if that was your choice.
5. **Groups.** In a group: no call button and no **Mark as spam**. Send, schedule and forward a text: every member gets it, and it appears only in the group chat. Remove a member: the automatic group name follows. While the private chat with a member is open, a group message still gives a notification, and tapping it opens the group.
6. **Backup.** Export a backup, then import it with **Add to my messages**: nothing appears twice, and groups stay separate from private chats. Turn on automatic backup and cancel the PIN: it goes back to off.

If you can: turn mobile data off and send a picture. It stays on "Sending" and is sent again when you open the app with data on. Swiss carriers have switched MMS off, so there it can only fail, and the app must say so.

Play Protect may block the install: **More details > Install anyway**.

Tested by Denis on the phone on 2026-12-22 with build dfe2259: OK.
