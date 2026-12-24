#!/usr/bin/env bash
# Plays a test clip as a film whose first scene is early, and presses the skip button when it comes.
# KIND is tv (the remote alone) or phone (a finger).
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
open_app; sleep 18; if [ "$KIND" = tv ]; then key $OK; else tap "Me"; fi; sleep 14; shot home
adb shell am start -a android.intent.action.VIEW -d "nuvio://movie/tt0458352" "$pkg" >/dev/null; sleep 14; shot film
if [ "$KIND" = tv ]; then on film; key $OK; else tap "Play"; fi; sleep 9; shot sources; [ "$KIND" = tv ] && on sources
# The remote starts on Play and then on the best source, so OK twice plays; the touch is only for when it does not.
if [ "$KIND" = tv ]; then key $OK; for w in $(seq 16); do grep -q 'GET /clip' addon.txt && break; sleep 0.5; done; grep -q 'GET /clip' addon.txt && echo "OKPLAYS" || { pic source-no; adb shell input tap 1100 430; }; else grep -q 'GET /clip' addon.txt || tap "Test 720p"; fi
for i in $(seq 60); do grep -q 'GET /clip' addon.txt && break; sleep 0.5; done
sleep 1; t0=$(cat t0 2>/dev/null || date +%s); echo "STARTED $(($(date +%s)-t0)) ago"; at() { local w=$(($t0+$1-$(date +%s))); [ $w -gt 0 ] && sleep $w; }
# While a film plays the screen's words cannot be read, so the phone presses where the buttons are.
# The controls hide by themselves after a few seconds, so the press comes before any picture.
show() { sleep 4; adb shell input tap 1200 300; sleep 0.7; }
at 10; pic play-10; at 50; pic play-50; at 56; pic play-56
if [ "$KIND" = tv ]; then adb shell input keyevent $OK; else show; adb shell input tap 424 690; fi
sleep 1; pic pressed-1; sleep 3; pic pressed-2; sleep 6; pic pressed-3
# A scene nobody timed: skip it by hand, let it settle, go back, and it has to be known.
if [ "$KIND" = tv ]; then key $OK $D $D $D; pic mark-focus; key 21 21 21 21; key $R $R $R; pic mark-0; key $OK
else show; adb shell input tap 1005 1003; fi
sleep 2; pic mark-2; for i in 1 2 3 4 5 6 7 8; do sleep 1; pic "mark-wait-$i"; done; sleep 4
if [ "$KIND" = tv ]; then key 4; key 21 21 21 21; else show; for i in 1 2 3 4; do adb shell input tap 857 534; sleep 1; done; fi
sleep 1; pic mark-back; sleep 3; pic mark-back-2; adb shell run-as "$pkg" true 2>/dev/null; adb shell cat /data/data/$pkg/shared_prefs/nuvio_social.xml | grep -oE 'scenes.{0,60}' | head -3
if [ "$KIND" = tv ]; then # The film page in Arabic, and a film with a wide name.
adb shell cmd locale set-app-locales "$pkg" --user 0 --locales ar; adb shell am force-stop "$pkg"; open_app; sleep 16; key $OK; sleep 10
for id in tt0816692 tt0903747; do ty=movie; [ $id = tt0903747 ] && ty=series; adb shell am start -a android.intent.action.VIEW -d "nuvio://$ty/$id" "$pkg" >/dev/null; sleep 12; pic "ar-$id"; on "ar-$id"; done; key $D $D; sleep 2; pic ar-down; key 4 4; sleep 3; pic ar-back
# A clip of the page being opened and used, and full pictures of it.
mkdir -p clip; adb shell screenrecord --time-limit 50 --bit-rate 12000000 /sdcard/page.mp4 & rec=$!; sleep 3
page() { adb shell am start -a android.intent.action.VIEW -d "nuvio://$1" "$pkg" >/dev/null; sleep 9; adb exec-out screencap -p > "clip/$2.png"; }
page movie/tt0816692 interstellar; key $OK; sleep 4; adb exec-out screencap -p > clip/sources.png; key 4; sleep 2; key $D; sleep 1; key 19; sleep 1; key 4; sleep 2
page movie/tt0099685 goodfellas; key 4; sleep 2; page series/tt0903747 breaking-bad; wait $rec; sleep 2
adb pull /sdcard/page.mp4 clip/page.mp4; ls -la clip; fi
cat addon.txt | tail -12
grep -E "FATAL|AndroidRuntime|ANR in|AdultScenes" log.txt | head -30
kill $(jobs -p) 2>/dev/null || true; pkill -f "adb logcat" || true; pkill -f player-addon || true
