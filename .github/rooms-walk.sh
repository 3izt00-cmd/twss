#!/usr/bin/env bash
# Joins a pretend friend's room (rooms-friend.mjs) by its code, plays, and sees that both stay together.
set -u
words() { timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -40 | tr '\n' ' '; echo; }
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
round() {
  adb shell am force-stop "$pkg"; adb emu network speed "$2" ; echo > addon.txt
  open_app; sleep 18; if [ "$KIND" = tv ]; then key $OK; else tap "Me"; fi; sleep 12
  adb shell am start -a android.intent.action.VIEW -d "nuvio://detail/movie/tt0458352" "$pkg" >/dev/null; sleep 12; shot "$1-page"; on "$1-page"
  if [ "$KIND" = tv ]; then key $OK; else tap "Resume" || tap "Play"; fi
  if [ "$1" = fast ]; then sleep 3; shot question; if [ "$KIND" = tv ]; then on question; key $OK; else tap "Automatic"; fi; fi
  sleep 0.6; pic "$1-1s"; sleep 1; pic "$1-2s"; sleep 4; pic "$1-6s"; sleep 6; pic "$1-12s"; sleep 8; shot "$1-20s"; sleep 12; pic "$1-32s"
  echo "PICKED $1 $(grep -aoE 'pick=[a-z0-9]+' addon.txt | sort | uniq -c | tr '\n' ' ')"
}
round fast 100000:100000
round slow 4000:4000
round crawl 1200:1200
adb emu network speed full
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head
kill $(jobs -p) 2>/dev/null || true; pkill -f "adb logcat" || true; pkill -f player-addon || true
