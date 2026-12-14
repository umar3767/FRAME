#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence/screens
pkg=com.frame.eclipse.preview
test=com.frame.eclipse.DeviceFlowTest#videoSurvivesLandscapeAndRestoresPortrait
grep -Fx "$test" tools/baseline-device-tests.txt tools/core-device-tests.txt >/dev/null
printf '%s\n' "$test" > evidence/rotation-required.txt
timeout 120 adb install -r apks/app-debug.apk
timeout 120 adb install -r apks/app-debug-androidTest.apk
timeout 30 adb shell wm density 350
timeout 30 adb shell wm size 860x1864
timeout 30 adb shell input keyevent KEYCODE_WAKEUP
timeout 30 adb shell wm dismiss-keyguard
timeout -k 5 240 adb shell am instrument -w -r -e class "$test" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee evidence/rotation-test.txt
python3 tools/check-device-results.py evidence/rotation-test.txt evidence/rotation-required.txt
timeout 30 adb pull /sdcard/Download/frame-qa/video-landscape.png evidence/screens/
timeout 30 adb pull /sdcard/Download/frame-qa/video-portrait.png evidence/screens/
