#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence/screens
pkg=com.frame.eclipse.preview
case "$1" in
  rotation) method=videoSurvivesLandscapeAndRestoresPortrait ;;
  navigation) method=measureTwentyTabTransitions ;;
  *) exit 2 ;;
esac
test="com.frame.eclipse.DeviceFlowTest#$method"
grep -Fx "$test" tools/baseline-device-tests.txt tools/core-device-tests.txt >/dev/null
printf '%s\n' "$test" > "evidence/$1-required.txt"
timeout 120 adb install -r apks/app-debug.apk
timeout 120 adb install -r apks/app-debug-androidTest.apk
timeout 30 adb shell wm density 350
timeout 30 adb shell wm size 860x1864
timeout 30 adb shell cmd uimode night yes
timeout 30 adb shell mkdir -p /sdcard/Download/frame-qa
timeout 30 adb shell input keyevent KEYCODE_WAKEUP
timeout 30 adb shell wm dismiss-keyguard
timeout -k 5 240 adb shell am instrument -w -r -e class "$test" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "evidence/$1-test.txt"
python3 tools/check-device-results.py "evidence/$1-test.txt" "evidence/$1-required.txt"
timeout 60 adb pull /sdcard/Download/frame-qa/. evidence/screens/
if [[ $1 == navigation ]]; then
    python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json
    test -s evidence/screens/navigation.mp4
else
    test -s evidence/screens/video-landscape.png
    test -s evidence/screens/video-portrait.png
fi
