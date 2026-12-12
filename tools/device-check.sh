#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
pkg=com.frame.eclipse.preview
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
collect() {
  adb logcat -d -s FrameEngineTest:I FrameSourceTest:I FrameSourceStatus:I FrameLifecycle:I AndroidRuntime:E > evidence/device.log || true
  mkdir -p evidence/screens
  adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
  # Keep useful fixture-device diagnostics in CI logs even if artifact upload is blocked.
  if ! grep -Eq '^OK \([1-9][0-9]* tests?\)' evidence/device-tests.txt 2>/dev/null; then
    echo '::group::Device failure diagnostics'
    adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
    adb shell dumpsys power | grep -E 'mWakefulness=|Display Power: state=' || true
    grep -E 'AndroidRuntime|Visible control labels:' evidence/device.log | tail -n 80 || true
    echo '::endgroup::'
  fi
}
trap collect EXIT
adb shell getprop ro.build.fingerprint > evidence/fingerprint.txt
adb shell dumpsys display > evidence/display.txt
sha256sum apks/*.apk > evidence/installed-sha256.txt
# Let HOME finish its first launch and configuration changes before measuring FRAME.
adb shell wm density 320
adb shell wm size 786x1704
adb shell cmd uimode night yes
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
timeout 60 adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME
for ((tick=0; tick<60; tick++)); do
  # SDK first boot can resolve HOME to sdksetup, then replace it with Launcher3.
  launcher=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.HOME | tr -d '\r' | tail -1)
  if [[ "$launcher" != */* || "$launcher" == com.android.sdksetup/* ]]; then
    sleep 1
    continue
  fi
  launcher_package=${launcher%%/*}
  focus=$(adb shell dumpsys window | grep 'mCurrentFocus=' || true)
  if [[ "$focus" == *"Application Not Responding: $launcher_package}"* ]]; then
    echo "::warning::First-boot HOME stopped responding before FRAME installation"
    adb shell dumpsys activity lastanr | head -c 8192 > evidence/launcher-anr.txt || true
    if [[ ${restarted_home:-false} == true ]]; then exit 1; fi
    restarted_home=true
    adb shell am force-stop "$launcher_package"
    timeout 60 adb shell am start -W -n "$launcher" -a android.intent.action.MAIN -c android.intent.category.HOME
  elif [[ "$focus" == *" $launcher_package/"* ]]; then
    break
  fi
  sleep 1
done
if [[ -z ${launcher_package:-} || "${focus:-}" != *" $launcher_package/"* ]]; then
  echo "::error::Emulator HOME was not ready: resolved=${launcher:-unknown} focus=${focus:-unknown}"
  exit 1
fi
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
# Disposable emulator only: avoid timeout/lock between test cases, without
# disabling explicit sleep/wake and background lifecycle tests.
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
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
adb shell am instrument -w -r -e notClass com.frame.eclipse.AuthorizedSourceTest,com.frame.eclipse.UpgradeTest "$runner" | tee evidence/device-tests.txt
mkdir -p evidence/screens
adb pull /sdcard/Download/frame-qa/. evidence/screens/ >/dev/null 2>&1 || true
result=$upgrade_result
if adb exec-out run-as "$pkg" cat files/frame-direct-timings.csv > evidence/direct-timings.csv; then
    cat evidence/direct-timings.csv
else
    result=1
fi
python3 tools/frame-timings.py evidence/screens > evidence/frame-timings.json || result=1
python3 tools/check-device-results.py evidence/device-tests.txt tools/baseline-device-tests.txt tools/core-device-tests.txt || result=1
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
