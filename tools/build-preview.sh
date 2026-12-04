#!/usr/bin/env bash
set -euo pipefail
baseline_commit=1ea3336eab3e19ffa4c897e3dd3b853a229fa457
baseline_hash=c5e77fca0e356823f43e40a10efbdeefbbc4cee62762ffbc16f9ca376c0f92c5
archive_dir="$RUNNER_TEMP/frame-previous"
args=()
mkdir -p "$archive_dir"
if [[ "$GITHUB_EVENT_NAME" == push && "$GITHUB_REF_NAME" == feature/* ]] &&
   gh run download 47296867634 --repo "$GITHUB_REPOSITORY" --name FRAME-preview --dir "$archive_dir"; then
    printf '%s  %s\n' "$baseline_hash" "$archive_dir/app-debug.apk" | sha256sum --check --status
    touch "$archive_dir/verified"
    echo 'Using the checksum-verified, previously installed versionCode 2 APK for the upgrade test.'
    if git diff --quiet "$baseline_commit" HEAD -- tools/build-engine.sh &&
       grep -Fq 'ndkVersion = "28.2.13676358"' app/build.gradle.kts; then
        # These four binaries were compiled from exactly this script, sources and NDK on CI.
        python3 - "$archive_dir/app-debug.apk" <<'PY'
from pathlib import Path
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as apk:
    for abi in ("arm64-v8a", "x86_64"):
        out = Path("app/build/generated/frameEngine") / abi
        out.mkdir(parents=True, exist_ok=True)
        for name in ("libffmpeg.so", "libffprobe.so"):
            (out / name).write_bytes(apk.read(f"lib/{abi}/{name}"))
PY
        args=(-x :app:buildEngine)
        echo "Reusing the four native media tools from $baseline_commit."
    fi
fi
./gradlew --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest "${args[@]}"
