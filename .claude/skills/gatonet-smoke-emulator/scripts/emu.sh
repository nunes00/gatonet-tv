#!/usr/bin/env bash
# Emulator/adb helpers for GatoNet TV. Run from the project root.
#   emu.sh boot              starts the headless AVD (tv_gtv_api36) if no device is attached and waits for boot
#   emu.sh install           debug build + install
#   emu.sh launch            force-stops and opens the app (prints the cold-start TotalTime)
#   emu.sh reset             clears the app data (back to first run)
#   emu.sh key K1 [K2 ...]   sends keys (DPAD_UP, DPAD_CENTER, BACK...; KEYCODE_ prefix optional)
#   emu.sh longok            long-press OK (toggle favorite)
#   emu.sh text "abc"        types text into the focused field
#   emu.sh clear             clears the focused field (Ctrl+A, Del)
#   emu.sh shot NAME         screenshot → $SHOTS/NAME.png (default: build/screenshots, gitignored)
#   emu.sh files             lists the persisted cache (files/, datastore)
#   emu.sh crashes           counts FATAL EXCEPTION in logcat since the last launch
set -euo pipefail
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
PKG=app.gatonet.tv
AVD="${AVD:-tv_gtv_api36}"
SHOTS="${SHOTS:-build/screenshots}"

kc() { local k="$1"; [[ "$k" == KEYCODE_* ]] && echo "$k" || echo "KEYCODE_$k"; }

case "${1:-}" in
  boot)
    if adb devices | grep -qw device$; then echo "device already connected"; else
      log="${TMPDIR:-/tmp}/iptv-emulator.log"
      nohup emulator -avd "$AVD" -no-window -gpu swiftshader_indirect -no-snapshot -no-audio >"$log" 2>&1 &
      echo "emulator started (log: $log)"
    fi
    adb wait-for-device
    until [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; do sleep 3; done
    echo "boot complete" ;;
  install)
    ./gradlew :app:assembleDebug -q
    adb install -r app/build/outputs/apk/debug/app-debug.apk ;;
  launch)
    adb shell am force-stop "$PKG"; adb logcat -c
    adb shell am start -W -n "$PKG/.MainActivity" | grep -E 'TotalTime' || true ;;
  reset) adb shell pm clear "$PKG" ;;
  key) shift; for k in "$@"; do adb shell input keyevent "$(kc "$k")"; sleep "${KEY_DELAY:-1.2}"; done ;;
  longok) adb shell input keyevent --longpress KEYCODE_DPAD_CENTER; sleep 1 ;;
  text) adb shell input text "$(printf '%s' "$2" | sed 's/ /%s/g')"; sleep 1 ;;
  clear) adb shell input keycombination KEYCODE_CTRL_LEFT KEYCODE_A; sleep 0.5; adb shell input keyevent KEYCODE_DEL; sleep 0.5 ;;
  shot)
    # /data/local/tmp is writable on the emulator and on the GP520 (whose /sdcard is not, and whose
    # vendor screencap prints debug lines to stdout — so `exec-out screencap -p` yields a broken PNG).
    mkdir -p "$SHOTS"; adb shell screencap -p /data/local/tmp/gatonet-shot.png >/dev/null 2>&1
    adb pull /data/local/tmp/gatonet-shot.png "$SHOTS/$2.png" >/dev/null; echo "$SHOTS/$2.png" ;;
  files) adb shell run-as "$PKG" ls -la files/ files/datastore 2>&1 ;;
  crashes) adb logcat -d | grep -c 'FATAL EXCEPTION' || true ;;
  *) sed -n '2,15p' "$0"; exit 1 ;;
esac
