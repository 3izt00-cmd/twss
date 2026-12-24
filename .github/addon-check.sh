#!/usr/bin/env bash
# Asks the app's own addon for every list it promises and says how many titles came back.
set -uo pipefail
base="$1/addon/ar"
count() { curl -s --max-time 40 "$base/catalog/$1.json" | jq -r '(.metas | length) // 0' 2>/dev/null || echo 0; }
sleep 5
line="lists:"
for it in movie/imdb movie/letterboxd movie/trending series/imdb series/trending; do line="$line $it=$(count "$it")"; done
echo "::notice::$line"
for group in platforms directors actors; do
  line="$group:"
  while IFS=$'\t' read -r type name; do
    [ -z "$name" ] && continue
    n="$(count "$type/$group/genre=$(jq -rn --arg n "$name" '$n|@uri')")"
    line="$line $name($type)=$n;"
  done < <(curl -s "$base/collections.json" | jq -r --arg g "twss-$group" '.[] | select(.id == $g) | .folders[].sources[] | [.type, .genre] | @tsv')
  echo "::notice::$line"
done
line="pictures:"
for it in cover/logo/{0..9}.svg face/directors/{0..19} face/actors/{0..19}; do
  line="$line $it=$(curl -s -o /dev/null -w '%{http_code}' "$base/$it")"
done
echo "::notice::$line"
echo "::notice::film page: $(curl -s "$base/meta/movie/tt0816692.json" | jq -c '.meta | {name, runtime, cast: (.cast|length), story: (.description // "" | length)}')"
echo "::notice::series page: $(curl -s "$base/meta/series/tt0903747.json" | jq -c '.meta | {name, releaseInfo, videos: (.videos|length)}')"

for id in 525 6193 5064 578 138; do echo "::notice::awards $id: $(curl -s "$base/awards/$id.json" | jq -c '[.groups[]? | {(.title): [.won[:6][] | "\(.name) / \(.work) / \(.year)"]}]' | cut -c1-2500)"; done
echo "::notice::scenes: $(curl -s "$base/scenes/tt0068646.json")"

# An account from its making to its end, under a name nobody uses.
name="check_$RANDOM$RANDOM"; key="$(openssl rand -hex 32)"; parcel="$(openssl rand -base64 60 | tr -d '\n')"
vault() { curl -s -o /tmp/vault -w '%{http_code}' -H "X-Name: $name" -H "X-Key: $key" "$@"; }
echo "::notice::account: make=$(vault -X POST --data "$parcel" "$1/vault") open=$(vault "$1/vault") same=$([ "$(jq -r .parcel /tmp/vault)" = "$parcel" ] && echo yes || echo no) save=$(vault -X PUT -H 'X-Version: 1' --data "$parcel" "$1/vault") wrong=$(curl -s -o /dev/null -w '%{http_code}' -H "X-Name: $name" -H "X-Key: $(openssl rand -hex 32)" "$1/vault") delete=$(vault -X DELETE "$1/vault")"
