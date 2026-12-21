# Mockups: Open a pattern match as a link

[open-as-link.png](open-as-link.png), agreed 2026-12-21. Issue #32.

| Panel | Shows |
|---|---|
| 1 | Your own patterns on Tap to copy: a pattern with a link shows it under the regex, with an open-in-browser icon |
| 2 | Edit pattern gets an optional **Open as link** field; the test line says what opens instead of what is copied |
| 3 | "How to write a link" folds out help under the field: {match} is the whole match, {1}, {2}… a bracket |
| 4 | Save stays off when the link doesn't start with https:// or http://, or names a bracket the regex doesn't have |
| 5 | In a chat the match is underlined; a tap opens the link in the browser |

Decided:
- Optional per own pattern. Without a link, a tap copies as today.
- Only https:// and http:// links; the inserted text is URL-encoded.
- A tap opens the browser straight away (Denis, 2026-12-21).
- Changed after the mockup: link matches are red (the theme's error colour) so they read as "goes somewhere else" (Denis, 2026-12-21). The link line on the settings page is red too.
- A pattern with a link underlines its whole match; own patterns beat built-in ones; overlapping own patterns keep the longer match, then the higher one.
