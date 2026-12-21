# Mockups: Tap to copy

Settings › Chats › Tap to copy, agreed 2026-12-21. Built in 71ae32b, phone-tested in debug build 7457100.

| File | Shows | Issue |
|---|---|---|
| [tap-to-copy-light](tap-to-copy-light.png), [tap-to-copy-dark](tap-to-copy-dark.png) | The page: One-time codes opens the #3 pattern list; Phone numbers, IBANs and Tracking numbers are switches, on by default; a description under each entry | #3, #29 |
| [tap-to-copy-own-and-sheets](tap-to-copy-own-and-sheets.png), [tap-to-copy-dark-2](tap-to-copy-dark-2.png) | Own patterns on the same page (name, description, regex, switch, Delete; "+ Add pattern" with the count, max 50) and the long-press sheet of each entry | #3, #29 |

Decided:
- Long-press an entry to see its patterns. Built-in ones are read-only, and "Copy patterns" puts them on the clipboard. Phone numbers use libphonenumber, not a regex, so their sheet lists the formats it covers and has no Copy button.
- A tapped phone number offers Copy, Call and Send message.
- Added after the mockup: Flight numbers (on by default, only underlined when the text also says flight, Flug, vol, volo, boarding or gate) and Copy automatically (off by default, copies as sensitive so Android hides it in the clipboard preview).
