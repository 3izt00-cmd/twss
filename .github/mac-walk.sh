#!/usr/bin/env bash
# Opens the finished app on a Mac, films the opening, then plays a small film of its own in the app's player.
app="$1"; exe="$(ls "$app/Contents/MacOS/"* | head -1)"
shot() { screencapture -x s.png && sips -Z 1280 -s format jpeg -s formatOptions 70 s.png --out s.jpg >/dev/null; echo "PIC $1 $(base64 -i s.jpg | tr -d '\n')"; }
"$exe" > app.log 2>&1 & pid=$!
for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14; do sleep 0.7; screencapture -x -t jpg o$i.jpg; done
sleep 15; shot door
for i in $(seq 14); do sips -Z 480 o$i.jpg >/dev/null; echo "PIC open$i $(base64 -i o$i.jpg | tr -d '\n')"; done
kill -0 $pid 2>/dev/null && echo "ALIVE yes" || echo "ALIVE no"; kill $pid; sleep 3
brew install ffmpeg > /dev/null 2>&1; mkdir -p film; ffmpeg -v error -y -f lavfi -i testsrc2=size=1280x720:rate=30 -f lavfi -i sine=440 -t 60 -c:v libx264 -pix_fmt yuv420p -c:a aac film/t.mkv; ls -la film
(cd film && python3 -m http.server 7011 > ../film.txt 2>&1 &) ; sleep 2
JAVA_TOOL_OPTIONS="-Dnuvio.desktop.smokePlayerUrl=http://127.0.0.1:7011/t.mkv" "$exe" > play.log 2>&1 & pid=$!
sleep 14; shot play-1; sleep 5; shot play-2
kill -0 $pid 2>/dev/null && echo "PLAYING yes" || echo "PLAYING no"; kill $pid; cat film.txt | head -5; echo "--- app"; tail -25 app.log | cut -c1-220; echo "--- play"; tail -40 play.log | cut -c1-240
