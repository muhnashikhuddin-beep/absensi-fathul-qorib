#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${KEYSTORE_B64:?KEYSTORE_B64 belum diatur}" "${KEYSTORE_PASSWORD:?KEYSTORE_PASSWORD belum diatur}"
alias_name=absensi-fq
export KEY_PASSWORD="$KEYSTORE_PASSWORD"
expected=90748947c61b58be9259e540be222cb89c9dfffd0c2114c215e3cb0f49de20c9
tools="$ANDROID_HOME/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-34/android.jar"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{classes,src,dex,assets} out
cp assets/admin.html assets/index.html "$work/assets/"
"$tools/aapt2" compile --dir res -o "$work/res.zip"
"$tools/aapt2" link -A "$work/assets" -I "$android" --java "$work/src" --manifest AndroidManifest.xml -o "$work/base.apk" "$work/res.zip"
javac -encoding UTF-8 --release 8 -classpath "$android" -d "$work/classes" MainActivity.java AdminActivity.java $(find "$work/src" -name R.java)
jar cf "$work/code.jar" -C "$work/classes" .
"$tools/d8" --min-api 23 --lib "$android" --output "$work/dex" "$work/code.jar"
zip -q -j "$work/base.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
printf '%s' "$KEYSTORE_B64" | tr -d '[:space:]' | base64 --decode > "$work/fq.p12"
unset KEYSTORE_B64
keytool -exportcert -keystore "$work/fq.p12" -storetype PKCS12 -alias "$alias_name" -storepass:env KEYSTORE_PASSWORD -file "$work/cert.der"
actual=$(sha256sum "$work/cert.der" | cut -d ' ' -f 1)
[[ "$actual" == "$expected" ]] || { echo "::error::Sertifikat berbeda dari kunci rilis Absensi FQ"; exit 1; }
apk="out/Absensi-FQ-v2.3.6-Supabase.apk"
"$tools/apksigner" sign --ks "$work/fq.p12" --ks-type PKCS12 --ks-key-alias "$alias_name" --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD --out "$work/signed.apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$work/signed.apk" | tee "$work/verify.txt"
grep -Fxiq "Signer #1 certificate SHA-256 digest: $expected" "$work/verify.txt"
"$tools/zipalign" -c 4 "$work/signed.apk"
mv "$work/signed.apk" "$apk"

