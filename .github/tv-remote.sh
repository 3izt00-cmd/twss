#!/usr/bin/env bash
# The remote alone, as a person on the sofa has it: into the sagas and back, and rows moved in the settings.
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
on() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; echo "ON $1 $(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep 'focused="true"' | grep -oE '(text|content-desc|bounds)="[^"]*"' | tr '\n' ' ')"; }
key $D; on 1; key $D; on 2; key $D; on 3; shot start
for i in 1 2 3; do adb shell cat /sdcard/u.xml | tr '>' '\n' | grep 'focused="true"' | grep -q 'Top 250' && break; key $D; on "down$i"; done
key $R $R $R $R; on sagas-tile; key $OK; sleep 8; on in-sagas; shot sagas; key $D; on sagas-d; shot sagas-d; key $R; on sagas-r; key $OK; sleep 12; on in-saga; shot saga; key $BACK; sleep 4; on back1; shot back1; key $BACK; sleep 4; on back2; shot back2
key $OK; sleep 8; on again; key $BACK; sleep 4; on back3; for i in 1 2 3 4 5 6; do key $U; done; on top; key $L $L $L; key $R $R $R $OK; sleep 6; on me; shot me; tap Look; sleep 2; tap Layout; sleep 3; tap "Order of lists and collections"; sleep 5; shot order
for i in 1 2 3 4 5 6; do key $D; on "order$i"; done; shot order-focus; key $R; on right1; key $R; on right2; shot order-right; key $OK; sleep 2; on moved; shot order-moved; key $R; on right3; key $OK $OK; sleep 2; on moved2; shot order-moved2
key $BACK; sleep 2; key $BACK; sleep 3; key $U $U $U $U; key $L $L $L $L $OK; sleep 5; shot home-after
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head -40
pkill -f "adb logcat" || true
