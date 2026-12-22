#!/usr/bin/env bash
# Opens the app on an Android TV emulator, walks around with the remote and prints small
# pictures into the log.
set -u
words() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -${1:-30} | tr '\n' ' '; echo; }
shot() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 55 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; echo "WORDS $1 $(words)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
U=19 D=20 L=21 R=22 OK=23 BACK=4
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; }
open_app; sleep 3; shot intro; sleep 12
key $D $D $OK; sleep 2; shot door
key $U $U $U $U; shot door-up
key $OK; sleep 14; shot after-door
key $OK; sleep 12; shot second
adb shell am start -a android.intent.action.VIEW -d "stremio://v3-cinemeta.strem.io/manifest.json" "$pkg"; sleep 10; shot addon
key $OK; sleep 8; shot addon-2
adb shell am force-stop "$pkg"; open_app; sleep 22; shot home
key $D; shot home-down; key $D $D; shot home-row; key $L $L; shot home-left; key $OK; sleep 12; shot title
key $D $D; shot title-down; key $D $D $D; shot title-more; key $BACK; sleep 3
key $U $U $U $U $U $U; shot menu; key $L $L $L; shot menu-left; key $OK; sleep 6; shot tab
key $D $D; shot tab-down; key $OK; sleep 4; shot tab-open; key $D $D $D; shot tab-open-down
adb logcat -d | grep -E "FATAL|AndroidRuntime|ANR in" | head -40
