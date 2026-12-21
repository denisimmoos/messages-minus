---
name: test-plans
description: >
  Every APK handed to the user for a phone test comes with a short test
  plan, committed under docs/test-plans/. Use when building an APK for the
  user, or when the user asks what to test.
---

# Test plans for phone builds

No phone is connected, and the CI emulators only check the basics (`.agents/skills/emulator-testing`), so the user's phone test is the last check. A test plan makes it quick and repeatable.

## When

Every time an APK goes to the user.

## The plan

- File: `docs/test-plans/YYYY-MM-DD-<topic>.md`, one per build. A second build of the same work updates its plan.
- Title: what the build contains and the APK name.
- At most 6 numbered steps, in the order the user can do them. Each step: the exact actions (screen, menu, button names as the app shows them) and what the user should see.
- Cover each change at least once; group small ones. Name anything that needs a second phone or waiting time ("send an SMS from another phone", "wait 15 minutes").
- Say whether the APK installs over the last one and keeps the data, and that Messages⁻ must be the default SMS app to receive messages.
- Name the app to test: "Messages⁻", never the original Messages app.

## Delivery

- Commit the plan with the work, in the same push.
- Put a copy next to the APK and link it when handing it over.
- After the phone test, note what was confirmed; failed steps become fixes first.
