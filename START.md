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

## Execution preflight (every new task, not every edit)
- Confirm the branch/HEAD descends from the handoff branch. If the cloud task starts on main, fetch and switch to the current approved codex branch or a task branch based on it before any edit. Never merge main automatically.
- Read the last checkpoint and active GitHub Actions result. The initial verification is [48553086899](https://github.com/umar3767/FRAME/actions/runs/48553086899); do not rerun a long CI unnecessarily if its exact source/build/test inputs match. The documentation-only commits are not new application binaries.
- Check exact requirements IDs and no missing rows: QA_TRACEABILITY D01–10, V01–12, A01–11, L01–10, S01–09, X01; QA_AUDIT_CASES R01–36; QA_APPROVALS U01–31. Use csv parser (UTF-8 BOM and semicolon delimiter), not naïve split. Preserve IDs as evidence fields evolve. Reconcile original named tests, not just count; retain all 20 baseline instrumentation scenarios and migrations.
- Current build toolchain from source/CI: JDK 17, compile/target SDK 36, build-tools 35.0.0, NDK 28.2.13676358, Gradle wrapper and pinned dependencies. Verify actual tool versions; use the existing GitHub-hosted verification workflow for KVM/Android emulator and native builds if the Codex Cloud VM lacks SDK, NDK, disk or KVM. No secrets in cloud environment; production signing only via existing protected GitHub environment after explicit authorization. No automatic unverified native binaries or upgrades.
- Before context limit or closing task, commit and push the coherent checkpoint when authorized on the task branch; report the exact branch/commit/CI URL. If push is unavailable, preserve the same task or open a PR toward the working branch (not main) where supported; tell owner how to review/merge. Never imply uncommitted changes survived a new task.
- Owner-only workflow and prompts: CODEX_PHONE.md. This is not a new source of product requirements.
