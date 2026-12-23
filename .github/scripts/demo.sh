#!/usr/bin/env bash
# Emulator walkthrough of the real app (CI demo build: onboarding and sign-in skipped).
set -x
OUT=screenshots
PKG=com.ss.wealthtracker
ACT=$PKG/com.example.wealthtracker.MainActivity
APK=$(ls app/build/outputs/apk/play/debug/*.apk | head -1)
PASS=Test1234
mkdir -p "$OUT"
shot() { sleep "${2:-0}"; adb exec-out screencap -p > "$OUT/$1.png"; }
tap() { python3 .github/scripts/tap.py "$1"; }

adb install -r "$APK"
python3 .github/scripts/make_sample_cas.py /tmp/sample_cas.pdf "$PASS"
adb push /tmp/sample_cas.pdf /data/local/tmp/sample_cas.pdf

adb shell screenrecord --bit-rate 6000000 --time-limit 170 /sdcard/flow.mp4 &
REC=$!
sleep 1

# 1) Launch: splash, then the dashboard (empty)
adb shell am start -n $ACT
shot 01_dashboard_empty 12

# 2) Share the statement into the app (like Share → TrackKarle from the mail app)
adb shell run-as $PKG mkdir -p files/demo
adb shell "cat /data/local/tmp/sample_cas.pdf | run-as $PKG sh -c 'cat > files/demo/CAS_sample.pdf'"
adb shell am start -a android.intent.action.VIEW -t application/pdf \
  -d "file:///data/user/0/$PKG/files/demo/CAS_sample.pdf" -n $ACT
shot 02_import_password 5

# 3) Unlock with the statement password
tap "Statement password"
sleep 1
adb shell input text "$PASS"
adb shell input keyevent 111   # hide keyboard
sleep 1
tap "Unlock and read"
shot 03_import_preview 6

# 4) Add to portfolio
tap "to portfolio"
shot 04_import_done 4

# 5) Portfolio, then Home, then Portfolio again (hero card morph)
tap "View portfolio"
shot 05_portfolio 4
tap "Home"
shot 06_dashboard 4
tap "Portfolio"
sleep 3
tap "Home"
sleep 3

# 6) Settings → Account section
tap "Settings"
shot 07_settings 4

sleep 2
adb shell pkill -INT screenrecord || true
wait $REC
sleep 2
adb pull /sdcard/flow.mp4 "$OUT/flow.mp4"
adb logcat -d -s AndroidRuntime:E FirestoreCloudSync:W | tail -40 > "$OUT/logcat.txt"
ls -la "$OUT"
