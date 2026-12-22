# Group texts on a SIM without MMS

APK: `messages-minus-debug-<commit>.apk` ("M⁻ Debug"). It installs over the last debug app. Make it the default SMS app for the test, and set M⁻ back afterwards. Use a Swiss SIM and a group with two people who can tell you what arrives.

1. **Send.** Write a text with an emoji to the group. It shows as sent, and each person gets it as a normal SMS from you. It appears once in the group chat, and in nobody's private chat.
2. **Retry.** If the debug app shows a group text that failed earlier, tap it. It is sent, and still appears once.
3. **Notification.** Let one of them write to you, and send another text to the group after that: both get it.
4. **Two SIMs.** Switch to the other SIM and send once more: it arrives from that number.
5. **Close and open the app** after a minute: no text appears twice.

Replies come back to you as private messages, because an SMS can't carry a group. That is how it works without MMS.

Play Protect may block the install: **More details > Install anyway**.
