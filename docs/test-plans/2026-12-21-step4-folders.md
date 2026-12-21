# Step 4: Trash, Archive and Spam (#7, #9, #14, #25)

APK: `messages-minus-debug-<commit>.apk` ("Messages⁻ Debug"). It installs over the last debug build and keeps its data. Messages⁻ Debug must be the default SMS app to receive texts.

1. **Archive single messages.** Open a chat, long-press two messages, tap the new Archive icon. They leave the chat and a snackbar offers Undo. Open Archive › chip **Messages · N**. The sender shows once with a count, and tapping it shows the two messages as a chat.
2. **Restore is blocked while the chat is archived (#25).** Archive that whole chat (swipe or long-press in the inbox). In Archive › Messages, open the sender and tap **Restore all**. You see "Restore the chat first", with Cancel and **Restore chat**. Tap Restore chat. The chat returns to the inbox, and the two messages are still in Archive › Messages. Now Restore all puts them back into the chat.
3. **Trash › Messages per sender (#7).** Delete three messages from one chat. Settings › Trash › chip **Messages · 3**. One row for that sender, with the count and the newest text. Open it, tap a message › Restore. It goes back into the chat.
4. **Trash › Chats like Archive (#9).** Delete a whole chat. In Trash › **Chats** the row looks like the inbox and has no buttons. Tap it to see the chat read-only, with **Delete forever** / **Restore** at the bottom. Back out, long-press the row: the bar shows Restore, Delete forever, Select all.
5. **Delete for good takes everything (#25).** Archive one message of a chat and delete another one, then delete the whole chat. In Trash › Chats, long-press it › Delete forever. The dialog says it also deletes 1 archived message and 1 message in Trash. Confirm. The chat and both messages are gone from Trash and Archive.
6. **Spam (#14).** Settings › Spam: the rows look like the inbox. Tap one to see it read-only, with **Delete all** / **Not spam**. Long-press shows Not spam, Delete forever, Select all. Not spam moves it back to the inbox.
