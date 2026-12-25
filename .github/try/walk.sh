#!/usr/bin/env bash
adb install -r $(ls apk/*.apk | head -1); pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E 'twss|nuvio')"; echo "APP $pkg $(adb shell dumpsys package $pkg | grep -m1 versionName)"
adb shell settings put global hide_error_dialogs 1; sleep 20; adb logcat -c
adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 25; adb shell am force-stop $pkg; sleep 3
for n in 1 2; do (adb shell screenrecord --time-limit 9 --bit-rate 6000000 --size 540x1170 /sdcard/i.mp4) & sleep 1; adb shell am start -W -n $(adb shell cmd package resolve-activity --brief $pkg | tail -1 | tr -d '\r') | grep Total; wait; adb pull /sdcard/i.mp4 i$n.mp4 >/dev/null; adb shell am force-stop $pkg; sleep 3; echo "PIC film$n $(base64 -w0 i$n.mp4)"; done
adb shell input keyevent 3; sleep 2; adb shell input swipe 540 1800 540 400 300; sleep 3; adb exec-out screencap -p > d.png; convert d.png -resize 540x d.jpg; echo "PIC drawer $(base64 -w0 d.jpg)"
adb logcat -d | grep -A8 "FATAL" | head -20; true
