---
name: emulator-testing
description: >
  Verify a change of M⁻: JUnit tests, then the CI emulator job
  on Android 10, 12, 14 and 17 (or a local emulator with hardware
  acceleration), then the user's phone test. Diagnostics as an assertion surface instead of
  screenshots. Use when testing a fix.
---

# Verify: tests, emulator, phone

Say for each change which layers were done.

## 1. Unit tests (always)

See `.agents/skills/test-coverage`.

## 2. Emulator

Cloud containers have no KVM: run it there through CI, not locally.

- **CI**: the `emulator` job in `.github/workflows/tests.yml` runs `.github/emulator/smoke.sh` on Android 10, 12, 14 and 17 (API 29, 31, 34, 37; google_apis x86_64): install, take the SMS role, open, receive an SMS into the app's database, no crash. It runs only for a push that will be released, or by hand (**Actions > Tests > Run workflow** on a branch). `main` skips an Android version that a beta with the same code already passed (`.github/emulator/same-code.sh`). Start it by hand for version-dependent changes.
- On a desktop with a hypervisor, use the same four images.
- Start headless: `emulator -avd <avd> -port <even port> -no-boot-anim -no-snapshot &`, then wait for `adb -s emulator-<port> shell getprop sys.boot_completed` = 1. The serial follows the even console port; the adb endpoint is console+1.
- Make the app the default SMS app: `adb shell cmd role add-role-holder android.app.role.SMS com.redpantyhose.messages_minus`.
- Inbound SMS: `adb emu sms send +15550100 "text"`. It needs a SIM: `getprop gsm.sim.state` must be `LOADED`. On hosts without a global IPv6 address the modem fails (`Unable to connect character device modem`); an `LD_PRELOAD` shim that clears `AI_ADDRCONFIG` for the emulator fixes it.
- `content insert` into `content://sms` silently does nothing on some images: use `adb emu sms send`.

## Assert from text, not pixels

- Don't take screenshots without the user's permission. Assert from `uiautomator dump` instead.
- If a value can only be seen in a pixel, make the app report it as text: **Settings › Advanced › Diagnostics** reports device and app state (theme colour, permissions, settings). Extend it rather than compare screenshots, and make it read the same functions the UI renders through, never a second copy of the decision.
- On a 1080x2400 screen the last settings row sits under the bottom inset: tap the bounds of the enclosing `clickable="true"` node, not the text's centre.

## 3. The user's phone

Real carriers, MMS, a second phone, a real night. Offer a debug app with a test plan (`.agents/skills/release`, `.agents/skills/test-plans`) and say clearly what stays unverified until the user reports back.
