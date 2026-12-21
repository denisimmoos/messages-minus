---
name: new-features
description: >
  How a new feature or any new UI comes to Messages⁻: ask first, a
  mockup before any UI code, then build, test and hand over. Use whenever a
  request or a bug report implies a new button, screen, setting or gesture.
---

# New features

1. **Ask first.** New UI (a button, screen, setting, gesture) is never added on your own initiative, even when it looks obvious. Describe what you would add and wait for a yes. Fixes to existing behaviour don't need this.
2. **Mockup before code.** After the yes, show a mockup of every new or changed screen and dialog before writing UI code, in the app's look (Material 3, the app's colours). Show the states that matter (defaults, empty, error). Iterate on the mockup, not on code.
   - On GitHub (issues, comments) a mockup is always a PNG image, never a claude.ai link. Commit the PNGs under `docs/mockups/<topic>/` and embed them with a `raw.githubusercontent.com` URL pinned to the commit SHA.
3. **Agree the details.** Defaults, limits, what happens to existing data, and which existing entry points must lead to it too (every Block opens Mark as spam, for example).
4. **Build** on `development` or a work branch (`.agents/skills/branches`):
   - strings in all 14 locales (`.agents/skills/translations`);
   - previews for every new composable (`.agents/skills/compose-previews`);
   - database steps with tests (`.agents/skills/database`);
   - the decision logic in a pure object with JUnit tests (`.agents/skills/test-coverage`).
5. **Hand over**: ask whether Denis wants a debug app; if yes, the debug APK with a test plan (`.agents/skills/release`, `.agents/skills/test-plans`). Changes the user asks for during the phone test go into the same work.
