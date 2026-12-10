#!/bin/sh
# Compila LC Optics Pocket senza Gradle.
# Tre varianti (sh build.sh base|micro|pro, predefinita base):
#   base  : gratuita, senza microscopio 3D               (com.cammello98.lcopticspocket)
#   micro : gratuita, microscopio 3D in versione base    (com.cammello98.lcopticspocket)
#   pro   : a pagamento, microscopio 3D completo         (com.cammello98.lcopticspocket.pro, altra chiave)
# Per ogni variante:
#   play_store/LCOpticsPocket_<variante>.aab : bundle firmato, da caricare sul Play Store
#   LCOpticsPocket_<variante>.apk            : APK universale dallo stesso bundle, per provarlo sul telefono
# Il codice del microscopio 3D (src3d/, assets3d/) non è su GitHub.
set -e
QUI="$(cd "$(dirname "$0")" && pwd)"
DEV="C:/Users/LORENZ~1/AndroidDev"          # percorso corto: i .bat dell'SDK non amano gli spazi
export JAVA_HOME='C:\Users\LORENZ~1\AndroidDev\jdk17'
JDK="$DEV/jdk17/bin"
BT="$DEV/sdk/build-tools/36.1.0"
JAR="$DEV/sdk/platforms/android-36/android.jar"
BUNDLETOOL="$DEV/bundletool.jar"
VARIANTE="${1:-base}"
case "$VARIANTE" in base|micro|pro) ;; *) echo "variante: base, micro o pro"; exit 1 ;; esac
VERSIONE=2.0
if [ "$VARIANTE" = pro ]; then
    KS="$DEV/lcopticspocketpro.jks"; PW="$DEV/lcopticspocketpro_password.txt"; ALIAS=lcopticspocketpro
    PACCHETTO=com.cammello98.lcopticspocket.pro; NOME="LC Optics Pocket Pro"
    CODICE=1                                 # app nuova: ad ogni caricamento +1
else
    KS="$DEV/lcopticspocket.jks"; PW="$DEV/lcopticspocket_password.txt"; ALIAS=lcopticspocket
    PACCHETTO=com.cammello98.lcopticspocket; NOME="LC Optics Pocket"
    CODICE=10                                # base e micro sono alternative: se ne carica una sola
fi
MICRO=true; COMPLETO=false
[ "$VARIANTE" = base ] && MICRO=false
[ "$VARIANTE" = pro ] && COMPLETO=true
cd "$QUI"; B="build/apk_$VARIANTE"

E="C:/Anaconda/envs/Analisi-immagini_nuovo"
PY="$E/python.exe"
PATH="$E:$E/Library/bin:$PATH" "$PY" -I icona.py

rm -rf "$B"; mkdir -p "$B/gen/com/cammello98/lcopticspocket" "$B/classes" "$B/dex" "$B/res" play_store
cp -r res/. "$B/res/"
[ "$VARIANTE" = pro ] && "$PY" -I grafica_store_2.py --icone "$B/res"     # bollino PRO sull'icona
sed -i "s|<string name=\"app_name\">.*</string>|<string name=\"app_name\">$NOME</string>|" "$B/res/values/strings.xml"
cat > "$B/gen/com/cammello98/lcopticspocket/Variante.java" <<FINE
package com.cammello98.lcopticspocket;

/** Generato da build.sh: variante $VARIANTE. */
final class Variante {
    private Variante() {}
    static final String NOME = "$VARIANTE";
    static final boolean MICROSCOPIO = $MICRO, COMPLETO = $COMPLETO;
}
FINE
"$BT/aapt2.exe" compile --dir "$B/res" -o "$B/res.zip"
"$BT/aapt2.exe" link --proto-format -o "$B/proto.zip" -I "$JAR" --manifest AndroidManifest.xml \
    --java "$B/gen" --min-sdk-version 21 --target-sdk-version 36 --rename-manifest-package $PACCHETTO \
    --version-code $CODICE --version-name $VERSIONE "$B/res.zip"

if [ "$MICRO" = true ]; then
    find src src3d "$B/gen" -name '*.java' > "$B/sorgenti.txt"
    ASSET=assets3d
else
    find src "$B/gen" -name '*.java' > "$B/sorgenti.txt"
    ASSET=
fi
"$JDK/javac.exe" -encoding UTF-8 --release 8 -classpath "$JAR" -Xlint:-options -Xlint:-deprecation \
    -d "$B/classes" @"$B/sorgenti.txt"
"$BT/d8.bat" --release --min-api 21 --lib "$JAR" --output "$B/dex" $(find "$B/classes" -name "*.class")

"$PY" -I modulo_base.py "$B/proto.zip" "$B/dex/classes.dex" "$B/base.zip" $ASSET
"$JDK/java.exe" -jar "$BUNDLETOOL" build-bundle --modules="$B/base.zip" --output="$B/app.aab" --overwrite

if [ ! -f "$KS" ]; then
    "$PY" -I -c "import secrets; print(secrets.token_urlsafe(18), end='')" > "$PW"
    "$JDK/keytool.exe" -genkeypair -keystore "$KS" -alias $ALIAS -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass "$(cat "$PW")" -dname "CN=$NOME"
fi
P="$(cat "$PW")"
"$JDK/jarsigner.exe" -keystore "$KS" -storepass "$P" -digestalg SHA-256 -sigalg SHA256withRSA \
    -signedjar play_store/LCOpticsPocket_$VARIANTE.aab "$B/app.aab" $ALIAS > /dev/null
"$JDK/jarsigner.exe" -verify play_store/LCOpticsPocket_$VARIANTE.aab | tail -1
"$JDK/java.exe" -jar "$BUNDLETOOL" validate --bundle=play_store/LCOpticsPocket_$VARIANTE.aab | head -3

# APK universale dallo stesso bundle, firmato con la stessa chiave, per la prova sul telefono
"$JDK/java.exe" -jar "$BUNDLETOOL" build-apks --bundle=play_store/LCOpticsPocket_$VARIANTE.aab --output="$B/app.apks" \
    --mode=universal --overwrite --ks="$KS" --ks-pass="pass:$P" --ks-key-alias=$ALIAS --key-pass="pass:$P"
"$PY" -I -c "import zipfile,sys; open(sys.argv[2],'wb').write(zipfile.ZipFile(sys.argv[1]).read('universal.apk'))" \
    "$B/app.apks" LCOpticsPocket_$VARIANTE.apk
"$BT/apksigner.bat" verify LCOpticsPocket_$VARIANTE.apk && echo "APK firmato OK"
cp LCOpticsPocket_$VARIANTE.apk play_store/
ls -la play_store/LCOpticsPocket_$VARIANTE.aab LCOpticsPocket_$VARIANTE.apk
