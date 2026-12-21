# Mockups

Every UI change is shown as a mockup before it is built (`.agents/skills/new-features`). This folder keeps them all, one folder per feature, with what each shows, the issue it belongs to and what Denis decided. Issues embed these images with `raw.githubusercontent.com` URLs pinned to the commit they were added in, so those links keep working after a rename.

An `.html` file next to a PNG is the source the PNG was rendered from.

| Folder | Feature | Issues |
|---|---|---|
| [trash-archive-spam](#trash-archive-spam) | One look for Trash, Archive and Spam; message lifecycle | #7, #9, #14, #25 |
| [settings-chats](#settings-chats) | Settings: one Chats page, delay picker, Import | #15, #16, #18 |
| [one-time-codes](#one-time-codes) | One-time code patterns, chat vs. pop-up | #3, #6 |
| [tap-to-copy](#tap-to-copy) | Settings › Chats › Tap to copy | #3, #29 |
| [mute-chat](#mute-chat) | Mute a single chat | #5 |

The permissions page (#28) and location links (#30) have no mockup here: #28's was never saved as an image, and #30 changed no screen layout.

## trash-archive-spam

Roadmap step 4. Built in 2c5ad3e, phone-tested in debug build 0b944f8.

| Screen | Shows | Issue |
|---|---|---|
| [01-Main](trash-archive-spam/01-Main.png) | Trash › Chats with the same chips as Archive (Chats · N / Messages · N), a hint line and inbox rows without buttons | #9 |
| [02-TrashSelect](trash-archive-spam/02-TrashSelect.png) | Long-press starts Select mode: Restore, Delete forever, Select all | #9 |
| [03-TrashMessages](trash-archive-spam/03-TrashMessages.png) | Trash › Messages: one row per sender with a count and the newest text, sorted by message time | #7 |
| [04-TrashSender](trash-archive-spam/04-TrashSender.png) | A trashed chat or sender opens read-only, with Restore / Delete forever at the bottom | #7, #9 |
| [05-ArchiveCleaned](trash-archive-spam/05-ArchiveCleaned.png) | Archive › Messages keeps its look; the chip says Messages because it also holds messages archived by hand | #14 |
| [06-Spam](trash-archive-spam/06-Spam.png) | Spam uses the same rows, no chips; Select mode has Not spam and Delete | #14 |
| [07-SpamSender](trash-archive-spam/07-SpamSender.png) | A spam sender opens read-only, with Delete all / Not spam at the bottom | #14 |
| [08-ChatArchive](trash-archive-spam/08-ChatArchive.png) | New Archive button in a chat's selection bar, for single messages | #25 |
| [09-RestoreBlocked](trash-archive-spam/09-RestoreBlocked.png) | Restoring a message whose chat is archived or in Trash is blocked: Cancel / Restore chat | #25 |
| [10-DeleteCascade](trash-archive-spam/10-DeleteCascade.png) | Deleting a chat for good says how many of its archived and trashed messages go with it | #25 |

Decided:
- Tapping a Trash chat or a Spam sender opens a read-only chat view with buttons at the bottom, not the real chat.
- #25 rules: a single message can't be restored while its chat is archived or in Trash (also in bulk); restoring a chat leaves its singly archived or trashed messages where they are; deleting a chat for good takes them along and the dialog gives the counts; a single message's Trash timer deletes only that message; folders sort by message time, not by when it was moved.

## settings-chats

Roadmap step 5. [settings-chats.png](settings-chats/settings-chats.png), approved 2026-12-21. Built in 43ffb50, 0252eb6 and 6f05510, phone-tested in debug build 7457100.

- #15: "Inbox settings" becomes one **Chats** page with the headings Inbox, In a chat and Sending. Link behaviour moves there from Advanced, and Tap to copy (#3, #29) sits first under In a chat. Advanced keeps Accessibility mode, Auto-delete and MMS support. Settings search lists each moved row under Chats.
- #16: delayed sending is one row with a picker: Off, 3, 5 or 10 seconds (1 s became 3 s, 30 s became 10 s).
- #18: Import is one entry with two choices, Add to my messages or Replace all; Replace all asks again and shows the chat and message counts.

## one-time-codes

How the app found one-time codes before #3 and #6, used to agree on one shared detector.

| File | Shows | Issue |
|---|---|---|
| [otp-patterns-screen](one-time-codes/otp-patterns-screen.png) | The built-in pattern list as Settings shows it: what each rule matches, an example, the regex | #3 |
| [otp-patterns-full](one-time-codes/otp-patterns-full.png) | The full page with a test field and the chat vs. pop-up comparison | #3 |
| [otp-chat-vs-popup](one-time-codes/otp-chat-vs-popup.png) | Where the chat and the pop-up disagreed: the pop-up's "any 4 to 8 digits" fallback copied phone numbers, amounts, times and order numbers | #6 |

Decided:
- One detector for the chat and the pop-up, so both always offer the same code (built in 8d65d15).
- Keywords in all 14 app languages, not only English.
- The rule "code, then is/: and the keyword" is dropped. New built-in patterns: Google "G-123456", bank mTAN with a dash ("mTAN 4821-55" copies 482155), letter codes with a dash ("X7K-9P2").
- The bare-number fallback fires only when the text has exactly one 4 to 8 digit number, and phone numbers (found with libphonenumber) are never codes.

## tap-to-copy

Settings › Chats › Tap to copy, agreed 2026-12-21. Built in 71ae32b, phone-tested in debug build 7457100.

| File | Shows | Issue |
|---|---|---|
| [tap-to-copy-light](tap-to-copy/tap-to-copy-light.png), [tap-to-copy-dark](tap-to-copy/tap-to-copy-dark.png) | The page: One-time codes opens the #3 pattern list; Phone numbers, IBANs and Tracking numbers are switches, on by default; a description under each entry | #3, #29 |
| [tap-to-copy-own-and-sheets](tap-to-copy/tap-to-copy-own-and-sheets.png), [tap-to-copy-dark-2](tap-to-copy/tap-to-copy-dark-2.png) | Own patterns on the same page (name, description, regex, switch, Delete; "+ Add pattern" with the count, max 50) and the long-press sheet of each entry | #3, #29 |

Decided:
- Long-press an entry to see its patterns. Built-in ones are read-only, and "Copy patterns" puts them on the clipboard. Phone numbers use libphonenumber, not a regex, so their sheet lists the formats it covers and has no Copy button.
- A tapped phone number offers Copy, Call and Send message.
- Added after the mockup: Flight numbers (on by default, only underlined when the text also says flight, Flug, vol, volo, boarding or gate) and Copy automatically (off by default, copies as sensitive so Android hides it in the clipboard preview).

## mute-chat

[mute-chat.png](mute-chat/mute-chat.png). Built in 7595d75, phone-tested 2026-12-21.

- Chat details get a **Mute** row under Notification profile (subtitle Off, Until 15:42, Until Mon 28 Dec or Always), groups too.
- The dialog offers 1 hour, 8 hours (default), 1 week and Always, plus Unmute while muted.
- Muted chats show a small bell-off before the time in the inbox. Select mode gets a Mute icon between Archive and Mark as read: it unmutes when every selected chat is muted, otherwise it opens the dialog.
- A muted text still lands in the notification shade, silently: no sound, vibration, pop-up or screen wake. The Android notification profile switch stays as it is.
