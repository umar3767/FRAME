#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence/screens
pkg=com.frame.eclipse.preview
case "$1" in
  flows) limit=900 ;;
  rotation|navigation) limit=240 ;;
  *) exit 2 ;;
esac
test -s "evidence/$1-required.txt"
tests=$(paste -sd, "evidence/$1-required.txt")
collect() {
    timeout -k 5 30 adb logcat -d -s FrameLifecycle:I AndroidRuntime:E > "evidence/$1.log" || true
    timeout -k 5 60 adb pull /sdcard/Download/frame-qa/. evidence/screens/
}
trap 'collect || true' EXIT
timeout 120 adb install -r apks/app-debug.apk
timeout 120 adb install -r apks/app-debug-androidTest.apk
timeout 30 adb shell wm density 350
timeout 30 adb shell wm size 860x1864
timeout 30 adb shell cmd uimode night yes
timeout 30 adb shell mkdir -p /sdcard/Download/frame-qa
timeout 30 adb shell input keyevent KEYCODE_WAKEUP
timeout 30 adb shell wm dismiss-keyguard
timeout 30 adb shell settings put system screen_off_timeout 1800000
timeout -k 5 "$limit" adb shell am instrument -w -r -e class "$tests" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "evidence/$1-test.txt"
python3 tools/check-device-results.py "evidence/$1-test.txt" "evidence/$1-required.txt"
collect
trap - EXIT
if [[ $1 == navigation ]]; then
    python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json
    test -s evidence/screens/navigation.mp4
elif [[ $1 == rotation ]]; then
    test -s evidence/screens/video-landscape.png
    test -s evidence/screens/video-portrait.png
else
    for name in home library audio mini video saved-theme-home launch-brand video-details video-scrub; do
        test -s "evidence/screens/$name.png"
    done
fi
