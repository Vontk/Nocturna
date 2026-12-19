#!/bin/bash
set -eu
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/35.0.0:$PATH"
jarfile="$ANDROID_HOME/platforms/android-35/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
aapt2 compile --dir res -o "$out/res.zip"
aapt2 link -I "$jarfile" --manifest AndroidManifest.xml --java "$out" -o "$out/base.apk" "$out/res.zip"
javac --release 17 -classpath "$jarfile" -d "$out" *.java "$out"/ar/noche/notas/R.java
d8 --lib "$jarfile" --min-api 34 --output "$out" "$out"/ar/noche/notas/*.class
jar uf "$out/base.apk" -C "$out" classes.dex
zipalign -f 4 "$out/base.apk" "$out/app.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --out Nocturna.apk "$out/app.apk"
apksigner verify --verbose Nocturna.apk
