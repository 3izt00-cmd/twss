#!/usr/bin/env bash
set -u
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.45; done; }
U=19 D=20 R=22 OK=23
pkg=com.twss.app
into() { adb shell monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1; }
adb install -r apk/*.apk >/dev/null
into; sleep 16; key $D $D $D $OK; sleep 14; key $OK; sleep 4; key $D $OK; sleep 2; adb shell input text Me; sleep 1; key 66 $D $D $D $D $OK; sleep 25
adb shell cmd package compile -m speed -f $pkg
adb shell am force-stop $pkg; into; sleep 18; key $OK; sleep 25
adb shell "simpleperf record --app $pkg -e cpu-clock -f 2000 -g --duration 26 -o /data/local/tmp/perf.data" > rec.txt 2>&1 &
sleep 3
for i in 1 2; do key $D $D $D $R $R $R $R $D $R $R $D $D $D; key $U $U $U $U $U $U $U; done
wait; tail -3 rec.txt
adb pull /data/local/tmp/perf.data . >/dev/null
gunzip -k names/mapping.txt.gz
sp="$(ls -d "$ANDROID_HOME"/ndk/*/simpleperf | sort -V | tail -1)"; bin="$sp/bin/linux/x86_64/simpleperf"; echo "TOOL $bin"
tid="$(adb shell pidof $pkg | tr -d '\r')"
"$bin" report -i perf.data --proguard-mapping-file names/mapping.txt --sort comm --percent-limit 1 2>/dev/null | head -30 | sed 's/^/COMM /'
"$bin" report -i perf.data --proguard-mapping-file names/mapping.txt --tids "$tid" --children --sort symbol --percent-limit 0.7 2>/dev/null | head -260 | cut -c1-230 | sed 's/^/MAIN /'
"$bin" report -i perf.data --proguard-mapping-file names/mapping.txt --tids "$tid" --sort symbol --percent-limit 0.5 2>/dev/null | head -70 | cut -c1-200 | sed 's/^/SELF /'
