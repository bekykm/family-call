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
expect "home screen shows SOS" 'SOS'
expect "home screen offers to add a child" 'add the first child'
tap Setup
expect "setup opens" 'Checklist\|Add a child'
tap "Add a child"
expect "add-child screen opens" 'Choose photo'
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell cmd package set-home-activity $P/.MainActivity; adb shell input keyevent KEYCODE_HOME; sleep 4
if adb shell dumpsys activity activities | grep -iE 'ResumedActivity' | grep -q $P; then say "PASS works as default Home app"; else say "FAIL works as default Home app"; fail=1; fi
expect "Home button returns to the photos" 'SOS'
if adb logcat -d | grep -A15 'FATAL EXCEPTION' | tee crash.txt | grep -q $P; then say "FAIL app crashed"; cat crash.txt | tee -a result.txt; fail=1; else say "PASS no crash"; fi
if ./gradlew connectedDebugAndroidTest > tests.txt 2>&1; then say "PASS device tests"; else say "FAIL device tests"; grep -A12 -E 'FAILED|Error|Exception' tests.txt | head -80 | tee -a result.txt; fail=1; fi
grep -hoE 'tests="[0-9]+" failures="[0-9]+"' -r app/build/outputs/androidTest-results 2>/dev/null | head -2 | tee -a result.txt
exit $fail
