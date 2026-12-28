#!/usr/bin/env bash
# Installs the built APK on the running emulator, runs the on-device tests and opens every screen.
set -euo pipefail
export PATH="$ANDROID_HOME/platform-tools:$PATH"
echo "Android $(adb shell getprop ro.build.version.release), API $(adb shell getprop ro.build.version.sdk)"

# Before FlowType is installed: can this system image show its screen to accessibility at all?
adb shell am start -W -a android.settings.SETTINGS > /dev/null
sleep 5
echo "PROBE: $(adb shell uiautomator dump /sdcard/probe.xml 2>&1 | tr -d '\r')"

adb install -r -g apks/app-debug.apk
adb install -r -g apks/app-debug-androidTest.apk

adb shell am instrument -w app.flowtype.dictation.test/androidx.test.runner.AndroidJUnitRunner | tee instrument.txt
adb logcat -d -s FlowType || true
grep -qE '^OK \([0-9]+ tests?\)' instrument.txt

python3 .github/scripts/ui_smoke.py
