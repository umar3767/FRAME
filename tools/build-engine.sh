#!/usr/bin/env bash
# Rebuildable LGPL audio/video tools. Only the Android package installer makes the binaries executable.
set -euo pipefail
ndk=${1:?Android NDK directory}
out=${2:?generated jniLibs directory}
cache=${FRAME_SOURCE_CACHE:-${GRADLE_USER_HOME:-$HOME/.gradle}/frame-sources}
mkdir -p "$out" "$cache"
tool="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
grep -q 'Pkg.Revision = 28.2.13676358' "$ndk/source.properties"
fetch() {
    local name=$1 checksum=$2 url=$3
    if [[ ! -f "$cache/$name" ]]; then
        curl --fail --show-error --silent --location --retry 3 "$url" -o "$cache/$name.part"
        mv "$cache/$name.part" "$cache/$name"
    fi
    echo "$checksum  $cache/$name" | sha256sum --check --status
}
fetch ffmpeg-7.1.3.tar.xz f0bf043299db9e3caacb435a712fc541fbb07df613c4b893e8b77e67baf3adbe https://ffmpeg.org/releases/ffmpeg-7.1.3.tar.xz
fetch lame-3.100.tar.gz ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e https://downloads.sourceforge.net/project/lame/lame/3.100/lame-3.100.tar.gz
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
for abi in arm64-v8a x86_64; do
    if [[ "$abi" = arm64-v8a ]]; then arch=aarch64; else arch=x86_64; fi
    build="$work/$abi"
    mkdir -p "$build" "$out/$abi"
    tar -xzf "$cache/lame-3.100.tar.gz" -C "$build"
    tar -xJf "$cache/ffmpeg-7.1.3.tar.xz" -C "$build"
    export CC="$tool/${arch}-linux-android26-clang" AR="$tool/llvm-ar" RANLIB="$tool/llvm-ranlib" NM="$tool/llvm-nm"
    export CFLAGS="-O2 -fPIC -ffile-prefix-map=$build=/usr/src/frame" LDFLAGS="-Wl,-z,max-page-size=16384"
    (
        cd "$build/lame-3.100"
        ./configure --host="$arch-linux-android" --prefix="$build/prefix" --disable-shared --enable-static --disable-frontend --disable-decoder
        make -C libmp3lame -j"${FRAME_BUILD_JOBS:-3}"
        make -C libmp3lame install
        make -C include install
    )
    (
        cd "$build/ffmpeg-7.1.3"
        ./configure --enable-cross-compile --target-os=android --arch="$arch" --cc="$CC" --ar="$AR" --nm="$NM" \
          --ranlib="$RANLIB" --strip="$tool/llvm-strip" --enable-pic --disable-x86asm --disable-autodetect --disable-doc \
          --disable-debug --disable-network --disable-everything --disable-ffplay --enable-ffmpeg --enable-ffprobe \
          --disable-avdevice --enable-avfilter --enable-libmp3lame --enable-protocol=file,pipe \
          --enable-demuxer=mov,mp3,matroska,aac,ogg,flac,wav,mpegts --enable-muxer=mp4,mp3,null \
          --enable-parser=h264,hevc,aac,mpegaudio,opus,vp9,av1,flac,ac3 \
          --enable-decoder=h264,hevc,mpeg4,vp8,vp9,aac,mp3,opus,vorbis,flac,pcm_s16le,ac3,mjpeg,png \
          --enable-encoder=libmp3lame,aac,wrapped_avframe,pcm_s16le --enable-bsf=aac_adtstoasc,extract_extradata \
          --enable-filter=aformat,aresample,anull,format,null,trim,atrim \
          --extra-cflags="$CFLAGS -I$build/prefix/include" --extra-ldflags="$LDFLAGS -L$build/prefix/lib"
        make -j"${FRAME_BUILD_JOBS:-3}" ffmpeg ffprobe
        for name in ffmpeg ffprobe; do
            "$tool/llvm-strip" -o "$out/$abi/lib$name.so" "$name"
            "$tool/llvm-readelf" -lW "$out/$abi/lib$name.so" | awk '$1=="LOAD" && $NF!="0x4000" && $NF!="0x10000" {exit 1}'
        done
    )
    rm -rf "$build"
done
