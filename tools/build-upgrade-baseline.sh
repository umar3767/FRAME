#!/usr/bin/env bash
set -euo pipefail
# Build the actual previous app with the same runner-owned preview certificate.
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
mkdir -p evidence/upgrade
cp "$worktree/app/build/outputs/apk/debug/app-debug.apk" evidence/upgrade/previous.apk
tools/verify-apk.sh evidence/upgrade/previous.apk com.frame.eclipse.preview evidence/upgrade
grep -F "versionCode='2'" evidence/upgrade/manifest.txt
diff <(grep 'certificate SHA-256 digest:' evidence/package/signature.txt) \
     <(grep 'certificate SHA-256 digest:' evidence/upgrade/signature.txt)
