#!/usr/bin/env bash
# The search page with the remote alone: down from the box to the posters, up again, typing, and the same with searches remembered.
set -u
adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
U=19 D=20 L=21 R=22 OK=23 BACK=4
adb logcat -c; (adb logcat -v time > log.txt 2>&1 &)
pic() { adb exec-out screencap -p > s.png; convert s.png -resize 640x -quality 55 s.jpg; echo "PIC $1 $(base64 -w0 s.jpg)"; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.8; done; }
# What the remote is on: its place, and the words inside that place.
on() {
  timeout 15 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > u.xml
  python3 - "$1" <<'P'
import re,sys
t=open('u.xml',encoding='utf8',errors='replace').read(); n=re.findall(r'<node [^>]*>',t)
b=lambda s:tuple(map(int,re.findall(r'-?\d+',re.search(r'bounds="([^"]*)"',s)[1])))
f=[s for s in n if 'focused="true"' in s]
if not f: print('ON',sys.argv[1],'NOTHING')
for s in f[-1:]:
    x=b(s); w=[v for m in n for v in re.findall(r'(?:text|content-desc)="([^"]+)"',m) if (lambda y:y[0]>=x[0]-2 and y[1]>=x[1]-2 and y[2]<=x[2]+2 and y[3]<=x[3]+2)(b(m))]
    print('ON',sys.argv[1],x,' | '.join(w)[:120])
P
}
step() { local n=$1 k=$2 c=$3; for i in $(seq "$c"); do key "$k"; on "$n$i"; pic "$n$i"; done; }
adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; sleep 18
key $D $D $D $OK; sleep 14; key $OK; sleep 5; key $D $OK; sleep 2; adb shell input text Me; sleep 1; key 66; sleep 2; key $D $D $D $D $OK; sleep 8; key $OK; sleep 16; on home; pic home
key $U $U $U $U; key $L $L $L $L $R $R $R $R; on menu-end
for i in 1 2 3 4 5; do on "menu$i"; grep 'focused="true"' u.xml >/dev/null; key $L; done; key $R; on menu-search; key $OK; sleep 12; on search; pic search; key $U
step a-down $D 8; step a-up $U 10
key $D; on box; key $OK; sleep 2; pic box-ok; adb shell input text Batman; sleep 1; key 66; sleep 10; on typed; pic typed
step b-down $D 3; key $U $U $U; on b-up; pic b-up; key $R; on clear; key $L $L; on clear2; pic clear2
# A new start, with a search remembered.
adb shell am force-stop "$pkg"; adb shell monkey -p "$pkg" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null; sleep 18; key $OK; sleep 14
key $U $U $U $U $L $L $L $L $R $OK; sleep 10; on again; pic again; key $U
step c-down $D 10; step c-up $U 11
key $D; on c-box; key $OK; sleep 2; adb shell input text Heat; sleep 1; key 66; sleep 8; on c-typed; pic c-typed; key $D $OK; sleep 12; pic c-film; key $BACK; sleep 4; on c-back; pic c-back
key $U $U $U $U; key $R $OK; sleep 6; on library; pic library; key $U $U $U; key $L $L $L $OK; sleep 5; on home-tab; pic home-tab
# A remembered search pressed, and one taken away.
key $U $U $U; key $L $L $L $L $R $OK; sleep 5; on r-box; pic r-box; key $OK; sleep 2; for i in 1 2 3 4 5 6; do adb shell input keyevent 67; done; key 4; sleep 2; on r-empty; pic r-empty; key $D; on r-recent; pic r-recent; key $OK; sleep 8; on r-pressed; pic r-pressed; key $D; on r-results
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head -20
pkill -f "adb logcat" || true
