#!/usr/bin/env bash
# Compare the exact previously delivered signed APK to a new signed candidate.
# Never re-sign either input. This is an identity check, not the device migration test.
set -euo pipefail
old=${1:?Previously published APK}
new=${2:?New signed APK}
sdk="${ANDROID_HOME:?}/build-tools/35.0.0"
expected=com.frame.eclipse
test -f "$old"
test -f "$new"
identity() {
    local apk=$1 badging signer pkg code
    signer=$("$sdk/apksigner" verify --verbose --print-certs "$apk") || return 1
    signer=$(printf '%s\n' "$signer" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')
    [[ "$signer" =~ ^[0-9a-fA-F]{64}$ ]] || return 1
    badging=$("$sdk/aapt" dump badging "$apk") || return 1
    pkg=$(printf '%s\n' "$badging" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
    code=$(printf '%s\n' "$badging" | sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p")
    test "$pkg" = "$expected" || return 1
    [[ "$code" =~ ^[1-9][0-9]*$ ]] || return 1
    if printf '%s\n' "$badging" | grep -q '^application-debuggable'; then
        echo 'Refusing a debuggable production APK.' >&2
        return 1
    fi
    printf '%s %s\n' "${signer,,}" "$code"
}
old_identity=$(identity "$old") || { echo "BLOCKED: invalid previous APK identity." >&2; exit 1; }
new_identity=$(identity "$new") || { echo "BLOCKED: invalid candidate APK identity." >&2; exit 1; }
read -r old_cert old_code <<< "$old_identity"
read -r new_cert new_code <<< "$new_identity"
if [[ "$old_cert" != "$new_cert" ]]; then
    echo 'BLOCKED: signer changed. Do not publish or ask owner to uninstall.' >&2
    exit 1
fi
if (( 10#$new_code <= 10#$old_code )); then
    echo 'BLOCKED: versionCode must increase.' >&2
    exit 1
fi
printf 'Identity PASS: %s; signer SHA-256 %s; versionCode %s -> %s\n' "$expected" "$new_cert" "$old_code" "$new_code"
echo 'Actual N-to-N+1 install and data-retention tests are still required.'
