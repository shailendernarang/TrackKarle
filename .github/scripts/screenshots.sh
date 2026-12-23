#!/usr/bin/env bash
# Runs inside the emulator job: real app launch + rendered screens + videos.
set -x
OUT=screenshots
PKG=com.example.wealthtracker
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
mkdir -p "$OUT"

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# 1) Real app launch, recorded: splash logo glides into the sign-in screen
adb shell screenrecord --bit-rate 6000000 --time-limit 14 /sdcard/launch.mp4 &
REC=$!
sleep 1
adb shell am start -n $PKG/.MainActivity
wait $REC
sleep 1
adb pull /sdcard/launch.mp4 "$OUT/launch.mp4"
adb exec-out screencap -p > "$OUT/00b_app_signin_gate.png"
adb shell am force-stop $PKG

# 2) Still screens with sample data
adb shell am instrument -w -e class com.example.wealthtracker.ScreenshotTest $RUNNER | tee "$OUT/instrument-log.txt"
for f in $(adb shell run-as $PKG ls files/screens | tr -d '\r'); do
  adb exec-out run-as $PKG cat "files/screens/$f" > "$OUT/$f"
done

# 3) Walkthrough of the app flow, recorded
adb shell screenrecord --bit-rate 6000000 --time-limit 150 /sdcard/flow.mp4 &
REC=$!
sleep 1
adb shell am instrument -w -e class com.example.wealthtracker.FlowDemoTest $RUNNER | tee -a "$OUT/instrument-log.txt"
sleep 1
adb shell pkill -INT screenrecord || true
wait $REC
sleep 2
adb pull /sdcard/flow.mp4 "$OUT/flow.mp4"
ls -la "$OUT"
