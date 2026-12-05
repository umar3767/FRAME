# FRAME — execution ledger v2.0
## Проверенный срез на 4 декабря 2026, ветка feature/frame-android

Исходная документация в main — dd0de91. Реализация и история исправлений доступны в [PR №1](https://github.com/umar3767/FRAME/pull/1). Ветка содержит приложение, CI, тестовые медиа и установочный APK в GitHub Actions.

| Этап | Состояние | Следующий критерий |
|---|---|---|
| P00 | Android runtime собран для ARM64/x86_64. Проверено выравнивание вложенных библиотек. | Установленный APK, реальные MP4/MP3, внешний разрешённый источник |
| P01 | Kotlin/Compose, Room, DataStore, темы, CI и сборка работают | Проверка начальных состояний на Android |
| P02 | Импорт, библиотека, операции с файлами, жесты видео реализованы | Сценарии устройства, ошибки и восстановление |
| P03 | MediaSession, очередь, таймер и EQ реализованы | Пять минут при блокировке, транспорт и взаимодействие с видео |
| P04 | Очередь, проверка результата, обработка сети и журнал публикации реализованы | Отказ источника, повтор, отмена и восстановление частичной загрузки |
| P05 | Настройки, история, экспорт и внешняя папка реализованы | Разрешения SAF, обновление и проверка на устройстве |
| P06 | Экраны и анимации ECLIPSE реализуются | Скриншоты, сравнение, замеры кадров и доступность |
| P07 | Отдельный preview-пакет; подготовлена проверка подписи/ABI/SHA | Постоянная подпись, обновление на месте и отчёт владельца |

## Required checkpoint after each milestone and before context limit
Append concise entry: UTC date; phase; status; branch/commit; files/modules changed; requirement IDs; exact commands and outcomes (including failed checks); evidence links/paths; dependencies and decisions; bugs/severity; next exact command/action; remaining user-only blockers. Update phase table based on real evidence; retain earlier history. Maintain docs/qa/traceability.md and docs/qa/release-report.md when implementation begins. If task interrupted, save/commit coherent work on working branch and log what is uncommitted or incomplete; no fake completion.
## Historical documentation-only handoff at dd0de91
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

## 2026-12-04 · исправление среды проверок Android
Запуски 47249385679 и 47250267775 построили APK, модульные тесты и Lint прошли. Хост второго запуска сообщил: требуется 7372,80 МБ для userdata при доступных 4350,49 МБ. Устройство не загрузилось, поэтому эти запуски не подтверждают поведение приложения. Теперь отдельная чистая машина CI устанавливает готовые APK основного приложения и тестов, записывает их SHA-256, проверяет вывод AndroidJUnitRunner и сохраняет журналы и снимки. Локально также проходят lintRelease, assembleRelease и testReleaseUnitTest. Релизный файл локальной сборки без подписи. Отдельный workflow для постоянной подписи требует владельческого ключа.

## 2026-12-04 · P00, P04, P06 и P07 · preview 0.2.1

Версия базы 3 сохраняет ожидаемую длительность файла и сведения о наличии звука. Для старых записей поля получают безопасные значения при миграции. Публикация проверяет реальную длительность по допуску QA; при сборке MP4 дорожка AAC копируется без повторного кодирования. Для видео без звука выбор MP4 сопровождается пояснением. Добавлены проверки несоответствия длительности, импорта и экспорта через ContentResolver и 20 переходов вкладок с сохранением реальных кадров HWUI. Проверка внешних источников выведена в отдельный обязательный результат CI. Локальные lintDebug, testDebugUnitTest, assembleDebug, assembleDebugAndroidTest прошли. Проверены оба ABI и все 294 ELF в подписанном preview. Отпечатки доступны в docs/qa/release-report.md. Следующий шаг — разобрать журналы свежего хоста Android, исправить фактические ошибки, сверить снимки и продолжить приёмку.

## P02, P04, P06, P07 · проверка обновления приложения

В CI добавлена сборка предыдущего коммита 1ea3336 с тем же preview-сертификатом и проверка обновления установленного приложения с versionCode 2. Тест записывает файл, избранное, позицию и настройку перемотки до замены APK и сверяет их после adb install -r. Проверка постоянного релизного сертификата остаётся отдельной. Добавлены проверки входящих ссылок при холодном и тёплом старте, блокировки и сворачивания видео. Ссылки на один ролик приводятся к его каноническому адресу, параметры прямых ссылок сохраняются. Для маленькой ширины применён отступ 16 dp, добавлены затухание элементов управления видео и отклик при завершении публикации. Compose и инструментальные тесты скомпилированы локально. Результаты на устройстве сохраняются отдельно. Чистая сборка, модульные тесты и Lint для 1ea3336 прошли в запуске 47296867634.

## 2026-12-04 · фактический прогон на Android 15 и исправления 0.2.2

Запуск 47298944314 для b6df344 подтвердил настоящую замену установленного preview с versionCode 2 на 3 с сохранением байтов файла, избранного, истории, позиции и настройки. AndroidJUnitRunner подтвердил 7 из 9 детерминированных сценариев. На x86_64 выполнены Python 3.12.11, yt-dlp 2025.11.12, QuickJS 2025-04-26 и FFmpeg/ffprobe 7.1.3. Тест на реальном медиа создал и проверил MP4 и MP3. Воспроизведение MP3 при выключенном экране продвинулось на 301443 мс. Последующая системная кнопка паузы по input keyevent не сработала. Инструментальный сценарий видео не успел прочитать кнопку после возобновления. В 20 переходах вкладок записано 196 кадров, p50 16,78 мс, p95 50,12 мс, 6 пропусков deadline, 0 кадров свыше 700 мс. Снимки медиатеки показывают две колонки на ширине 320 dp. Ссылки YouTube и прямого файла Blender отдельно завершились ошибками до получения метаданных. Архив наблюдений: https://github.com/umar3767/FRAME/actions/runs/47298944314/artifacts/15823613881.

Версия 0.2.2 проверяет системную паузу через активную платформенную MediaSession, наблюдает за исчезающими контролами с коротким интервалом и отдельно тестирует разрешённый трейлер с сайта W3C. В приложении добавлены различимые причины ошибки источника и восстановление задания при остановке foreground service. В тестах добавлены настоящая локальная очередь MP4→MP3, запрет публикации при неверной длительности и интерфейс выбора формата с метаданными реальной фикстуры.

## 2026-12-04 · P00/P06 · сравнение экранов и предпочтение кодеков

Сохранены подлинные снимки главной, медиатеки и видео в docs/qa/evidence/b6df344. Сравнение и измеренные сроки кадров приведены в docs/qa/visual-review.md. Скорректированы свечение дуги, метаданные карточки продолжения, пиктограммы настроек и реальные обложки загрузок. Для доступных потоков одинакового разрешения приложение предпочитает H.264 и AAC; отдельные видео и аудио учитываются в оценке размера. Неизвестный размер и переполнение суммы проверяются тестами. Gitleaks 8.24.3 проверил 21 коммит до 8593dcc, находок 0. CI сохраняет скан секретов и граф зависимостей релиза. Сборка 0.2.2 на ревизии 8593dcc прошла все локальные задачи debug и release. SHA-256 локального preview APK 126289acb2f826b93e28459fd46bce971ecbb8628aaa58d95268eea8e858943b. Проверка внешнего трейлера W3C на хосте подтвердила H.264/AAC, 853×480, 33 с и 11053871 байт. Результат Android отслеживается отдельно.

## P04/P06/P07 · возобновление и публикация

Восстановление проверенного файла теперь продолжает запись в назначение до сетевого запроса. Отменённое задание не добавляет файл в медиатеку после перезапуска. Для этого случая добавлен регрессионный тест Room. Локальные assembleDebug, assembleDebugAndroidTest, lintDebug и testDebugUnitTest прошли. Добавлены отдельная запись повторных переходов после замеров времени кадров и проверка фонового воспроизведения в авиарежиме. Ручная публикация подписанного кандидата сверяет тег, исходный workflow, ревизию, сертификат и SHA-256, после чего прикладывает к релизу проверенный APK. Окружение frame-release отсутствовало при запросе GitHub API. Попытка подготовить его получила HTTP 403 Resource not accessible by integration. Секреты и релиз не созданы. Проверка владельца и постоянная подпись ожидаются.

## 2026-12-04 · Android 15 · 1b7bf99

В запуске 47349539352 на x86_64 прошли 10 из 12 детерминированных сценариев, оба прогона обновления и загрузка разрешённого трейлера W3C через настоящее приложение. Выходной MP4 480p содержит 33003 мс и 11053550 байт. MP3 содержит 33048 мс и 755691 байт. В авиарежиме под блокировкой MP3 продвинулся на 301170 мс, прошли системная пауза и нажатия медиакнопок. YouTube сообщил об ограничении доступа. Исходный прямой URL Blender вернул ответ для недоступного файла. Сохранена видеозапись навигации длительностью 4,21 с. На эмуляторе с программной графикой при 786×1704 p95 полного времени кадра достиг 169,56 мс, 133 из 199 кадров опоздали, кадров дольше 700 мс нет. G3 открыт.

Две ошибки UI-тестов воспроизвелись во всех трёх запусках. Сценарий видео теперь проверяет реальное продвижение сохранённой позиции после явного нажатия воспроизведения. Кнопка подтверждения MP3/MP4 получила отдельное описание для доступности и автоматизации. В 0.2.4 добавлены офлайн-тексты лицензий, уточнены правила резервного копирования и положение индикатора вкладки рассчитывается в фазе размещения. Следующий шаг — проверить оба исправленных сценария на том же API и сохранить полный комплект экранов.

## 0.2.4 · повторная проверка интерфейса

Изменены переход вкладок и шкала времени обоих плееров по снимкам и профилю Android. Видео и остальные экраны проверяются отдельными тестами. Задачи сборки preview, модульные тесты и Lint выполняются вместе. Для push в feature CI может использовать проверенный по SHA-256 установочный APK 1ea3336 как источник предыдущей версии и четырёх неизменённых нативных инструментов. При изменении скрипта или NDK выполняется сборка инструментов из исходников. При недоступности архива предыдущая версия собирается из закреплённой ревизии. Для main, ручной проверки и релизной сборки сохранена сборка из исходников.

## 0.2.5 · повторные попытки и проверка обновления

При новой попытке загрузки Room сбрасывает ранее обнаруженную поддержку HTTP Range. Кнопка паузы становится доступной после подтверждения сервером текущего ресурса. В тесте реальной базы проверяются три автоматических повтора, отказ от четвёртого, монотонность прогресса и отбрасывание старых обратных вызовов. Проверка четырёх ширин при масштабе текста 1,3 теперь выполняется независимо от аудиоплеера и восстанавливает исходные параметры экрана. В запуске 47402883441 сборка, тесты JVM, Lint и проверка APK прошли. Подготовка предыдущей версии остановилась на отсутствии файла /home/runner/.android/debug.keystore. Путь к фактически использованному хранилищу теперь сообщает Gradle. Проверка совпадения сертификатов обеих версий сохранена.

## 5 декабря · P00, P04, P06, P07

В 0.2.5 обновление preview с versionCode 2 на 7, шесть тестов Room, конвертация и W3C прошли на Android 15. В авиарежиме за блокировкой позиция MP3 продвинулась на 301057 мс. YouTube сообщил об ограничении доступа. JUnit отклонил два метода класса UI за неверный тип возврата, поэтому его тесты и замер кадров в этом запуске не выполнялись. [Результаты устройства](https://github.com/umar3767/FRAME/actions/runs/47404003729/artifacts/15879218201)

В 0.2.6 методы UI-тестов с корутинами явно возвращают Unit. Проверка остановки видео читает положение и состояние реального Media3 Player после блокировки и сворачивания. Повторное нажатие подтверждения проверяется по числу фактических вызовов. Для TalkBack добавлены состояния вкладок, форматов и пунктов плейлиста, а также действие закрытия панели. Выбор 2160p сообщает требования к воспроизведению. Оценка общего размера сохраняет неопределённость при неполных данных или переполнении. В APK закреплена версия yt-dlp 2026.11.23 с проверкой SHA-256 при сборке и установке движка.

## 2026-12-05 · continuation after Codex · 0.2.7 preview

Baseline 002f40fa7db4bba6052abd50167a5a0944e5d411. Verified actual [CI 47472828781](https://github.com/umar3767/FRAME/actions/runs/47472828781): android and device jobs passed; 18 deterministic instrumented tests and both separate upgrade tests passed. Independent authorized-source job failed on ownerSuppliedYouTube. Direct-source result for this run requires evidence inspection because the gate exits early; prior W3C pass remains valid. No owner device test or release signature yet.

Static review of HttpMedia/TransferService found unsolicited 206 responses were accepted for full downloads and resumed responses could claim an inconsistent byte range. Fixed validation of Content-Range syntax, bounds, requested start/end and known body length; open-ended resume must reach the declared resource end. Use range length for streaming byte-count validation even with unknown Content-Length. Added regression cases and fixed the redirect fixture to return a valid header. No source-access policies, screens, or approved functions changed. Bumped preview to 0.2.7 (versionCode 9). Work assembled on fix/frame-range-integrity before fast-forwarding feature/frame-android. Fresh Android CI NOT RUN at this checkpoint; next action is inspect new push run and resolve any failing checks, then test the verified preview on owner's ARM64 phone and complete visual/feature/signing acceptance. No READY claim.

## 2026-12-05 · 0.2.8 playback readiness and test synchronization

[0.2.7 CI 47536276817](https://github.com/umar3767/FRAME/actions/runs/47536276817): build passed, both upgrade checks passed, 18/19 instrumentation tests passed. Failure: DeviceFlowTest.libraryPlaybackAndScreens, line 384, UiObjectNotFoundException from scrollToAction("Таймер сна"). The new HTTP integrity regression passed. Independent YouTube gate still failed. Static review identified two possible causes: immediate search for a scrollable container during asynchronous navigation, and production play() dropping taps when MediaSession controller has not connected. Preserve actual screen/action assertions; wait for the collapse action, then for the target or scroll container, never require scrolling on a screen that fits. Production launchPlayer now keeps the latest early tap, waits at most 12 seconds for MediaSession, aborts on navigation, reports disconnection if still unavailable, and opens the requested media once connected. No design changes. These changes address plausible causes; the exact failing on-screen state was not verified from a screenshot. Fresh 0.2.8 CI pending. No test disabled, no access restriction bypass, no final release. Next: inspect CI and owner-device evidence.
