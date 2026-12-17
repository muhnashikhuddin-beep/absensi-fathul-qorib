#!/usr/bin/env bash
set -euo pipefail
tools="$ANDROID_HOME/build-tools/35.0.0"
android="$ANDROID_HOME/platforms/android-34/android.jar"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{classes,src,dex} out
"$tools/aapt2" compile --dir res -o "$work/res.zip"
"$tools/aapt2" link -A assets -I "$android" --java "$work/src" --manifest AndroidManifest.xml -o "$work/base.apk" "$work/res.zip"
javac -encoding UTF-8 --release 8 -classpath "$android" -d "$work/classes" MainActivity.java AdminActivity.java $(find "$work/src" -name R.java)
jar cf "$work/code.jar" -C "$work/classes" .
"$tools/d8" --min-api 23 --lib "$android" --output "$work/dex" "$work/code.jar"
zip -q -j "$work/base.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
if [[ -n "${FQ_KEYSTORE:-}" ]]; then
  printf '%s' "$FQ_KEYSTORE" | base64 -d > "$work/fq.p12"
  : "${FQ_ALIAS:?}" "${FQ_PASSWORD:?}"
  type=Signed
else
  echo "::warning::APK uji memakai kunci sementara yang berbeda pada setiap build."
  export FQ_PASSWORD=$(openssl rand -hex 24)
  FQ_ALIAS=test
  keytool -genkeypair -keystore "$work/fq.p12" -storetype PKCS12 -storepass:env FQ_PASSWORD -alias test -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Absensi FQ Test"
  type=Uji
fi
apk="out/Absensi-FQ-2.0.1-$type.apk"
"$tools/apksigner" sign --ks "$work/fq.p12" --ks-key-alias "$FQ_ALIAS" --ks-pass env:FQ_PASSWORD --key-pass env:FQ_PASSWORD --out "$apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose "$apk"
"$tools/zipalign" -c 4 "$apk"
