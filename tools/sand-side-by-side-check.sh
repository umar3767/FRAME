#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence/screens
pkg=com.frame.eclipse.sand
apk=app/build/outputs/apk/debug/app-debug.apk
test_apk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
collect() {
  adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
  adb logcat -d -s FrameLifecycle:I AndroidRuntime:E > evidence/device.log || true
}
trap collect EXIT
sha256sum "$apk" "$test_apk" old-preview/FRAME-SAND-preview.apk > evidence/installed-sha256.txt
adb install old-preview/FRAME-SAND-preview.apk
adb install "$apk"
adb install "$test_apk"
adb shell pm list packages | tr -d '\r' > evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse.preview' evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse.sand' evidence/installed-packages.txt
adb shell wm density 320
adb shell wm size 786x1704
adb shell cmd uimode night yes
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n com.frame.eclipse.preview/com.frame.eclipse.MainActivity
adb shell am force-stop com.frame.eclipse.preview
adb shell am start -W -n "$pkg/com.frame.eclipse.MainActivity"
adb shell mkdir -p /sdcard/Download/frame-qa
adb shell am instrument -w -e notClass com.frame.eclipse.AuthorizedSourceTest,com.frame.eclipse.UpgradeTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee evidence/device-tests.txt
grep -Eq '^OK \(20 tests\)' evidence/device-tests.txt
adb pull /sdcard/Download/frame-qa/. evidence/screens/
python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json
# Independent acquisition remains required for final acceptance; record outcomes
# here without treating the side-by-side installation as final release.
for method in ownerSuppliedYouTube blenderPublishedFile w3cPublishedTrailer; do
  adb shell am instrument -w -e class "com.frame.eclipse.AuthorizedSourceTest#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "evidence/$method.txt" || true
  if grep -Eq '^OK \(1 test\)' "evidence/$method.txt"; then echo "$method: PASS"; else echo "$method: FAIL"; fi
done
grep -Eq '^OK \(1 test\)' evidence/w3cPublishedTrailer.txt
adb shell pm list packages | tr -d '\r' > evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse.preview' evidence/installed-packages.txt
grep -Fx 'package:com.frame.eclipse.sand' evidence/installed-packages.txt
