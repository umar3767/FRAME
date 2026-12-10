# Start FRAME — MASTER 3.1
One task: implement the approved specification into the existing native FRAME, not a new app. Start after the owner authorizes implementation. Do not read superseded design documents.

| Phase | Read MASTER | Exit evidence |
|---|---|---|
| N00 baseline | §0–2, 19–22, A; QA.md | inspect source/head/releases, reproduce baseline build/test/runtime, map IDs to tests, classify blockers, verify branch CI safety |
| N01 CORE | §3,5,19.5 | cancellation/publish race, durable queue/recovery, network/storage/permission/OS chaos, lifecycle/security; regressions pass |
| N02 SPEED | §4,3,5 | singleflight/metadata reuse, actual format/codec, direct/remux/convert, resume validators, comparable performance report |
| N03 PLATINUM foundation | §2,6,17,18; references | design tokens, isolated static wave/mark, two themes, contrast/responsive/real screenshot checkpoint |
| N04 main screens | §7–11,15–16 | home/list library/format/playlist/download/settings/dialog states; no missing actions, Q01–Q05 |
| N05 players | §12–14 | audio/video/mini gestures, lifecycle, background/offline; Q06–Q08 |
| N06 MOTION/IDENTITY | §17–18 | exact D icon, launch, motion interruption, reduced motion, performance/screenshots |
| N07 QA/release | §19–22, A; QA.md | 120 acceptance positions, G0–G5, real source/owner device and actual published upgrade, signed exact candidate, release only after authorization |

Loop per phase: inspect → define tests → small changes → run real tests → fix root cause → record evidence → commit → next phase. Update QA matrices on actual execution only. If blocked, record why and next action; continue independent work without faking PASS. Never merge/publish automatically. 
Use `git status --short`, `git ls-files`, `rg '^##' FRAME_MASTER.md`, targeted `git grep`. Validate actual task names; standard baseline `./gradlew --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug` and applicable `./gradlew :app:connectedDebugAndroidTest`. Never run publish workflows as ordinary checks.
