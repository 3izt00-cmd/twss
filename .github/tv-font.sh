#!/usr/bin/env bash
# On the TV emulator: opens the font sheet, reads the barcode the way a phone camera would, and
# sends a font file to the address in it, as the phone's page does. Prints small pictures into the log.
set -u
words() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -${1:-40} | tr '\n' ' '; echo; }
shot() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 55 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; echo "WORDS $1 $(words)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; local b; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)) || echo "NOTAP $1"; }
U=19 D=20 L=21 R=22 OK=23 BACK=4
command -v zbarimg >/dev/null || sudo apt-get install -y -q zbar-tools >/dev/null
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c
(adb logcat -v time > log.txt 2>&1 &)
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales en-US
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; }
open_app; sleep 15
key $D $D $D $OK; sleep 14
key $OK; sleep 5; key $D; key $OK; sleep 2; adb shell input text Me; sleep 1
key 66; sleep 2
for i in 1 2 3 4; do key $D; done
key $OK; sleep 8; key $OK; sleep 14; shot entered
key $U $U $U $U $U $U; key $R $R $R $OK; sleep 6; shot me
tap Settings; sleep 3; tap Look; sleep 2; tap Appearance; sleep 3; shot look
for n in 1 2 3 4 5 6 7 8; do words 80 | grep -q 'text="Font"' && break; key $D $D; done
tap Font; sleep 3; shot sheet
tap "Add a font from your phone"; sleep 4; shot barcode
adb exec-out screencap -p > qr.png
url="$(zbarimg -q --raw qr.png | head -1 | tr -d '\r')"; echo "URL $url"
if [ -z "$url" ]; then echo "NOBARCODE"; grep -E "FATAL|AndroidRuntime" log.txt | head; exit 0; fi
port="${url##*:}"; port="${port%%/*}"; secret="${url##*/}"
adb forward tcp:8765 tcp:"$port"
echo "PAGE $(curl -s -m 10 "http://127.0.0.1:8765/$secret" | grep -oE '<h1>[^<]*</h1>|type="file" multiple' | tr '\n' ' ')"
cp composeApp/src/commonMain/composeResources/font/amiri_regular.ttf "Test Font-Regular.ttf"
cp composeApp/src/commonMain/composeResources/font/amiri_bold.ttf "Test Font-Bold.ttf"
echo "SENT $(curl -s -m 30 -w ' %{http_code}' -X POST --data-binary @"Test Font-Regular.ttf" "http://127.0.0.1:8765/$secret/font?name=Test%20Font-Regular.ttf")"
sleep 3; shot arrived
echo "SENT $(curl -s -m 30 -w ' %{http_code}' -X POST --data-binary @"Test Font-Bold.ttf" "http://127.0.0.1:8765/$secret/font?name=Test%20Font-Bold.ttf")"
echo "BAD $(curl -s -m 10 -w ' %{http_code}' -X POST --data-binary 'hello' "http://127.0.0.1:8765/$secret/font?name=notes.txt")"
echo "WRONG $(curl -s -m 10 -o /dev/null -w '%{http_code}' -X POST --data-binary 'hello' "http://127.0.0.1:8765/font?name=a.ttf")"
sleep 2; shot arrived-2
tap Done; sleep 3; shot sheet-after
key $BACK; sleep 2; shot look-after
echo "CLOSED $(curl -s -m 5 -o /dev/null -w '%{http_code}' "http://127.0.0.1:8765/$secret")"
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 14; shot reopened
grep -E "FATAL|AndroidRuntime" log.txt | head
pkill -f "adb logcat" || true
