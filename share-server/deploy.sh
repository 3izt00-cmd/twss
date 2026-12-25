#!/usr/bin/env bash
# Puts worker.js on the owner's Cloudflare account and prints where it answers.
set -euo pipefail
api=https://api.cloudflare.com/client/v4
call() { curl -sS -H "Authorization: Bearer $CLOUDFLARE_API_TOKEN" "$@"; }
need() { jq -e '.success' >/dev/null <<<"$1" || { echo "::warning::share server: $2: $(jq -c '[.errors[]? | {code, message}]' <<<"$1")" >&2; exit 1; }; }

r=$(call "$api/accounts"); need "$r" "reading the account"
account=$(jq -r '.result[0].id' <<<"$r"); echo "::add-mask::$account" >&2

r=$(call "$api/accounts/$account/workers/subdomain"); need "$r" "no workers.dev name yet, open Workers & Pages once"
name=$(jq -r '.result.subdomain' <<<"$r")

r=$(call "$api/accounts/$account/storage/kv/namespaces?per_page=100"); need "$r" "listing storage"
store=$(jq -r '[.result[] | select(.title == "twss-shares")][0].id // empty' <<<"$r")
if [ -z "$store" ]; then
  r=$(call -X POST -H 'Content-Type: application/json' -d '{"title":"twss-shares"}' "$api/accounts/$account/storage/kv/namespaces"); need "$r" "making storage"
  store=$(jq -r '.result.id' <<<"$r")
fi

here=$(cd "$(dirname "$0")" && pwd)
# Accounts live in the Vault class and the addon's lists in Shelf. Cloudflare wants to be told of new
# classes exactly once.
r=$(call "$api/accounts/$account/workers/scripts"); need "$r" "listing servers"
tag=$(jq -r '[.result[] | select(.id == "twss-share")][0].migration_tag // empty' <<<"$r")
meta=$(jq -nc --arg id "$store" --arg tag "$tag" --arg tmdb "${TMDB_API_KEY:-}" --arg mdb "${MDBLIST_API_KEY:-}" --arg omdb "${OMDB_API_KEY:-}" '{main_module:"worker.js", compatibility_date:"2026-09-01", keep_bindings:["secret_text"],
  bindings:([{type:"kv_namespace", name:"SHARES", namespace_id:$id},
    {type:"durable_object_namespace", name:"VAULT", class_name:"Vault"}, {type:"durable_object_namespace", name:"SHELF", class_name:"Shelf"}]
    + (if $tmdb == "" then [] else [{type:"secret_text", name:"TMDB_KEY", text:$tmdb}] end)
    + (if $mdb == "" then [] else [{type:"secret_text", name:"MDBLIST_KEY", text:$mdb}] end)
    + (if $omdb == "" then [] else [{type:"secret_text", name:"OMDB_KEY", text:$omdb}] end))}
  + (if $tag == "" then {migrations:{new_tag:"v1", new_sqlite_classes:["Vault", "Shelf"]}} else {} end)')
put() { call -X PUT --form-string "metadata=$1" -F "worker.js=@$here/worker.js;type=application/javascript+module" -F "shelves.js=@$here/shelves.js;type=application/javascript+module" -F "covers.js=@$here/covers.js;type=application/javascript+module" -F "events.js=@$here/events.js;type=application/javascript+module" -F "flags.js=@$here/flags.js;type=application/javascript+module" -F "scenes.js=@$here/scenes.js;type=application/javascript+module" -F "party.js=@$here/party.js;type=application/javascript+module" "$api/accounts/$account/workers/scripts/twss-share"; }
r=$(put "$meta")
if ! jq -e '.success' >/dev/null <<<"$r"; then
  # Codes and friends must keep working even when accounts cannot be set up.
  echo "::warning::share server: accounts are off: $(jq -c '[.errors[]? | {code, message}]' <<<"$r")" >&2
  if [ -z "$tag" ]; then r=$(put "$(jq -c 'del(.migrations) | .bindings |= map(select(.name != "VAULT" and .name != "SHELF"))' <<<"$meta")"); fi
fi
need "$r" "uploading"
r=$(call -X POST -H 'Content-Type: application/json' -d '{"enabled":true}' "$api/accounts/$account/workers/scripts/twss-share/subdomain"); need "$r" "opening its address"
echo "https://twss-share.$name.workers.dev"
