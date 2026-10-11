#!/usr/bin/env bash
# Boots the headless ironweb_test AVD (creating it if needed) and waits for boot.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$ROOT/env.sh"
export ANDROID_AVD_HOME="$ROOT/.toolchain/avd"
# A physical phone may also be attached; always target the emulator.
export ANDROID_SERIAL="${ANDROID_SERIAL:-emulator-5554}"
IMAGE="system-images;android-36;google_apis;x86_64"
mkdir -p "$ANDROID_AVD_HOME"
if ! "$ANDROID_HOME/emulator/emulator" -list-avds | grep -qx ironweb_test; then
  echo no | avdmanager create avd -n ironweb_test -k "$IMAGE" -d pixel_6 --force
fi
if adb devices | grep -q '^emulator-5554[[:space:]]*device'; then echo "emulator already running"; exit 0; fi
nohup "$ANDROID_HOME/emulator/emulator" -avd ironweb_test -no-window -no-audio -no-snapshot \
  -gpu swiftshader_indirect -no-boot-anim > "$ROOT/.toolchain/emulator.log" 2>&1 &
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 3; done
adb shell input keyevent 82 || true
adb devices
