# Deprecated APIs replaced

APK: `messages-minus-debug-<commit>.apk` ("M⁻ Debug"). It also contains the slimmer settings (#34, #35, #36; own plan: [slim settings](2026-12-21-slim-settings.md)). It installs over the last debug app and keeps its data. Nothing should look or behave differently: you are checking that typing, PINs, sheets and swipes still work as before. M⁻ must be the default SMS app for step 1.

1. **Message field.** In a chat, type a text of more than four lines: the field grows to four lines, then scrolls. Leave the chat and come back: the draft is still there. Move the cursor into the middle, type and delete, then send: the field is empty.
2. **New chat and new group.** Start chat: type part of a name, the list filters as you type. Then **Create group**: pick someone, the search text clears and the keyboard stays. With the field empty, press delete on the keyboard: the last person goes away.
3. **Group name.** Continue to the group's name and paste a text longer than the limit: it is cut at the limit and the counter shows the limit. The ✕ clears it.
4. **Backup PIN.** Settings › Backup: both PIN fields show only dots, also right after a digit. Letters and a 17th digit are refused. Two different PINs give an error. Make a backup and restore it with **Add to my messages**.
5. **Swipe a chat in the list.** A short, slow swipe springs back. A swipe over about a third of the row archives or deletes (your setting), and so does a quick flick.
6. **Sheets.** Long-press a chat in the list, and long-press an entry in Settings › Chats › **Tap to copy**: the sheet opens fully at once and closes with a swipe down or Back.

Play Protect may block the install: **More details › Install anyway**.
