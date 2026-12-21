# Mockups: Trash, Archive and Spam

Part of the roadmap (#24). Built in 2c5ad3e, phone-tested in debug build 0b944f8.

| Screen | Shows | Issue |
|---|---|---|
| [01-Main](01-Main.png) | Trash › Chats with the same chips as Archive (Chats · N / Messages · N), a hint line and inbox rows without buttons | #9 |
| [02-TrashSelect](02-TrashSelect.png) | Long-press starts Select mode: Restore, Delete forever, Select all | #9 |
| [03-TrashMessages](03-TrashMessages.png) | Trash › Messages: one row per sender with a count and the newest text, sorted by message time | #7 |
| [04-TrashSender](04-TrashSender.png) | A trashed chat or sender opens read-only, with Restore / Delete forever at the bottom | #7, #9 |
| [05-ArchiveCleaned](05-ArchiveCleaned.png) | Archive › Messages keeps its look; the chip says Messages because it also holds messages archived by hand | #14 |
| [06-Spam](06-Spam.png) | Spam uses the same rows, no chips; Select mode has Not spam and Delete | #14 |
| [07-SpamSender](07-SpamSender.png) | A spam sender opens read-only, with Delete all / Not spam at the bottom | #14 |
| [08-ChatArchive](08-ChatArchive.png) | New Archive button in a chat's selection bar, for single messages | #25 |
| [09-RestoreBlocked](09-RestoreBlocked.png) | Restoring a message whose chat is archived or in Trash is blocked: Cancel / Restore chat | #25 |
| [10-DeleteCascade](10-DeleteCascade.png) | Deleting a chat for good says how many of its archived and trashed messages go with it | #25 |

Decided:
- Tapping a Trash chat or a Spam sender opens a read-only chat view with buttons at the bottom, not the real chat.
- #25 rules: a single message can't be restored while its chat is archived or in Trash (also in bulk); restoring a chat leaves its singly archived or trashed messages where they are; deleting a chat for good takes them along and the dialog gives the counts; a single message's Trash timer deletes only that message; folders sort by message time, not by when it was moved.
