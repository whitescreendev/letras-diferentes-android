#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa/emulator-results
adb shell wm size 1080x1920
adb shell wm density 420
adb shell svc wifi disable
adb shell svc data disable
adb shell settings put global stay_on_while_plugged_in 3
adb install -r artifacts/build/apk/debug/app-debug.apk
adb install -r artifacts/test/app-debug-androidTest.apk
adb logcat -c
set +e
adb shell am instrument -w -r co.letrasdiferentes.android.test/androidx.test.runner.AndroidJUnitRunner | tee qa/emulator-results/instrumentation.txt
rc=${PIPESTATUS[0]}
set -e
adb logcat -d -v threadtime > qa/emulator-results/logcat.txt
adb pull /sdcard/Android/data/co.letrasdiferentes.android/files/emulator-qa qa/emulator-results/ || true
if [ "$rc" -ne 0 ]; then exit "$rc"; fi
grep -F "OK (1 test)" qa/emulator-results/instrumentation.txt
grep -F "PASS all required native smoke checks" qa/emulator-results/instrumentation.txt || grep -F "PASS all required native smoke checks" qa/emulator-results/logcat.txt
