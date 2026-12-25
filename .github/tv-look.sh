#!/usr/bin/env bash
# Every page of the television app as a full picture, with the place of each word on it: what the LG and Samsung app is drawn from.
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
open_app; sleep 20; tap "Without an account"; sleep 14; tap "Add Profile"; sleep 5; tap "Profile name"; sleep 3; for i in 1 2 3; do key $BACK; sleep 1; key $OK; sleep 4; adb shell input text Me; sleep 3; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -qE 'text="q*Me"' && break; done; key 66; sleep 3; shot typed; tap "Create Profile"; sleep 9; shot profiles-2; key $OK; sleep 16; shot home
grep -q "Profile name\|Without an account" clip/*-home.xml && { echo STUCK; pictures; exit 1; }
key $D; shot home-1; key $D; shot home-2; key $D; shot home-3; key $D; shot home-4; key $D; shot home-5; key $OK; sleep 9; shot folder; key $D $L; shot folder-down; key $BACK; sleep 4
adb shell am start -a android.intent.action.VIEW -d "stremio://raw.githubusercontent.com/3izt00-cmd/twss/$GITHUB_SHA/.github/test-addon/manifest.json" "$pkg" >/dev/null; sleep 10; shot addon-ask; key $OK; sleep 8; shot addons
adb shell am force-stop "$pkg"; open_app; sleep 17; key $OK; sleep 12
page movie/tt0816692; shot film; for i in 1 2 3 4 5 6; do key $D; sleep 1; shot "film-down$i"; done; key $BACK; sleep 3
page series/tt0903747; shot series; for i in 1 2 3 4 5; do key $D; sleep 1; shot "series-down$i"; done; key $BACK; sleep 3
page movie/tt0458352; key $OK; sleep 9; shot sources; key $OK; sleep 9; shot play blind; key $OK; sleep 1; shot play-controls blind; key $D; shot play-down blind; key $D; shot play-down2 blind; sleep 1; key $R $OK; sleep 2; shot play-panel blind; key $BACK; sleep 1; key $BACK; sleep 2; shot after-play; key $BACK $BACK; sleep 3
adb shell am force-stop "$pkg"; open_app; sleep 17; key $OK; sleep 12
key $U $U $U $U; key $R $R $R $R $L $L $OK; sleep 9; shot search; key $D $D $D; shot search-down; key $U $U $U $U; key $D $OK; sleep 1; adb shell input text Batman; sleep 1; key 66; sleep 10; shot search-typed; key $D; shot search-results
key $U $U $U $U $U; key $R $R $R $R $L $OK; sleep 7; shot library; key $U $U $U $U; key $R $R $R $R $OK; sleep 7; shot me; key $D; shot me-1
for i in 1 2 3 4 5; do key $OK; sleep 2; shot "cat$i"; key $R; shot "cat$i-in"; key $OK; sleep 3; shot "cat$i-page"; key $D $D $D $D $D; shot "cat$i-page-down"; key $BACK; sleep 2; key $L $L; key $D; shot "cat$i-next"; done
# The same in Arabic, from right to left.
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales ar; adb shell am force-stop "$pkg"; open_app; sleep 17; key $OK; sleep 13; shot ar-home; page series/tt0903747; shot ar-series; key $BACK; sleep 3; key $U $U $U $U; key $L $L $L $L $OK; sleep 6; shot ar-me
pictures
pkill -f player-addon || true
