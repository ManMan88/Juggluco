#!/bin/bash
# Builds the stand-in for AAPS: build.sh OUTPUT_FOLDER. Needs ANDROID_HOME and a JDK.
set -e
here=$(cd "$(dirname "$0")" && pwd)
out=$(mkdir -p "$1" && cd "$1" && pwd)
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
jar=$(ls -d "$ANDROID_HOME"/platforms/android-*/android.jar | sort -V | tail -1)
mkdir -p "$out/classes"
javac --release 8 -cp "$jar" -d "$out/classes" "$here/Receiver.java" 2>/dev/null
"$tools/d8" --min-api 26 --output "$out" "$out"/classes/standin/*.class
"$tools/aapt2" link --manifest "$here/AndroidManifest.xml" -I "$jar" -o "$out/unsigned.apk"
(cd "$out" && zip -q unsigned.apk classes.dex)
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
"$tools/apksigner" sign --ks "$here/../../../everyone.keystore" --ks-pass pass:IDontKnow --key-pass pass:IDontKnow --out "$out/aaps-stand-in.apk" "$out/aligned.apk"
echo "$out/aaps-stand-in.apk"
