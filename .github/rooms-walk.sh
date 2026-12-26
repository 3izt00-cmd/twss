#!/usr/bin/env bash
# Joins a pretend friend's room (rooms-friend.mjs) by its code, plays, and sees that both stay together.
set -u
words() { timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -120 | tr '\n' ' '; echo; }
pic() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 60 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; }
shot() { pic "$1"; echo "WORDS $1 $(words)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
tap() { local b; for i in 1 2 3; do timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && { adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)); return 0; }; sleep 1; done; echo "NOTAP $1"; return 1; }
D=20 R=22 OK=23
python3 - <<'P'
import json
p='win/.github/player-addon.js'; t=open(p).read()
t=t.replace('q.url !== "/clip.mp4"','!q.url.startsWith("/clip.mp4")')
i=t.index('{ streams: ['); j=t.index('});',i)
t=t[:i]+open('.github/test-addon/stream/movie/tt0458352.json').read()+t[j+1:]
open(p,'w').write(t)
P
node win/.github/player-addon.js >> addon.txt 2>&1 &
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
for n in 1 2 3; do
adb shell am start -a android.intent.action.VIEW -d "stremio://raw.githubusercontent.com/3izt00-cmd/twss/$GITHUB_SHA/.github/test-addon/manifest.json" "$pkg" >/dev/null; sleep 14; shot addon; on addon
key $OK; sleep 8; shot addon-2
adb shell am force-stop "$pkg"; open_app; sleep 18; key $OK; sleep 12
adb shell am start -a android.intent.action.VIEW -d "nuvio://detail/movie/tt0458352" "$pkg" >/dev/null; sleep 12
words | tee w.txt; grep -q "unavailable" w.txt || break; done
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
cp font-src/lalezar_regular.ttf "Test Font-Regular.ttf"; adb push "Test Font-Regular.ttf" /sdcard/Download/ ; adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/Test%20Font-Regular.ttf" >/dev/null
adb shell am force-stop "$pkg"; open_app; sleep 18; tap "Me"; sleep 8; read W H < <(adb shell wm size | tail -1 | grep -oE "[0-9]+x[0-9]+" | tr x " "); adb shell input tap $((W*245/300)) $((H*572/650)); sleep 5; shot me
for n in 1 2 3 4 5; do words | grep -q 'Appearance' && break; adb shell input swipe 500 1500 500 700 300; sleep 2; done
tap "Appearance"; sleep 4; shot look
for n in 1 2 3 4 5 6 7 8; do words | grep -q 'text="Font"' && break; adb shell input swipe 500 1500 500 900 300; sleep 2; done
tap "Font"; sleep 3; shot sheet; tap "Add your own font"; sleep 5; shot picker
words | grep -q "Test Font" || { adb shell input tap 60 150; sleep 3; tap "Downloads"; sleep 3; shot picker-2; }
tap "Test Font-Regular.ttf"; sleep 5; shot brought
adb shell input keyevent 4; sleep 2; shot after
adb shell am force-stop "$pkg"; open_app; sleep 18; tap "Me"; sleep 8; shot reopened; read W H < <(adb shell wm size | tail -1 | grep -oE "[0-9]+x[0-9]+" | tr x " "); adb shell input tap $((W*245/300)) $((H*572/650)); sleep 5; shot reopened-2
grep -E "FATAL|AndroidRuntime" log.txt | head
kill $(jobs -p) 2>/dev/null || true; pkill -f "adb logcat" || true; pkill -f player-addon || true
