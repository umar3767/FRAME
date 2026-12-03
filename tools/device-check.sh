#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
trap 'adb logcat -d -s FrameEngineTest:I AndroidRuntime:E > evidence/device.log' EXIT
./gradlew :app:connectedDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.frame.eclipse.preview/com.frame.eclipse.MainActivity
sleep 2
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F com.frame.eclipse.preview
adb exec-out screencap -p > evidence/home.png
