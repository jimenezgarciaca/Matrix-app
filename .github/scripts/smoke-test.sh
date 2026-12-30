#!/usr/bin/env bash
# Prueba de arranque: instala el APK en el emulador, abre la app y comprueba
# que sigue en ejecución. Deja capturas y registros en /tmp/smoke (no se publican).
set -u

VARIANT="${VARIANT:-debug}"
OUT=/tmp/smoke
mkdir -p "$OUT"

APK="${APK_PATH:-$(ls app/build/outputs/apk/"$VARIANT"/*.apk | head -1)}"
PKG=io.github.jimenezgarciaca.charla
if [ "$VARIANT" = "debug" ]; then PKG="$PKG.debug"; fi

if ! adb install -r "$APK" > "$OUT/install.txt" 2>&1; then
  cat "$OUT/install.txt"
  echo "No se pudo instalar el APK" > "$OUT/smoke.txt"
  exit 1
fi

adb logcat -c
adb shell am start -W -n "$PKG/io.github.jimenezgarciaca.charla.MainActivity" > "$OUT/start.txt" 2>&1
sleep 20

# Como si otra app compartiera con Charla: el sistema tiene que encontrarla para texto, una foto y varias.
for caso in "SEND text/plain" "SEND image/jpeg" "SEND application/pdf" "SEND_MULTIPLE image/*"; do
  set -- $caso
  if ! adb shell "cmd package query-activities --brief -a android.intent.action.$1 -t '$2'" | grep -q "$PKG/"; then
    echo "ERROR: Charla no aparece al compartir ($caso)" | tee "$OUT/smoke.txt"
    exit 1
  fi
done
adb shell "am start -W -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT Hola -n $PKG/io.github.jimenezgarciaca.charla.MainActivity" >> "$OUT/start.txt" 2>&1
sleep 5

adb logcat -d -b crash > "$OUT/crash.txt" 2>&1 || true

if adb shell pidof "$PKG" > /dev/null 2>&1; then
  echo "OK: la app sigue en ejecución tras 20 s" | tee "$OUT/smoke.txt"
  exit 0
fi

echo "ERROR: la app no está en ejecución (cierre al arrancar)" | tee "$OUT/smoke.txt"
# Solo la traza del cierre (emulador sin datos personales).
cat "$OUT/crash.txt"
exit 1
