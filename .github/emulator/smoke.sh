#!/usr/bin/env bash
# Starts the debug app on one Android version and checks the basics a phone
# test would: it installs, opens, becomes the default SMS app, receives an
# SMS into its own database and doesn't crash. Usage: smoke.sh <apk>
# Expects a booted emulator with a SIM (adb emu sms send needs one).
set -euo pipefail

APK="$1"
PKG=com.redpantyhose.messages_minus.debug
TEXT="CI smoke $(date +%s)"
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "Android API $SDK"

fail() {
  echo "::error::API $SDK: $1"
  adb logcat -d -b crash | tail -60 || true
  exit 1
}

adb install -r -g "$APK" >/dev/null || fail "install failed"
# Right after boot, older images still hand out their default roles and
# refuse the request, and Android 12 grants it a moment after the command
# returns. So ask again every few seconds, for up to a minute.
# Android keeps the secure setting in step with the role; some versions
# print the role holders in another shape, so either answer counts.
isDefault() {
  adb shell cmd role get-role-holders android.app.role.SMS | tr -d '\r' | grep -qF "$PKG" ||
    [ "$(adb shell settings get secure sms_default_application | tr -d '\r')" = "$PKG" ]
}
for _ in $(seq 1 20); do
  adb shell cmd role add-role-holder android.app.role.SMS "$PKG" 0 ||
    adb shell cmd role add-role-holder android.app.role.SMS "$PKG" || true
  sleep 3
  isDefault && break
done
if ! isDefault; then
  echo "Role holders: $(adb shell cmd role get-role-holders android.app.role.SMS | tr -d '\r')"
  echo "Default SMS setting: $(adb shell settings get secure sms_default_application | tr -d '\r')"
  adb logcat -d | grep -iE "role|$PKG" | grep -v "default holder" | tail -40 || true
  fail "could not become the default SMS app"
fi

adb logcat -c
adb shell am start -W -n "$PKG/com.redpantyhose.messages_minus.MainActivity" | tr -d '\r' | grep -q "Status: ok" ||
  fail "the app did not start"
sleep 5
adb shell pidof "$PKG" >/dev/null || fail "the app died after starting"

adb emu sms send 5550100 "$TEXT"
for _ in $(seq 1 30); do
  sleep 2
  if adb shell content query --uri content://sms/inbox --projection body | grep -qF "$TEXT"; then
    break
  fi
done
adb shell content query --uri content://sms/inbox --projection body | grep -qF "$TEXT" ||
  fail "the SMS never reached the inbox"

# The app keeps its own copy; a debug build lets run-as read it. The
# database runs in WAL mode, so the newest rows may still be in -wal.
DB=$(mktemp -d)
for f in messages.db messages.db-wal messages.db-shm; do
  adb exec-out run-as "$PKG" cat "databases/$f" > "$DB/$f" 2>/dev/null || rm -f "$DB/$f"
done
[ -s "$DB/messages.db" ] || fail "the app has no database"
STORED=$(sqlite3 "$DB/messages.db" "SELECT COUNT(*) FROM messages WHERE body='$TEXT'")
[ "$STORED" = "1" ] || fail "the SMS is not in the app's database (found $STORED)"

if adb logcat -d -b crash | grep -q "$PKG"; then
  fail "the app crashed"
fi
echo "API $SDK: installed, default SMS app, SMS received, no crash"
