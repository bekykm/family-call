#!/usr/bin/env bash
# Starts the app, checks Mom's screen, Setup, default Home and crashes, then runs the device tests.
set -o pipefail
P=com.familycall.launcher
mkdir -p shots
fail=0
say() { echo "$1" | tee -a result.txt; }
shots=0
shot() { shots=$((shots + 1)); adb exec-out screencap -p > "shots/$shots-$1.png"; }
ui() { # the screen's contents, retried because the first read can fail
  for _ in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/u.xml > dump.txt 2>&1
    adb shell cat /sdcard/u.xml > u.xml 2> /dev/null
    if grep -q "$P" u.xml; then break; fi
    sleep 3
  done
  cat u.xml
}
expect() {
  ui > seen.xml
  shot "${1// /-}"
  if grep -q "$2" seen.xml; then say "PASS $1"; else say "FAIL $1"; cat dump.txt; head -c 3000 seen.xml; fail=1; fi
}
tap() { # finds a node by text or description and taps its centre
  local b
  b=$(ui | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | head -1 | grep -oE 'bounds="[^"]+"' | grep -oE '[0-9]+' | tr '\n' ' ')
  [ -n "$b" ] || { say "FAIL could not find '$1'"; fail=1; return; }
  set -- $b
  adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2)); sleep 3
}
chmod +x gradlew
./gradlew installDebug > build.txt 2>&1 || { tail -40 build.txt | tee -a result.txt; exit 1; }
adb logcat -c
adb shell am start -W -n $P/.MainActivity; sleep 8
# Android shows its own full-screen notice once per phone. It covers every app.
adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1
if adb shell cat /sdcard/u.xml | grep -q immersive_cling; then P0=$P; P=android; tap "(Got it|GOT IT)"; P=$P0; say "INFO dismissed Android's full-screen notice"; fi
expect "home screen shows SOS" 'SOS'
expect "home screen offers to add a child" 'add the first child'
tap Setup
expect "setup opens" 'Checklist\|Add a child'
tap "Add a child"
expect "add-child screen opens" 'Choose photo'
tap "Child.{1,6}s name"; adb shell input text Sara; sleep 1
tap "Username, phone number or chat ID"; adb shell input text '@sara_test'; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 2
expect "username is understood" 'username @sara_test'
adb shell input swipe 540 1500 540 300 300; sleep 2
adb shell input swipe 540 1500 540 300 300; sleep 2
tap Save
expect "child is saved and listed" 'text="Sara"'
adb shell input keyevent KEYCODE_BACK; sleep 2
expect "photo button is on Mom's screen" 'content-desc="Sara"'
tap Sara
expect "clear message when Telegram is missing" 'Telegram is not installed'
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell cmd package set-home-activity $P/.MainActivity; adb shell input keyevent KEYCODE_HOME; sleep 4
if adb shell dumpsys activity activities | grep -iE 'ResumedActivity' > top.txt; grep -q $P top.txt; then say "PASS works as default Home app"; else say "FAIL works as default Home app"; fail=1; fi
expect "Home button returns to the photos" 'content-desc="Sara"'
tap Setup
for _ in 1 2 3 4; do adb shell input swipe 540 1500 540 200 200; sleep 1; done
expect "developer credit is shown" "Developed by Bekan Kitaw"
adb shell input keyevent KEYCODE_HOME; sleep 2
# Now with the real Telegram app (not signed in), downloaded from telegram.org.
front() { adb shell dumpsys activity activities | grep -iE 'ResumedActivity' > top.txt; if grep -q "$2" top.txt; then say "PASS $1"; else say "FAIL $1"; cat top.txt; fail=1; fi; }
if curl -sL -o tg.apk https://telegram.org/dl/android/apk && adb install -r tg.apk > install.txt 2>&1; then
  say "INFO real Telegram installed: $(adb shell pm list packages | grep telegram | tr '\n' ' ') $(adb shell dumpsys package org.telegram.messenger.web | grep versionName | head -1)"
  tap Sara & sleep 5; wait
  shot hint-before-telegram
  sleep 6; front "tap opens Telegram (chat path)" org.telegram; shot telegram-open
  adb shell input keyevent KEYCODE_HOME; sleep 3
  adb shell appops set $P SYSTEM_ALERT_WINDOW allow; sleep 1
  tap Sara; sleep 2; shot hint-over-telegram
  adb shell input keyevent KEYCODE_HOME; sleep 3
  # A contact line exactly like the ones Telegram writes, to test the direct-call request.
  adb shell pm grant $P android.permission.READ_CONTACTS; adb shell pm grant $P android.permission.CALL_PHONE; sleep 2
  adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_name:s:1 --bind account_type:s:org.telegram.messenger
  R=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -oE '_id=[0-9]+' | tail -1 | cut -d= -f2)
  M=vnd.android.cursor.item/vnd.org.telegram.messenger.android.call
  adb shell "content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/name --bind data2:s:Sara"
  adb shell "content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:$M --bind data1:s:777 --bind data3:s:'Voice call +353871234567' --bind data4:s:777"
  adb shell am start -n $P/.MainActivity; sleep 4
  tap Setup; tap Sara
  tap "Link to a Telegram contact \(best for calls\)"; shot pick-telegram-contact
  tap Sara; shot linked
  adb shell input swipe 540 1500 540 300 300; sleep 2
  tap "Check what one tap will do"; adb shell input swipe 540 1200 540 700 300; sleep 2
  expect "app reports direct call is ready" 'Ready. One tap asks'
  expect "phone number was filled in" '+353871234567'
  adb shell input swipe 540 1500 540 200 300; sleep 2
  tap Save; adb shell input keyevent KEYCODE_BACK; sleep 2
  adb logcat -c; tap Sara; sleep 3
  adb logcat -d | grep -E 'START u0|Permission Denial' > start.txt
  if grep -q 'telegram.*CallsActivity' start.txt; then say "PASS call request reaches Telegram's call entry"; else say "FAIL call request reaches Telegram's call entry"; cat start.txt; fail=1; fi
  front "Telegram is in front after call request" org.telegram; shot after-call-request
else say "INFO Telegram could not be installed"; tail -3 install.txt; fi
if adb logcat -d | grep -A15 'FATAL EXCEPTION' | tee crash.txt | grep -q $P; then say "FAIL app crashed"; cat crash.txt | tee -a result.txt; fail=1; else say "PASS no crash"; fi
if ./gradlew connectedDebugAndroidTest > tests.txt 2>&1; then say "PASS device tests"; else say "FAIL device tests"; grep -A12 -E 'FAILED|Error|Exception' tests.txt | head -80 | tee -a result.txt; fail=1; fi
python3 - <<'PY' | tee -a result.txt
import glob, xml.etree.ElementTree as E
for f in glob.glob('app/build/outputs/androidTest-results/**/*.xml', recursive=True):
    for c in E.parse(f).iter('testcase'):
        bad = c.find('failure')
        print('FAILED' if bad is not None else 'ok', c.get('name'), (bad.text or '')[:900] if bad is not None else '')
PY
for f in shots/*.png; do echo "IMG $f $(python3 -c "
import base64,io,sys
from PIL import Image
i=Image.open(sys.argv[1]).convert('RGB'); i.thumbnail((420,900)); b=io.BytesIO(); i.save(b,'JPEG',quality=70); print(base64.b64encode(b.getvalue()).decode())" "$f")"; done
exit $fail
