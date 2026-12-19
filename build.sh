#!/bin/bash
set -eu
test -f assets/tiny.bin || curl -fLsS https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny-q5_1.bin -o assets/tiny.bin
echo "818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7  assets/tiny.bin" | sha256sum -c
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/35.0.0:$PATH"
jarfile="$ANDROID_HOME/platforms/android-35/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
aapt2 compile --dir res -o "$out/res.zip"
aapt2 link -A assets -0 bin -I "$jarfile" --manifest AndroidManifest.xml --java "$out" -o "$out/base.apk" "$out/res.zip"
javac --release 17 -classpath "$jarfile" -d "$out" *.java "$out"/ar/noche/notas/R.java
d8 --lib "$jarfile" --min-api 34 --output "$out" "$out"/ar/noche/notas/*.class
jar uf "$out/base.apk" -C "$out" classes.dex
mkdir -p "$out/lib/arm64-v8a"
cp native/out/libnoche.so "$out/lib/arm64-v8a/"
jar uf0 "$out/base.apk" -C "$out" lib
zipalign -P 16 -f 4 "$out/base.apk" "$out/app.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --out Nocturna.apk "$out/app.apk"
apksigner verify --verbose Nocturna.apk
