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
# APKs and upgrade fixtures have already been built. Release space on this dedicated runner.
if [[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]; then
    "$avdmanager" delete avd --name frame-core-api35 || true
    build_ndk="28.2.13676358"
    if [[ -d "$ANDROID_HOME/ndk/$build_ndk" ]]; then
        "$sdkmanager" --uninstall "ndk;$build_ndk"
    fi
    df -h "$RUNNER_TEMP"
fi
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d "$RUNNER_TEMP/frame-transfer-avds.XXXXXXXX")

run_platform() (
    set -euo pipefail
    local api=$1 pkg="system-images;android-$1;google_apis;x86_64" name="frame-api-$1"
    local report="$results/$api" pid="" installed_here=false gpu=swiftshader
    # API 33/34 lost the GLES transport or segfaulted in recent runs.
    # Use the same ANGLE software backend that allowed API 35 core to finish.
    # Keep Android versions, display, notification-denied tests and assertions.
    if (( api >= 33 )); then gpu=swangle; fi
    mkdir -p "$report"
    export ANDROID_SERIAL=emulator-5580
    cleanup() {
        if [[ -n "$pid" ]]; then
            # Collect the actual final emulator state even when ADB or qemu crashes.
            timeout -k 2 10 adb get-state > "$report/final-adb-state.txt" 2>&1 || true
            timeout -k 2 15 adb logcat -d -s AndroidRuntime:E ActivityTaskManager:I > "$report/final-logcat.txt" 2>&1 || true
            tail -n 80 "$report/emulator-$boot.log" > "$report/emulator-tail.txt" 2>/dev/null || true
            echo "Shutting down emulator API $api (pid $pid)"
            timeout -k 2 8 adb emu kill >/dev/null 2>&1 || true
            if ! timeout 20 tail --pid="$pid" -f /dev/null; then
                kill -KILL "$pid" 2>/dev/null || true
            fi
            wait "$pid" 2>/dev/null || true
        fi
        timeout -k 5 60 "$avdmanager" delete avd --name "$name" >/dev/null 2>&1 || true
        if [[ "$installed_here" == true ]]; then
            timeout -k 5 120 "$sdkmanager" --uninstall "$pkg" >/dev/null || true
        fi
    }
    trap cleanup EXIT
    if [[ ! -f "$ANDROID_HOME/system-images/android-$api/google_apis/x86_64/package.xml" ]]; then
        installed_here=true
        "$sdkmanager" "$pkg"
    fi
    "$avdmanager" create avd --name "$name" --package "$pkg" --device pixel_2 <<< no
    booted=false
    for boot in 1 2; do
        echo "Starting API $api, boot $boot"
        "$emulator" -avd "$name" -port 5580 -no-window -no-snapshot -noaudio -no-boot-anim \
            -gpu "$gpu" -feature -Vulkan -cores 2 -memory 2048 -partition-size 2048 > "$report/emulator-$boot.log" 2>&1 &
        pid=$!
        deadline=$((SECONDS + 480))
        while (( SECONDS < deadline )) && kill -0 "$pid" 2>/dev/null; do
            if [[ $(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then
                booted=true
                break
            fi
            sleep 3
        done
        if [[ "$booted" == true ]]; then break; fi
        echo "::warning::API $api did not reach boot completion (boot $boot)"
        tail -n 40 "$report/emulator-$boot.log"
        df -h "$ANDROID_AVD_HOME"
        kill -KILL "$pid" 2>/dev/null || true
        wait "$pid" 2>/dev/null || true
        pid=""
    done
    [[ "$booted" == true ]]
    timeout -k 5 45 adb shell input keyevent KEYCODE_WAKEUP
    timeout -k 5 45 adb shell wm dismiss-keyguard
    timeout -k 5 45 adb shell getprop ro.build.fingerprint > "$report/fingerprint.txt"
    [[ $(timeout -k 5 30 adb shell getprop ro.build.version.sdk | tr -d '\r') == "$api" ]]
    timeout -k 5 120 adb install apks/app-debug.apk
    timeout -k 5 120 adb install apks/app-debug-androidTest.apk
    if (( api >= 33 )); then
        timeout -k 5 45 adb shell pm revoke com.frame.eclipse.preview android.permission.POST_NOTIFICATIONS
        timeout -k 5 45 adb shell dumpsys package com.frame.eclipse.preview > "$report/package.txt"
        grep -F 'android.permission.POST_NOTIFICATIONS: granted=false' "$report/package.txt"
    fi
    local class=com.frame.eclipse.TransferTest
    local methods=(localQueuePublishesOnlyVerifiedMp3AndPreservesSource confirmedRemoteJobRequestsItsOriginalLinkAfterProcessLoss)
    printf "$class#%s\n" "${methods[@]}" > "$report/expected.txt"
    timeout -k 5 300 adb shell am instrument -w -r -e class "$class" \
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
