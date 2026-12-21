# Test plan: open an own pattern's match as a link (#32)

APK: `messages-minus-debug-<sha>-open-as-link.apk`. Installs over the last debug build and keeps its data (the database goes to v43 on first start). Messages⁻ must be the default SMS app to receive texts.

1. **Settings > Chats > Tap to copy > Add pattern.** Name `Incident`, pattern `INC(\d+)`, Open as link `https://example.com/ticket?id={1}`. Test text `see INC123456`: the line under it says **Opens: https://example.com/ticket?id=123456**. Save. The list shows the pattern with a red open-in-new icon and `example.com/ticket?id={1}`.
2. **Help and checks.** Edit the pattern. Tap **How to write a link**: the explanation of `{match}` and `{1}` folds out. Type `example.com/{1}`: error "starts with https://", Save is off. Type `https://{1}.example.com/`: error about the website's name. Type `https://example.com/{2}`: "{2} names a bracket…". Cancel.
3. **In a chat.** From another phone send `Your verification code is in INC123456`. In Messages⁻ open that chat (an old chat with such text works too): all of **INC123456** is underlined in **red**, and 123456 is not underlined on its own. The notification offers no OTP button for it.
4. **Tap it.** The browser opens `https://example.com/ticket?id=123456`. Back in Messages⁻, long-press the bubble: the usual message actions show.
5. **Copy still works.** A text with a normal code, like `Your code is 482913`, is still underlined in the usual colour and a tap copies it.
6. **Empty link copies.** Edit Incident, clear Open as link, save. The match is underlined in the usual colour (only `123456` now, the part in brackets) and a tap copies it.
