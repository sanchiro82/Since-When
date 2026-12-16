#!/usr/bin/env bash
# Compila el APK sin Gradle: aapt2 + javac + d8 + zipalign + apksigner.
#
# Variables de entorno (todas opcionales):
#   ANDROID_SDK         carpeta del SDK con android-15/ (build-tools) y android-35/ (platform)
#   BUILD_TOOLS         carpeta de build-tools, por defecto $ANDROID_SDK/android-15
#   ANDROID_JAR         android.jar, por defecto $ANDROID_SDK/android-35/android.jar
#   JAVA_HOME           un JDK 17
#   VERSION_CODE        por defecto 6
#   VERSION_NAME        por defecto 1.0.1
#   KEYSTORE            ruta del .jks de firma (por defecto keystore/release.jks)
#   KEYSTORE_PASS_FILE  fichero con la contrasena del keystore (por defecto keystore/pass.txt)
#   KEYSTORE_DNAME      nombre del certificado, solo si hay que crear un keystore de prueba
#
# El .jks y su contrasena se quedan fuera del repositorio (ver .gitignore). Si no se indica
# ninguno, el script crea un keystore de ejemplo en keystore/ para que la compilacion funcione
# en un clon recien descargado; ese keystore NO sirve para publicar actualizaciones.
set -euo pipefail
SDK="${ANDROID_SDK:-$HOME/android}"
BT="${BUILD_TOOLS:-$SDK/android-15}"
JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
AJ="${ANDROID_JAR:-$SDK/android-35/android.jar}"
PROJ="$(cd "$(dirname "$0")" && pwd)"
OUT="$PROJ/build"
VERSION_CODE="${VERSION_CODE:-6}"
VERSION_NAME="${VERSION_NAME:-1.0.1}"
OUT_APK="$PROJ/desde-cuando-$VERSION_NAME.apk"
KS="${KEYSTORE:-$PROJ/keystore/release.jks}"
KSPASSFILE="${KEYSTORE_PASS_FILE:-$PROJ/keystore/pass.txt}"
DNAME="${KEYSTORE_DNAME:-CN=Desde cuando, OU=Android, O=Ejemplo, C=ES}"

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "1/6 aapt2 compile"
"$BT/aapt2" compile --dir "$PROJ/res" -o "$OUT/res.zip"

echo "2/6 aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" \
  --manifest "$PROJ/AndroidManifest.xml" \
  -R "$OUT/res.zip" --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 35 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" --auto-add-overlay

echo "3/6 javac"
javac -encoding UTF-8 --release 11 -classpath "$AJ" -d "$OUT/classes" \
  $(find "$PROJ/src" "$OUT/gen" -name '*.java')

echo "4/6 d8"
"$BT/d8" --lib "$AJ" --min-api 26 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "5/6 empaquetar y alinear"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes.dex )
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "6/6 firmar"
if [ ! -f "$KS" ]; then
  echo "    no hay keystore en $KS: se crea uno de ejemplo (no vale para publicar)"
  mkdir -p "$(dirname "$KS")"
  if [ ! -f "$KSPASSFILE" ]; then
    python3 -c "import secrets;print(secrets.token_urlsafe(24), end='')" > "$KSPASSFILE"
    chmod 600 "$KSPASSFILE"
  fi
  keytool -genkeypair -keystore "$KS" -storetype PKCS12 -alias desde-cuando \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass:file "$KSPASSFILE" -keypass:file "$KSPASSFILE" \
    -dname "$DNAME" >/dev/null 2>&1
fi
KSPASS="$(cat "$KSPASSFILE")"
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KSPASS" --key-pass "pass:$KSPASS" \
  --min-sdk-version 26 --v1-signing-enabled true --v2-signing-enabled true \
  --out "$OUT_APK" "$OUT/aligned.apk"

echo "OK -> $OUT_APK"
ls -l "$OUT_APK"
