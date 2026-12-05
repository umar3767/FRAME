#!/usr/bin/env bash
# Stage the fixed upstream Python zipapp as an Android resource at build time.
set -euo pipefail
version=${1:?version}
checksum=${2:?sha256}
out=${3:?raw resource}
cache=${FRAME_SOURCE_CACHE:-${GRADLE_USER_HOME:-$HOME/.gradle}/frame-sources}
mkdir -p "$cache" "$(dirname "$out")"
source_file="$cache/yt-dlp-$version"
verified() { printf '%s  %s\n' "$checksum" "$1" | sha256sum --check --status; }
if [[ ! -f "$source_file" ]] || ! verified "$source_file"; then
    part=$(mktemp "$cache/yt-dlp.XXXXXXXX")
    trap 'rm -f "$part"' EXIT
    curl --proto '=https' --proto-redir '=https' --fail --location --silent --show-error --retry 3 \
        "https://github.com/yt-dlp/yt-dlp/releases/download/$version/yt-dlp" -o "$part"
    verified "$part"
    mv "$part" "$source_file"
fi
cp "$source_file" "$out"
verified "$out"
