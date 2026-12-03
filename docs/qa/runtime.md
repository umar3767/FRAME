# Android runtime audit

The baseline uses API 26–36, JDK 17, Kotlin 2.2.0 and AGP 8.11.1 with Gradle 8.13. UI, data, playback and acquisition are packages in a single application module. The debug package has a separate .preview suffix. No broad storage permission. Android backup disabled. Imported copies live in private files and survive normal same-signer upgrades.

Maven Central publishes youtubedl-android 0.18.1. Its README mentions Python 3.8, while the arm64 AAR actually contains libpython3.12.so. Its bundled zipapp declares yt-dlp 2025.11.12 (335653be82d5ef999cfc2879d005397402eebec1) and contains yt_dlp_ejs solver resources. Current upstream expects Python 3.11+ and recommends FFmpeg, ffprobe and a supported external JS runtime for YouTube. FRAME does not request remote components or enable challenge solving. Restricted sources return an error. Public HTTPS media and local import are separate paths. Never infer remote-source success from the owned fixture.

| Maven Central artifact | SHA-256 |
|---|---|
| library-0.18.1.aar | 579b5fb480892b1abc2b218c2089699d52759cc8d7ba256bf876453f0365faef |
| ffmpeg-0.18.1.aar | 0a87ffa6cf912b0fe76c1a99b9107f543ee2f247935fae2c71f0822eb7bc5f49 |

ARM64 and x86_64 are selected. Host readelf found 0x4000 LOAD alignment on the packaged arm64 FFmpeg front end. Nested libraries and device execution require separate verification. The installed app runs native executables from nativeLibraryDir with fixed argument vectors. Downloads of runtime executables are disabled. The instrumentation fixture uses generated test images and an audible 440 Hz sine wave.

GPL wrapper and FFmpeg build options require corresponding source and third-party license review before distribution of a signed release. AndroidX uses Apache-2.0, Kotlin Apache-2.0, OkHttp Apache-2.0. See [wrapper source](https://github.com/yausername/youtubedl-android/tree/0.18.1), [yt-dlp](https://github.com/yt-dlp/yt-dlp), [EJS requirements](https://github.com/yt-dlp/yt-dlp/wiki/EJS), [page sizes](https://developer.android.com/guide/practices/page-sizes).
