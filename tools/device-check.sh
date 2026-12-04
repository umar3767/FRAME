#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
collect() {
  adb logcat -d -s FrameEngineTest:I AndroidRuntime:E > evidence/device.log
  adb pull /sdcard/Download/frame-qa evidence/screens 2>/dev/null || true
}
trap collect EXIT
# External results have their own evidence; an upstream restriction leaves G2 open.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
for method in ownerSuppliedYouTube blenderPublishedFile; do
    adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" \
      com.frame.eclipse.preview.test/androidx.test.runner.AndroidJUnitRunner > "evidence/$method.txt"
done
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.notClass=com.frame.eclipse.AuthorizedSourceTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.frame.eclipse.preview/com.frame.eclipse.MainActivity
sleep 2
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F com.frame.eclipse.preview
adb exec-out screencap -p > evidence/home.png
