# Final cleanup before the next beta

Debug app: the build from this commit. Covers the deprecated API swap and the
final pass. Everything else should behave exactly as in 1.1.0-beta.

## Cursor in restored text (the one visible change)

1. Open a chat, type a few words, leave the chat without sending.
2. Open the chat again: the draft is back and the cursor sits at the end.
3. Long-press a received message that offers suggested replies (if shown),
   tap a suggestion: the text lands in the box with the cursor at the end.

## Quick look (no change expected)

- Send a text, reply to one, react to one.
- Settings opens; Backup asks for a PIN and accepts up to its usual length.
- Inbox, chat and Select mode show their icons as before.
