# FRAME ECLIPSE
Private Android offline media player and authorized media downloader. Russian UI, no ads, no account, no backend. Android implementation and QA are in progress on `feature/frame-android`. Status: PREVIEW, not a final release.

## Current verified preview
- [Android 0.2.6 build and test results](https://github.com/umar3767/FRAME/actions/runs/47472828781): build and Android device jobs passed (18 instrumented tests; two upgrade checks); the separate YouTube integration gate failed.
- [Installable preview ZIP](https://github.com/umar3767/FRAME/actions/runs/47472828781/artifacts/15912512710) — extract `app-debug.apk` on Android after signing in to GitHub.
- [Current acceptance report](docs/qa/release-report.md). Physical-device validation, visual acceptance, YouTube integration and permanent signing are still open.

## Start or resume development
1. Select this repository in Codex.
2. Send: «Прочитай AGENTS.md и START.md. Реализуй FRAME по всей документации и визуальным эталонам до проверенного APK. Продолжай автономно.»
3. See [START.md](START.md) for full execution and resume contracts.

## Source of truth
- [FRAME_MASTER.md](FRAME_MASTER.md) — functional and engineering requirements.
- [DESIGN.md](DESIGN.md) — ECLIPSE visual/motion specification.
- [Approved reference pack](docs/design/reference/README.md) — both image previews, vector layouts and exact tokens.
- [QA.md](QA.md) — test and readiness gates.
- [PROGRESS.md](PROGRESS.md) — current checkpoint.
- [Phone-only delivery](docs/PHONE_DELIVERY.md) — CI, APK signing and installation process.

No final signed release APK is available yet. No manual file uploads are required to resume.
