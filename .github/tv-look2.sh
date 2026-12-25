#!/usr/bin/env bash
# Search, library and the settings in Arabic, each as a full picture, with the place of each word on it: what the LG and Samsung app is drawn from.
set -u
mkdir -p clip; n=0
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
shot() { n=$((n+1)); local f; f="clip/$(printf %02d $n)-$1"; adb exec-out screencap -p > "$f.png"; [ "${2:-}" = blind ] && return; timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > "$f.xml"; }
tap() { local b i; for i in $(seq 14); do timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && { adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)); return 0; }; sleep 2; done; echo "NOTAP $1"; return 1; }
U=19 D=20 L=21 R=22 OK=23 BACK=4
node win/.github/player-addon.js > addon.txt 2>&1 &
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb reverse tcp:7011 tcp:7011
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales ar-SA
pictures() { local f b; for f in clip/*.png; do b=$(basename "$f" .png); convert "$f" -quality 80 p.jpg; echo "PIC $b $(base64 -w0 p.jpg)"; [ -f "clip/$b.xml" ] && echo "XML $b $(gzip -c "clip/$b.xml" | base64 -w0)"; done; }
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; }
page() { adb shell am start -a android.intent.action.VIEW -d "nuvio://$1" "$pkg" >/dev/null; sleep 13; }
open_app; sleep 20; key $U $U $U; sleep 1; key $OK; sleep 4; shot ar-door
key $D $D $D $D $OK; sleep 16; key $OK; sleep 6; key $D $OK; sleep 9; adb shell input text Me; sleep 2; key 66; sleep 2; key $D $D $D $D $OK; sleep 9; shot in; key $OK; sleep 16; shot home
# Right to left: the menu's first is at the right.
key $U $U $U; key $R $R $R $R; key $L $OK; sleep 10; shot search; key $D; shot search-1; key $D; shot search-2; key $D; shot search-3; key $D; shot search-4
key $U $U $U $U $U $U; key $R $R $R $R; key $L $L $OK; sleep 7; shot library; key $D; shot library-1; key $D; shot library-2
key $U $U $U $U; key $R $R $R $R; key $L $L $L $OK; sleep 7; shot me; key $D; shot me-1
i=0; while [ $i -lt 5 ]; do i=$((i+1)); [ $i -gt 1 ] && key $D; key $OK; sleep 2; shot "cat$i"; key $L; sleep 1; shot "cat$i-in"; for t in 1 2; do [ $i = 1 ] && break; [ $t = 2 ] && key $D; key $OK; sleep 4; shot "cat$i-page$t"; key $D $D $D $D; shot "cat$i-page$t-down"; key $D $D $D $D $D; shot "cat$i-page$t-end"; key $BACK; sleep 2; done; key $R $R; key $U $U $U $U $U $U; key $D; for n in $(seq 2 $i); do key $D; done; shot "cat$i-back"; done
pictures; pkill -f player-addon || true
