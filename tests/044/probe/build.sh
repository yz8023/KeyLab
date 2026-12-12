#!/bin/sh
set -eu
# Run from the project root after build-local.sh.
J=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}/bin
SDK=${ANDROID_HOME:-/opt/vector-build-sdk}
P=tests/044/probe
mkdir -p "$P/classes" "$P/dex"
"$J/javac" --release 17 -cp "$SDK/platforms/android-37.0/android.jar:build/classes" -d "$P/classes" "$P/src/dev/keylab/probe/LaunchProbe.java" tests/044/model/src/dev/keylab/nativepages/ModelProbe.java
"$J/jar" cf "$P/classes.jar" -C "$P/classes" .
"$J/java" -cp "$SDK/build-tools/37.0.0/lib/d8.jar" com.android.tools.r8.D8 --lib "$SDK/platforms/android-37.0/android.jar" --classpath build/classes.jar --min-api 26 --output "$P/dex" "$P/classes.jar"
"$SDK/aapt2" link -I "$SDK/platforms/android-37.0/android.jar" --manifest "$P/AndroidManifest.xml" -o "$P/resources.apk"
python3 - <<'PY'
import zipfile,pathlib
p=pathlib.Path('tests/044/probe')
with zipfile.ZipFile(p/'resources.apk') as src,zipfile.ZipFile(p/'unsigned.apk','w') as z:
 for f in src.infolist():z.writestr(f,src.read(f.filename))
 z.write(p/'dex/classes.dex','classes.dex')
PY
"$J/java" -jar "$SDK/build-tools/37.0.0/lib/apksigner.jar" sign --ks build/debug.jks --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$P/probe.apk" "$P/unsigned.apk"
