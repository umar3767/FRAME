#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence/screens
pkg=com.frame.eclipse
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
collect() {
  adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
  adb logcat -d -s FrameLifecycle:I AndroidRuntime:E > evidence/device.log || true
}
trap collect EXIT
adb install old-preview/FRAME-SAND-separate.apk
adb install signed/previous.apk
adb install signed/tests.apk
upgrade_test() {
  adb shell am instrument -w -e expectedPreviousVersion 13 -e expectedUpdatedVersion 14 -e class "com.frame.eclipse.UpgradeTest#$1" "$runner" | tee "evidence/$1.txt"
  grep -Eq '^OK \(1 test\)' "evidence/$1.txt"
}
upgrade_test preparePreviousInstall
adb install -r signed/current.apk
upgrade_test verifyUpdatedInstall
adb shell pm list packages | tr -d '\r' > evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse.sand' evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse' evidence/installed-packages.txt
adb shell wm density 320
adb shell wm size 786x1704
adb shell cmd uimode night yes
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/com.frame.eclipse.MainActivity"
adb shell mkdir -p /sdcard/Download/frame-qa
adb shell am instrument -w -e notClass com.frame.eclipse.AuthorizedSourceTest,com.frame.eclipse.UpgradeTest "$runner" | tee evidence/device-tests.txt
grep -Eq '^OK \(20 tests\)' evidence/device-tests.txt
adb pull /sdcard/Download/frame-qa/. evidence/screens/
python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json
for method in ownerSuppliedYouTube blenderPublishedFile w3cPublishedTrailer; do
  adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" "$runner" > "evidence/$method.txt" || true
  if grep -Eq '^OK \(1 test\)' "evidence/$method.txt"; then echo "$method: PASS"; else echo "$method: FAIL"; fi
done
grep -Eq '^OK \(1 test\)' evidence/w3cPublishedTrailer.txt
