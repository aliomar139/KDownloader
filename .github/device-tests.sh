#!/usr/bin/env bash
# Runs the device tests on the connected emulator. They normally take seconds, so a run that is
# still going after LIMIT seconds is frozen: save what the app was doing, then fail.
set -u
LIMIT="${LIMIT:-300}"
APP=com.kira.kdownloader
OUT=device-report

# Built first, so that only the tests count towards the limit.
./gradlew assembleDebug assembleDebugAndroidTest || exit 1

./gradlew connectedDebugAndroidTest &
tests=$!
for ((waited = 0; waited < LIMIT; waited++)); do
  if ! kill -0 "$tests" 2>/dev/null; then
    wait "$tests"
    exit $?
  fi
  sleep 1
done

echo "::error::The device tests were still running after $LIMIT seconds. See the device-report artifact."
mkdir -p "$OUT"
device() { timeout 30 adb "$@"; }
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
device logcat -d > "$OUT/logcat-after-dump.txt" 2>&1

kill "$tests" 2>/dev/null
timeout 60 ./gradlew --stop
exit 1
