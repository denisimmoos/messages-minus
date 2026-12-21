#!/usr/bin/env bash
# Takes the README screenshots on a booted emulator with demo data only
# (.agents/skills/readme-screenshots): made-up names and +1 555 01xx numbers.
# Usage: screenshots.sh <apk> <out dir>
set -uo pipefail

APK="$1"; OUT="$2"; mkdir -p "$OUT"
PKG=com.redpantyhose.messages_minus.debug
NOW=$(( $(date +%s) * 1000 ))
MIN=60000; HOUR=3600000; DAY=86400000

adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb install -r -g "$APK" >/dev/null || { echo "::error::install failed"; exit 1; }
for _ in $(seq 1 20); do
  adb shell cmd role add-role-holder android.app.role.SMS "$PKG" 0 >/dev/null 2>&1 || true
  sleep 3
  adb shell dumpsys role | tr -d '\r' | grep -A6 "android.app.role.SMS" | grep -qF "$PKG" && break
done

contact() { # name number
  adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
  local id
  id=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | tr -d '\r' | sed -nE 's/.*_id=([0-9]+).*/\1/p' | sort -n | tail -1)
  adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:"$id" --bind mimetype:s:vnd.android.cursor.item/name --bind "data1:s:'$1'"
  adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:"$id" --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind "data1:s:$2" --bind data2:i:2
}
sms() { # number type(1 in, 2 sent) ago_ms body
  adb shell content insert --uri content://sms --bind "address:s:$1" --bind "type:i:$2" --bind "date:l:$((NOW - $3))" --bind read:i:1 --bind "body:s:'$4'" ||
    echo "::warning::could not insert: $4"
}

# The shell may only write texts once the WRITE_SMS app-op allows it.
adb shell appops set com.android.shell WRITE_SMS allow
contact "Dad" "+15550101"
contact "Alex" "+15550102"
contact "Mom" "+15550103"
contact "Emma" "+15550104"
contact "Jake" "+15550105"
contact "Sam" "+15550106"
contact "Parcel Service" "+15550107"
contact "City Clinic" "+15550108"
contact "Bank" "+15550109"

sms +15550107 1 $((1*DAY+2*HOUR)) "Your parcel arrives tomorrow between 9 and 12."
sms +15550105 2 $((4*DAY)) "Did you send the invoice?"
sms +15550105 1 $((4*DAY-10*MIN)) "Not yet, I will chase them tomorrow."
sms +15550104 1 $((3*DAY)) "Table for four on Friday?"
sms +15550104 2 $((3*DAY-5*MIN)) "Yes, booked the table for seven."
sms +15550103 1 $((2*DAY)) "Can you bring the photos on Sunday?"
sms +15550103 2 $((2*DAY-HOUR)) "Will do."
sms +15550108 1 $((2*DAY+3*HOUR)) "Your appointment is confirmed for Tuesday at half past ten."
sms +15550109 1 $((1*DAY)) "Your one-time code is 482915. Do not share it."
sms +15550102 2 $((22*HOUR)) "Running ten minutes late."
sms +15550102 1 $((21*HOUR)) "See you then."
sms +15550106 1 $((3*HOUR)) "Deploy is green, rolling out now."
sms +15550101 2 $((3*HOUR+2*MIN)) "Are you still coming at the weekend?"
sms +15550101 1 $((3*HOUR)) "Yes! Leaving after lunch, back by six."
sms +15550101 2 $((2*HOUR)) "Perfect. I will grab milk on the way."
sms +15550101 1 $((35*MIN)) "Good plan. See you soon."

echo "texts in the provider: $(adb shell content query --uri content://sms --projection _id | grep -c Row)"
echo "contacts: $(adb shell content query --uri content://com.android.contacts/contacts --projection display_name | tr -d '\r' | tr '\n' ' ')"
# A tidy status bar.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 0941
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4
demo network -e mobile hide
demo network -e fully true
demo notifications -e visible false

unAnr() { # tap Wait on any "isn't responding" dialog the slow emulator shows
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb shell cat /sdcard/ui.xml | tr -d '\r' | grep -q "isn't responding" || return 0
    tapRaw "Wait"; sleep 3
  done
}
bounds() { # centre of the first node whose text or description is $1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  local b
  b=$(adb shell cat /sdcard/ui.xml | tr -d '\r' | grep -oE "(text|content-desc)=\"$1(\. [^\"]*)?\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" | head -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]')
  [ -n "$b" ] || { echo "no '$1' on screen" >&2; return 1; }
  read -r x1 y1 x2 y2 < <(echo "$b" | sed 's/\]\[/ /; s/[][]//g; s/,/ /g')
  echo "$(( (x1 + x2) / 2 )) $(( (y1 + y2) / 2 ))"
}
tapRaw() { local c; c=$(bounds "$1") || return 1; adb shell input tap $c; }
tapText() { unAnr; tapRaw "$1"; }
pressText() { unAnr; local c; c=$(bounds "$1") || return 1; adb shell input swipe $c $c 900; }
texts() { # what is on screen, for the log
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb shell cat /sdcard/ui.xml | tr -d '\r' | grep -oE '(text|content-desc)="[^"]+"' | tr '\n' '|'; echo
}
shot() { unAnr; sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; echo "took $1"; texts; }
open() { adb shell am force-stop "$PKG"; adb shell am start -W -n "$PKG/com.redpantyhose.messages_minus.MainActivity" >/dev/null; sleep 6; unAnr; }
back() { adb shell input keyevent 4; sleep 2; }

# Let the slow software-rendered system settle before the first screen.
sleep 45; unAnr
adb shell cmd uimode night yes
open
tapText "Later"; sleep 3
open
shot chats-dark

adb shell cmd uimode night no
open
shot chats-light

# Reply screen.
tapText "Dad"; sleep 3
tapText "Message" || true
sleep 2
adb shell input text "On%smy%sway,%swill%spick%sup%smilk"
sleep 3
shot replying-light
back; back

# Tap to copy: the code in a text is underlined and copies on a tap.
tapText "Bank"; sleep 3
shot tap-to-copy-light
back

# Long-press: the actions bar with Auto-cleanup.
pressText "Jake"; sleep 2
shot select-light
tapText "Auto-cleanup"; sleep 3
shot auto-cleanup-light
back; back

# Mute a chat from its details.
tapText "Mom"; sleep 3
tapText "Mom"; sleep 3
shot details-light
tapText "Mute"; sleep 2
shot mute-light
back; back; back

# Archive and Settings.
tapText "Archived"; sleep 3
shot archive-light
back
tapText "Settings"; sleep 3
shot settings-light
tapText "Chats"; sleep 3
shot settings-chats-light
back; back

ls -la "$OUT"
# The artifact store is out of reach from some machines: print the images too.
for f in "$OUT"/*.png; do
  echo "=====BEGIN $(basename "$f")"; base64 -w 0 "$f"; echo; echo "=====END"
done
