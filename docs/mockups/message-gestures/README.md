# Mockups: Message gestures (swipe and double-tap a message)

[message-gestures.png](message-gestures.png), agreed 2026-12-21. Issue #33.

| Panel | Shows |
|---|---|
| 1 | Settings › Chats › In a chat gets a **Message gestures** row; the inbox row "Swipe actions" becomes "Swipe a chat" |
| 2 | The Message gestures page: Swipe left, Swipe right and Double-tap, each with a preview, built like the chat swipe page |
| 3 | One action list for all three: None, Copy, Forward, Share, Archive, Trash, Lock / unlock, Details |
| 4 | In a chat the bubble follows the finger and uncovers the action's colour, icon and name |
| 5 | Trash and Archive offer Undo; a locked message slides back and says why |

Decided:
- Same set-up as the inbox swipe: one action per gesture, each can be None.
- Defaults like the inbox swipe: swipe left Archive, swipe right Trash. Double-tap starts as Share, which opens the Android share sheet straight away.
- Double-tap on empty space between bubbles does nothing (chat zoom was removed in #34); on a bubble whose Double-tap is None it does nothing either.
- No Reply/quote action: the app has no quote feature and SMS has no reply threads.
