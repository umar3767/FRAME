# FRAME · отчёт о приёмке Android

Состояние — PREVIEW. На Android 15 установлена и испытана версия 0.2.3, versionCode 5, из коммита 1b7bf9967b6321bec9c21324d989483437646f73. Ветка feature/frame-android. [PR №1](https://github.com/umar3767/FRAME/pull/1) · [Испытанный APK внутри ZIP](https://github.com/umar3767/FRAME/actions/runs/47349539352/artifacts/15848897803) · [Журналы Android, снимки и запись](https://github.com/umar3767/FRAME/actions/runs/47349539352/artifacts/15850719354)

| Критерий | Результат | Открытая часть |
|---|---|---|
| G0 · требования | Для 52 обязательных функций и X01 есть строки с привязкой к исходникам. Ссылки в матрице проверены. | Полная положительная и отрицательная приёмка по каждой функции. |
| G1 · сборка | На чистом GitHub-хосте прошли сборка, Lint и модульные тесты. Проверены APK с двумя ABI, выравнивание всех 294 ELF, подпись и отсутствие находок Gitleaks. | Итоговая проверка ревизии релиза. |
| G2 · работа на Android | Из прямой ссылки на трейлер W3C получены и проверены MP4 480p и MP3. Прошли преобразование локального файла, защита от публикации неверной длительности, восстановление и тесты Room. В авиарежиме при погашенном экране позиция MP3 продвинулась на 301170 мс, прошли системная пауза и команды медиакнопок. | YouTube ограничил доступ к ролику владельца. Прямая ссылка Blender недоступна. Для видео требуется закончить сценарий блокировки и сворачивания. |
| G3 · ECLIPSE | Сохранены снимки главной, медиатеки, видео и панели MP4/MP3. Сделана отдельная запись навигации после замера кадров. | Полный набор экранов, крупный шрифт и TalkBack. На программном рендерере при 786×1704 за 20 переходов 133 из 199 кадров опоздали, p95 относительно срока кадра +36,49 мс, кадров дольше 700 мс нет. |
| G4 · подпись и обновление | При установке preview с versionCode 5 поверх 2 сохранились исходные байты, избранное, история, позиция и настройка. | Постоянный сертификат com.frame.eclipse, обновление с ним и публикация подписанного релиза. GitHub API вернул 403 при создании frame-release. |
| G5 · телефон владельца | Предоставлен установочный preview и проверочный сценарий. | Фактический результат на телефоне владельца. |

В установленном пакете com.frame.eclipse.preview прошли 10 из 12 детерминированных инструментальных тестов. Два сбоя относятся к UI-проверкам кнопки паузы и подтверждения загрузки. В отдельных прогонах проверены оба этапа обновления и внешний источник W3C. Для MP4 ffprobe подтвердил 33003 мс и размер 11053550 байт, для MP3 — 33048 мс и 755691 байт. SHA-256 установленного CI APK 801c0c79e0176133a9a78fca5cebfdb6e6903f1459f6804648d0307850f8d98e. Минимальная версия Android 8.0, поддерживаемые ABI arm64-v8a и x86_64. [Результаты сборки и сертификат](https://github.com/umar3767/FRAME/actions/runs/47349539352/artifacts/15848823285)

Версия 0.2.4 исправляет оба сценария UI. Результаты последующих запусков публикуются с каждой ревизией. Контрольная сумма и сертификат локальной сборки и сборки CI учитываются отдельно. [Проверка исправлений](https://github.com/umar3767/FRAME/actions/runs/47401892131)

[Журнал по этапам P00–P07](../../PROGRESS.md) · [Матрица функций](traceability.md) · [Сравнение ECLIPSE](visual-review.md) · [Движок и зависимости](runtime.md) · [Установка и подпись с телефона](../PHONE_DELIVERY.md)

## 2026-12-05 — 0.2.6, versionCode 8

[Run 47472828781](https://github.com/umar3767/FRAME/actions/runs/47472828781), commit [002f40fa](https://github.com/umar3767/FRAME/commit/002f40fa7db4bba6052abd50167a5a0944e5d411). Verified directly from GitHub Actions job logs: Android build, Lint/unit checks, APK verification and device job completed successfully; AndroidJUnitRunner reported OK (18 tests) and both upgrade checks reported OK (1 test) each. The independent authorized-source job failed on ownerSuppliedYouTube. Its script exits before evaluating the direct-source condition when YouTube fails, so do not infer this run's W3C/Blender result from the job summary alone. Previous direct W3C success remains documented above. Overall CI remains FAIL; status remains PREVIEW. [APK ZIP](https://github.com/umar3767/FRAME/actions/runs/47472828781/artifacts/15912512710) · [Device evidence](https://github.com/umar3767/FRAME/actions/runs/47472828781/artifacts/15912409703) · [Build reports](https://github.com/umar3767/FRAME/actions/runs/47472828781/artifacts/15911809307).

0.2.7 adds strict HTTP partial-response validation and range byte-count verification, with a new Android regression test. These changes are pending fresh CI; the 0.2.6 test results do not certify 0.2.7. No release gate was removed. YouTube remains unverified; no access-control workaround was added. G0, G2, G3, G4, G5 remain open.

## 2026-12-05 — 0.2.7 and 0.2.8 follow-up

[0.2.7 run 47536276817](https://github.com/umar3767/FRAME/actions/runs/47536276817): package/build job PASS; two upgrade tests PASS; 18/19 device tests PASS including HTTP integrity regression. The failing device test is libraryPlaybackAndScreens at the sleep-timer action, with UiObjectNotFoundException for a scrollable container. The independent YouTube gate failed. 0.2.8 addresses asynchronous player connection and UI test synchronization without removing any assertion or release gate. Exact UI failure state has not been independently confirmed from an image. 0.2.8 remains unverified until fresh CI completes. No owner-device test or release signing completed; status PREVIEW.

## 2026-12-05 — 0.2.8 / 0.2.9

[0.2.8 CI](https://github.com/umar3767/FRAME/actions/runs/47538103266): build PASS; both upgrade scenarios PASS; 18/19 Android tests PASS. Library/audio UI regression passed. The video pause/resume scenario failed on its 1000 ms timeout; exact transition not distinguishable from previous assertion. YouTube external gate remains FAIL. 0.2.9 introduces redundant foreground-only video lifecycle guards, immediate pause state and diagnostic test stages (including Activity onPause/onResume); retains the one-second deadline measured after actual system state transition. Each external source outcome will be reported separately in device logs. Fresh CI pending. Permanent release signing, full visual acceptance, authorized YouTube test and owner ARM64 validation remain open; PREVIEW only.
