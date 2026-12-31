#!/bin/bash
# Compila y firma Telarana-Iconos.apk. En Windows se corre con Git Bash; usa el SDK de Android que ya esta instalado.
# En Linux tambien sirve si aapt2, zipalign, apksigner y dalvik-exchange estan en el PATH.
set -e
cd "$(dirname "$0")"
SDK="$ANDROID_HOME"
if [ -z "$SDK" ] && [ -n "$LOCALAPPDATA" ]; then SDK="$(cygpath -m "$LOCALAPPDATA")/Android/Sdk"; fi
nuevo() { ls -d "$1"/*/ 2>/dev/null | sort -V | tail -1 | sed 's#/$##'; }
if [ -n "$SDK" ] && [ -d "$SDK/build-tools" ]; then
  BT="$(nuevo "$SDK/build-tools")"
  JAR="$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -1)"
fi
JAR="${ANDROID_JAR:-$JAR}"
con() { for e in .exe .bat ""; do if [ -n "$BT" ] && [ -f "$BT/$1$e" ]; then echo "$BT/$1$e"; return; fi; done; command -v "$1" || true; }
AAPT2="$(con aapt2)"; D8="$(con d8)"; ALINEA="$(con zipalign)"; FIRMA="$(con apksigner)"
echo "herramientas: ${BT:-las del PATH}"; echo "plataforma: $JAR"

[ -f llave.jks ] || keytool -genkeypair -keystore llave.jks -storepass android -keypass android -alias llave -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Telarana"   # tu propia llave: guardala para poder actualizar
rm -rf salida; mkdir -p salida/gen salida/clases
"$AAPT2" compile --dir res -o salida/res.zip
"$AAPT2" link -A assets -I "${RES_JAR:-$JAR}" --manifest AndroidManifest.xml --java salida/gen -o salida/base.apk salida/res.zip
javac -encoding UTF-8 -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$JAR${BT:+;$BT/core-lambda-stubs.jar}" -d salida/clases $(find src salida/gen -name '*.java')
if [ -n "$D8" ]; then "$D8" --release --min-api 33 --lib "$JAR" --output salida salida/clases/mx/jozet/telarana/*.class
else dalvik-exchange --dex --min-sdk-version=28 --output=salida/classes.dex salida/clases; fi
jar ufM salida/base.apk -C salida classes.dex
"$ALINEA" -f -p 4 salida/base.apk salida/alineado.apk
"$FIRMA" sign --ks llave.jks --ks-pass pass:android --key-pass pass:android --out Telarana-Iconos.apk salida/alineado.apk
rm -f Telarana-Iconos.apk.idsig
ls -la Telarana-Iconos.apk
