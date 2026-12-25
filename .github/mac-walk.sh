#!/usr/bin/env bash
# Opens the finished app on a Mac, clicks through the door and keeps pictures.
app="$1"; exe="$(ls "$app/Contents/MacOS/"* | head -1)"
shot() { screencapture -x s.png && sips -Z 1280 -s format jpeg -s formatOptions 70 s.png --out s.jpg >/dev/null; echo "PIC $1 $(base64 -i s.jpg | tr -d '\n')"; }
command -v cliclick >/dev/null || brew install cliclick >/dev/null 2>&1
"$exe" > app.log 2>&1 & pid=$!
sleep 30; shot start
osascript -e 'tell application "System Events" to get {position, size} of window 1 of (first process whose unix id is '$pid')' 2>&1
sleep 5; shot door
kill -0 $pid 2>/dev/null && echo "ALIVE yes" || echo "ALIVE no"
tail -40 app.log
