#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
pkg=com.frame.eclipse.preview
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
collect() {
  adb logcat -d -s FrameEngineTest:I FrameSourceTest:I FrameLifecycle:I AndroidRuntime:E > evidence/device.log
  adb pull /sdcard/Download/frame-qa evidence/screens >/dev/null 2>&1 || true
}
trap collect EXIT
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
result=0
grep -Eq '^OK \([1-9][0-9]* tests?\)' evidence/device-tests.txt || result=1
for method in ownerSuppliedYouTube blenderPublishedFile; do
    adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" "$runner" > "evidence/$method.txt"
done
exit "$result"
