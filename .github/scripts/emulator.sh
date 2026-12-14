#!/usr/bin/env bash
# Arranca un emulador Android 14 sin ventana y ejecuta la prueba de arranque.
# Escribe "result=ok|crash|infra" en GITHUB_OUTPUT.
set -u
OUT=/tmp/smoke
mkdir -p "$OUT"
LOG="$OUT/emulator-setup.txt"

result() {
  echo "result=$1" >> "${GITHUB_OUTPUT:-/dev/null}"
  echo "resultado: $1" >> "$LOG"
}

{
  echo "== KVM"
  echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
  sudo udevadm control --reload-rules
  sudo udevadm trigger --name-match=kvm
  ls -l /dev/kvm

  SDK="${ANDROID_HOME:-/usr/local/lib/android/sdk}"

  echo "== Espacio en disco"
  sudo rm -rf /usr/share/dotnet /opt/ghc /usr/local/share/boost /usr/local/lib/android/sdk/ndk "${AGENT_TOOLSDIRECTORY:-/opt/hostedtoolcache}/CodeQL" || true
  df -h "$HOME" | tail -1
  echo "SDK=$SDK"
  SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"
  AVDMANAGER="$SDK/cmdline-tools/latest/bin/avdmanager"
  IMAGE="system-images;android-34;google_apis;x86_64"

  echo "== Instalación de la imagen"
  yes | "$SDKMANAGER" --install "$IMAGE" "emulator" "platform-tools" > "$OUT/sdkmanager.txt" 2>&1
  tail -5 "$OUT/sdkmanager.txt"

  echo "== Creación del AVD"
  export ANDROID_AVD_HOME="$HOME/.android/avd"
  mkdir -p "$ANDROID_AVD_HOME"
  echo no | "$AVDMANAGER" create avd -n prueba -k "$IMAGE" -d pixel_6 --force
  echo "avdmanager: código $?"
  "$AVDMANAGER" list avd
  # partición de datos pequeña: el disco del runner va justo
  {
    echo "disk.dataPartition.size=2G"
    echo "hw.cpu.ncore=2"
    echo "hw.ramSize=2048"
  } >> "$ANDROID_AVD_HOME/prueba.avd/config.ini"
  ls -la "$ANDROID_AVD_HOME"
  "$SDK/emulator/emulator" -list-avds

  echo "== Arranque"
  nohup "$SDK/emulator/emulator" -avd prueba -no-window -no-audio -no-boot-anim \
    -gpu swiftshader_indirect -no-snapshot -camera-back none -camera-front none \
    > "$OUT/emulator.txt" 2>&1 &

  export PATH="$SDK/platform-tools:$PATH"
  timeout 120 adb wait-for-device
  for i in $(seq 1 120); do
    booted=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
    [ "$booted" = "1" ] && break
    sleep 5
  done
  echo "boot_completed=${booted:-}"
} >> "$LOG" 2>&1

if [ "${booted:-}" != "1" ]; then
  result infra
  exit 1
fi

export PATH="${ANDROID_HOME:-/usr/local/lib/android/sdk}/platform-tools:$PATH"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

if bash .github/scripts/smoke-test.sh >> "$LOG" 2>&1; then
  result ok
  exit 0
fi

if grep -q "No se pudo instalar" "$OUT/smoke.txt" 2>/dev/null; then
  result infra
else
  result crash
  # Solo la traza del cierre (emulador sin datos personales).
  echo "== Traza del cierre"
  cat "$OUT/crash.txt" 2>/dev/null | head -60
fi
exit 1
