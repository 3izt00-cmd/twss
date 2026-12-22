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
meta=$(jq -nc --arg id "$store" '{main_module:"worker.js", compatibility_date:"2026-09-01", bindings:[{type:"kv_namespace", name:"SHARES", namespace_id:$id}]}')
r=$(call -X PUT --form-string "metadata=$meta" -F "worker.js=@$here/worker.js;type=application/javascript+module" "$api/accounts/$account/workers/scripts/twss-share"); need "$r" "uploading"
r=$(call -X POST -H 'Content-Type: application/json' -d '{"enabled":true}' "$api/accounts/$account/workers/scripts/twss-share/subdomain"); need "$r" "opening its address"
echo "https://twss-share.$name.workers.dev"
