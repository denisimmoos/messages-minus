---
name: readme-screenshots
description: >
  Make README images of Messages Minus with demo data and no personal data,
  from Compose previews or an emulator. Use for new or changed screenshots.
---

# README screenshots

Show new images to the user before pushing.

## Look

- Demo data only: the names and `+1 555 01xx` numbers of `SampleData.kt`. Never a real inbox (`.agents/skills/privacy`).
- English (US), one idea per image; the README caption says what to look at.
- Light and dark when the feature looks different in each.

## Without an emulator

The Compose previews in `app/src/debug/.../ui/previews/` already render every visual composable with demo data (`@PreviewLightDark`). Mockups for a new feature are made as HTML first (`.agents/skills/new-features`), not as screenshots.

## With an emulator

`.agents/skills/emulator-testing`: install the sideload APK, seed demo conversations with `adb emu sms send`, set `wm size 720x1600`, take the screenshot with `adb exec-out screencap -p`, convert to JPEG (quality 85) into `docs/screenshots/`, and look at every image before using it.
