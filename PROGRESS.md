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
Next: P00. Read all docs, inspect repo, establish dependency versions and actual Android environment. Do not spend entire session on theoretical design. If engine blocked, document and implement independent modules, while retaining P00/P04 critical gate. Visual references not in repo; attach approved final home and eight-screen board to Codex or store them under docs/design/reference if user provides; written DESIGN.md is fallback. Package ID/minSdk suggested, not frozen until P00. Signing key not configured; never create/commit secret or claim signed final. User uses Android phone only.
## Required checkpoint after each milestone and before context limit
Append concise entry: UTC date; phase; status; branch/commit; files/modules changed; requirement IDs; exact commands and outcomes (including failed checks); evidence links/paths; dependencies and decisions; bugs/severity; next exact command/action; remaining user-only blockers. Update phase table based on real evidence; retain earlier history. Maintain docs/qa/traceability.md and docs/qa/release-report.md when implementation begins. If task interrupted, save/commit coherent work on working branch and log what is uncommitted or incomplete; no fake completion.
## Completion state
G0–G5: NOT RUN. App status: NOT READY. APK: none. CI: not configured. Reference images: not in repo. Owner device tests: NOT RUN. Current documentation upgrade does not change any app code.
