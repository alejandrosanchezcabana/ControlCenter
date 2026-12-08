#!/usr/bin/env bash
# Emulator helper for ControlCenter: boot a local AVD, run the instrumented tests on it, or install
# the app there to look at it. An addition to the phone check in docs/WORKFLOW.md, not a replacement.
#
#   scripts/emulator.sh test [gradle args]   boot (if needed), run connectedDebugAndroidTest, then shut down
#                                            what it booted; e.g. a single class:
#                                            scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=dev.controlcenter.launcher.home.HomeScreenTest
#   scripts/emulator.sh run                  boot (if needed), build, install and open the launcher; stays up
#   scripts/emulator.sh shot [file]          screenshot of the running emulator (default: $TMPDIR/emulator.png)
#   scripts/emulator.sh stop                 shut the emulator down
#
# Environment: AVD (default: first of `emulator -list-avds`), WINDOW=1 to show the emulator window
# (default: headless), ANDROID_HOME, JAVA_HOME (default: Android Studio's bundled JDK).
set -euo pipefail

cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"
export JAVA_HOME="${JAVA_HOME:-$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
APP_ID=dev.controlcenter.launcher

die() { echo "emulator.sh: $*" >&2; exit 1; }

# Serial of a running emulator, if any. Only emulator-NNNN serials: never the phone.
running() { "$ADB" devices | awk '$1 ~ /^emulator-[0-9]+$/ && $2 == "device" { print $1; exit }'; }

STARTED=""
boot() {
  SERIAL="$(running)"
  if [[ -n "$SERIAL" ]]; then
    echo "Using running emulator $SERIAL"
    return
  fi
  [[ -x "$EMULATOR" ]] || die "no emulator at $EMULATOR (install it from Android Studio's SDK Manager)"
  local avd="${AVD:-$("$EMULATOR" -list-avds | head -1)}"
  [[ -n "$avd" ]] || die "no AVD found; create one in Android Studio's Device Manager (API 35+)"
  # -read-only: the AVD itself is left untouched, and other sessions can boot it at the same time.
  local flags=(-avd "$avd" -read-only -no-audio -no-boot-anim -no-snapshot-save)
  [[ "${WINDOW:-0}" == 1 ]] || flags+=(-no-window)
  echo "Booting $avd…"
  local log="${TMPDIR:-/tmp}/controlcenter-emulator.log"
  "$EMULATOR" "${flags[@]}" >"$log" 2>&1 &
  local pid=$!
  STARTED=1
  local waited=0
  until SERIAL="$(running)" && [[ -n "$SERIAL" ]] \
      && [[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; do
    kill -0 "$pid" 2>/dev/null || die "emulator exited; see $log"
    sleep 2
    waited=$((waited + 2))
    (( waited < 300 )) || die "emulator didn't boot in 5 minutes; see $log"
  done
  # Unlock, so activities started by tests are in front.
  "$ADB" -s "$SERIAL" shell input keyevent KEYCODE_WAKEUP
  "$ADB" -s "$SERIAL" shell wm dismiss-keyguard
  echo "Booted $SERIAL"
}

stop() {
  local serial="${1:-$(running)}"
  [[ -n "$serial" ]] && "$ADB" -s "$serial" emu kill >/dev/null 2>&1 || true
}

cmd="${1:-}"
shift || true
case "$cmd" in
  test)
    boot
    # Shut down only an emulator this run started, also when the tests fail.
    [[ -n "$STARTED" ]] && trap 'stop "$SERIAL"' EXIT
    status=0
    ANDROID_SERIAL="$SERIAL" ./gradlew connectedDebugAndroidTest "$@" || status=$?
    echo "Report: app/build/reports/androidTests/connected/debug/index.html"
    exit $status
    ;;
  run)
    boot
    ./gradlew assembleDebug
    "$ADB" -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
    "$ADB" -s "$SERIAL" shell am start -n "$APP_ID/.MainActivity"
    echo "Running on $SERIAL. Screenshot: scripts/emulator.sh shot  ·  Stop: scripts/emulator.sh stop"
    ;;
  shot)
    SERIAL="$(running)"
    [[ -n "$SERIAL" ]] || die "no emulator running"
    out="${1:-${TMPDIR:-/tmp}/emulator.png}"
    "$ADB" -s "$SERIAL" exec-out screencap -p >"$out"
    echo "$out"
    ;;
  stop)
    stop
    ;;
  *)
    sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
    ;;
esac
