# FRAME MASTER 3.1 — независимый повторный аудит спецификации



Дата: 10 декабря 2026. Объект: полный исходный пакет FRAME MASTER 3.0 (7 файлов), его утверждённые референсы, сохранённые требования и предыдущая документация, отражённая в MASTER. Аудит выполнен как критическая проверка документации, не внешняя сертификация и не аудит исходников. Все 53 прежних ID сохранены, все явные выборы владельца сохранены. Код и GitHub не изменялись.



## Итог: 36 замечаний



Приоритет означает риск при реализации, не доказанный дефект установленного APK. Исправлено в тексте требований; фактические тесты NOT RUN. R28 и R36 требуют отдельного решения/проверки; R20 — production assets и реальная визуальная приёмка.



| Приоритет | Количество |

|---|---:|

| P0 | 16 |

| P1 | 20 |



## Реестр замечаний и исправлений



### R01 · P0 · §0,20

**Риск:** Две конкурирующие редакции MASTER/DESIGN и пересекающиеся обозначения P00–P07 могут привести к старому дизайну или старту без разрешения.

**Исправление:** Единая иерархия документов, новые этапы обозначить N00–N07; approval gate до любых записей.

**Приёмка:** Проверить ссылочную целостность и отсутствие команд на немедленное изменение проекта.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R02 · P0 · §1,20

**Риск:** Исторический статус v0.4.0 и проверка fixture 13→14 не доказывают безопасный следующий upgrade.

**Исправление:** Обязательное подтверждение точного baseline, immutable hash, signer, package и фактического upgrade exact bytes.

**Приёмка:** Подписанный предыдущий APK с реальными данными → exact candidate; неправильный signer/version отклоняется.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R03 · P0 · §3.2,4.1

**Риск:** Санитизированный source descriptor может оказаться недостаточен для восстановления произвольной прямой ссылки после смерти процесса.

**Исправление:** Разделить durable canonical source identity и чувствительный URL; никакого plaintext в DB/logs; при невосстановимости запросить исходную ссылку явно.

**Приёмка:** Перезапуск с обычным source ID и с истёкшим signed URL; нет утечки или ложного auto-resume.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R04 · P0 · §3.3

**Риск:** Схема переходов не определяет переходы из processing/publishing, причины ожидания и конфликт нескольких команд.

**Исправление:** Ввести явную таблицу переходов и durable user intent, CAS generation, отдельный commit barrier.

**Приёмка:** Property/state tests: незаконные переходы, cancel/pause/complete race, process kill.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R05 · P0 · §3.3,5.2

**Риск:** Файловая публикация и БД не атомарны между собой, а отмена в PUBLISHING неоднозначна.

**Исправление:** Постоянный journal, stable URI, durable commit decision; recovery finish/rollback по ownership, без дубликата.

**Приёмка:** Kill между create URI, copy, verify, commit decision, publish, index; два recovery подряд.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R06 · P0 · §4.4

**Риск:** Checkpoint по размеру без подтверждения fsync и строгой идентичности representation может собрать повреждённый файл.

**Исправление:** Durable checkpoint после sync, truncate лишний хвост, strong validator, проверка exact range/encoding; restart при mismatch.

**Приёмка:** Оборванная запись, 206/200/416, ETag change, gzip, oversized/wrong Content-Range, missing track.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R07 · P1 · §4.1,8,10

**Риск:** Автоанализ ручного ввода может открывать sheet при неполном URL; duplicate confirm/recreation не определены.

**Исправление:** Авто только paste/share; manual submit; generation и persisted confirmation idempotency, pending overlay после recreation.

**Приёмка:** Печать по символу, paste/edit/cancel/share twice, stale callback, process death после confirm.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R08 · P1 · §4.1

**Риск:** Single-flight cancellation может отменить общий запрос другого потребителя, кэш устаревших форматов может запустить неверный job.

**Исправление:** Ref-count consumers, per-request fencing, adapter/schema key, monotonic TTL; refresh exact selection.

**Приёмка:** Два потребителя, один cancel; TTL expiry/adapter update/format disappears.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R09 · P1 · §4.2,11

**Риск:** FIFO и длительное ожидание первой задачи могут блокировать остальные, включая локальную конвертацию.

**Исправление:** FIFO среди eligible jobs; ожидание освобождает слот, сохраняется ordinal; conversion не требует сети.

