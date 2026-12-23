#!/usr/bin/env bash
# Writes the owner's signing keystore to $1 and a password made up for this run to $2.
# The secret is one line of 64 letters and numbers, short enough to copy on a phone; the
# certificate beside this file is public and has to stay the same for updates to install.
set -uo pipefail
umask 077
cert="$(dirname "$0")/signing-cert.pem"
key="$(printf '%s' "$KEYSTORE_BASE64" | grep -oE '[0-9a-f]{64}' | head -1)"
[ -n "$key" ] || { echo "::error::signing key: the line of 64 letters and numbers is not there"; exit 1; }
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
# An EC private key (RFC 5915) for prime256v1 is this fixed frame around the number.
printf '30310201010420%sa00a06082a8648ce3d030107' "$key" | python3 -c "import sys;sys.stdout.buffer.write(bytes.fromhex(sys.stdin.read()))" > "$work/key.der"
openssl ec -inform DER -in "$work/key.der" -out "$work/key.pem" 2>/dev/null || { echo "::error::signing key: cannot be read"; exit 1; }
[ "$(openssl pkey -in "$work/key.pem" -pubout 2>/dev/null)" = "$(openssl x509 -in "$cert" -noout -pubkey)" ] || { echo "::error::signing key: this is not the app's key"; exit 1; }
openssl rand -hex 24 | tr -d '\n' > "$2"
openssl pkcs12 -export -name twss -inkey "$work/key.pem" -in "$cert" -out "$1" -passout "file:$2" || exit 1
echo "::notice::signing key: the owner's own"
