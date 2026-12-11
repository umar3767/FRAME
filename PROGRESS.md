# FRAME MASTER 3.1 · текущая точка продолжения

Рабочая ветка `codex/frame-master-3.1`. Активен N01 CORE. Исторические записи ниже отражают состояние на момент соответствующей проверки. Актуальные результаты дописываются в конце.

## История проверки

### Подготовка · 2026-12-10
Phase: environment preparation, N00 NOT RUN. MASTER 3.1 approved; application implementation not started. All new acceptance rows NOT RUN. Work branch codex/frame-master-3.1 is based on 9ce7944408ceea6c123c8b25a809627ab0acb26e (planning/frame-next). Application source, tests, build scripts and package identity unchanged. Existing workflows preserved; added isolated `.github/workflows/frame-codex-check.yml` (read-only permissions, no release signing/publishing). Initial verification [run 48553086899](https://github.com/umar3767/FRAME/actions/runs/48553086899) observed IN PROGRESS; job 149174987001 steps 1–11 succeeded, including source scan, wrapper validation, build-preview (lint/unit/debug/instrumentation APK build) and debug APK verification. Step 12 fixture upgrade preparation in progress at last read; emulator, external sources and artifact delivery not yet established. Run is for commit aa207d6df836e95a9de613d29609948156d9c7de; not accepted until actual results and evidence reviewed. This run is not the complete N00 or production upgrade test.
Historical baseline: private prerelease v0.4.0, versionCode 14, com.frame.eclipse, FRAME; existing permanent signer. [APK release](https://github.com/umar3767/FRAME/releases/tag/v0.4.0); [baseline CI](https://github.com/umar3767/FRAME/actions/runs/48521945493). Historical build/lint/unit/signature and 20/20 instrumentation, 2 fixture upgrades, permitted W3C direct MP4/MP3 PASS; YouTube and Blender external tests did not pass; owner general confirmation only. Actual published N→exact candidate, phone QA, visual assets, current upstream/runtime and speed/performance verification outstanding. S08 private update metadata channel unresolved. Verify these historical facts at N00; do not repeat signing setup without evidence.
History preserved at pinned base 9ce7944408ceea6c123c8b25a809627ab0acb26e: old PROGRESS.md, DESIGN.md, docs/FRAME_NEXT_PREPARATION.md, docs/design/reference/*, docs/qa/* and docs/PHONE_DELIVERY.md. Read specific historical evidence only when necessary.
Next: owner authorizes implementation; run N00 from START.md. Review initial verification run first; use isolated Codex verification workflow for future code commits, never publish a stale SAND/foundation artifact. Debug fixture upgrade is not the actual signed release upgrade. Update checkpoint with revision, test command, real outcome/evidence, next phase and blocker at every milestone.

Handoff finalization: owner guide CODEX_PHONE.md and original-reference upload/check instructions added. Full originals are available separately to the owner, compact previews remain in Git. No source implementation, cloud-account configuration, production signing or release publication done. The one-time Codex Cloud environment publishing is owner-only. Start N00 after owner sends the implementation prompt; a missing visual original blocks final visual acceptance, not N00/N01/N02.

## N00 · рабочая ветка codex/frame-master-3.1, разрешение на реализацию получено

Исходный HEAD и remote ref 6abba29ca6b4635a25e0fe0e1c80347981971735. Тег v0.4.0 указывает на 9ce7944408ceea6c123c8b25a809627ab0acb26e. Проверен фактический APK из private release: `gh release download v0.4.0`, `sha256sum -c SHA256SUMS.txt`, `tools/verify-apk.sh` прошли. SHA-256 b56f2e77da6aca29d62c910870979837a83fea24e5a0d3df45d41755a934b3f6, сертификат 9b980644a1f178c6e41b07db344c0860fb01596a838726f6ec9fa7051507c50f, com.frame.eclipse / 14 / 0.4.0, ARM64 и x86_64. Проверены выравнивание и отсутствие debuggable.

Прямая загрузка LAME по URL из tools/build-engine.sh с переходом на yer.dl.sourceforge.net вернула HTTP 200, 1524133 байта, sha256sum подтвердил ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e. Архив помещён в кэш исходников. На Cloud JDK 17, SDK 36, NDK 28.2.13676358, нет /dev/kvm.

[Исходная проверка aa207d6](https://github.com/umar3767/FRAME/actions/runs/48553086899/job/149174987001) завершена FAILURE. Между ней и 6abba29 только документация. По job log: build/lint/unit, проверка debug APK, эмулятор, 20 deterministic и два одиночных fixture-upgrade теста прошли. W3C PASS, YouTube и Blender FAIL. Пять загрузок artifacts завершились ошибкой квоты. Исторический вывод не содержит результата каждого метода. В tools/baseline-device-tests.txt зафиксированы все 20 исходных имён, для новых проверок CI сверяет каждое со статусом AndroidJUnitRunner. Проверен точный состав ID в трёх CSV (53+36+31). Приёмочные статусы не повышены.

Карта исходников для дальнейшей трассировки: D01–03/D10 — MainActivity, Engine, FormatSheet, DeviceFlowTest; D04–09 — Formats, HttpMedia, TransferService, Catalog, HttpMediaTest/TransferTest/CatalogTest; V01–12 — VideoScreen/DeviceFlowTest; A01–11/X01 — AudioScreen, AudioService, MainActivity, PlaybackLifecycleTest; L01–10 — CollectionScreens, MediaRepository, CatalogTest; S01–09 — PreferencesScreen, Preferences, FrameTheme, UpgradeTest и проверка реальной подписи. Наличие исходников не доказывает соответствия требованиям.

Открыты исходные внешние ошибки, квота артефактов, S08, физическая проверка и два полноразмерных оригинала. Workspace: baseline Gradle запущен с командами из START.md плюс assembleDebugAndroidTest. Продолжение: N01, приоритет целостности файлов, гонок и восстановления; CI только frame-codex-check.

### N01 · промежуточный коммит CORE

База 6d24cf1 (оригиналы владельца поверх N00 85fddc5). Оба файла проверены на точное совпадение SHA-256 из references/originals/README.md: PLATINUM 1536×1024, D 387×387. Блокер отсутствующих оригиналов снят. Сравнение с реальными экранами ещё предстоит.

Room v4 с auto-migration от v3 сохраняет историю и очередь. Команды UI и уведомлений привязаны к попытке. Задержка retry хранится в БД, другие готовые работы проходят во время backoff. Для недостатка места есть WAITING_STORAGE. Журнал и переход VERIFYING→PUBLISHING записываются вместе; решение о публикации защищено от поздней отмены, назначение SAF перечитывается и сверяется по длине и SHA-256. Сбой при неоднозначном создании документа останавливает повторное создание. Очистка обложек ограничена файлами кэша, не следует по ссылкам. Добавлены пять Android-регрессий для очереди, сохранения и кэша. Схемы v1–v3 и исходные сценарии сохранены.

На этом коммите автоматические результаты N01 ожидаются. `git diff --check` прошёл. Схема 4 сгенерирована KSP. Первая промежуточная компиляция совпала с редактированием enum/ресурсов: KSP и R не содержали WAITING_STORAGE. Полный повтор со стабильными входами запущен. Для локальной проверки кода взяты четыре native-библиотеки из текущей локальной сборки неизменённых tools/build-engine.sh и NDK; CI собирает их из исходников. Остаются проверки миграций/SAF, маршрутизации Wi-Fi, внешних источников и остальные критерии N01. Следующий шаг: сверить lint/unit/build и именованные результаты эмулятора, продолжить N01.

### N01 · возобновление с edd987d7409d13f8f0bb95531ab6aa0d53fb13c2

В [проверке исходной линии 85fddc5](https://github.com/umar3767/FRAME/actions/runs/48563781783/job/149212869708) все 20 именованных детерминированных Android-сценариев получили PASS, W3C PASS, Blender и YouTube FAIL. Квота GitHub помешала выгрузить artifacts. Локальная исходная сборка (без изменений кода относительно 6abba29) завершилась BUILD SUCCESSFUL: lintDebug, testDebugUnitTest, assembleDebug, assembleDebugAndroidTest.

В [CI edd987d](https://github.com/umar3767/FRAME/actions/runs/48565167936/job/149217835408) и локально compileDebugAndroidTestKotlin упал в CatalogTest: RoomDatabase 2.7.2 не реализует Closeable. Исправлено в регрессии retry: оба экземпляра базы закрываются явно в finally; отдельное открытие и все проверки очереди сохранены. CI этого исправления должен подтвердить сборку и исполнение новых методов. N01 остаётся открыт.

### N01 · сеть, частные ссылки и подтверждение очереди

`3a1831e`: после исправления Room полный локальный Gradle (assembleDebugAndroidTest, lintDebug, testDebugUnitTest, assembleDebug) прошёл, 12/12 JVM. [Android CI](https://github.com/umar3767/FRAME/actions/runs/48623334028) на момент записи дошёл до эмулятора. Для внешних ошибок исходной линии проверен job log: ownerSuppliedYouTube получил отказ источника, blenderPublishedFile — источник удалён/недоступен. Исходные URL и обязательный gate сохранены.

`2f5ffdd`: DNS и HTTP-сокеты привязаны к одному Android Network, потеря маршрута отменяет его вызовы, неоднозначный VPN/cellular исключён из Wi-Fi-only. Native extractor в режиме «Только Wi-Fi» даёт явную причину ограничения. Retry-After (секунды/HTTP-date) не сокращается ручным retry. Полный локальный Gradle PASS, 13/13 JVM.

`b30d575`: Room v5 заменяет чувствительные параметры прямых ссылок отпечатком, сохраняет задачи v4, запрашивает точную исходную ссылку после потери оперативной памяти. Подтверждения плейлиста транзакционные, с устойчивым ID и порядком. Отмена прерывает активный сетевой вызов. Полный локальный Gradle PASS, 14/14 JVM. Тесты миграции, гонок и повторного чтения назначения собраны в Android test APK, runtime ожидается.

Добавлена защита удаления/экспорта/конвертации активного файла, восстановление при разрыве между переименованием и удалением строки, отчёт при частичном групповом удалении. CI требует 20 исходных и 12 новых Android-сценариев по именам. Полная матрица N01, включая реальный SAF/USB, API-зависимые лимиты ОС и физическую смену маршрутов, остаётся открыта.

### N01 · результаты эмулятора для 289b254d119a64e22cbf5011e5783a678abc2423

[GitHub Actions](https://github.com/umar3767/FRAME/actions/runs/48625667809/job/149435578247): build-preview и проверка debug APK прошли. В детерминированном прогоне 32 сценария, одна ошибка. HttpMediaTest получил IOException("Canceled") от OkHttp при отменённом coroutine job. Два теста установки также не прошли: тестовый APK вызывал изменённую Kotlin-сигнатуру publish на предыдущем APK, поэтому preparePreviousInstall получил NoSuchMethodError и verifyUpdatedInstall не нашёл запись. То же нарушение совместимости есть в [3a1831e](https://github.com/umar3767/FRAME/actions/runs/48623334028/job/149427231609). Старую сигнатуру восстановили отдельной перегрузкой; сетевую ошибку после отмены теперь классифицирует состояние coroutine job. W3C PASS; YouTube ограничил доступ, Blender недоступен. Все 5 upload-artifact упали на квоте; artifacts API вернул 0. Локальный полный Gradle для 289b254 завершился BUILD SUCCESSFUL, 14/14 JVM. Следующая проверка должна подтвердить оба исправления на эмуляторе.

### N01 · планировщик Android

Удалённые передачи API 34+ используют user-initiated JobScheduler, системное уведомление и выданный заданию Network для HTTP/DNS. Локальные задачи API 35+ используют mediaProcessing FGS, младшие версии — совместимый dataSync FGS. Оба механизма используют существующую очередь, CAS попытки и общий mutex. При потере сети и остановке действует проверка поколения. Компонент UIDT отключён ресурсом до API 34. Для реального прогона добавлен именованный тест раздельного claim. Итого обязательны 33 детерминированных сценария. Варианты API 26/31/33/34/35+, Task Manager stop и физическая смена сети ещё требуют runtime-подтверждения. Для ранней редакции lint указал на объявление класса UIDT при minSdk 26; исправлена доступность компонента и добавлена явная проверка API в коде.

### N01 · восстановление при отзыве доступа к папке

Для 21d9b67b22124fecb3b8629528060914cf264dad локальный Gradle завершился BUILD SUCCESSFUL, 14/14 JVM. [Проверка точного коммита на эмуляторе](https://github.com/umar3767/FRAME/actions/runs/48700039973). Через 2d9b08f добавлены реальные проверки планировщика/конвертации на API 26, 31, 33 и 34 в том же read-only workflow. Для API 33+ в дополнительном прогоне уведомления явно запрещены. Основной эмулятор — API 35. Скрипт сохраняет fingerprint и исходный instrumentation-отчёт отдельно для каждой версии. На момент записи эти дополнительные runtime-проверки ещё не выполнены.

При ошибке внешнего назначения пользователь теперь может явно выбрать сохранение уже проверенных байтов в медиатеку FRAME. До подтверждения назначение сохраняется; ранее созданная внешняя копия сохраняется. Регрессия проверяет поколение задачи, сохранность байтов и повторное действие. Для этого дерева локально пройдены lintDebug, 14/14 JVM, assembleDebug и assembleDebugAndroidTest. 35 имён (20 исходных и 15 CORE) требуются на основном эмуляторе.

### N01 · принадлежность файлов при удалении

База b7e6a2f1d22f7213dfba4631fbc22a178fb661c3. Room v6 записывает намерение удалить конкретный файл до переименования. Восстановление возвращает файл живой записи или удаляет остаток завершённой операции только при наличии журнала. Неизвестные файлы старой версии остаются на месте. Очистка staging не следует по символьным ссылкам. Добавлен 36-й именованный Android-тест с внешним контрольным файлом.

Проверено локально для дерева этой записи: `:app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest` — BUILD SUCCESSFUL, 14/14 JVM. Два [прогона UIDT](https://github.com/umar3767/FRAME/actions/runs/48700039973) и [восстановления SAF](https://github.com/umar3767/FRAME/actions/runs/48700889968) ещё выполнялись при записи. Следующий шаг — проверить исходы на устройстве, состояние очереди при ограничениях ОС и ожидании Wi-Fi. Готовность и прохождение 120 позиций не подтверждены.

### N01 · ожидание системного маршрута до claim

После 7099e36 рабочая очередь API 34+ передаёт Android условие Wi-Fi либо любого разрешённого интернет-маршрута. Отложенные удалённые задачи отображают причину ожидания без расхода попытки; локальные задачи и ручные паузы исключены. При изменении настройки из интерфейса пересматривается требование планировщика. Остановка записывает состояние текущего поколения до освобождения общего mutex. Для регрессии добавлен 37-й именованный тест. Локально прошли lint (0 ошибок, 33 предупреждения), 14/14 JVM и сборка обоих debug APK. Для независимой работы N02 далее — устранить повторное извлечение метаданных, пока CI выполняет проверки CORE.
