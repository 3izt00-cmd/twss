#!/usr/bin/env bash
# Writes the owner's signing key to $1 and its password to $2, and says only whether they fit.
# Copying from a phone can add spaces or line breaks, so those are left out.
set -uo pipefail
OWNER_KEY=97baffce1d32222a839c0f338ae953d619a811906e6a2a0f2dd1f75251c76ce1
size() { printf '%s' "$1" | tr -cd 'A-Za-z0-9+/=' | wc -c; }
# The two were pasted into each other's place.
if [ "$(size "$KEYSTORE_BASE64")" -lt 1000 ] && [ "$(size "$KEYSTORE_PASSWORD")" -gt 1000 ]; then
  swap="$KEYSTORE_BASE64"; KEYSTORE_BASE64="$KEYSTORE_PASSWORD"; KEYSTORE_PASSWORD="$swap"
  echo "::notice::signing key: the two were in each other's place"
fi
[ "$(printf '%s' "$KEYSTORE_BASE64" | tr -cd 'A-Za-z0-9+/=' | wc -c)" -gt 1000 ] || { echo "::error::signing key: what was pasted is too short to be the key (password box: $([ "$(size "$KEYSTORE_PASSWORD")" = 48 ] && echo right length || echo wrong length))"; exit 1; }
printf '%s' "$KEYSTORE_BASE64" | tr -cd 'A-Za-z0-9+/=' | base64 --decode > "$1" 2>/dev/null || { echo "::error::signing key: the pasted text is not whole"; exit 1; }
printf '%s' "$KEYSTORE_PASSWORD" | tr -d '[:space:]' > "$2"
print="$(keytool -list -v -keystore "$1" -storepass:file "$2" 2>/dev/null | sed -n 's/.*SHA256: //p' | head -1 | tr -d ':' | tr 'A-F' 'a-f')"
[ "$print" = "$OWNER_KEY" ] || { echo "::error::signing key: the key and its password do not open together"; exit 1; }
echo "::notice::signing key: the owner's own"
