#!/usr/bin/env bash
app="$1"; id=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "$app/Info.plist")
sim=$(xcrun simctl list devices available -j | python3 -c 'import json,sys
d=json.load(sys.stdin)["devices"]
print([x["udid"] for k in sorted(d) if "iOS" in k for x in d[k] if x["name"].startswith("iPhone")][-1])')
xcrun simctl boot "$sim"; xcrun simctl bootstatus "$sim" -b >/dev/null
xcrun simctl install "$sim" "$app"
put() { xcrun simctl spawn "$sim" defaults write "$id" "$1" -string "$2"; }
put anonymous_user_id check-person
put selected_app_language ar
put profile_payload '{"userId":"check-person","activeProfileIndex":1,"hasEverSelectedProfile":true,"rememberLastProfileEnabled":true,"profiles":[{"user_id":"check-person","profile_index":1,"name":"Me"}]}'
put device_share_giving '{"ownerKey":"00000000000000000000000000000000000000000000000000000000c0ffee00","given":[]}'
closed=0
for n in 1 2 3 4; do
  xcrun simctl launch --console-pty "$sim" "$id" > "run$n.txt" 2>&1 &
  sleep 30
  if xcrun simctl spawn "$sim" launchctl list | grep -q "$id"; then
    echo "RUN $n stayed open"
  else
    closed=$((closed+1)); echo "RUN $n CLOSED ITSELF"
    grep -nE -A45 "Uncaught|Exception|fatal|Fatal" "run$n.txt" | sed -E 's#https?://[^ "]+#(address)#g' | cut -c1-240 | head -70
  fi
  if [ $n -le 2 ] || [ $n = 4 ]; then
    xcrun simctl io "$sim" screenshot "s$n.png" >/dev/null 2>&1; sips -Z 640 -s format jpeg -s formatOptions 45 "s$n.png" --out "s$n.jpg" >/dev/null 2>&1
    echo "PIC run$n $(base64 -i "s$n.jpg" | tr -d '\n')"
  fi
  xcrun simctl terminate "$sim" "$id" >/dev/null 2>&1; sleep 3
done
echo "CLOSED $closed of 4"
