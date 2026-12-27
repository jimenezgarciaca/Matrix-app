#!/usr/bin/env bash
# Comprobaciones del APK final: permisos, debuggable, componentes exportados y lanzador.
set -euo pipefail

APK="$1"
PKG=io.github.jimenezgarciaca.charla
SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
AAPT="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)aapt2"
fallo=0

permisos=$("$AAPT" dump permissions "$APK" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p" | sort -u)
# INTERNET: servidor Matrix. POST_NOTIFICATIONS: avisos. WAKE_LOCK, ACCESS_NETWORK_STATE y
# RECEIVE_BOOT_COMPLETED: WorkManager y servicio. FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE y
# REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: actualización «Al momento». USE_BIOMETRIC: bloqueo de la app.
permitidos=$(printf '%s\n' "android.permission.INTERNET" "android.permission.POST_NOTIFICATIONS" \
  "android.permission.WAKE_LOCK" "android.permission.ACCESS_NETWORK_STATE" "android.permission.RECEIVE_BOOT_COMPLETED" \
  "android.permission.FOREGROUND_SERVICE" "android.permission.FOREGROUND_SERVICE_SPECIAL_USE" \
  "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" "android.permission.USE_BIOMETRIC" \
  "$PKG.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" | sort -u)
extra=$(comm -23 <(echo "$permisos") <(echo "$permitidos"))
echo "Permisos:"; echo "$permisos"
if [ -n "$extra" ]; then echo "::error::Permisos no esperados: $extra"; fallo=1; fi

manifiesto=$("$AAPT" dump xmltree --file AndroidManifest.xml "$APK")
if echo "$manifiesto" | grep -E ":debuggable\(0x0101000f\)=(\(type 0x12\)0xffffffff|true)" > /dev/null; then
  echo "::error::El APK es debuggable"; fallo=1
fi

# Componentes con android:exported=true
exportados=$(echo "$manifiesto" | awk '
  /E: (activity|activity-alias|service|receiver|provider) / { tipo=$2; nombre="" }
  /A: .*:name\(0x01010003\)/ && tipo != "" && nombre == "" { match($0, /"[^"]+"/); nombre=substr($0, RSTART+1, RLENGTH-2) }
  /A: .*:exported\(0x01010010\)/ && tipo != "" { if ($0 ~ /0xffffffff|=true/) { print tipo " " nombre }; tipo="" }
' | sort -u)
echo "Exportados:"; echo "$exportados"
# La actividad principal debe aparecer: si no, el análisis no ha funcionado.
if ! echo "$exportados" | grep -qx "activity $PKG.MainActivity"; then
  echo "::error::No se ha podido leer el atributo exported del manifiesto"
  echo "$manifiesto" | grep -E "E: (activity|receiver|service|provider)|:exported|:name\(" | head -12
  fallo=1
fi
# ProfileInstallReceiver y DiagnosticsReceiver (WorkManager) exigen el permiso DUMP y SystemJobService
# (WorkManager) BIND_JOB_SERVICE: solo el sistema puede usarlos.
permitidosExp=$(printf '%s\n' "activity $PKG.MainActivity" "receiver androidx.profileinstaller.ProfileInstallReceiver" \
  "receiver androidx.work.impl.diagnostics.DiagnosticsReceiver" \
  "service androidx.work.impl.background.systemjob.SystemJobService" | sort -u)
extraExp=$(comm -23 <(echo "$exportados") <(echo "$permitidosExp"))
if [ -n "$extraExp" ]; then echo "::error::Componentes exportados no esperados: $extraExp"; fallo=1; fi

if ! "$AAPT" dump badging "$APK" | grep -q "launchable-activity: name='$PKG.MainActivity'"; then
  echo "::error::No hay actividad de lanzador activa"; fallo=1
fi

exit $fallo
