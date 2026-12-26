#!/usr/bin/env bash
# Joins a pretend friend's room (rooms-friend.mjs) by its code, plays, and sees that both stay together.
set -u
words() { timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -40 | tr '\n' ' '; echo; }
pic() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 60 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; }
shot() { pic "$1"; echo "WORDS $1 $(words)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
tap() { local b; for i in 1 2 3; do timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && { adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)); return 0; }; sleep 1; done; echo "NOTAP $1"; return 1; }
D=20 R=22 OK=23
node win/.github/player-addon.js > addon.txt 2>&1 &
(until grep -q 'GET /clip' addon.txt; do sleep 0.3; done; date +%s > t0) &
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg $KIND"
echo "ROOT $(adb root 2>&1)"; sleep 4; adb wait-for-device; adb reverse tcp:7011 tcp:7011
adb logcat -c; (adb logcat -v time > log.txt 2>&1 &)
if [ "$KIND" = tv ]; then home=LEANBACK_LAUNCHER; else home=LAUNCHER; fi
open_app() { adb shell monkey -p "$pkg" -c android.intent.category.$home 1 >/dev/null; }
open_app; sleep 18
if [ "$KIND" = tv ]; then
  key $D $D $D $OK; sleep 14; key $OK; sleep 5; key $D $OK; sleep 2; adb shell input text Me; sleep 1; key 66; sleep 2; key $D $D $D $D $OK; sleep 8; key $OK; sleep 14
else
  tap "Without an account"; sleep 12; tap "Add Profile"; sleep 4; tap "Profile name"; sleep 2; adb shell input text Me; sleep 1; key 111; sleep 2; tap "Create Profile"; sleep 36
fi
shot entered
on() { timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; echo "ON $1 $(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep 'focused="true"' | grep -oE '(text|content-desc|bounds)="[^"]*"' | tr '\n' ' ')"; }
if [ "$KIND" = tv ]; then
# This emulator gives no root, so the addon comes from a link; its film still comes from here.
adb shell am start -a android.intent.action.VIEW -d "stremio://raw.githubusercontent.com/3izt00-cmd/twss/$GITHUB_SHA/.github/test-addon/manifest.json" "$pkg" >/dev/null; sleep 10; shot addon; on addon
key $OK; sleep 8; shot addon-2
adb shell am force-stop "$pkg"
else
# The clip's addon, put in as if it had been added by hand.
adb shell am force-stop "$pkg"
f="/data/data/$pkg/shared_prefs/nuvio_addons.xml"; o=$(adb shell stat -c %u:%g "$f" | tr -d '\r')
adb shell cat "$f" > a.xml; grep -c installed_manifest_urls_1 a.xml
python3 - <<'P'
import re
t=open('a.xml').read(); u='http://127.0.0.1:7011/manifest.json'
n=re.sub(r'(<string name="installed_manifest_urls_1">)', lambda m: m[1]+u+'&#10;', t)
if n==t: n=t.replace('</map>','<string name="installed_manifest_urls_1">'+u+'</string></map>') if '</map>' in t else '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><string name="installed_manifest_urls_1">'+u+'</string></map>'
open('a.xml','w').write(n)
P
adb push a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $f"; [ -n "$o" ] && adb shell chown "$o" "$f"
fi
open_app; sleep 18; if [ "$KIND" = tv ]; then key $OK; else tap "Me"; fi; sleep 12
node .github/rooms-friend.mjs > friend.txt 2>&1 & friend=$!
for i in $(seq 20); do [ -s code.txt ] && break; sleep 0.5; done; code="$(cat code.txt)"; echo "CODE $code"
adb shell am start -a android.intent.action.VIEW -d "nuvio://party/$code" "$pkg" >/dev/null; sleep 9; shot join; [ "$KIND" = tv ] && on join
if [ "$KIND" = tv ]; then for k in 1 2 3; do key $D; on "down-$k"; [ $k = 1 ] && pic down; key $OK; sleep 3; grep -q member_joined friend.txt && break; pic "ok-$k"; done; else tap "Join"; fi
sleep 2; pic joined; sleep 7; shot sources; [ "$KIND" = tv ] && on sources
if ! grep -q 'GET /clip' addon.txt; then if [ "$KIND" = tv ]; then key $OK; else tap "Test 720p"; fi; fi; for i in $(seq 60); do grep -q 'GET /clip' addon.txt && break; sleep 0.5; done
sleep 9; pic play-1; sleep 5; pic play-2
kill -USR1 $friend; sleep 3; pic friend-paused; kill -USR2 $friend; sleep 4; pic friend-played
if [ "$KIND" = tv ]; then key $OK; pic controls; else adb shell input tap 1200 300; sleep 0.8; pic controls; fi
adb shell input keyevent 127; sleep 3; pic i-paused; adb shell input keyevent 126; sleep 3; pic i-played
echo "=== FRIEND"; cat friend.txt; echo "=== ADDON"; tail -4 addon.txt; grep -E "FATAL|AndroidRuntime|ANR in|Party" log.txt | head -30
kill $(jobs -p) 2>/dev/null || true; pkill -f "adb logcat" || true; pkill -f player-addon || true
