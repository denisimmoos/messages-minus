# Mockups: One-time codes

How the app found one-time codes before #3 and #6, used to agree on one shared detector.

| File | Shows | Issue |
|---|---|---|
| [otp-patterns-screen](otp-patterns-screen.png) | The built-in pattern list as Settings shows it: what each rule matches, an example, the regex | #3 |
| [otp-patterns-full](otp-patterns-full.png) | The full page with a test field and the chat vs. pop-up comparison | #3 |
| [otp-chat-vs-popup](otp-chat-vs-popup.png) | Where the chat and the pop-up disagreed: the pop-up's "any 4 to 8 digits" fallback copied phone numbers, amounts, times and order numbers | #6 |

Decided:
- One detector for the chat and the pop-up, so both always offer the same code (built in 8d65d15).
- Keywords in all 14 app languages, not only English.
- The rule "code, then is/: and the keyword" is dropped. New built-in patterns: Google "G-123456", bank mTAN with a dash ("mTAN 4821-55" copies 482155), letter codes with a dash ("X7K-9P2").
- The bare-number fallback fires only when the text has exactly one 4 to 8 digit number, and phone numbers (found with libphonenumber) are never codes.
