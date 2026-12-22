# Review before the main release, 2026-12-22

- **Reviewed**: all code, in three rounds. First commit `3a3db0f`; then the fixes of round one (`a946791`) and everything else again; then only the newest fixes (`21c72be`).
- **How**: by reading the code, and by trying some of the database queries on a small copy of the tables. Nothing was tried on a phone during the review.
- **Found**: about 30 problems in round one, 38 in round two (7 of them serious) and about ten in round three. Nearly all were older than the fixes.
- **Outcome**: all fixed for 1.3.2-beta, most with a test. Many of those tests check how the code is wired, not a running phone.

## Round one

| Finding | Outcome |
| --- | --- |
| A photo shared from another app went straight to the open chat, without asking who should get it. | Fixed, [#47]. Nothing is sent before a tap on Send. |
| A picture message was dropped when it had a CC or BCC, or a name as sender. | Fixed, [#45] |
| A downloaded picture message that could not be saved was downloaded again and again, without a notice. | Fixed, [#46]. It stops after three tries and says so. |
| A quick double tap sent a picture, or scheduled a text, twice. | Fixed, [#47] |
| With more than 16 group pictures, older groups lost theirs. | Fixed, [#49] |
| Text sent with a video, audio file or contact was not shown, and subjects never appeared. | Fixed, [#45] |
| Text in some Asian and Unicode encodings was garbled. | Fixed, [#45] |
| With two SIMs, a private picture message could become a group that includes yourself. | Fixed, [#45] |
| Some mirrored photos were sent rotated the wrong way. | Fixed, [#45] |
| Group notifications credited every line to the latest sender; videos and contacts were blank. | Fixed, [#48] |
| Message details named the wrong sender in a group. | Fixed, [#49] |
| Some shared contact cards showed no name or number. | Fixed, [#45] |
| App lock did not block screenshots until a restart, and turning privacy mode off allowed them again. | Fixed, [#48] |
| Small: number of parts for long texts, contacts by full name, Unarchive, next scheduled text, loading animation. | Fixed, [#52] |

## Round two

### Serious

| Finding | Outcome |
| --- | --- |
| A spam message from one member could send a whole group to Spam, where it was later deleted. | Fixed, [#49]. Groups hidden this way come back. |
| A backup could miss the newest messages and still say "Saved". | Fixed, [#50] |
| **Replace all** with a damaged or foreign file could destroy the history. | Fixed, [#50]. The file is checked and prepared before anything is replaced. |
| A very old backup, from the app M⁻ is based on, lost its messages when restored. | Fixed, [#50]. It is merged message by message. |
| Deleting one attachment for good lost the others of the same message. | Fixed, [#51] |
| Opening the app could stop a running download, and a message over 1 MB never arrived without a word. | Fixed, [#46]. A notification offers to download it. |
| Deleting several selected chats skipped the warning. | Fixed, [#51] |

### Medium

| Finding | Outcome |
| --- | --- |
| A failed or pending delivery showed as "Delivered". This was M5 of the [review earlier that day](2026-12-22-whole-app.md), whose fix could not work. | Fixed, [#52]. Not checked on a phone. |
| A temporary carrier error deleted the message, and one with a hidden sender was never shown. | Fixed, [#45], [#46] |
| Shared text, attached pictures and camera photos were lost when the phone was turned or the chat left. | Fixed, [#47] |
| Search did not find a group by its name. | Fixed, [#49] |
| Changing the members split a group. | Fixed, [#49] |
| Notifications kept their text after app lock or privacy mode was turned on. | Fixed, [#48] |
| A text with a code showed its sender and wording on a lock screen that hides content. | Fixed, [#48] |
| A reply from a notification could leave from the wrong SIM. | Fixed, [#48] |
| Senders with a text name were blank in Trash and Spam. | Fixed, [#52] |
| Select on Archive's Messages tab acted on chats that were not visible. | Fixed, [#52] |
| Two identical texts within two minutes became one on the first import. | Fixed, [#51] |
| A text could disappear when it arrived during a sync. | Fixed, [#51] |

### Small

- Sending ([#47]): Retry twice, Delayed sending together with a picture, blocked numbers, and an old share that came back from Recents.
- Lists ([#48], [#49], [#52]): notification left after a swipe, automatic group name, names in Spammers, contacts with a comma, unread counts of 100 and more, and Undo in Archive.
- Data ([#50], [#51]): chats with only a draft, cleanup rules after a restore, and the sender of group texts in other SMS apps.
- Accents and Asian texts in picture messages that were already stored ([#45]).
- The emulator check could be skipped when GitHub did not answer. It now runs then.

## Round three

These were gaps in the fixes above, all closed:

- A restore interrupted halfway, or met by a sync, could still lose messages.
- A picture message read while it was being stored could be filed under "Unknown sender".
- The notice about a missed download did not return after a restart.
- A waiting picture was lost when Back closed the app, and after **Replace all** it could wait in another chat.
- A picture that failed to store could block sending in that chat.

## Left as they are

- Short codes that differ only in their first digits, such as 12345 and 2345, count as one sender.
- The "Unknown sender" chat is named in the phone's language, so changing the language starts a second one.
- Pictures of deleted groups may stay on the phone until the app is removed.
- A number that is not in the contacts cannot be added to a new group.

[#45]: https://github.com/denisimmoos/messages-minus/issues/45
[#46]: https://github.com/denisimmoos/messages-minus/issues/46
[#47]: https://github.com/denisimmoos/messages-minus/issues/47
[#48]: https://github.com/denisimmoos/messages-minus/issues/48
[#49]: https://github.com/denisimmoos/messages-minus/issues/49
[#50]: https://github.com/denisimmoos/messages-minus/issues/50
[#51]: https://github.com/denisimmoos/messages-minus/issues/51
[#52]: https://github.com/denisimmoos/messages-minus/issues/52
