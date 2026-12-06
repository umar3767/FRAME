#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
pkg=com.frame.eclipse.preview
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
collect() {
  adb logcat -d -s FrameEngineTest:I FrameSourceTest:I FrameSourceStatus:I FrameLifecycle:I AndroidRuntime:E > evidence/device.log
  mkdir -p evidence/screens
  adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
}
trap collect EXIT
adb shell getprop ro.build.fingerprint > evidence/fingerprint.txt
adb shell dumpsys display > evidence/display.txt
sha256sum apks/*.apk > evidence/installed-sha256.txt
adb install apks/previous.apk
adb install apks/app-debug-androidTest.apk
upgrade_test() {
  adb shell am instrument -w -e class "com.frame.eclipse.UpgradeTest#$1" "$runner" | tee "evidence/$1.txt"
  grep -Eq '^OK \(1 test\)' "evidence/$1.txt"
}
upgrade_result=0
upgrade_test preparePreviousInstall || upgrade_result=1
adb install -r apks/app-debug.apk
upgrade_test verifyUpdatedInstall || upgrade_result=1
adb shell wm density 320
adb shell wm size 786x1704
adb shell cmd uimode night yes
adb shell wm dismiss-keyguard
adb shell am force-stop "$pkg"
adb shell mkdir -p /sdcard/Download/frame-qa
adb shell screenrecord --size 384x832 --bit-rate 1500000 --time-limit 5 /sdcard/Download/frame-qa/startup.mp4 &
recording_pid=$!
sleep 0.5
adb shell am start -W -n "$pkg/com.frame.eclipse.MainActivity" | tee evidence/startup.txt
wait "$recording_pid"
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$pkg"
adb exec-out screencap -p > evidence/launch.png
# Android's instrumentation command may exit zero even on assertion failure.
adb shell am instrument -w -e notClass com.frame.eclipse.AuthorizedSourceTest,com.frame.eclipse.UpgradeTest "$runner" | tee evidence/device-tests.txt
mkdir -p evidence/screens
adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
result=$upgrade_result
python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json || result=1
grep -Eq '^OK \([1-9][0-9]* tests?\)' evidence/device-tests.txt || result=1
for method in ownerSuppliedYouTube blenderPublishedFile w3cPublishedTrailer; do
    # Report each source independently, even if instrumentation transport fails.
    # The required authorized-source job still checks the original JUnit evidence.
    if adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" "$runner" > "evidence/$method.txt"; then
        if grep -Eq '^OK \(1 test\)' "evidence/$method.txt"; then
            printf '%s: PASS\n' "$method"
        else
            printf '%s: FAIL (see device evidence)\n' "$method"
        fi
    else
        printf '%s: FAIL (instrumentation transport)\n' "$method"
    fi
done
exit "$result"
