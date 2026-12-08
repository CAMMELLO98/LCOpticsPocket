#!/bin/sh
# Compila LC Optics Pocket senza Gradle.
#   play_store/LCOpticsPocket.aab : bundle firmato con la chiave di caricamento, da caricare sul Play Store
#   LCOpticsPocket.apk            : APK universale ricavato dallo stesso bundle, per provarlo sul telefono
# Uso (da Git Bash):  sh build.sh
set -e
QUI="$(cd "$(dirname "$0")" && pwd)"
DEV="C:/Users/LORENZ~1/AndroidDev"          # percorso corto: i .bat dell'SDK non amano gli spazi
export JAVA_HOME='C:\Users\LORENZ~1\AndroidDev\jdk17'
JDK="$DEV/jdk17/bin"
BT="$DEV/sdk/build-tools/36.1.0"
JAR="$DEV/sdk/platforms/android-36/android.jar"
BUNDLETOOL="$DEV/bundletool.jar"
KS="$DEV/lcopticspocket.jks"
PW="$DEV/lcopticspocket_password.txt"
ALIAS=lcopticspocket
cd "$QUI"; B="build/apk"
VERSIONE=1.4.1
CODICE=8                                     # ad ogni nuovo caricamento sul Play Store: +1

E="C:/Anaconda/envs/Analisi-immagini_nuovo"
PY="$E/python.exe"
PATH="$E:$E/Library/bin:$PATH" "$PY" -I icona.py

rm -rf "$B"; mkdir -p "$B/gen" "$B/classes" "$B/dex" play_store
"$BT/aapt2.exe" compile --dir res -o "$B/res.zip"
"$BT/aapt2.exe" link --proto-format -o "$B/proto.zip" -I "$JAR" --manifest AndroidManifest.xml \
    --java "$B/gen" --min-sdk-version 21 --target-sdk-version 36 \
    --version-code $CODICE --version-name $VERSIONE "$B/res.zip"

find src "$B/gen" -name '*.java' > "$B/sorgenti.txt"
"$JDK/javac.exe" -encoding UTF-8 --release 8 -classpath "$JAR" -Xlint:-options -Xlint:-deprecation \
    -d "$B/classes" @"$B/sorgenti.txt"
"$BT/d8.bat" --release --min-api 21 --lib "$JAR" --output "$B/dex" $(find "$B/classes" -name "*.class")

"$PY" -I modulo_base.py "$B/proto.zip" "$B/dex/classes.dex" "$B/base.zip"
"$JDK/java.exe" -jar "$BUNDLETOOL" build-bundle --modules="$B/base.zip" --output="$B/app.aab" --overwrite

if [ ! -f "$KS" ]; then
    "$PY" -I -c "import secrets; print(secrets.token_urlsafe(18), end='')" > "$PW"
    "$JDK/keytool.exe" -genkeypair -keystore "$KS" -alias $ALIAS -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass "$(cat "$PW")" -dname "CN=LC Optics Pocket"
fi
P="$(cat "$PW")"
"$JDK/jarsigner.exe" -keystore "$KS" -storepass "$P" -digestalg SHA-256 -sigalg SHA256withRSA \
    -signedjar play_store/LCOpticsPocket.aab "$B/app.aab" $ALIAS > /dev/null
"$JDK/jarsigner.exe" -verify play_store/LCOpticsPocket.aab | tail -1
"$JDK/java.exe" -jar "$BUNDLETOOL" validate --bundle=play_store/LCOpticsPocket.aab | head -3

# APK universale dallo stesso bundle, firmato con la stessa chiave, per la prova sul telefono
"$JDK/java.exe" -jar "$BUNDLETOOL" build-apks --bundle=play_store/LCOpticsPocket.aab --output="$B/app.apks" \
    --mode=universal --overwrite --ks="$KS" --ks-pass="pass:$P" --ks-key-alias=$ALIAS --key-pass="pass:$P"
"$PY" -I -c "import zipfile,sys; open(sys.argv[2],'wb').write(zipfile.ZipFile(sys.argv[1]).read('universal.apk'))" \
    "$B/app.apks" LCOpticsPocket.apk
"$BT/apksigner.bat" verify LCOpticsPocket.apk && echo "APK firmato OK"
cp LCOpticsPocket.apk play_store/
ls -la play_store/LCOpticsPocket.aab LCOpticsPocket.apk
