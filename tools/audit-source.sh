#!/usr/bin/env bash
set -euo pipefail
out=${1:?report directory}
mkdir -p "$out"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
url=https://github.com/gitleaks/gitleaks/releases/download/v8.24.3/gitleaks_8.24.3_linux_x64.tar.gz
curl --fail --silent --show-error --location --retry 2 "$url" -o "$work/scanner.tgz"
printf '%s  %s\n' 9991e0b2903da4c8f6122b5c3186448b927a5da4deef1fe45271c3793f4ee29c "$work/scanner.tgz" | sha256sum --check --status
tar -xzf "$work/scanner.tgz" -C "$work" gitleaks
"$work/gitleaks" git --no-banner --redact --report-format json --report-path "$out/secret-scan.json" .
