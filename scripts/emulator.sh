#!/usr/bin/env bash
# Emulator helper for ControlCenter: boot a local AVD, run the instrumented tests on it, or install
# the app there to look at it. An addition to the phone check in docs/WORKFLOW.md, not a replacement.
#
#   scripts/emulator.sh test [gradle args]   boot an emulator of its own (ports 5600+), run connectedDebugAndroidTest
#                                            on it, then shut it down; e.g. a single class:
#                                            scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=dev.controlcenter.launcher.home.HomeScreenTest
#   scripts/emulator.sh run                  build, install and open the launcher on a running emulator
#                                            (booting one if none is up); it stays up
#   scripts/emulator.sh shot [file]          screenshot of that emulator (default: $TMPDIR/emulator.png)
#   scripts/emulator.sh stop [serial]        shut it down (default: the first one)
# run, shot and stop never touch a test run's emulator.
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

# Ports: test runs boot from TEST_PORT up, so run, shot and stop (below it) never touch them.
FIRST_PORT=5554
TEST_PORT=5600
LAST_PORT=5682

# Running emulators outside test runs, by serial. Only emulator-NNNN serials: never the phone.
emulators() {
  "$ADB" devices | awk -v limit="$TEST_PORT" '$1 ~ /^emulator-[0-9]+$/ && $2 == "device" && substr($1, 10) + 0 < limit { print $1 }'
}

booted() { [[ "$("$ADB" -s "$1" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; }

wait_booted() {
  local serial="$1" pid="${2:-}" waited=0
  until booted "$serial"; do
    [[ -z "$pid" ]] || kill -0 "$pid" 2>/dev/null || die "emulator exited; see $LOG"
    sleep 2
    waited=$((waited + 2))
    (( waited < 300 )) || die "$serial didn't boot in 5 minutes; see $LOG"
  done
}

# A console port no emulator uses, from $1 to $2: each emulator takes an even port and the next one up.
free_port() {
  local port
  for port in $(seq "$1" 2 "$2"); do
    "$ADB" devices | grep -q "^emulator-$port[[:space:]]" && continue
    nc -z localhost "$port" 2>/dev/null && continue
    nc -z localhost $((port + 1)) 2>/dev/null && continue
    echo "$port"
    return
  done
  die "no free emulator port"
}

LOG="${TMPDIR:-/tmp}/controlcenter-emulator.log"

# Boots a new emulator on a free port from $1 to $2 and sets SERIAL. It is shut down when this
# script exits, however it exits.
boot_own() {
  [[ -x "$EMULATOR" ]] || die "no emulator at $EMULATOR (install it from Android Studio's SDK Manager)"
  local avd="${AVD:-$("$EMULATOR" -list-avds | head -1)}"
  [[ -n "$avd" ]] || die "no AVD found; create one in Android Studio's Device Manager (API 35+)"
  local port
  port="$(free_port "$1" "$2")"
  SERIAL="emulator-$port"
  LOG="${TMPDIR:-/tmp}/controlcenter-emulator-$port.log"
  # -read-only: the AVD itself is left untouched, and several runs can boot it at the same time.
  local flags=(-avd "$avd" -port "$port" -read-only -no-audio -no-boot-anim -no-snapshot-save)
  [[ "${WINDOW:-0}" == 1 ]] || flags+=(-no-window)
  echo "Booting $avd as $SERIAL…"
  "$EMULATOR" "${flags[@]}" >"$LOG" 2>&1 &
  EMULATOR_PID=$!
  trap 'stop_own' EXIT
  # Covers coming online too: getprop fails while adb shows the emulator offline or not at all.
  wait_booted "$SERIAL" "$EMULATOR_PID"
  unlock "$SERIAL"
  echo "Booted $SERIAL"
}

stop_own() {
  # Only while this script's emulator is alive: if it died (say, another run took the port first),
  # $SERIAL may now be someone else's emulator.
  if kill -0 "$EMULATOR_PID" 2>/dev/null; then
    "$ADB" -s "$SERIAL" emu kill >/dev/null 2>&1 || true
    kill "$EMULATOR_PID" 2>/dev/null || true
  fi
}

# Unlocked, so activities started by tests are in front.
unlock() {
  "$ADB" -s "$1" shell input keyevent KEYCODE_WAKEUP
  "$ADB" -s "$1" shell wm dismiss-keyguard
}

cmd="${1:-}"
shift || true
case "$cmd" in
  test)
    # Always its own emulator: another run's orchestrator would clear and uninstall the app under this one.
    boot_own "$TEST_PORT" "$LAST_PORT"
    status=0
    ANDROID_SERIAL="$SERIAL" ./gradlew connectedDebugAndroidTest "$@" || status=$?
    echo "Report: app/build/reports/androidTests/connected/debug/index.html"
    exit $status
    ;;
  run)
    SERIAL="$(emulators | head -1)"
    if [[ -n "$SERIAL" ]]; then
      echo "Using running emulator $SERIAL"
      wait_booted "$SERIAL"
    else
      boot_own "$FIRST_PORT" $((TEST_PORT - 2))
      # Left running for a look; `stop` shuts it down.
      trap - EXIT
    fi
    ./gradlew assembleDebug
    "$ADB" -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
    "$ADB" -s "$SERIAL" shell am start -n "$APP_ID/.MainActivity"
    echo "Running on $SERIAL. Screenshot: scripts/emulator.sh shot  ·  Stop: scripts/emulator.sh stop $SERIAL"
    ;;
  shot)
    SERIAL="$(emulators | head -1)"
    [[ -n "$SERIAL" ]] || die "no emulator running"
    out="${1:-${TMPDIR:-/tmp}/emulator.png}"
    "$ADB" -s "$SERIAL" exec-out screencap -p >"$out"
    echo "$out"
    ;;
  stop)
    SERIAL="${1:-$(emulators | head -1)}"
    [[ "$SERIAL" =~ ^emulator-[0-9]+$ ]] || die "no emulator to stop"
    (( ${SERIAL#emulator-} < TEST_PORT )) || die "$SERIAL belongs to a test run; it shuts itself down"
    "$ADB" -s "$SERIAL" emu kill
    ;;
  *)
    sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
    ;;
esac
