#!/usr/bin/env bash
# Tries the friends' page and the chat on a phone emulator against a server of its own on this machine:
# the emulator is told that the app's server lives here, so nothing is written on the real one.
set -u
mkdir -p shots
words() { timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -oE '(text|content-desc)="[^"]+"' | head -45 | tr '\n' ' '; echo; }
shot() { adb exec-out screencap -p > "shots/$1.png"; convert "shots/$1.png" -resize 540x -quality 80 "shots/$1.jpg"; rm "shots/$1.png"; echo "WORDS $1 $(words)"; }
tap() { local b; for i in 1 2 3; do timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\"" | tail -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '); set -- "$1" $b; [ $# -ge 5 ] && { adb shell input tap $((($2+$4)/2)) $((($3+$5)/2)); return; }; sleep 2; done; echo "NOTAP $1"; }
type() { adb shell input text "$1"; sleep 1; }
back() { adb shell input keyevent 4; sleep 2; }

host="$(for d in $(unzip -Z1 apk/*.apk 'classes*.dex'); do unzip -p apk/*.apk "$d" | strings; done | grep -oE 'twss-share\.[a-z0-9-]+\.workers\.dev' | sort -u | head -1)"
[ -n "$host" ] || { echo "NO SERVER ADDRESS IN THE APP"; exit 1; }
mkdir -p here && cp share-server/*.js here/ && cd here
openssl req -x509 -newkey rsa:2048 -nodes -days 5 -keyout ca.key -out ca.crt -subj "/CN=TWSS walk" 2>/dev/null
openssl req -newkey rsa:2048 -nodes -keyout s.key -out s.csr -subj "/CN=$host" 2>/dev/null
openssl x509 -req -in s.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 5 -out s.crt -extfile <(echo "subjectAltName=DNS:$host") 2>/dev/null
npm init -y >/dev/null; npm i miniflare@4 >/dev/null 2>&1
cat > serve.mjs <<'JS'
import { readFileSync } from "node:fs";
import { Miniflare } from "miniflare";
const mf = new Miniflare({
  host: "0.0.0.0", port: 443, httpsKey: readFileSync("s.key", "utf8"), httpsCert: readFileSync("s.crt", "utf8"),
  modules: true, scriptPath: "worker.js", modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
  compatibilityDate: "2025-09-01", kvNamespaces: ["SHARES"],
  durableObjects: { VAULT: { className: "Vault", useSQLite: true }, SHELF: { className: "Shelf", useSQLite: true } },
});
await mf.ready;
console.log("SERVER READY");
JS
(sudo "$(command -v node)" serve.mjs > serve.txt 2>&1 &); cd ..
sara() { curl -sk --resolve "$host:443:127.0.0.1" -X "$1" -H "X-Name: sara" -H "X-Key: $(printf 'b%.0s' {1..64})" ${3:+-d "$3"} "https://$host/social$2"; echo; }
for i in $(seq 30); do sleep 1; grep -q READY here/serve.txt && break; done; cat here/serve.txt
sara POST /enter

adb root; sleep 4; adb wait-for-device; adb shell setenforce 0
hash="$(openssl x509 -subject_hash_old -noout -in here/ca.crt)"
adb push here/ca.crt "/data/local/tmp/$hash.0"
adb shell "mkdir -p /data/local/tmp/ca && cp /system/etc/security/cacerts/* /data/local/tmp/ca/ && cp /data/local/tmp/$hash.0 /data/local/tmp/ca/ && mount -t tmpfs tmpfs /system/etc/security/cacerts && cp /data/local/tmp/ca/* /system/etc/security/cacerts/ && chmod 755 /system/etc/security/cacerts && chmod 644 /system/etc/security/cacerts/*"
adb shell "printf '127.0.0.1 localhost\n10.0.2.2 $host\n' > /data/local/tmp/hosts && chmod 644 /data/local/tmp/hosts && mount -o bind /data/local/tmp/hosts /system/etc/hosts"
adb shell ping -c1 "$host" | head -1

adb install -r apk/*.apk
pkg="$(adb shell pm list packages | tr -d '\r' | sed 's/package://' | grep -m1 -E "$APP")"; echo "APP $pkg"
adb logcat -c; (adb logcat -v time > log.txt 2>&1 &)
adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 18
tap "Without an account"; sleep 12
tap "Add Profile"; sleep 4; tap "Profile name"; sleep 2; type Me; adb shell input keyevent 111; sleep 2; tap "Create Profile"; sleep 36
adb shell input swipe 640 2070 640 2070 140; sleep 5; shot 1-library
tap "Friends"; sleep 4; shot 2-enter
tap "Your name (letters and numbers)"; sleep 1; type ahmed
tap "Password (8 or more)"; sleep 1; type walkwalk1; shot 3-typed
tap "Enter"; sleep 12; shot 4-entered
sara POST /friends/ahmed
tap "Your friend's name"; sleep 1; type sara; tap "Add"; sleep 6; shot 5-friends
sara POST /chat/ahmed '{"text":"Did you watch the new episode?"}'
sara POST /chat/ahmed '{"text":"شفت الحلقة الجديدة؟"}'
back; shot 6-after-back; sleep 62; shot 7-told
timeout 40 adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
adb shell cat /sdcard/u.xml | grep -q 'text="Message"\|content-desc="Message"' || { tap "Friends"; sleep 4; }
shot 8-unread
tap "Message"; sleep 7; shot 9-chat
tap "Write a message"; sleep 2; type "Not%syet"; shot 10-writing; tap "Send"; sleep 4; shot 11-sent
echo "SARA SEES $(sara GET /chat/ahmed)"
sara POST /chat/ahmed '{"text":"Watch it tonight"}'; sleep 7; shot 12-came-in
tap "Not yet"; sleep 2; shot 13-picked; tap "Delete"; sleep 4; shot 14-deleted
echo "SARA SEES $(sara GET /chat/ahmed)"
tap "Back"; sleep 3; tap "Back"; sleep 3; shot 15-friend
grep -E "FATAL|AndroidRuntime|ANR in" log.txt | head -40
adb shell dumpsys package "$pkg" | grep -m1 versionName
pkill -f "adb logcat" || true
