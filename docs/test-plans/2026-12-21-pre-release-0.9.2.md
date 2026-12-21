# 0.9.2-beta: review of Open as link (#32) and message gestures (#33)

APK: `messages-minus-debug-<commit>.apk` ("M⁻ Debug"). It installs over the last debug app and keeps its data. M⁻ Debug must be the default SMS app. The full step lists are in `2026-12-21-open-as-link.md` and `2026-12-21-message-gestures.md`; this plan checks what the review changed.

1. **New name.** The launcher, the inbox title, Settings › About and the share text in About all say **M⁻** (German: "Schauen Sie sich M⁻ an"). About shows 0.9.2-beta.
2. **Open as link and Copy automatically.** With the `Incident` pattern from the Open-as-link plan and **Copy automatically** on, receive `REF 079 123 45 67 INC123456`. The clipboard does not get the phone number inside the incident match. A text with only `Call 079 123 45 67` still copies the number.
3. **Share a long chat.** In a chat with many messages, ⋮ › Share chat. The app stays smooth while the share sheet opens. A very long chat is shared as a .txt file.
4. **Share labels.** Share a text from an unknown number (no contact). The header shows the number once, not twice. Times follow your 12/24-hour setting.
5. **Double-tap set to None.** In Settings › Chats › Message gestures, set Double-tap to None. Double-tapping a bubble does nothing and doesn't zoom; double-tapping the space between bubbles still zooms. Set it back to Share.
6. **German.** Switch the phone to German: Tap to copy, Message gestures, Mute and Permissions all say "Sie", never "du".

Play Protect may block the install: **More details › Install anyway**.
