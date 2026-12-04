#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
pkg=com.frame.eclipse.preview
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
collect() {
  adb logcat -d -s FrameEngineTest:I FrameSourceTest:I FrameLifecycle:I AndroidRuntime:E > evidence/device.log
  mkdir -p evidence/screens
  adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
}
trap collect EXIT
adb shell getprop ro.build.fingerprint > evidence/fingerprint.txt
adb shell dumpsys display > evidence/display.txt
sha256sum apks/*.apk > evidence/installed-sha256.txt
adb install -r apks/app-debug.apk
adb install -r apks/app-debug-androidTest.apk
adb shell cmd uimode night yes
adb shell wm dismiss-keyguard
adb shell am start -W -n "$pkg/com.frame.eclipse.MainActivity" | tee evidence/startup.txt
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$pkg"
adb exec-out screencap -p > evidence/launch.png
# Android's instrumentation command may exit zero even on assertion failure.
adb shell am instrument -w -e notClass com.frame.eclipse.AuthorizedSourceTest "$runner" | tee evidence/device-tests.txt
mkdir -p evidence/screens
adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
result=0
python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json || result=1
grep -Eq '^OK \([1-9][0-9]* tests?\)' evidence/device-tests.txt || result=1
for method in ownerSuppliedYouTube blenderPublishedFile; do
    adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" "$runner" > "evidence/$method.txt"
done
exit "$result"
