# QA — FRAME
All tests below initially NOT RUN. Record exact commands, environment/API/ABI, commit, actual outcome and evidence path. PASS only after execution; BLOCKED with reason and reproduction; SKIP only with explicit justification, never silently count as pass. No private user URLs/credentials in logs.
| ID | Acceptance |
|---|---|
| Q00 | Clean checkout Gradle wrapper build, lint, unit tests, dependency provenance/license; engine feasibility real authorized media Android MP4+MP3; report codec probe. |
| Q01 | All screens real data and genuine empty/loading/error states, Russian labels, offline cold start, 320/360/430dp, font 1.3x, light/dark, TalkBack, system insets. |
| Q02 | Paste/share valid link, malformed/unsupported links, metadata failure, real available resolutions, MP3 no bitrate, unknown/estimated size accurately labeled. |
| Q03 | Authorized MP4 video+audio, MP3 actual codec, local MP4→MP3, Unicode/long titles, duplicate name, large file bounded memory, corrupted file. |
| Q04 | Persistent queue, playlist selection for allowed sources, cancel, supported pause/resume, network loss/recovery, retry bounds, Wi-Fi-only, offline, low storage, denied/revoked URI, foreground service timeout and recovery. No false 100%. |
| Q05 | Library search/sort/filter/favorite/history/multiselect, import/export rename/delete confirmation, no folders/playlists, missing file reconcile, no cache cleanup deleting media. |
| Q06 | Video landscape/portrait/aspect, subtitles if available, ±10s double-tap, hold right/left restore prior speed, cancellation/multitouch, scrub preview where supported, pinch/reset, lock/unlock, speeds, last position. No volume/brightness gestures. |
| Q07 | Video pauses screen off AND app background; no unintended audio continuation/PiP/resume on unlock; audio remains playable after lock/background, system notification and Bluetooth actions, audio focus/noisy, sleep timer, queue/repeat/shuffle/speed/position, equalizer fallback. |
| Q08 | Process death/rotation, app restart, DB migration, signed N→N+1 update preserves files/preferences/progress; cancellation cleans staging only. |
| Q09 | Visual screenshots home/library/downloads/format sheet/audio/video/mini/settings/splash/icon; compare approved reference; measure frame timing, no flashing/overshoot, reduced motion, rapid tap/transition interruptions. |
| Q10 | Release APK signature/ABI/version/hash, secret scan, no ads/analytics/account, install on actual user device, authorized-source end-to-end smoke and airplane mode playback. |
## Evidence
Use deterministic locally generated/owned test media for unit/instrumentation/CI; external integration test separate and disclose variability. Suggested commands after project exists: ./gradlew lint test assembleDebug; ./gradlew connectedDebugAndroidTest when device available; signed release build with secrets. Capture real screenshots and device model/API, no mock screenshot as runtime evidence. Device-only tests by owner from phone: install APK, import test files, lock screen for 5 min audio and verify controls; play video and lock, confirm stopped; toggle airplane mode and verify local playback; resume after network interruption; upgrade signed APK and verify prior media. Record results before release designation.
