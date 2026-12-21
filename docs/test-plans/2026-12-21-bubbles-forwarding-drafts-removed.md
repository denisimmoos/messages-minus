# Bubbles, Forwarding, Drafts, emoji button and Delete action removed: messages-minus-debug-175919c.apk

Install the APK. It is the debug app ("Messages⁻ Debug", orange icon) with its own data, next to the real app; it installs over the last debug build and keeps its data. To receive SMS it must be the default SMS app. Play Protect may block it: **More details > Install anyway**.

1. **No bubbles (#8):** send an SMS from another phone. It arrives as an ordinary pop-up and stays in the shade under "Conversations" with the contact's picture; it never floats as a bubble. Tapping it opens the chat in the app. Settings has no "Bubbles" row, Advanced settings > Notifications has no "Close bubble with Back", and the contact page has no "Show in a bubble" switch.
2. **Notification buttons (#11):** the plain text from step 1 shows Copy, Reply, Mark as read. Send a code text ("Your code is 482913") from the other phone: it shows Copy code, Copy, Reply. No Delete button, and Advanced settings > Notifications has no Delete action switch. Turn Reply off: the code text then shows Copy code, Copy, Mark as read.
3. **Forward (#12):** long-press a message in a chat and tap Forward: the chat picker opens. Settings > Chats has no Forwarding row.
4. **Drafts (#13):** type a few words in a chat without sending, go back. The list shows the draft. Settings > Chats has no Drafts row.
5. **No emoji button (#26):** the composer shows only the plus, the field and Send; no emoji face and no emoji row. Long-press a message: the reaction bar still appears. Settings > Chats has no Emoji button row.
6. **Upgrade:** after installing over the last debug build, Settings opens and every remaining switch keeps its value.
