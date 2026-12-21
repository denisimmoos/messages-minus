# Chat zoom removed (#34)

APK: `messages-minus-debug-<commit>.apk` ("M⁻ Debug"). It installs over the last debug app and keeps its data.

1. **A zoomed chat opens normal.** Open a chat you had zoomed before: the text is at the normal size and there is no zoom pill.
2. **Pinch does nothing.** Pinch in and out on a chat: the text size stays the same, and the list doesn't jump.
3. **Double-tap between bubbles does nothing.** Double-tap the empty space between bubbles: nothing happens. Double-tap a bubble: its gesture runs (Share by default).
4. **Scrolling and swipes.** Scroll a long chat with one finger and swipe a message left and right: both work as before.
5. **Settings.** Settings › Chats › In a chat has no "Pinch to zoom conversation text" row, and searching settings for "zoom" doesn't find it.
6. **Photos still zoom.** Open a picture full screen and pinch: it zooms.
