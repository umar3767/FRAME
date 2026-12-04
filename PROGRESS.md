# FRAME — execution ledger v2.0
Last verified documentation revision: 2026-12-03. User approved functionality (52 capabilities; exclusions documented), ECLIPSE visual direction, home and screen board, restrained smooth animation. Repository currently documentation only. No app source, build, real tests, signing secrets, or release APK have been produced in this revision. No phase may be marked complete based on this document.
| Phase | Status | Gate / next concrete output |
|---|---|---|
| P00 toolchain & engine feasibility | NOT STARTED | compatible version lock, license/ABI/16KB audit, installed Android spike with authorized MP4/MP3 and actual probes |
| P01 foundation | NOT STARTED | reproducible Gradle wrapper, native navigation/theme/state/Room/CI, tested empty UI |
| P02 library/video | NOT STARTED | import, library ops, offline video, gesture/lifecycle tests |
| P03 audio | NOT STARTED | MediaSessionService, background/lock, queue/timer/EQ/mini-player tests |
| P04 acquisition | NOT STARTED | real adapter, format selection/share, durable queue, conversion, failure recovery |
| P05 remaining features | NOT STARTED | settings, storage, export/history/favorites, update check |
| P06 ECLIPSE visual QA | NOT STARTED | all real screenshots/themes, motion metrics, accessibility, comparison |
| P07 delivery | NOT STARTED | full evidence, signed APK and hash, upgrade, owner device smoke |
## Current checkpoint
Next: P00. Read all docs, inspect repo, establish dependency versions and actual Android environment. Do not spend entire session on theoretical design. If engine blocked, document and implement independent modules, while retaining P00/P04 critical gate. Visual reference previews, supplemental vector layouts and JSON tokens are checked in at docs/design/reference; original full-resolution PNGs are not included. Start using these repository files, no manual attachment required. Package ID/minSdk suggested, not frozen until P00. Signing key not configured; never create/commit secret or claim signed final. User uses Android phone only.
## Required checkpoint after each milestone and before context limit
Append concise entry: UTC date; phase; status; branch/commit; files/modules changed; requirement IDs; exact commands and outcomes (including failed checks); evidence links/paths; dependencies and decisions; bugs/severity; next exact command/action; remaining user-only blockers. Update phase table based on real evidence; retain earlier history. Maintain docs/qa/traceability.md and docs/qa/release-report.md when implementation begins. If task interrupted, save/commit coherent work on working branch and log what is uncommitted or incomplete; no fake completion.
## Completion state
G0–G5: NOT RUN. App status: NOT READY. APK: none. CI: not configured. Reference images: both approved compressed previews in repo; original PNGs not included. Owner device tests: NOT RUN. Current documentation upgrade does not change any app code.

Documentation handoff v2.1: both approved image previews verified against locally encoded Git blob hashes; supplemental vector layout guides, machine-readable tokens and phone delivery procedure added. No implementation or app QA has yet occurred.

## Implementation checkpoint — 2026-12-03 · feature/frame-android
Baseline dd0de91. Reviewed both approved WebPs, both SVGs, tokens and normative documents. Created the native build, Room catalog, local file repository, URL rules, engine spike, owned fixture and the acceptance ledger. Android SDK 36 and build-tools 35.0.0 were obtained from Google's published package index and verified by checksum. Gradle 8.13 distribution SHA-256 verified. Initial Gradle configuration failed with JAVA_COMPILER on the preinstalled JRE. Retrying with Temurin JDK 17. Local /dev/kvm absent. Actual Android probes, release key, remote authorized input and owner smoke remain open. See docs/qa/runtime.md.

## P01–P05 implementation — feature/frame-android
Added native ECLIPSE Compose screens, media import/export and library actions, Media3 video and audio service, foreground transfer service, preferences and migration baseline schema. Initial CI run 47171414830 stopped at sdkmanager not on PATH. Added pinned Android SDK setup. Local Kotlin compilation now succeeds. APK assembly/lint/device QA still pending. Owner supplied the Big Buck Bunny YouTube ID YE7VzlLtp-4 and Blender license page for the external smoke. Cloud proxy refused the YouTube connection (HTTP CONNECT 403); Android execution tracked separately.

## Native and storage fixes
Preview build/test/assemble succeeded locally on JDK 17; APK v0.1.0 verified with apksigner (v2, preview certificate only) and aapt (API 26/36, ARM64 and x86_64). Lint first found two API 27 thumbnail calls and an activity context cast. Added API checks and LocalActivity, reran lintDebug, assembleDebug and unit tests successfully. Implemented journaled indexing, an additive Room 1→2 migration, validator-based HTTP pause/resume and external destination recovery. Replacing prebuilt FFmpeg after nested ARM64 ELF audit, see docs/qa/runtime.md. Pending Android lifecycle/UI, integration and final signature.

## 2026-12-04 · P00/P06 on feature/frame-android
Reconciled f970b4e with GitHub Actions run 47174631827: wrapper, unit tests, both APK builds and lint passed on a clean runner. Android 15 actually ran EngineTest and stopped during the QuickJS help invocation before conversion. The companion frame-qa archive contains the instrumented JUnit and per-test logcat. Replaced help/exit-status inference with execution of a fixed arithmetic expression and a runtime memory/version report. Added real Room publication/claim tests and an installed-app UI flow with owned media, screenshots and width/font checks. Results pending CI. The previous generated 2.json lacked the final resumability columns; synchronized the schema export.

## Transfer, playback and integrity checks
Added legal job transitions, network waiting and Wi-Fi preference wake-up, startup interruption recovery, safer export to an empty destination, range-cached direct metadata reads with a real thumbnail, and paused restoration of the audio queue and transport settings. Added APK tests for migration from the checked-in v1 schema, five-minute locked audio plus media key pause, and separate real-source runs for the supplied YouTube URL and the direct Blender-published MP4. Local lintDebug, testDebugUnitTest, assembleDebug and assembleDebugAndroidTest succeeded on 2026-12-04. Physical-device and release-signature results remain outstanding.