**Приёмка:** Head waiting network/storage; eligible local job выполняется; pause/cancel/retry не нарушают очередь.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R10 · P1 · §4.2,11

**Риск:** Требование не показывать 100% до публикации конфликтует с фактом завершения передачи байтов.

**Исправление:** Проценты относятся только к transfer; на 100% сразу заменить на этап проверки, COMPLETE только после commit.

**Приёмка:** Known/unknown total, 100% bytes then failed probe, retry/reset; не fake completion.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R11 · P1 · §4.3,10

**Риск:** Качество по высоте неоднозначно для вертикальных видео; output compatibility/codec и silent media не полностью определены.

**Исправление:** Определить nominal quality из источника с реальными размерами и orientation; probe exact raster, tracks, compatibility, предупредить о silent.

**Приёмка:** Vertical 1080×1920, anamorphic/rotation, unavailable codec, silent, no audio track, exact quality loss.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R12 · P0 · §5.1

**Риск:** Wi-Fi-only проверяется перед запуском, но смена маршрута или сокет после loss может тратить mobile data.

**Исправление:** Проверка actual selected network и bind/request policy перед/во время передачи, закрытие при loss, запрет fallback.

**Приёмка:** Переключить Wi-Fi→mobile на активной загрузке; проверить байты на интерфейсе, captive/VPN.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R13 · P0 · §5.1

**Риск:** Foreground service/UIDT/WorkManager описаны как кандидаты без матрицы владельца работы и timeout/reboot.

**Исправление:** Выбрать ровно одного scheduler на attempt, правила по API, onTimeout быстро остановить, запрет обхода force-stop.

**Приёмка:** API 26/31/33/34/35+; notification denied, timeout, Task Manager stop, reboot, duplicate worker.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R14 · P0 · §5.2

**Риск:** Проверка free-space только на одном томе недостоверна при SAF, revoke, больших файлах и двух копиях.

**Исправление:** Reservation по известным томам и staging/target, unknown capacity честно, обработка ENOSPC, overflow-safe.

**Приёмка:** Мало места отдельно на staging и target, USB/SD eject, >2 GiB, parallel operations.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R15 · P0 · §5.2

**Риск:** Delete/rename/clear cache одновременно с playback/export/processing может повредить данные; импорт linked ownership неоднозначен.

**Исправление:** Per-media lease + operation serialization, подтверждение остановки/отказ, safe external original policy, cache namespace whitelist.

**Приёмка:** Delete playing/queued/convert input, rename/export race, revoke, symlink/path ownership, cache clear active job.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R16 · P0 · §5.4

**Риск:** Проверка URL/redirect без DNS/IP и всех внутренних запросов extractor не исключает SSRF/доступ к локальным сервисам.

**Исправление:** Ограничить remote egress, проверять адрес каждого соединения/redirect/thumbnail/playlist; fail closed для adapter без доказуемого контроля.

**Приёмка:** DNS rebinding, IPv4 mapped IPv6, loopback/link-local/private, redirect, native child request; test fixtures отдельно.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R17 · P0 · §5.4

**Риск:** Недоверенные медиа, субтитры и имена могут перегрузить parser/decoder, а diagnostic может утечь через native logs.

**Исправление:** Bound parser/cover/subtitle sizes, process output/time, redact before persistence, no raw secrets; subprocess args allowlist.

**Приёмка:** Decompression bomb, malformed container/subtitle, huge stderr, signed URLs, malicious filename/flags.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R18 · P1 · §5.5,19.3

**Риск:** Скорость и память не имеют строгой методики и допустимых регрессий.

**Исправление:** Парные benchmark samples, фиксированный release profile, критерии jank/ANR/resource trend, отчёт confidence/variance.

**Приёмка:** Сопоставимый baseline/candidate; cold/warm trials, 100 reopen, 2h playback, network stress.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R19 · P1 · §6.1,6.2

**Риск:** Tertiary #65666B на muted #E1E2E5 даёт 4.42:1; тёмный текст на блике зависит от stop, белый на silver 3.06:1.

**Исправление:** Корректировать tertiary light до #5F6065, on-silver dark, sample gradient boundaries; не менять общую эстетику.

**Приёмка:** Автоматический contrast check + реальный кадр с текстом, gradient, pressed/focus/dynamic theme.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R20 · P1 · §6,17,19.2

**Риск:** Утверждённый рендер не задаёт все точные assets/geometry; разработчик может придумать новый вид.

