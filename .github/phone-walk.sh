#!/usr/bin/env bash
# Opens the app on a phone emulator, taps through the new pages and prints small pictures into the log.
set -u
words() { timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -45 | tr '\n' ' '; echo; }
shot() { adb exec-out screencap -p > s.png; convert s.png -resize 540x -quality 62 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; echo "WORDS $1 $(words)"; }
tap() { local b; for i in 1 2 3; do timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && { adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)); return; }; sleep 2; done; echo "NOTAP $1"; }
up() { adb shell input swipe 540 1700 540 600 400; sleep 2; }
back() { adb shell input keyevent 4; sleep 2; }
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c; (adb logcat -v time > log.txt 2>&1 &)
adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 18; shot door
tap "Create an account"; sleep 3; shot create
tap "Back"; sleep 2; tap "Without an account"; sleep 12; shot who
tap "Add Profile"; sleep 4; tap "Profile name"; sleep 2; adb shell input text Me; sleep 1; adb shell input keyevent 111; sleep 2; tap "Create Profile"; sleep 6; shot who-made
tap "Me"; sleep 40; shot home
up; shot home-2; up; up; shot home-3; up; up; shot home-4
tap "Netflix"; sleep 12; shot netflix; back
adb shell input swipe 540 600 540 1900 200; adb shell input swipe 540 600 540 1900 200; adb shell input swipe 540 600 540 1900 200; adb shell input swipe 540 600 540 1900 200; sleep 3
tap "Search"; sleep 6; shot search; tap "Library"; sleep 4; shot library
tap "Me"; sleep 6; shot me; tap "Settings"; sleep 4; shot settings; up; shot settings-2
adb shell input swipe 540 600 540 1900 200; sleep 1; tap "Look"; sleep 3; shot look; tap "Layout"; sleep 3; shot layout; up; shot layout-2
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head -40
adb shell dumpsys package "$pkg" | grep -m1 versionName
pkill -f "adb logcat" || true
