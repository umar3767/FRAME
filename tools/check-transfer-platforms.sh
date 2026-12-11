#!/usr/bin/env bash
# Exercise both production scheduler entry points on fresh Android installations.
set -euo pipefail
: "${ANDROID_HOME:?Android SDK required}"
: "${RUNNER_TEMP:?ephemeral CI workspace required}"
sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
avdmanager="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
emulator="$ANDROID_HOME/emulator/emulator"
results=evidence/transfer-platforms
mkdir -p "$results"
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d "$RUNNER_TEMP/frame-transfer-avds.XXXXXXXX")

run_platform() (
    set -euo pipefail
    local api=$1 pkg="system-images;android-$1;google_apis;x86_64" name="frame-api-$1"
    local report="$results/$api" pid="" installed_here=false
    mkdir -p "$report"
    export ANDROID_SERIAL=emulator-5580
    cleanup() {
        if [[ -n "$pid" ]]; then
            adb emu kill >/dev/null 2>&1 || true
            kill "$pid" 2>/dev/null || true
            wait "$pid" 2>/dev/null || true
        fi
        "$avdmanager" delete avd --name "$name" >/dev/null 2>&1 || true
        if [[ "$installed_here" == true ]]; then
            "$sdkmanager" --uninstall "$pkg" >/dev/null || true
        fi
    }
    trap cleanup EXIT
    if [[ ! -f "$ANDROID_HOME/system-images/android-$api/google_apis/x86_64/package.xml" ]]; then
        installed_here=true
        "$sdkmanager" "$pkg"
    fi
    "$avdmanager" create avd --name "$name" --package "$pkg" --device pixel_2 <<< no
    "$emulator" -avd "$name" -port 5580 -no-window -no-snapshot -noaudio -no-boot-anim \
        -gpu swiftshader_indirect -cores 2 -memory 2048 -partition-size 2048 > "$report/emulator.log" 2>&1 &
    pid=$!
    timeout 480 bash -c 'until [[ $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r") == 1 ]]; do sleep 3; done'
    adb shell input keyevent KEYCODE_WAKEUP
    adb shell wm dismiss-keyguard
    adb shell getprop ro.build.fingerprint > "$report/fingerprint.txt"
    [[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == "$api" ]]
    adb install apks/app-debug.apk
    adb install apks/app-debug-androidTest.apk
    if (( api >= 33 )); then
        adb shell pm revoke com.frame.eclipse.preview android.permission.POST_NOTIFICATIONS
        adb shell dumpsys package com.frame.eclipse.preview > "$report/package.txt"
        grep -F 'android.permission.POST_NOTIFICATIONS: granted=false' "$report/package.txt"
    fi
    local class=com.frame.eclipse.TransferTest
    local methods=(localQueuePublishesOnlyVerifiedMp3AndPreservesSource confirmedRemoteJobRequestsItsOriginalLinkAfterProcessLoss)
    printf "$class#%s\n" "${methods[@]}" > "$report/expected.txt"
    timeout 300 adb shell am instrument -w -r -e class "$class" \
        com.frame.eclipse.preview.test/androidx.test.runner.AndroidJUnitRunner > "$report/instrumentation.txt"
    python3 tools/check-device-results.py "$report/instrumentation.txt" "$report/expected.txt"
)

result=0
for api in 26 31 33 34; do
    # Each fresh AVD releases its system image and userdata before the next install.
    set +e
    run_platform "$api"
    status=$?
    set -e
    if (( status != 0 )); then
        echo "::error::Android API $api transfer checks failed with exit code $status"
        result=1
    fi
done
exit "$result"
