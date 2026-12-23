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
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales ar-SA
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; }
open_app; sleep 3; shot intro; sleep 12; shot door
key $U $U $U $OK; sleep 14
key $OK; sleep 5; key $D; shot profile-form; key $OK; sleep 2; adb shell input text Me; sleep 1; shot profile-typed
key 66; sleep 2; shot profile-done
for i in 1 2 3 4; do key $D; done; shot profile-create
key $OK; sleep 8; shot profile-after; key $OK; sleep 14; shot entered
adb shell am start -a android.intent.action.VIEW -d "stremio://v3-cinemeta.strem.io/manifest.json" "$pkg"; sleep 10; shot addon
key $OK; sleep 8; shot addon-2
adb shell am force-stop "$pkg"; open_app; sleep 18; shot reopened; key $OK; sleep 18; shot home
key $D; shot home-down; key $D $D; shot home-row; key $OK; sleep 12; shot title
key $D $D; shot title-down; key $D $D $D; shot title-more; key $BACK; sleep 3
key $U $U $U $U $U $U; shot menu; key $L $L $L; shot menu-left; key $OK; sleep 6; shot settings
key $D $D; shot settings-down; key $OK; sleep 4; shot settings-page; key $BACK; sleep 2
adb shell wm size 1080x2340; adb shell wm density 440; sleep 2
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 16; shot phone-home
adb shell input swipe 540 1700 540 900 400; sleep 3; shot phone-scrolled
adb logcat -d | grep -E "FATAL|AndroidRuntime|ANR in" | head -40
