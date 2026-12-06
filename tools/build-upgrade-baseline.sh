#!/usr/bin/env bash
set -euo pipefail
# Build the actual previous app with the same runner-owned preview certificate.
mkdir -p evidence/upgrade
archived="$RUNNER_TEMP/frame-previous/app-debug.apk"
if [[ -f "$RUNNER_TEMP/frame-previous/verified" ]]; then
    printf '%s  %s\n' c5e77fca0e356823f43e40a10efbdeefbbc4cee62762ffbc16f9ca376c0f92c5 "$archived" | sha256sum --check --status
    # AGP also supports XDG and custom Android user directories. Ask the variant that signed the APK.
    ./gradlew --quiet :app:signingReport > "$RUNNER_TEMP/frame-signing-report"
    debug_store=$(awk '/^Variant: / { debug = ($2 == "debug") } debug && /^Store: / { sub(/^Store: /, ""); print; exit }' "$RUNNER_TEMP/frame-signing-report")
    test -f "$debug_store"
    "$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks "$debug_store" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out evidence/upgrade/previous.apk "$archived"
else
    worktree=$(mktemp -d)
    baseline=1ea3336eab3e19ffa4c897e3dd3b853a229fa457
    git worktree add --detach "$worktree" "$baseline"
    trap 'git worktree remove --force "$worktree"' EXIT
    args=()
    if cmp -s "$worktree/tools/build-engine.sh" tools/build-engine.sh &&
       grep -Fq 'ndkVersion = "28.2.13676358"' "$worktree/app/build.gradle.kts" &&
       grep -Fq 'ndkVersion = "28.2.13676358"' app/build.gradle.kts; then
        mkdir -p "$worktree/app/build/generated"
        cp -a app/build/generated/frameEngine "$worktree/app/build/generated/"
        args=(-x :app:buildEngine)
    fi
    (cd "$worktree" && ./gradlew :app:assembleDebug "${args[@]}")
    cp "$worktree/app/build/outputs/apk/debug/app-debug.apk" evidence/upgrade/previous.apk
fi
tools/verify-apk.sh evidence/upgrade/previous.apk com.frame.eclipse.preview evidence/upgrade
grep -F "versionCode='2'" evidence/upgrade/manifest.txt
diff <(grep 'certificate SHA-256 digest:' evidence/package/signature.txt) \
     <(grep 'certificate SHA-256 digest:' evidence/upgrade/signature.txt)