**Исправление:** Visual handoff gate до UI rollout: isolated wave/icon/vector, обе темы, компонентные эталоны, screenshot review; хеши approved refs.

**Приёмка:** Проверить original refs byte-for-byte и runtime screenshots после реализации.

**Статус:** уточнено в 3.1; открытый gate (см. ниже), фактическая проверка не выполнена.



### R21 · P1 · §7,14

**Риск:** Скрытый мини-плеер на паузе может не иметь видимого способа вернуться, если нет системного уведомления.

**Исправление:** Явный пункт «Текущая композиция» в имеющемся меню медиатеки при hidden session, восстановить full player без autoplay.

**Приёмка:** Hide paused/playing, notification denied, другой screen, return без restart.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R22 · P1 · §8,9

**Риск:** Meaningful history, recent sorting и continue near-end не формализованы.

**Исправление:** Стабильный порядок createdAt/id, actual played interval threshold, near-end only known duration, missing records не подменяют данные.

**Приёмка:** Короткий файл, неизвестная длительность, одинаковые даты, удалённый continue, preview не history.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R23 · P1 · §10

**Риск:** Playlist selection не задаёт политику per-item quality, атомарность bulk, expired formats.

**Исправление:** Явное подтверждение состава и политики качества, показать unavailable/unknown, идемпотентный batch с per-item outcomes.

**Приёмка:** Смешанные resolutions, pagination/dedupe, частичная ошибка, cancel, repeated confirm.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R24 · P1 · §11

**Риск:** Отменённые/ошибочные записи без определённого размещения и действия могут застрять или исчезнуть.

**Исправление:** Active = всё незавершённое actionable; cancelled отдельно в существующем контексте истории, не playable completed; dismiss terminal отдельно от удаления медиа.

**Приёмка:** Fail/cancel/retry, remove history vs delete media, completed missing file.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R25 · P1 · §12

**Риск:** Repeat/shuffle, previous, next, timer и interruption в конце очереди неоднозначны.

**Исправление:** Определить порядок и boundary behavior, sleep timer priority, стабильная очередь, safe persisted state without autoplay.

**Приёмка:** Repeat one/manual next, shuffle on/off, end of queue, timer/end/focus races, missing all tracks.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R26 · P0 · §12,13

**Риск:** Audio/video arbitration и системные команды могут запустить вторую сессию или возобновить видео в фоне.

**Исправление:** Serialized playback coordinator с generation и explicit focus intent; video background latch, stale controller rejected.

**Приёмка:** Audio→video→audio, headset command during video, lock/rotation race, process death.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R27 · P1 · §13

**Риск:** Hold/seek conflicts и auto rotate при system lock/ручной кнопке не полностью определены.

**Исправление:** Gesture reducer, one owner/pointer, lock cancels, hold speed restoration, manual override policy и accessible alternatives.

**Приёмка:** Cancel/multitouch/touch slop, repeated double taps, landscape cutout, system rotation lock, TalkBack.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R28 · P1 · §15,20

**Риск:** Автопроверка private GitHub не реализуема анонимно; fallback не удовлетворяет принятому требованию.

**Исправление:** Оставить BLOCKED; конкретные варианты с отдельным approval (user-authorized scoped access или signed public metadata only); не открывать repo/вшивать токены.

**Приёмка:** Private 404/401, offline, stale cache, wrong signer/hash, prerelease policy, no secret in APK.

**Статус:** уточнено в 3.1; открытый gate (см. ниже), фактическая проверка не выполнена.



### R29 · P1 · §16

**Риск:** Группирование completion и exactly-once sound/notification невозможно гарантировать между OS side-effect и DB.

**Исправление:** Idempotent stable notification IDs, persisted event/outbox, at-most-once sound best effort; crash may suppress not duplicate.

**Приёмка:** Crash before/after notification, multiple completions, DND/permission/channel off.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R30 · P1 · §17

**Риск:** Системный splash может не показать полноценную волну без искусственной задержки; сохранённая тема и системный старт могут различаться.

**Исправление:** System icon/background, first app frame with wave, no forced dwell; documented OS limitation, visual QA cold/warm/forced theme.

**Приёмка:** API31+ cold/warm, offline, saved opposite theme, Android masks.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R31 · P1 · §18

**Риск:** Motion durations/easing не задают measurable tolerance или отмену во время modal/theme/input.

