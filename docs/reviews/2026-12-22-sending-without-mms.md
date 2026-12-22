# Review of sending on SIMs without MMS, 2026-12-22

- **Why**: right after 1.4.0, texts to a group turned out to fail on Swiss SIMs, also on Retry. The [review before that release](2026-12-22-before-main-release.md) had read this code and missed it.
- **Reviewed**: the fix (`923a84b`), and every way the app sends something, for private chats and groups, on a SIM without MMS and with two SIMs. The rest of the code is the same as in the review before 1.4.0 and was not read again.
- **How**: by reading the code. The tests cover the decisions for Swiss network codes, but no emulator has a Swiss SIM.
- **Outcome**: fixed in 1.5.1-beta and 1.4.1.

## The bug

A text to a group left as one picture message (MMS), so that everyone sees the group, unless the carrier's settings forbade it. The Swiss carriers have switched MMS off without saying so in those settings. The **+** menu knew this since 1.0.1, but group texts didn't ask. The rule is older than M⁻'s first release.

Now one check decides for everything that is sent ([#53]). Without MMS, each person in the group gets an SMS, and Retry turns a failed group message into SMS too.

## Also found

| Finding | Outcome |
| --- | --- |
| When one person in a group could not be reached, Retry sent the text again to everyone. | Fixed: only those who are missing it get it. |
| A group text that failed for one person could turn into "Delivered" when the others' reports arrived. | Fixed |
| A picture that was shared or attached before switching the SIM, or forwarded, could still be sent on a SIM without MMS, where it can only fail. | Fixed: the app says that MMS isn't available. |
| After the chosen SIM was taken out, pictures, Retry, forwarded and scheduled texts still used it and failed. | Fixed: the default SIM is used. |
| A picture sent again later could leave from the wrong SIM. | Fixed |
| Retry kept the label of the first SIM when another one was chosen. | Fixed |

## Left as they are

- A reaction sent as text does not show when it could not be sent.
- A carrier outside Switzerland that switched MMS off without saying so is not recognised, so a group text fails there. The list of such countries is in `MmsShutdown`.
- After **Replace all** on another phone, a group text may also show in private chats.

[#53]: https://github.com/denisimmoos/messages-minus/issues/53
