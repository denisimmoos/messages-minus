# 0.9.1-beta: pre-release cleanup

APK: `messages-minus-debug-<commit>.apk` ("Messages⁻ Debug"). It installs over the last debug build and keeps its data, and the database moves to version 42 on first start. Messages⁻ Debug must be the default SMS app. Settings › About shows 0.9.1-beta.

1. **Update keeps everything.** Install over the last debug build. All chats, pinned chats, mutes, Archive, Trash, Spam and your own Tap to copy patterns are still there. Nothing crashes on the first start.
2. **Texts in and out.** Send a text to yourself or a friend and receive one. Each arrives once, with one notification. Schedule a text two minutes ahead: it is sent exactly once.
3. **Spam › Delete.** Settings › Spam, open a sender › **Delete all**. The dialog counts what goes with the chat. Confirm: the chat is gone, and the sender is still listed as spam in Settings › Chats › Spammers.
4. **Undo in Archive.** Open an archived chat, delete a message, tap **Undo**. The message comes back. Archive every message of a chat one by one: the chat leaves the inbox instead of showing an empty row.
5. **Tap to copy.** A code in a text (for example "Your code is 482915") is tappable even with link hiding on. With **Copy automatically** on, a new code is copied while the chat is open. In Settings › Tap to copy, an own pattern like `(a+)+$` is refused with a message.
6. **Language and battery.** Switch the phone to German: texts use "Sie" and the app name is Messages⁻. Leave the phone idle for an hour with the app closed: Settings › Battery shows no unusual use by Messages⁻ Debug.

Play Protect may block the install ("harmful app blocked"): **More details › Install anyway**.