**Исправление:** Tokens with tolerance, latest intent wins, reduced motion; no visual delay gates; native transition fallback.

**Приёмка:** Rapid nav/theme, interrupted mini expansion, gesture cancellation, accessibility focus, animator scale 0.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R32 · P0 · §19,20

**Риск:** 53 trace rows по legacy функциям не покрывают все новые утверждённые решения; release gates могут пропустить отдельные scenario tests.

**Исправление:** Дополнительная матрица R01–R36 + отдельные U-ID всех решений; mandatory evidence/blocked status.

**Приёмка:** Проверка уникальности и mapping, ни один PASS без evidence; release stop when required blocked.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R33 · P0 · §20

**Риск:** Порядок SPEED до CORE рискует оптимизировать небезопасный storage/transfer; release gate и owner test имеют круговую зависимость.

**Исправление:** Сначала safety/core invariant tests, затем оптимизация; signed candidate для owner gate ≠ final release; exact bytes publish.

**Приёмка:** CI gating plan, candidate installation before G5, no publish READY before all gates.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R34 · P0 · §20

**Риск:** Автообновление и публикация допускают stale/incorrect asset или переподписанный APK; версия 1.0.0 не утверждена.

**Исправление:** Immutable evidence manifest, hash recheck, unique versionCode, no overwriting released artifacts, no version claim before approval.

**Приёмка:** Wrong candidate/tag/hash/version/draft/prerelease, old signed APK unchanged, install rollback only forward.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R35 · P1 · §19.2

**Риск:** 48dp targets и font 1.3x не обеспечивают доступность gesture-only actions, landscape, 2x text.

**Исправление:** Accessible actions and focus/labels, 200% text check, modal safe scroll, TalkBack alternative without persistent visual buttons.

**Приёмка:** TalkBack/keyboard/accessibility actions for audio/video seek, hidden lock, mini hide; 320dp/2x and landscape.

**Статус:** уточнено в 3.1; реализация/QA не проверены.



### R36 · P1 · §3,19

**Риск:** Версии SDK/engine/licenses и фактическая доступность upstream источника не проверены этим аудитом.

**Исправление:** P00/N00 requires actual Android runtime probes, verified dependencies and licenses; keep external gate separate; no fabricated tests.

**Приёмка:** Clean runner pinned builds, 16KB/ABI where applicable, permitted YouTube and direct URL, local fallback.

**Статус:** уточнено в 3.1; открытый gate (см. ниже), фактическая проверка не выполнена.



## Открытые блокеры и границы результата



1. S08: автоматическая проверка private GitHub — нужен отдельно одобренный безопасный канал. Ручная проверка не заменяет согласованную автоматическую.

2. P00/N00: актуальный исходный код, зависимости, реальные версии движка, CI и доступность разрешённых внешних источников ещё не перепроверены в рамках этого аудита. Исторический baseline v0.4.0 не является новой приёмкой.

3. Visual gate: изображения сохранены без изменений; production wave/icon assets и реальный screenshot parity предстоит сделать.

4. G4/G5: настоящий signed upgrade опубликованного APK → точный кандидат и физические тесты ещё не выполнены. Никаких гарантий безошибочной работы или абсолютной скорости.

5. Инженерные уточнения (manual submit вместо auto при наборе по символам; eligible FIFO; fail-closed network; контраст #5F6065; history/timer/prev/mini return; benchmark thresholds; порядок CORE→SPEED) приняты на уровне спецификации без отдельного согласования; не меняют явно утверждённые выборы. Существенные изменения продукта — только после разрешения.



## Источники внешней сверки (10.12.2026)

- Android: https://developer.android.com/develop/background-work/background-tasks/uidt

- Android: https://developer.android.com/develop/background-work/services/fgs/timeout

- Android: https://developer.android.com/develop/background-work/background-tasks/data-transfer-options

- Android: https://developer.android.com/media/media3/session/background-playback

- Android: https://developer.android.com/develop/ui/views/notifications/notification-permission

- Android: https://developer.android.com/develop/ui/views/launch/splash-screen

- Android: https://developer.android.com/develop/ui/views/launch/icon_design_adaptive

- GitHub: https://docs.github.com/en/rest/releases/releases



Источники использованы для уточнения платформенных ограничений, не подтверждают работу FRAME. Проверка всех SDK/runtime versions и лицензий отложена до N00.

