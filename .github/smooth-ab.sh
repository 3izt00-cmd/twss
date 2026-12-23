#!/usr/bin/env bash
# The same walk over the home page with two builds on the same emulator, turn about. Counts only the
# time the app itself spends on a frame: the emulator has no graphics chip, so drawing says nothing.
set -u
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.45; done; }
U=19 D=20 L=21 R=22 OK=23
pkg=com.twss.app
into() { adb shell monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; }
frames() { adb shell dumpsys gfxinfo $pkg framestats | tr -d '\r' | python3 .github/smooth-ab.py "$1"; }
for round in 1 2; do for build in before after; do
  adb uninstall $pkg >/dev/null 2>&1; adb install -r $build/*.apk >/dev/null
  into; sleep 16; key $D $D $D $OK; sleep 14; key $OK; sleep 4; key $D $OK; sleep 2; adb shell input text Me; sleep 1; key 66 $D $D $D $D $OK; sleep 25
  adb shell am force-stop $pkg; into; sleep 18; key $OK; sleep 25
  for pass in 1 2 3; do
    adb shell dumpsys gfxinfo $pkg reset >/dev/null
    key $D $D $D $R $R $R $R $D $R $R $D $D $D; sleep 1; frames "$build round$round down$pass"
    adb shell dumpsys gfxinfo $pkg reset >/dev/null
    key $U $U $U $U $U $U $U; sleep 1; frames "$build round$round up$pass"
  done
done; done
