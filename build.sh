#!/bin/bash
set -eu
python3 tools/package.py fetch
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/35.0.0:$PATH"
jarfile="$ANDROID_HOME/platforms/android-35/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
aapt2 compile --dir res -o "$out/res.zip"
aapt2 link -A assets -0 bin -I "$jarfile" --manifest AndroidManifest.xml --java "$out" -o "$out/base.apk" "$out/res.zip"
javac --release 17 -classpath "$jarfile" -d "$out" *.java "$out"/ar/noche/notas/R.java
d8 --lib "$jarfile" --min-api 34 --output "$out" "$out"/ar/noche/notas/*.class
mkdir -p "$out/lib/arm64-v8a"
cp native/out/libnoche.so "$out/lib/arm64-v8a/"
python3 - "$out" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]+"/base.apk","a") as z:
    z.write(sys.argv[1]+"/classes.dex","classes.dex",compress_type=zipfile.ZIP_DEFLATED)
    path="lib/arm64-v8a/libnoche.so"
    z.write(sys.argv[1]+"/"+path,path,compress_type=zipfile.ZIP_STORED)
PY
zipalign -P 16 -f 4 "$out/base.apk" "$out/app.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --out Nocturna.apk "$out/app.apk"
apksigner verify --verbose Nocturna.apk
python3 tools/package.py pack
