#!/usr/bin/env bash
# Installs the app and its device tests on the connected emulator and runs them.
#
# This does not use connectedDebugAndroidTest: its streamed install sometimes never finishes on
# Android 7, and Gradle can report success although the install failed. A step that takes longer
# than LIMIT seconds counts as frozen, and what the device was doing is saved in device-report.
set -u
LIMIT="${LIMIT:-180}"
APP=com.kira.kdownloader
APKS=app/build/outputs/apk
OUT=device-report
mkdir -p "$OUT"

device() { timeout 30 adb "$@"; }

save_report() {
  device logcat -d > "$OUT/logcat.txt" 2>&1
  # The emulator images allow root, which is needed to read the thread dumps.
  device root
  device wait-for-device
  device shell "ps -A 2>/dev/null || ps" > "$OUT/processes.txt" 2>&1
  for pid in $(device shell pidof "$APP" | tr -d '\r'); do
    device shell kill -3 "$pid"   # Android writes every Java thread's stack to /data/anr
    sleep 5
    device shell debuggerd -b "$pid" > "$OUT/native-$pid.txt" 2>&1
  done
  device pull /data/anr "$OUT/anr"
}

fail() {
  echo "::error::$1 See the device-report artifact."
  save_report
  exit 1
}

./gradlew assembleDebug assembleDebugAndroidTest || exit 1

for apk in "$APKS/debug/app-debug.apk" "$APKS/androidTest/debug/app-debug-androidTest.apk"; do
  timeout "$LIMIT" adb install --no-streaming -r -t "$apk" || fail "Could not install $apk (exit code $?)."
done

timeout "$LIMIT" adb shell am instrument -w "$APP.test/androidx.test.runner.AndroidJUnitRunner" 2>&1 \
  | tr -d '\r' | tee "$OUT/tests.txt"
[ "${PIPESTATUS[0]}" -ne 124 ] || fail "The tests were still running after $LIMIT seconds."

# am instrument exits with 0 even when tests fail, so its summary decides.
expected=$(grep -rhE '^\s*@Test\b' app/src/androidTest | wc -l)
grep -qE "^OK \($((expected)) tests?\)" "$OUT/tests.txt" || fail "Expected $((expected)) passing tests."
