#!/usr/bin/env bash
# Opens the app on an Android TV emulator, walks around with the remote and prints small
# pictures into the log.
set -u
words() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -${1:-30} | tr '\n' ' '; echo; }
gone() { [ "$(timeout 10 adb get-state 2>/dev/null | tr -d "\r")" = device ] && return; echo "GONE before $1"; tail -60 log.txt | cut -c1-240; free -m; dmesg 2>/dev/null | tail -5; sudo dmesg | grep -iE "oom|kill|segfault" | tail -5; exit 0; }
shot() { gone "$1"; adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 55 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; echo "WORDS $1 $(words)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; local b; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)) || echo "NOTAP $1"; }
# How evenly the pictures came while the given command ran. The emulator draws without a graphics chip: compare runs, not phones.
smooth() { local n=$1; shift; adb shell dumpsys gfxinfo "$pkg" reset >/dev/null; "$@"; sleep 1; echo "SMOOTH $n $(adb shell dumpsys gfxinfo "$pkg" | tr -d '\r' | grep -E '^(Total frames|Janky frames|50th|90th|95th|99th|Number Missed)' | tr '\n' ' ')"; }
swipes() { for i in 1 2 3 4 5 6; do adb shell input swipe 540 1700 540 700 250; sleep 0.7; done; for i in 1 2 3 4 5 6; do adb shell input swipe 540 700 540 1700 250; sleep 0.7; done; }
U=19 D=20 L=21 R=22 OK=23 BACK=4
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c
(adb logcat -v time > log.txt 2>&1 &)
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales ar-SA
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; }
open_app; sleep 3; shot intro; sleep 12; shot door
key $D $D $D $OK; sleep 14
key $OK; sleep 5; key $D; shot profile-form; key $OK; sleep 2; adb shell input text Me; sleep 1; shot profile-typed
key 66; sleep 2; shot profile-done
for i in 1 2 3 4; do key $D; done; shot profile-create
key $OK; sleep 8; shot profile-after; key $OK; sleep 14; shot entered
adb shell am start -a android.intent.action.VIEW -d "stremio://v3-cinemeta.strem.io/manifest.json" "$pkg"; sleep 10; shot addon
key $OK; sleep 8; shot addon-2
arabic() { adb root >/dev/null; sleep 4; adb shell "setprop persist.sys.locale ar-SA; settings put system system_locales ar-SA; stop; start"; sleep 45; adb wait-for-device; sleep 10; }
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 16; shot home
key $D $D $OK; sleep 16; shot folder; key $D $D; sleep 3; shot folder-down; key $BACK; sleep 4; key $U $U $U; key $D; shot home-down; key $D $D; shot home-row; key $OK; sleep 12; shot title
key $D; shot title-down; key $U; shot title-up; key $U $U; shot title-back; key $D; shot title-back-down; key $D $D $D; shot title-more; key $BACK; sleep 3
key $U $U $U $U $U $U; shot menu; key $D $D; shot menu-down; smooth television key $D $D $D $D $D $U $U $U $U $U; smooth television-again key $D $D $D $D $D $U $U $U $U $U; key $U $U $U $U $U; key $R $R $R $OK; sleep 6; shot me
tap Settings; sleep 3; shot settings; tap Look; sleep 2; tap Appearance; sleep 3; shot look; key $D $D $D $D $D $D; shot look-down
tap Font; sleep 3; shot font; key $D $D; shot font-down; key $OK; sleep 2; shot font-cairo; key $BACK; sleep 2; shot look-cairo; key $BACK $BACK; sleep 2; shot after-cairo
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 14; key $U $U $R $R $R $OK; sleep 6; tap Look; sleep 2; tap Layout; sleep 3; shot layout; tap "Order of lists and collections"; sleep 4; shot order; key $D $D; shot order-down; key $D $D; shot order-focus; key $R $R; shot order-right; key $OK; sleep 2; shot order-moved
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 14; key $D $D $D $D; tap "Sagas"; sleep 8; shot sagas; key $D; key $OK; sleep 12; shot saga; key $BACK; sleep 3; shot sagas-again; key $BACK; sleep 4; tap "Around the world"; sleep 8; shot world
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 14; key $U $U $R $R $R $OK; sleep 6; tap Settings; sleep 3; tap Services; sleep 2; shot services; tap Integrations; sleep 3; shot integrations; tap "TMDB Enrichment"; sleep 3; shot tmdb
key $BACK $BACK; sleep 2; tap System; sleep 2; shot system; tap About; sleep 3; shot about; tap "Abdulaziz"; sleep 4; shot about-link; key $BACK; sleep 2
adb shell wm size 1080x2340; adb shell wm density 440; sleep 2
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 14; shot phone-home; smooth phone swipes; smooth phone-again swipes; adb shell dumpsys package "$pkg" | grep -iE 'versionName|status=' | head -4
adb shell input tap 860 2150; sleep 6; shot phone-me; adb shell wm size reset; adb shell wm density reset; sleep 2
timeout 20 adb shell pm clear "$pkg"; open_app; sleep 16; key $U; shot door-up; key $OK; sleep 9; shot ar-door
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head -40
pkill -f "adb logcat" || true
