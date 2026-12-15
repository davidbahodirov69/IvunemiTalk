#!/usr/bin/env bash
# Isolated signing job. Inputs are a zipaligned unsigned APK and UTF-8 release notes.
set -euo pipefail
umask 077
apk="$1"
notes="$2"
: "${PASS:?}" "${KEYSTORE:?}" "${PIN:?}" "${PREVIOUS:?}"
[[ "$PIN" =~ ^[0-9a-f]{64}$ && "$PREVIOUS" =~ ^[0-9]{1,10}$ ]]
tools="$ANDROID_HOME/build-tools/36.0.0"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
printf %s "$KEYSTORE" | base64 -d > "$tmp/owner.p12"
unset KEYSTORE
actual=$(keytool -exportcert -keystore "$tmp/owner.p12" -storepass:env PASS -alias dgram | sha256sum | cut -d' ' -f1)
test "$actual" = "$PIN"
"$tools/aapt" dump badging "$apk" > "$tmp/manifest"
grep -Fq "package: name='uz.davidbahodirov.dgram'" "$tmp/manifest"
grep -Eq "^native-code: 'arm64-v8a'[[:space:]]*$" "$tmp/manifest"
if grep -q '^application-debuggable' "$tmp/manifest"; then exit 1; fi
"$tools/zipalign" -c -P 16 4 "$apk"
code=$(sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p" "$tmp/manifest")
version=$(sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p" "$tmp/manifest")
[[ "$code" =~ ^[1-9][0-9]{0,9}$ && "$version" =~ ^[A-Za-z0-9._-]{1,60}$ ]]
(( code > PREVIOUS && code <= 2100000000 ))
mkdir distribution
file="distribution/$code.apk"
"$tools/apksigner" sign --ks "$tmp/owner.p12" --ks-type PKCS12 --ks-key-alias dgram \
   --ks-pass env:PASS --key-pass env:PASS --v4-signing-enabled false --out "$file" "$apk"
"$tools/apksigner" verify --verbose --print-certs "$file" > "$tmp/verify"
grep -Fxq "Signer #1 certificate SHA-256 digest: $PIN" "$tmp/verify"
size=$(stat -c%s "$file")
(( size > 0 && size <= 536870912 ))
hash=$(sha256sum "$file" | cut -d' ' -f1)
jq -en --arg version "$version" --argjson code "$code" --argjson bytes "$size" \
  --arg sha "$hash" --rawfile notes "$notes" \
  'select(($notes|length)>0 and ($notes|utf8bytelength)<=6000) |
  {package:"uz.davidbahodirov.dgram",version:$version,versionCode:$code,bytes:$bytes,sha256:$sha,notes:$notes}' > "$tmp/payload"
openssl pkcs12 -in "$tmp/owner.p12" -passin env:PASS -nocerts -nodes |
  openssl dgst -sha256 -sign /dev/stdin -out "$tmp/signature" "$tmp/payload"
openssl pkcs12 -in "$tmp/owner.p12" -passin env:PASS -clcerts -nokeys |
  openssl x509 -pubkey -noout > "$tmp/pub"
openssl dgst -sha256 -verify "$tmp/pub" -signature "$tmp/signature" "$tmp/payload"
jq -n --arg p "$(base64 -w0 "$tmp/payload")" --arg s "$(base64 -w0 "$tmp/signature")" \
  '{payload:$p,signature:$s}' > distribution/latest.json
( cd distribution && sha256sum "$code.apk" > SHA256SUMS )
