# Test plan: message gestures and sharing chats (#33)

APK: `messages-minus-debug-<commit>.apk` ("Messages⁻ Debug"). It installs over the last debug app and keeps its data. Messages⁻ Debug must be the default SMS app to receive messages.

1. **Settings › Chats.** Under Inbox the row is now "Swipe a chat". Under In a chat there is a new row, "Message gestures", that reads "Swipe left: Archive · Swipe right: Trash · Double-tap: Share". Open it: it has three rows with previews (Swipe left, Swipe right, Double-tap). Tap Swipe left and pick Copy: the dialog closes and the row says Copy. Set it back to Archive.
2. **Swipe in a chat.** Open a chat. Slowly swipe a message to the left: the bubble follows your finger and uncovers "Archive" with its icon, and the phone vibrates once you pass the threshold. Let go: the message disappears and "Undo" shows up. Tap Undo and the message comes back. Swipe another message to the right: it goes to Trash with Undo. Let go early and the bubble slides back with nothing done.
3. **Locked message.** Long-press a message, then ⋮ › Lock. Swipe it left or right: it slides back and "This message is locked. Unlock it first." appears.
4. **Double-tap.** Double-tap a text bubble: the Android share sheet opens straight away with the text. In Message gestures, set Double-tap to None. Double-tapping a bubble now does nothing and doesn't zoom, while double-tapping the space between bubbles still zooms the text. Single taps on links, codes and bubbles still work as before.
5. **Share several messages.** Long-press a message, tap two more, then ⋮ › Share. The shared text lists the three messages, oldest first, each headed by its sender ("You" for your own) and its date and time.
6. **Share a whole chat.** In a chat, ⋮ › Share chat. In the inbox, double-tap a chat. Both open the share sheet with the whole conversation in the same format. Messages that are locked and still hidden are left out. A single tap on a chat in the inbox still opens it.
