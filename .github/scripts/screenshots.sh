#!/usr/bin/env bash
# Runs inside the emulator job: real app launch + rendered screens.
set -x
OUT=screenshots
PKG=com.example.wealthtracker
mkdir -p "$OUT"

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# 1) The real app as built (no Firebase config in CI)
adb shell am start -n $PKG/.MainActivity
sleep 2
adb exec-out screencap -p > "$OUT/00a_app_splash.png"
sleep 10
adb exec-out screencap -p > "$OUT/00b_app_signin_gate.png"
adb shell am force-stop $PKG

# 2) New screens rendered with sample data
adb shell am instrument -w -e class com.example.wealthtracker.ScreenshotTest \
  $PKG.test/androidx.test.runner.AndroidJUnitRunner | tee "$OUT/instrument-log.txt"
for f in $(adb shell run-as $PKG ls files/screens | tr -d '\r'); do
  adb exec-out run-as $PKG cat "files/screens/$f" > "$OUT/$f"
done
ls -la "$OUT"
