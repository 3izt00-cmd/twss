#!/usr/bin/env bash
# Opens the app on an Android TV emulator, walks around with the remote and prints small
# pictures into the log.
set -u
shot() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 55 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.7; done; }
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c
adb shell cmd locale set-app-locales "$pkg" --locales ar-SA || true
adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1
sleep 3; shot intro; sleep 12; shot door
adb shell dumpsys window | grep -m2 -i "mCurrentFocus\|mFocusedApp"
# "Store on this device" is found by its words, whatever its place is.
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b="$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -m1 -E "$1" | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')"; set -- $b; [ $# = 4 ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) && echo "tapped $b"; }
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | head -40
key 20 20; shot door-down
tap 'text="[^"]*(بدون حساب|الجهاز|Continue without|this device)[^"]*"'; sleep 14; shot home
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | head -40
key 20; shot home-1; key 20 20; shot home-2; key 21 21; shot home-3; key 23; sleep 10; shot page; key 20 20; shot page-2; key 4; sleep 2
key 19 19 19 19 19; shot top; key 21 21 21; shot menu; key 23; sleep 5; shot settings; key 20 20; shot settings-2; key 23; sleep 4; shot settings-3
adb logcat -d | grep -E "FATAL|AndroidRuntime" | head -30
