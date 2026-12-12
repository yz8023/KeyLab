#!/bin/sh
set -eu
cd "$(dirname "$0")"
JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}
SDK=${ANDROID_HOME:-/opt/vector-build-sdk}
J="$JAVA_HOME/bin"
CP="$SDK/platforms/android-37.0/android.jar:app/libs/api.jar:app/libs/service.jar:app/libs/dexkit.jar:app/libs/flatbuffers.jar:app/libs/kotlin-stdlib.jar"
mkdir -p build/classes build/dex
"$J/javac" --release 17 -classpath "$CP" -d build/classes app/src/main/java/dev/keylab/nativepages/*.java
sed 's/<manifest xmlns:/<manifest package="dev.keylab.nativepages" xmlns:/' app/src/main/AndroidManifest.xml > build/AndroidManifest.xml
"$SDK/aapt2" link -I "$SDK/platforms/android-37.0/android.jar" --manifest build/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 35 --version-code 27 --version-name 0.4.4-native-actions -o build/resources.apk
"$J/jar" cf build/classes.jar -C build/classes .
"$J/java" -cp "$SDK/build-tools/37.0.0/lib/d8.jar" com.android.tools.r8.D8 --lib "$SDK/platforms/android-37.0/android.jar" --classpath app/libs/api.jar --min-api 26 --output build/dex build/classes.jar app/libs/service.jar app/libs/dexkit.jar app/libs/flatbuffers.jar app/libs/kotlin-stdlib.jar
python3 - <<'PY'
import pathlib,zipfile
p=pathlib.Path('build')
with zipfile.ZipFile(p/'resources.apk') as src,zipfile.ZipFile(p/'unsigned.apk','w') as dst:
 for f in src.infolist():dst.writestr(f,src.read(f.filename))
 for f in (p/'dex').glob('*.dex'):dst.write(f,f.name)
 for f in pathlib.Path('app/src/main/resources').rglob('*'):
  if f.is_file():dst.write(f,str(f.relative_to('app/src/main/resources')))
 for f in pathlib.Path('app/src/main/assets').rglob('*'):
  if f.is_file():dst.write(f,'assets/'+str(f.relative_to('app/src/main/assets')))
 for f in pathlib.Path('app/src/main/jniLibs').rglob('*.so'):
  dst.write(f,'lib/'+str(f.relative_to('app/src/main/jniLibs')))
PY
if [ ! -f build/debug.jks ]; then
 "$J/keytool" -genkeypair -keystore build/debug.jks -storepass android -keypass android -alias androiddebugkey -dname 'CN=KeyLab Native Pages Debug' -keyalg RSA -validity 3650 -noprompt
fi
"$J/java" -jar "$SDK/build-tools/37.0.0/lib/apksigner.jar" sign --ks build/debug.jks --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out build/KeyLab-NativePages-0.4.4.apk build/unsigned.apk
"$J/java" -jar "$SDK/build-tools/37.0.0/lib/apksigner.jar" verify --verbose build/KeyLab-NativePages-0.4.4.apk
