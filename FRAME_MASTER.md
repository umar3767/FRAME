# FRAME MASTER — PLATINUM / MOTION / SPEED / CORE

**Редакция 3.1 FINAL — после аудита · 10 декабря 2026 · Техническая спецификация для следующего цикла разработки**

**Статус:** пользователь согласовал визуальное направление, функциональность экранов, параметры MOTION, иконку D и концепции SPEED/CORE. Этот документ фиксирует требования и конкретизирует инженерные решения. Реализация новой редакции не начата; новые сборки и проверки не выполнялись. Исходный код, ветки, релизы, подписывающий ключ и данные пользователя не изменены.

**Целевой продукт:** FRAME, нативное Android-приложение для скачивания разрешённых медиа и локального воспроизведения видео и музыки. Внешнее имя — только FRAME. PLATINUM, SPEED, CORE, MOTION, IDENTITY — внутренние названия направлений, не отдельные приложения, не подписки и не суффиксы имени пакета.

## 0. Как использовать документ

- **[У]** — утверждённый пользователем выбор либо ранее согласованный функциональный контракт.
- **[Т]** — инженерное уточнение / предложенное значение для реализации, не отдельное утверждение пользователя. Обязательно документировать и проверять; менять только с объяснением и без визуального или функционального дрейфа.
- **[П]** — обязательная проверка; результат ещё не установлен. Не подменять целью или демонстрацией.
- **[Б]** — ограничение / известный блокер или конфликт, который нельзя скрывать.

Редакция 3.1 — единственная актуальная спецификация будущей реализации; заменяет 3.0 и прежние визуальные ECLIPSE/SAND в пределах согласованного дизайна. Обязательная безопасность, сохранность данных, права на медиа и платформенные ограничения действуют всегда. Внутри этих границ: последние явные решения владельца > настоящий MASTER 3.1 > прежние функциональные/QA контракты в непротиворечащей части > старые визуальные макеты. При конфликте с обязательными ограничениями остановить затронутый этап, объяснить причину и согласовать решение, а не менять выбор молча. `AUDIT_REPORT.md`, `QA_AUDIT_CASES.csv` и `QA_APPROVALS.csv` — обязательные дополнения к этому документу. Старые docs до разрешения остаются неизменными. [Т] Любое изменение принятого решения требует отдельного согласия; исправления аудита не дают разрешения на реализацию. Он не отменяет функциональные требования FRAME_MASTER v2.0, QA, операционный контракт AGENTS.md, гарантии хранения и подписывания. При реализации обновить старые документы согласованно, но не до разрешения на изменение репозитория. Если техническое уточнение здесь противоречит явному выбору пользователя, действует явный выбор. Не удалять функцию только потому, что она не показана на концептуальном изображении. Не добавлять несогласованные функции ради заполнения пустого пространства.

**Визуальные источники:** `references/PLATINUM_APPROVED.webp` — именно финальный выбранный пользователем трёхэкранный референс; `references/IDENTITY_APPROVED_BOARD.png` — последний лист иконок, выбран только D (нижняя правая); `references/IDENTITY_D_REFERENCE.png` — вырезка D для приближённого изучения. Эти файлы — эталоны направления, не экспортированные компоненты Figma, не реальные скриншоты APK и не готовые Android adaptive icons. Не вставлять целые скриншоты в интерфейс; не извлекать демонстрационный медиаконтент как пользовательские файлы. Проработать геометрию в векторе, изолированные статичные ресурсы и настоящие интерактивные компоненты.

## 1. Базовая линия и границы работ

[У] Репозиторий: https://github.com/umar3767/FRAME (private). Постоянная идентичность: `com.frame.eclipse`, launcher label `FRAME`. Последний известный постоянный подписанный baseline: `v0.4.0`, versionCode 14, планировочная ветка `planning/frame-next`, commit `9ce7944408ceea6c123c8b25a809627ab0acb26e`, CI run `48521945493`, job `149066676736`. Старый SAND checkpoint: `2d49f9e56bb7c3ad39017edfc9def68b54441156` / `checkpoint/sand-phone-confirmed`. Старые `.sand` и `.preview` — отдельные пакеты; не удалять, не считать их данные автоматически мигрированными.

Из предыдущего подтверждения: сборка/lint/unit и проверка подписи прошли; 20/20 основных instrumentation; две проверки миграции 13→14 на fixtures; W3C direct MP4/MP3 прошли, внешние YouTube и Blender не прошли. Владелец сообщил «все работает» после установки v0.4.0. Это исторические результаты, не свежая перепроверка и не доказательство каждого сценария. [Б] Требуется фактический upgrade опубликованного v0.4.0 → новый точный APK, а не повторно подписанный fixture; внешние источники и физическое устройство требуют отдельного подтверждения. Старые отчёты о неподготовленном ключе в `docs/FRAME_NEXT_PREPARATION.md` устарели относительно уже выполненного этапа постоянной подписи. Не повторять настройку без необходимости.

[П] До изменения кода проверить текущие head/tag, AGENTS.md, FRAME_MASTER.md, DESIGN.md, QA.md, PROGRESS.md, START.md, workflow и реальные исходники. Не считать планировочную ветку автоматически новой main. Не предполагать, что CI-артефакты доступны бесконечно. При отсутствии доступа зафиксировать конкретный блокер.

[У] Не требуется собственный сервер, аккаунт FRAME, реклама, подписки, платный API, телеметрия или сбор пользовательских данных. GitHub — канал разработки и доставки, не зависимость для локального проигрывания. Никаких папок и пользовательских плейлистов; допускается выбор элементов разрешённого исходного плейлиста и временная очередь воспроизведения. Нет выбора битрейта MP3, яркостных/громкостных жестов, фонового видео и PiP. Медиа скачивать только при наличии разрешения правообладателя и сервиса; не обходить DRM, ограничения доступа, антиабьюз и rate limits. Никаких запросов паролей/куки, произвольных скриптов, незаверенных исполняемых обновлений. Скачанные данные принадлежат пользователю, сохраняются при обычном обновлении.

## 2. Реестр всех утверждённых выборов

| Область | Зафиксированный выбор [У] |
|---|---|
| Тема | Две полноценные: светлая и тёмная; системная по умолчанию. |
| Главная: ссылка | Сразу анализировать после вставки; перенос через Android Поделиться; до явного подтверждения не скачивать. |
| Главная: продолжение | Большая карточка по референсу, адаптируется под последнее видео/аудио. |
| Главная: недавние | 3 последних добавленных файла. |
| Обложки | Оригинальные цвета, никакого принудительного обесцвечивания. |
| Волна | Статичная, без лишней нагрузки. |
| Пустая главная | Чистая страница и поле скачивания, без демонстрационных файлов. |
| Медиатека | Только компактный список, без Bento и сетки; поиск, фильтры, избранное, сортировка, контекстные действия. |
| Формат | MP4 / MP3, большая обложка, только фактические форматы. |
| Качество | 1080p или ближайшее доступное ниже; размер только выбранного варианта. |
| После подтверждения | Автоматический переход к активным загрузкам. |
| Загрузки | Платиновые карточки; скорость, объём, ETA, проценты; без общей статистики. |
| Завершение | Короткий мягкий звук; нажать завершённую загрузку — открыть плеер. |
| Пустые загрузки | «Нет активных загрузок», без дополнительной кнопки. |
| Аудиоплеер | Монохромный PLATINUM; неподвижная квадратная оригинальная обложка; объёмная сатиновая кнопка. |
| Аудио: вторичные функции | Повтор и перемешивание на основном экране; остальные в меню ⋯; предыдущая/следующая сохранены; отдельные ±10с убраны, жест двойного тапа. |
| Видеоплеер: ориентация | Автоматически при повороте + ручная кнопка. |
| Видео: управление | Скрывать через 3 секунды; только центральная кнопка play/pause. |
| Видео: масштаб | Оригинальные пропорции без обрезки; предпросмотр кадра, если поддерживается. |
| Видео: окончание | Остановить; не запускать следующее автоматически. |
| Мини-плеер | Play/pause + следующая; отдельная капсула над навигацией; тонкая линия прогресса. |
| Мини-плеер: пауза | Остаётся видимым; свайп вниз скрывает, не останавливая музыку. |
| Настройки | Русский только; мягкая вибрация при важных действиях; авто-проверка обновлений без блокировки + ручная. |
| Хранилище | Статистика, выбор расположения новых файлов, очистка кеша без удаления медиа. |
| Внутренние уведомления | Сверху экрана. |
| Диалоги | Компактные платиновые окна по центру. |
| Семантический цвет | Приглушённый красный и зелёный только где необходимо. |
| Звук | Только мягкое завершение скачивания; системные завершения группировать. |
| Иконка | Вариант D последнего листа: серебристая F + символ play на матовом графите. Все предыдущие варианты отклонены. |
| Запуск | Логотип, название и платиновая волна, без искусственной задержки. |
| MOTION | BALANCE; лёгкое уменьшение/затемнение кнопок; единая трансформация мини-плеера; движущийся индикатор навигации; мягкая смена цветов темы. |

**Не считать решениями отвергнутые варианты**: A–C из последнего листа, прошлые наборы иконок, Bento, сетка, светло-тёмный гибрид как единственная тема, пустая главная с подсказками, автопереход к следующему видео, статичное мгновенное переключение вкладок без движения индикатора.

## 3. Архитектура FRAME CORE

[Т] Сохранять существующий Kotlin/Compose/Media3/Room/DataStore/OkHttp и интеграцию FFmpeg/ffprobe/yt-dlp, если аудит подтверждает совместимость. Не переписывать рабочую часть проекта целиком ради нового дизайна. Минимальный SDK исходно предлагался API26; подтвердить действующий minSdk, compile/target, AGP/Gradle/Kotlin/Compose BOM/Media3/Room/KSP, Java toolchain и нативные ABI по сборке. Не назначать неподтверждённые номера зависимостей; при реализации проверить актуальные официальные требования, закрепить версии и контрольные суммы, лицензии/NOTICE и исходники при необходимости GPL. Не использовать динамические `+`, SNAPSHOT или неподписанные runtime updates. ARM64 обязателен; x86_64 для подходящих emulator tests; проверить 16KB page size ELF/ZIP alignment при применимости. Если native adapter недоступен, локальная медиатека остаётся рабочей.

### 3.1 Границы модулей

| Компонент | Ответственность |
|---|---|
| composition root | Один граф зависимостей; репозитории, clock/dispatcher, service connection; никаких глобальных mutable player/context leaks. |
| core/model | Неизменяемые доменные данные, sealed outcomes и статусы; не зависит от Compose. |
| core/designsystem | PLATINUM tokens, компоненты, семантика, Motion; принципы shadcn/ui (composition, variants, accessible states), нативная реализация Compose, не React/WebView. |
| core/data | Room, DataStore, транзакции, URI, журнал файлов, хранение и миграции. |
| core/acquisition | Link validation, Resolve, formats, cache, transfer, retry, process wrapper, проверка, публикация; не управляет UI. |
| core/media | AudioService/MediaSession, VideoPlayer owner, coordinator, position, cover loader, gestures, conversion. |
| features | Home, Library, Downloads, Player, Settings; ViewModels со StateFlow, узкие потоки, стабильные ключи, scoped effects. |

Допускается пакетная, а не Gradle-модульная организация, если границы соблюдены. Разделить монолитный UI (исторически MainActivity ~765 строк), не держать все коллекции в одной часто меняющейся композиции; `.isFile`, декодирование, DB/IO, network и FFmpeg вынести с main thread. Structured concurrency, scoped SupervisorJob с явным обработчиком, никакого GlobalScope; cancel propagate, finally cleanup; инъекция clock/dispatcher для тестов. Запрет swallowed CancellationException. Один DB instance, один playback coordinator, один writer per job. Compose lifecycle-aware collect; lazy list stable keys, derived state; не пересоздавать медиаплеер при смене темы/фильтра. Любое видимое управление — настоящее действие или понятное disabled, не имитация.

### 3.2 Данные и контракт

[Т] Доменная схема (адаптировать к текущим таблицам, не делать разрушительный reset):

- `Media`: stable id, source ID nullable, uri, display title, kind MP4/MP3, duration nullable, bytes, mime, codec/container если известно, resolution nullable, cover URI/key, createdAt, lastPlayedAt, positionMs, favorite. Уточнить признак owned/imported copy/linked, состояние отсутствующего файла. История и favorites — независимые поля/запросы.
- `DownloadJob`: jobId, canonical source ID, sanitized source descriptor, requested format & exact quality, immutable destination snapshot, status, attempt generation, bytes, total nullable, retryCount, timestamps, temp ref, published URI, errorCode. Не сохранять временные подписанные stream URLs в DB или логи.
- `TransferTrack`: jobId, trackId/role, attemptId, expected format, durable checkpoint, strong validator/expected range/size, staging ref, processing status; реальный metadata refresh не должен подменять качество.
- `PublishJournal`: PREPARED/PUBLISHED/INDEXED с идемпотентным recovery; одна публикация и один Media ID на job. Queue/history/position state сохраняются; preference schema версионирована. Export Room schemas, тесты миграций; никаких destructive fallback и DROP user data.

`inspect(source)` → metadata (stable ID, title, duration?, thumbnail?, list of actual compatible formats, exact height, audio availability, estimated size?, warnings, playlist pagination). `enqueue(requestId, selectedSpec)` — явное одноразовое подтверждение, идемпотентное при повторном тапе. `observeJob`, `pause`, `resume`, `cancel`, `retry` работают на persisted state и не зависят от screen lifecycle. `convert(input, destination, MP3)` — тот же durable conversion contract. `probe` и `verify` — настоящая проверка результата. Операции back/cancel не порождают скрытых работ. Временная очередь аудио — список ID, не пользовательский плейлист.

### 3.3 Состояния загрузки

```
QUEUED → RESOLVING → DOWNLOADING → PROCESSING → VERIFYING → PUBLISHING → COMPLETE
                  ↘ WAITING_NETWORK / WAITING_WIFI / WAITING_STORAGE
                  ↘ PAUSED / INTERRUPTED / FAILED / CANCELLED
```

PUBLISHING — предложенное явное состояние либо внутренний журнал, сохранить совместимость DB. Разрешить только валидные переходы (включая прямой маршрут на VERIFYING для совместимого файла). При ожидании не крутить busy-loop и не тратить retry count без реальной попытки. PAUSED/INTERRUPTED возобновлять после проверки identity и checkpoint. FAILED→QUEUED только явный retry либо разрешённый transient retry. CANCELLED не возвращается автоматически. COMPLETE только после probe, проверенной публикации и индексации, не после окончания HTTP. Cancellation выигрывает до durable commit decision (см. 3.4); после решения нельзя отменить публикацию как обычную загрузку. Показать «Сохранение» до фактического COMPLETE, затем отдельно предложить удаление с подтверждением. Не объявлять COMPLETE в момент решения commit. Временно невидимые данные не считать готовым файлом. Не путать задачу скачивания и локальную конвертацию; обе имеют понятный этап.

### 3.4 Уточнённая транзакционная машина состояний [Т, R03–R05, R09]

Два независимых аспекта: `intent` (RUN / PAUSE / CANCEL) и persisted `phase`; не выводить intent из UI. `jobId`, `batchId?`, `ordinal`, `attemptGeneration`, `leaseOwner`, `resumePhase`, `waitReason`, `retryAt`, `retryCount`, `destinationSnapshot`, `confirmationId`, `journalState`. Одно transactional CAS-владение attempt; каждый callback/notification action сверяет jobId+generation, не допускается повторный claim действующим worker. После рестарта старый lease инвалидируется до запуска нового; не считать истечение времени доказательством остановки другого живого процесса.

| Из | Событие | В | Инвариант |
|---|---|---|---|
| QUEUED | claim eligible | RESOLVING | один writer; intent RUN |
| RESOLVING | exact formats доступны | DOWNLOADING | selected spec frozen |
| DOWNLOADING | все нужные треки получены | PROCESSING либо VERIFYING | проверка representation и checkpoint |
| PROCESSING | конвертация успешно закрыта | VERIFYING | output staging; no partial publish |
| VERIFYING | probe/decode и размер прошли | PUBLISHING | journal PREPARED |
| PUBLISHING | durable commit decision, verified destination, index | COMPLETE | только один Media ID; outbox event |
| любой pre-commit active | временное ограничение сети/места/политики | WAITING_* или INTERRUPTED | остановить IO, checkpoint, отпустить слот |
| любой pre-commit active/waiting | pause | PAUSED | RUN intent сброшен; обработка без resume перезапускает свой этап |
| PAUSED/INTERRUPTED/WAITING_* | разрешённое resume/constraint resolved | QUEUED | восстановить resumePhase после валидации; только RUN |
| любой pre-commit nonterminal | cancel | CANCELLED после quiescence | cleanup only owned; no late publish |
| active | transient failure | WAITING_NETWORK/QUEUED с retryAt | ограничение попыток |
| active | permanent/exhausted | FAILED | причина, безопасный retry только по явному действию |
| FAILED | явный допустимый retry | QUEUED | новая generation; повторная валидация |
| COMPLETE/CANCELLED | любые stale callbacks | без изменения | терминальные состояния |

Не ставить WAITING_NETWORK для чисто локальной конвертации; WAITING_STORAGE/WAITING_WIFI не расходуют attempts. Если PUBLISHING после durable commit decision прерван, journal recovery завершает/согласует публикацию; при невосстановимой ошибке сохранить диагностируемый PUBLISHING/INTERRUPTED с `commitDecided`, запрет повторной записи и destructive cleanup, показать действие исправления. COMPLETE только после верификации фактического URI и DB.

У очереди один scheduler ownership, FIFO среди eligible. Ожидающий первый job сохраняет ordinal, отпускает ресурс, не блокирует локальные eligible jobs; при возвращении eligible сортировка по ordinal, текущую работу не прерывать. Retry/backoff сохраняются при смерти процесса, ручной retry начинает отдельную явно санкционированную серию.

Для повторного resolve хранить безопасный canonical source ID/тип/достаточный публичный descriptor, без query tokens, cookies и credentials. Не сохранять signed stream URLs. Если прямая ссылка не может быть восстановлена без чувствительного параметра, сохранять checkpoint и статус «Нужна исходная ссылка», повторный явный ввод + проверка той же representation; никакого автоматического склеивания другой ссылки. Не использовать sanitized descriptor как сетевой адрес, если он неполон.

## 4. FRAME SPEED — производительность получения файлов

[У] Цель — максимально быстрое открытие превью и скачивание, без искусственного ограничения пропускной способности или выбранного разрешения. Сеть, устройство, сервер и обработка ограничивают реальное время. Не обещать 1 секунду для каждого нового видео или абсолютный максимум скорости. Не пытаться обойти ограничения источника.

### 4.1 Instant Resolve / Smart Cache

- Открывать экран выбора сразу после явного paste/share или ручного submit; skeleton без фиктивных названий, блокировать только недоступные действия. UI response target ≤100 мс; warm cached metadata ≤500 мс; uncached 1–3 с при благоприятных условиях. Измерять отдельно cold/warm, cache hit/miss, timeout, не обещать SLA для внешних сайтов.
- Устранить повторный вызов extractor на одну ссылку (исторически `Engine.inspect` и `streams` повторно извлекали JSON); single-flight по canonical source ID/adapter version/options. Несколько потребителей одной операции не инициируют дубли. Смена/отмена ссылки отменяет устаревшего потребителя, результат сверяется с requestId. Обложка загружается независимо от readiness форматов. Разрешённая metadata cache TTL + LRU/bounds; [Т] старт: 10 минут публичных метаданных, до 128 записей/4 MiB serialized, уточнить профилем. Не держать signed URLs в durable cache; memory-only с TTL по реальному expiry и запасом. Перепроверять форматы при устаревании. Для private/недоступных данных не создавать небезопасный persistent cache. Не cache failure как успешную запись.
- Не извлекать clipboard в фоне, только явный paste. Manual typing: валидировать локально с debounce ~300 мс [Т], не открывать sheet и не отправлять запрос на каждый символ; клавиатурный submit или «Скачать» анализирует немедленно. Автоанализ после явной вставки и share сохраняется. Reject неоднозначных share payload. `inspect` ограничен временем (ориентир 30–60 с и inactivity), объёмом ответа, параллельностью и отменой. Ошибка не стирает ссылку. Direct URL адаптер проверяет фактический content type/probe, а не только расширение.

### 4.2 Adaptive Transfer / Zero Throttle

- Переиспользовать безопасный HTTP connection pool, HTTP/2 если поддерживается, streaming bounded buffers (исторические 64 KiB — исходная точка); не читать целый файл в RAM. Не ставить искусственный bitrate/download speed cap или произвольный лимит длительности/размера файлов. Реальные ограничения хранилища, ОС, памяти, лицензий, безопасного парсинга и сервера сохраняются.
- FIFO среди готовых к исполнению jobs, default 1 активный job (согласовано прежним контрактом). Параллельное скачивание двух независимых аудио/видеодорожек рассмотреть только с измеримым выигрышем, допустимостью источника и ресурсным бюджетом; не раздувать конкурентность, не делать агрессивный сегментированный Range для обхода ограничений. При деградации сети/температуре/нагрузке — sequential fallback. Не включать 2 jobs глобально без профиля и согласованного поведения.
- Progress по реально полученным байтам, total nullable, ETA только если достоверна; скорость smoothed по монотонному времени, не средняя по всем фазам. [Т] UI обновления до 4 Гц с немедленными terminal/state changes. Суммировать только сопоставимые треки, явно отражать restart; Процент отражает transfer bytes, не готовность всего файла: на завершении передачи переключить UI на «Обработка»/«Проверка»/«Сохранение» без процента, оставив полный фактический объём. Статус «Завершено» и итоговый 100% допустимы лишь после подтверждённой публикации. Никакой фиктивной шкалы обработки. Отдельные метрики inspect, first byte, transfer, process, verify, publish.

### 4.3 Direct Save / Smart Remux / Convert

- Direct Save: если реальный контейнер и кодеки уже соответствуют MP4/MP3 и требуемому разрешению/треку, сохранить без лишней конвертации после probe/verify.
- Remux: совместимые раздельные потоки объединять без перекодирования видео, по возможности audio copy; при необходимости преобразовать аудио в совместимый codec без ухудшения выбранного видео. Сохранять фактическое разрешение, не upscale. Если формат/codec недоступны, объяснить, не silently downgrade. Предпочитать совместимое MP4 H.264/AAC если фактический источник и запрос допускают; не подменять качество. 4K зависит от декодера устройства и источника, предупреждение при необходимости.
- Convert: только когда нужно, с проверенным FFmpeg encoder; MP3 — реально MP3, автоматически высокое качество относительно источника, не обещать улучшение источника, не предлагать bitrate. Локальная MP4→MP3 сохраняет оригинал. Проверка контейнера, ожидаемых дорожек, длительности, не нулевых байт, декодируемости; прежний ориентир допустимой разницы длительности max(1s, 2%) при сопоставимом источнике, в иных случаях документировать. По возможности переиспользовать валидные результаты probe без ослабления проверки; short decode smoke. Ошибка/отмена не публикует partial.

### 4.4 Smart Resume / Resource Balance

- Checkpoint по каждой дорожке с фактическими durable bytes и валидатором; записывать атомарно с разумной частотой (например, каждые 2 с или 4 MiB [Т], финально на pause/stop), сверять staging length при восстановлении. Range resume только с подтверждённым Content-Range и устойчивой identity (например strong ETag / If-Range). При смене ETag, неверном диапазоне, 200 вместо 206, mismatch размера/identity не склеивать данные; объяснить restart. Если источник не поддерживает resume, не обещать продолжение с байта. При expiry безопасно обновить доступные URL для того же формата; при исчезновении точного качества потребовать повторное подтверждение, не понижать молча.
- Cancellation: отменить OkHttp Call, закрыть body/streams, прекратить процесс и descendants средствами платформы, ограничить graceful timeout, не оставлять child/partial вне journal. Применять attempt fencing и проверку generation к callbacks; cancel/complete не гоняются за одним staging. Не удалять чужие медиа и временные файлы других jobs.
- Профилировать CPU/RAM/thermal/disk I/O при воспроизведении и скачивании; не допускать starvation аудио и UI. Не увеличивать buffer/threads наугад. Скорость сравнивать на одинаковом разрешённом источнике, качестве, телефоне/сети/версии, отдельно cold и warm. Не выдавать локальную direct URL проверку за YouTube.

### 4.5 Проверяемый контракт получения файла [Т, R06–R11, R23]

- Single-flight: key = adapter/schema version + canonical identity + output-relevant options, consumer refs; отмена одного потребителя не отменяет общий запрос, пока есть другой; отменить producer, если не осталось consumers. Не кэшировать access denials как успех; TTL по monotonic clock внутри процесса, durable metadata expiry проверять консервативно при смене часов. Результат привязывать к `requestId` и актуальному input. Подтверждение `confirmationId` транзакционно unique: повтор после rotation/process death возвращает тот же job/batch, не новый. Существующие intentional повторные скачивания получают новый confirmationId, не глобальная дедупликация всех файлов.
- Checkpoint: сначала flush + fsync доступного staging FD, затем сохранить durable offset/representation identity в DB; offset никогда не превышает подтверждённую длину. При recovery truncate только собственный лишний хвост до durable offset, если меньше offset — restart этого трека; не считать `Content-Length` контрольной суммой. Range resume использовать identity encoding и strong validator, 206 строго соответствует старту и полному размеру, проверять end/length, 416 только при доказанном полном треке и повторной проверке; иначе restart с объяснением. 200 вместо 206, другая ETag/format/codec/track or URL expiry без доказанной identity — не append. Полный файл сверить с достоверным digest, если источник даёт, и локально SHA-256 для upgrade/evidence; probe не заменяет integrity.
- Размеры `Long`, проверять overflow; raw bytes, B/s и ETA использовать monotonic clock, исключать время pause/processing. Слишком мало samples/unstable speed — «Оценка недоступна»; не показывать отрицательные значения. Потоки transfer и processing не суммировать как единый процент.
- Quality descriptor: source nominal tier + coded width/height + rotation/display aspect + codec/container/track IDs. Для вертикального 1080×1920 nominal 1080p допустим только когда источник так классифицирует, иначе показать реальные размеры и не переименовывать произвольно. При probe проверить фактический размер/ориентацию, не считать coded height единственной метрикой. Не транспонировать/апскейлить ради label. Если источник действительно silent, показать «Без звука» до confirm; не терять существующий звук. Для exact quality с неподдерживаемым кодеком предупреждение/реальный совместимый вариант того же разрешения либо честный отказ; другой quality — только явный выбор.
- Playlist: preview по страницам с ограниченным metadata buffer; selection сохраняется; явная политика выбора качества на каждый item (1080p или ниже как default, недоступные не silently downgrade после confirm); перед enqueue показать список/число, выбранные варианты, sum known + unknown count. Unique batch confirmation; транзакционно добавить только подтверждённые eligible items, показать непринятые с причиной, partial failure не отменяет другие. Смена формата/качества после confirm требует нового явного выбора, не создаёт второй скрытый job.
- Ограничить in-flight producer, work threads, parser input, redirects и thumbnails; это ресурсные лимиты, а не ограничение скачиваемого медиа. Прекратить child work и освободить lease только после закрытия IO/worker; не запускать повтор поверх живого writer.

## 5. FRAME CORE — восстановление, ошибки, безопасность

### 5.1 Сеть и жизненный цикл задач

[У] Приложение работает с мобильным интернетом без Wi‑Fi; при отсутствии интернета локальное воспроизведение, импорт, конвертация, поиск, избранное, настройки и история остаются доступны. Новая remote-загрузка ожидает сеть либо показывает понятный recoverable state; нельзя скачать удалённый файл без связи.

[Т] Один network monitor: ConnectivityManager/NetworkCallback, onAvailable/onLost/onCapabilitiesChanged, INTERNET + VALIDATED как сигнал, но исход запроса — окончательная истина. Учитывать captive portal, смену Wi‑Fi↔mobile, режим полёта, VPN и Wi-Fi-only; не считать наличие Wi‑Fi доступом к интернету. При Wi-Fi-only off допустима мобильная сеть; on — WAITING_WIFI. Не возобновлять пользовательскую PAUSED/CANCELLED автоматически. Сетевой обрыв → WAITING_NETWORK, закрыть IO, сохранить checkpoint, не крутить retry loop; при доступной сети автоматически продолжить в рамках OS и user intent. Retry до 3 transient попыток с backoff 2/5/15 с + jitter, учитывать Retry-After и длинные ожидания. Постоянные ошибки и запрет доступа не повторять автоматически. Не обходить force-stop, battery saver, ограничения Android/OEM.

Скачать/конвертировать в фоне — подходящий механизм Android с обязательной foreground visibility: оценить user-initiated data transfer (API34+) для подходящих задач, совместимый foreground service на старых версиях, WorkManager для допустимых deferred retries. Проверить ограничения target API, включая dataSync/mediaProcessing timeouts Android 15+, обработать onTimeout/переход в INTERRUPTED с checkpoint. Не злоупотреблять mediaPlayback service для загрузок. Не стартовать работу из запрещённых background contexts. После process death/reboot восстановить durable state и допустимый user intent; не autoplay. При notification denial объяснить системное ограничение, не ломать локальную работу. Системные уведомления и разрешения по API проверять на устройстве.

### 5.2 Хранилище, публикация и данные

Staging, durable media и cache раздельны. Preflight и periodic free-space check с учётом двух дорожек, merge/transcode, final copy + reserve; не обещать неограниченное пространство. Санитизация имени Unicode: запрет slash/control/path traversal, безопасное ограничение длины, collision suffix, отсутствие overwrite. Результат сначала проверяется, затем atomic rename в пределах подходящего FS либо MediaStore IS_PENDING/SAF с журналом PREPARED→PUBLISHED→INDEXED. При crash между шагами recovery сверяет фактические URI/размер/ownership; idempotent, не дублирует Media row. SAF не всегда атомарен: частичную запись удалять/восстанавливать только принадлежащую job, revoked permission — не маскировать как успех. Долговременный URI grant сохранять по правилам Android. Не полагаться на файловый путь content URI.

Импорт через system picker, по умолчанию копирование в managed storage (сохранять внешний оригинал), проверка перед индексацией; если связанный файл — обозначить владение и разрешения. Экспорт — отдельная копия через MediaStore/SAF, collision policy; share — content URI с минимальным read grant. Переименование — display title и физическое имя где поддерживается, иначе объяснить. Удаление только подтверждённое; multi-select показывает count/bytes, разрешения и частичные ошибки. Не удалять внешний оригинал без явного разрешения. Cache cleanup удаляет только воспроизводимые обложки/metadata cache и безопасные временные кеши, не staging active/paused/interrupted, DB, настройки, media, history, favorites. Очистка кеша не убивает playback. Новый storage destination применяется к новым jobs, не переносит старые автоматически. Отдельно показывать free space устройства. Не MANAGE_EXTERNAL_STORAGE; review manifest/grants. Backup/restore OS — документировать, не обещать облачную миграцию.

### 5.3 Матрица ошибок

| Код/класс | Текст и действие |
|---|---|
| INVALID_URL | «Проверьте ссылку»; редактирование, сохранить введённый текст. |
| UNSUPPORTED_SOURCE | «Источник не поддерживается»; другой разрешённый источник/импорт. |
| RESTRICTED | «Источник не разрешает скачивание» или более точное подтверждённое объяснение; без обхода и авто retry. |
| NO_FORMAT | «Выбранное качество недоступно»; обновить варианты и подтвердить другой. |
| ENGINE_UNAVAILABLE | «Компонент скачивания недоступен»; проверить обновление, локальные функции остаются. |
| NETWORK / TIMEOUT | «Нет подключения» или «Источник не ответил»; ожидание/ограниченный retry. |
| WIFI_REQUIRED | «Ожидание Wi‑Fi»; изменить предпочтение или дождаться сети. |
| RATE_LIMIT | «Источник временно ограничил запросы»; учитывать Retry-After. |
| STORAGE_FULL | «Недостаточно свободного места»; хранилище, сохранять checkpoint. |
| PERMISSION_REVOKED | «Нет доступа к папке сохранения»; выбор нового места с подтверждением. |
| PROCESSING_FAILED / CORRUPT_OUTPUT | «Не удалось обработать/проверить файл»; детали, повтор, безопасная очистка own staging. |
| CANCELLED | «Отменено»; не красная ошибка; не возобновлять автоматически. |
| INTERRUPTED | «Загрузка прервана»; продолжить если возможно, иначе честный restart. |
| MEDIA_MISSING / PLAYBACK | «Файл недоступен» / «Не удалось воспроизвести»; повтор/импорт/удаление отсутствующей записи с подтверждением. |
| RESOURCE / THERMAL | «Устройство временно ограничило обработку» при подтверждённой причине; отложить, не маскировать. |
| UNKNOWN | «Не удалось выполнить действие» + локальный diagnostic ID; пользователь может скопировать санитизированные детали. |

Не выдавать guessed diagnosis как факт. Все adapter exceptions map к outcome, raw stack не в UI. Локальная bounded диагностика без telemetry; удалять URL query tokens, auth headers, credentials, приватные пути; экспорт diagnostic только явным действием. Уведомления дедуплицировать.

### 5.4 Security и зависимости

Проверять URI структурным parser, HTTPS и разрешённые хосты/схемы; не доверять substring host, userinfo, произвольным file/content/intent/javascript remote inputs, redirects на private/local networks. Для локальных тестов — отдельная test-only fixture policy, не production bypass. Ограничивать redirects, metadata/playlist pagination, parser input; не произвольный лимит размера пользовательского файла. Никаких shell interpolation, user flags и недоверенного кода. Review exported components и MediaSession controller permissions; только необходимые grants. Никакого автоисполнения скачанных runtime scripts. Не хранить GitHub PAT/пароли в APK. Проверить upstream runtime requirements реальным Android spike, лицензии FFmpeg/yt-dlp/wrapper, encoder/ABI, версия probes. Нельзя объявлять engine рабочим только по desktop CLI. Источник, доступный для просмотра, не автоматически разрешён для скачивания.

### 5.5 Память, UI, ресурсы

Cover loader: исторические RAM LRU 12 MiB и disk 24 MiB — baseline, проверить фактический код. Декодировать под размер, dedupe, отменять offscreen, trimMemory, keys по media/version, ограничить RAM и disk, не хранить целые bitmap full resolution. Не показывать чужую обложку при reuse. Не блокировать main thread файловыми запросами. Один service/session; controller lifecycle отдельно; отпускать decoder/surface/EQ, отменять scoped jobs. StrictMode debug, LeakCanary debug, Native/bitmap memory profiler, Macrobenchmark и Baseline Profiles если измеримый выигрыш; не включать диагностические зависимости в production. Отсутствие crash/ANR/устойчивого роста памяти — тестируемое требование, не обещание абсолютного отсутствия багов.

### 5.6 Сеть, ОС, публикация и безопасность — обязательные инварианты [Т, R05, R12–R17]

**Маршрут и lifecycle.** При Wi-Fi-only включённом перед каждым запросом проверять фактический Network, transport и политику, использовать per-network client/socket где поддерживается; не fallback на cellular после loss, закрыть открытые calls и cache DNS/connection pool, относящиеся к старому маршруту. VPN/неоднозначный underlying transport — не утверждать Wi-Fi, ждать допустимой сети. Для native extractor/child проверить, что он тоже соблюдает ограничения; если нельзя гарантировать, блокировать соответствующую операцию при Wi-Fi-only с понятной причиной до решения, не тратить mobile data молча. Network callback — сигнал, не бесконечный poll. Retry-After сохранять (delta seconds или HTTP date), соблюдать нижнюю границу ожидания; cap своих retry/ожиданий, при чрезмерной паузе предложить вернуться позже, не сокращать серверную задержку.

**Матрица Android.** N00 определяет актуальные min/target: API26–33 — допустимый foreground service/foreground WorkManager в подходящих сценариях, запуск по явному intent; API34+ — UIDT для долгого user-initiated remote transfer, если совместим, `JobService.setNotification` и нужные permissions; локальная обработка отдельно, соответствующий dataSync/mediaProcessing механизм по target. Не создавать одновременно UIDT и FGS/WorkManager writer для одной job; один scheduler lease. Android 15+ при target ≥35: dataSync и mediaProcessing имеют отдельные системные фоновые лимиты (в документации 6h/24h для каждого типа); `onTimeout` прекращает работу и вызывает stopSelf в разрешённый срок, не ждать долгого fsync/FFmpeg в callback; частые durable checkpoints нужны заранее. Reboot/force-stop/Task Manager stop не дают права запустить новый service; restore state при следующем допустимом запуске, не обойти OS. При POST_NOTIFICATIONS denied не путать с запретом FGS; выполнить обязательное системное уведомление, доступность drawer определяется ОС; MediaSession уведомления имеют отдельные правила. Не блокировать offline features. [П] Проверить фактический target/API/manifest и тесты.

**Журнал.** До внешнего side-effect записать PREPARED с устойчивым operation/media/job ID и назначением. Для MediaStore insert использовать уникальный staging identifier и IS_PENDING, сохранить URI как можно раньше, recovery при crash до записи URI ищет только однозначно принадлежащий job объект; для SAF создать и записать URI/ownership, provider may expose partial, не обещать atomic visibility. Copy stream + close, verify final size/digest/decodable metadata (чтение если доступно). Перед раскрытием файла и index — durable commit decision CAS против CANCEL, затем publish/index и completion outbox. Journal содержит фактические шаги и cleanup pending; recovery повторяем, не перезаписывает чужие файлы. Неоднозначное ownership — не удалять/перезаписывать, показать recoverable failure. COMPLETE только если проверенный destination доступен и Media row сохранён; позже внешний revoke/missing — отдельный media state, не фальсифицировать историю.

**Хранилище.** Reservation по staging и target volumes отдельно: учитывай исходные треки + output + destination copy + concurrent reservations + safety margin; unknown SAF capacity обозначить, обрабатывать write failure/ENOSPC, USB eject, revoked grant, `Long` overflow. Не создавать огромную предварительную аллокацию без причины. Новый destination snapshot фиксирован до явной смены; persist URI grant если provider/flags поддерживают, fallback безопасный app-owned storage только с явным подтверждением, не silent relocation. При remove/rename active media/convert input/export: serialized per-media operations/lease; показать, что будет остановлено, отменить действие или завершить consumer перед удалением; не удалять исходник без явной воли. При partial bulk delete сохранить surviving rows, сообщить count и причины. Cache clear по whitelist root/ownership, без traversal/symlink escape, не удалять active cover lease или staging/DB/media; invalidated cache keys не должны вернуть устаревшие изображения.

**Защита remote input.** Проверять URI authority, scheme, userinfo, port, canonical host, DNS/IP и конечное соединение для всех запросов (metadata, media, thumbnail, redirects, playlists и native subprocess). Запрещать локальные, loopback, link-local, multicast, private, unspecified и другие non-public endpoints, включая IPv4-mapped IPv6; учитывать DNS rebinding. Только поддерживаемые источники/явные разрешённые direct URLs; HTTPS certificate validation, без trust-all. Если adapter/native child не позволяет доказать политику egress, не объявлять безопасным; изолировать или не включать затронутый путь до исправления. Test-only fixtures исключены из release. Не логировать URL с query/auth/headers, raw stdout/stderr может содержать sensitive data; redact before disk/CI, bounded ring. Ограничить размер metadata/parser, число/размер/декодированные пиксели обложек, субтитров и preview кадров; обрабатывать повреждённые media и OOM-risk. Process invocation argv allowlist, без shell, без user-supplied flags; исключить путь с traversal, restrict temporary roots. No arbitrary scripts; зависимости/лицензии/16KB/ABI проверяются до release.

Официальные источники сверки (10.12.2026): [UIDT](https://developer.android.com/develop/background-work/background-tasks/uidt), [варианты transfer](https://developer.android.com/develop/background-work/background-tasks/data-transfer-options), [FGS timeout](https://developer.android.com/develop/background-work/services/fgs/timeout), [notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission). Конкретная реализация и версии не проверены на устройстве этим аудитом.

## 6. FRAME PLATINUM — визуальная система

### 6.1 Направление и палитра

[У] Два полноценных варианта светлая/тёмная. Главный контраст — статичная серебристая волна и глубокий графит; материалы «сатиновое серебро», «матовый графит». Сдержанная технологичная роскошь, не дешёвый хром. Никаких неонов, радуг, постоянной анимации, стеклянных карточек повсюду, тяжёлого размытия и лишнего декора. Волна только на утверждённых основных экранах, не в video/format sheet; не перекрывает текст. Реальный media content в оригинальных цветах. Нативные системные области не маскировать фальшивыми iOS status bars.

Опорная палитра из этапа 01: Obsidian #0B0B0D, Carbon #19191B, Graphite #333437, Titanium #85878C, Platinum #C6C7CB, Pearl #F2F2F4. [Т] Следующие role tokens конкретизируют согласованную палитру (не считать автоматически пиксельным совпадением с рендером):

| Роль | Dark | Light |
|---|---|---|
| Canvas | #111214 | #EDEDF0 |
| Surface | #242529 | #F8F8FA |
| Elevated surface | #303135 | #FFFFFF |
| Muted surface | #19191B | #E1E2E5 |
| Track | #444549 | #D7D8DC |
| Primary text | #F2F2F4 | #202124 |
| Secondary text | #B0B1B6 | #55565A |
| Tertiary readable | #A0A1A6 | #5F6065 |
| Fine decorative border | #45464A | #D1D2D6 |
| Strong interactive outline | #85878C | #77787D |
| Accent / onAccent | #C6C7CB / #151517 | #242529 / #FFFFFF |
| Primary download / onPrimary | #0D0D10 / #FFFFFF | #0D0D10 / #FFFFFF |
| Success semantic | #A5BBAA | #356247 |
| Error semantic | #E2A0A0 | #963C43 |
| Scrim | #000000 48% | #000000 38% |

Semantics: цвет не единственный сигнал, добавить иконку/текст. Проверить контраст на реальных gradient backgrounds ≥4.5:1 для обычного текста, ≥3:1 для крупного и значимых graphical/control boundaries; декоративные линии не интерактивная граница. Не использовать Titanium как мелкий текст на Pearl без проверки. На светлом фоне active dark indicator с белым текстом, на светлом серебристом indicator — тёмный. Избегать белого на светлом блике. Disabled явно различимо, focus видим. Динамический Android accent не должен подменять PLATINUM; системные high-contrast, font scale и reduced motion учитывать.

### 6.2 Материалы и градиенты [Т]

- Wave: статичная локальная векторная/растровая композиция по approved reference, мягкая волнистая граница, широкая световая поверхность; не простая полоса градиента. База: stops 0% #F5F5F7, 28% #D0D1D5, 54% #929399, 76% #55565B, 100% #242529 (dark) / #DADBE0 (light); тонкий светлый край ≤1dp, opacity ≤0.65. Отдельная адаптация dark/light, один согласованный язык формы. Главная волна доминирует только в верхней части, остальные — сдержанный top accent. Без рендеринга в каждом кадре, без blur animation. Проверить ручную геометрию по reference, а не объявлять этот список stops точным исходником сгенерированного изображения.
- Satin play button: диагональный или радиально-диагональный мягкий блик; stops 0 #F5F5F7, .40 #B9BAC0, .68 #77787D, 1 #C3C4C9; тонкий край #FFFFFF→#4D4E53; иконка #17181B. Лёгкая глубина, без белого ореола, отражений в реальном времени, тяжёлой тени.
- Main action: #222327→#0D0D10, тонкая граница, иконка/надпись белые. Карточки загрузок: matte #252629 (dark) / #F7F7F8 (light), возможен едва видимый статичный верхний блик; не каждая строка в рамке.
- Навигация: спокойная капсула, silver active dark #D0D1D6→#92939A, light active graphite #414246→#18191B. Контраст пересчитать, особенно label. Фон/блики не ухудшают семантику.
- Тени: restrained 0–6dp elevation либо статичная низко-контрастная тень (alpha dark ~0.15–0.25, light ~0.08–0.12), без многослойного глянца. В списке простые разделители. Все световые элементы кэшировать.

### 6.3 Типографика, сетка, формы [Т]

Inter (уже применялся в прежнем FRAME) — предложенная основа при наличии полного Cyrillic и лицензии; не смешивать случайные шрифты, fallback системный sans. Логотип кастомный wordmark FRAME, вес 400–500, tracking +0.28em (ориентир референса), 25–28sp. Заголовок экрана 28–30sp/34–36 line height regular 400; section 18–20sp/24 medium; title media 15–16sp/20–22 medium; primary action 15–16sp medium; secondary 12–13sp/16–18; navigation 11–12sp; крупный audio title 24–26sp/30; dialog title 20sp/26. Никаких сверхтонких шрифтов на мелких подписях. Time/bytes — tabular nums, русский locale, правильные plurals, десятичная запятая, МБ/ГБ/МБ/с. Не рисовать текст bitmap.

4dp base rhythm; боковой padding 20dp, на 320dp 16dp, для hero 16–20dp. Gap 8/12/16/20/24/32dp. Insets реальные WindowInsets; учитывать IME, жестовую/трёхкнопочную навигацию, cutout, rotation, font scale ≥1.3, TalkBack и доступные действия. Touch target минимум 48×48dp (иконка 20–24dp); маленькая видимая кнопка имеет расширенный hit area без перекрытия соседней. Скругления: tiny 8–10dp; thumbnail 10–12dp; card 18–24dp; large hero 24dp; sheet top 28dp; nav/input/button capsule radius height/2. Не задавать одинаковый чрезмерный radius всему. Мини-плеер 20dp. Layout 320/360/393/430dp, динамическая высота и scroll; никакого масштабирования статичного изображения экрана целиком. Горизонтальный video edge-to-edge. Широкие устройства — разумная max width, без растягивания typography.

### 6.4 Компонентные контракты

`PlatinumScaffold`, `WaveHeader`, `Wordmark`, `PlatinumButton` (primary/secondary/destructive/icon/transport), `LinkField`, `SegmentedControl`, `MediaRow`, `ContinueCard`, `TransferCard`, `Timeline`, `BottomNav`, `MiniPlayer`, `ModalSheet`, `ConfirmDialog`, `Notice`, `EmptyState`, `LoadingSkeleton`, `SettingsGroup`. Нативная Compose композиция на принципах shadcn/ui; не переносить CSS/DOM в приложение. Все variants: default/pressed/focused/disabled/loading/selected/error; focus/semantics; long labels, max 2 lines с полным доступным title; минимум декора, реальные actions. Press не блокирует next input. Loading skeleton static или короткий низкозатратный переход, не бесконечный shimmer. Screen states initial/loading/content/empty/error/offline/unavailable. Ошибка не стирает ввод или текущий список. Только русский UI strings resources (бренд/MP3/MP4/HD и названия контента не переводить).

### 6.5 Визуальный handoff и проверка контраста [Т, R19–R20, R35]

Утверждённые WebP/PNG — визуальные цели, не исходники UI. Перед массовым изменением экранов N03 подготовить отдельно: `wave_dark`, `wave_light`, primary action material, nav pill, satin play, identity foreground/background/monochrome, wordmark; лицензии и размеры, light/dark render. Сверить с оригинальными refs из `references/`, по SHA-256 в manifest. Векторные/растровые isolated assets — только собственные элементы, не целый mockup; cover placeholders отдельные нейтральные без подмены пользовательского содержимого. Ручной review обоих режимов с живыми цветными медиа; любые существенные изменения геометрии D, волны или компоновки — повторное согласование, не произвольная замена. [П] Production assets пока не существуют; визуальный gate не закрыт.

Контраст рассчитан по WCAG relative luminance для flat RGB (не для всей волны): старый #65666B / #E1E2E5 = 4.42:1, исправлен на #5F6065; белый на #92939A = 3.06:1 (не использовать как мелкий текст); #151517 на #92939A = 5.96:1. На серебристом active pill использовать тёмный текст/иконку; на графитовом белый. Центральный символ play тёмный, проверять его на самых тёмных участках сатинового градиента и в pressed state, ≥3:1. Текст на фотографиях — локальная подложка/scrim с реальным измерением, не обесцвечивать фото. При смене темы не интерполировать независимо foreground/background через нечитабельный промежуточный кадр; переключать пару синхронно/короткий crossfade только если сохраняется контраст, иначе snap пары.

320dp и font scale 2.0: содержимое доступно через scroll, modal max height по safe area, нижние CTA доступны над IME, список не перекрыт mini/nav. Проверить system bars light/dark, high-contrast text, TalkBack, клавиатурный focus, accessibility actions для gesture-only seek/lock/mini-hide; это не дополнительные постоянные кнопки. Не уменьшать touch targets ради симметрии. Русские strings для accessibility semantics, стандартные Android системные окна могут использовать язык системы.

## 7. Навигация и общие сценарии

[У] Три постоянные вкладки Главная / Медиатека / Загрузки, settings из верхней кнопки Home. [Т] Routes Home, Library, Downloads, Settings/{section}, History, MediaDetails(id) при необходимости, AudioPlayer(id), VideoPlayer(id), FormatSheet(requestId), PlaylistSelection(requestId), ConfirmDelete(ids), QueueSheet, SleepSheet, SpeedSheet, EqualizerSheet, SubtitlesSheet. Single nav owner; back closes overlay first, then player, then prior route. Home/library/downloads сохраняют scroll/filter/route state; не создавать duplicate player. Нажатие завершённой загрузки открывает соответствующий player, а не лишний intermediate screen. Back из audio возвращает mini без остановки; из video pause/save/release. Rotation сохраняет session/position, настоящий background pause отличать от recreation. Process death restore saved data без неожиданного autoplay. Share intent cold/warm route once; при конфликте с редактируемым запросом — явное подтверждение replacement, уже enqueued jobs unaffected. Dismiss format sheet не enqueue. Мини-плеер на главных разделах и settings; settings может иметь back вместо nav, капсула закрепляется в безопасной нижней области. Не перекрывает ввод/диалог/IME.

## 8. Главная (этап 02)

[У] Верх: логотип FRAME слева, settings круг справа, статичная платиновая волна. Нет приветствия, слогана, аккаунта. Link field с иконкой ссылки слева и явным paste справа, editable/clear, кнопка «Скачать». После paste анализ сразу; field/cancel сохраняет ввод. Android ACTION_SEND из YouTube. Кнопка вызывает анализ/открывает актуальное окно выбора, не инициирует передачу без confirmation. [Т] Header ~88–108dp после safe top; settings target 48dp; download panel radius 30–35dp, padding 12–16, input 52–56dp, CTA 50–52dp, gap 12dp. Кнопка чёрная с белым текстом, небольшая иконка download, state loading/error. Статичная wave-композиция наиболее выразительна именно здесь. При активном запросе не запускать duplicate; при вводе invalid показать inline error. Не создавать полноэкранную блокировку metadata.

Большая карточка «Продолжить просмотр» с настоящей обложкой и central play, названием, progress и time. Ориентир 16:10–16:11, ширина доступная, radius 24dp, текстовая зона снизу с лёгким градиентом только под текст. Продолжить последнее meaningful playback с сохранённого места (audio вариант адаптирован «Продолжить прослушивание»). Если последнего файла нет, не показывать placeholder, если файл отсутствует — reconcile и предложить действие. Last playback почти завершён — watched, explicit replay с нуля. Три «Недавние» последние добавленные; row thumbnail 64×48 для video (сохранить ratio/crop), 48–56 square для audio, название/формат/длительность, ⋯. Header стрелка может открывать медиатеку; не дублировать навигацию лишним CTA. Empty library: только чистая главная и download field/nav; нет sample media и пустых карточек. Если нет только continue, recent остаётся. Не заменять реальные цветные обложки чёрно-белыми.

## 9. Медиатека (этап 03)

[У] Только компактный список, НЕ Bento, НЕ сетка, НЕ переключатель этих режимов. Title «Медиатека», search локально по title (debounce короткий либо сразу на маленьком наборе), sort icon, segmented «Все / Видео / Аудио», отдельный компактный фильтр «Избранное» (может сочетаться с типом). Сортировать по дате, названию, размеру с направлениями; сохранять selection/scroll. [Т] Заголовок 28sp, search 44–48dp визуально с 48dp target, segment 40–44dp; filter row 48dp доступная, не загромождать. Строки высотой ~68–76dp, 12dp gap, cover video 64×48/58×52 в пределах композиции, audio 48–56 square, title max 2 lines, format/resolution/duration, ⋯. Оригинальное ratio изображения не растягивать; vertical Shorts только миниатюра safe crop/letterbox, файл неизменен. Ленивая загрузка, stable keys. Нет рамки вокруг каждой строки. Tap на media → player; ⋯ independently clickable. Missing file не crash; убрать/переимпортировать после явного действия.

Меню ⋯ (sheet): добавить/убрать избранное, переименовать, поделиться, экспортировать файл, конвертировать в MP3 (только MP4), информация о файле, удалить. Destructive отдельный приглушённый красный. Длинное нажатие — multi-select, count, доступные bulk actions (удаление с confirmation, share/export если платформа поддерживает; не выдумывать новые unsupported операции). История воспроизведения сохраняется и доступна через компактное меню сортировки/действий медиатеки [Т], не новая вкладка. Импорт через Android picker; предложенное место — action в меню медиатеки, в empty state — кнопка импорта. Истинно пусто ≠ нет результатов: «В медиатеке пока нет файлов» + импорт, «Ничего не найдено» + очистить search/filter. Offline fully functional; no folders/playlists. 

### 9.1 Детерминированные списки и восстановление [Т, R21–R22]

Недавние = 3 реально добавленных и доступных Media rows по `createdAt DESC, id` как tie-break, не last played; история отдельно по `lastPlayedAt DESC, id`. Meaningful playback: после фактического продвижения playhead ≥ min(3s, duration) [Т], неизвестная длительность ≥3s; seek/preview/metadata не пишут history сами. Near-end только при известной конечной длительности и фактическом воспроизведении/достижении end; однажды сохранённая позиция не превращает просмотр в autoplay. Если последний файл недоступен, reconcile, показать доступный fallback или скрыть continue; не подменять запись чужим файлом. Search/filter/sort/multiselect state сохранять на rotation и при навигации; при process death восстановить фильтры/scroll anchor если item существует, selection восстановить только после проверки ID, ничего не удалять автоматически.

При скрытом mini, даже при paused session и denied media notification, существующее меню медиатеки получает условный пункт «Текущая композиция»: открыть full player в текущей позиции без запуска звука. Скрытие mini не равнозначно закрытию/удалению очереди. Новое явное воспроизведение показывает mini снова.

## 10. Выбор формата и качества (этап 04)

[У] Bottom sheet поверх Home, не отдельная страница. Показывается сразу, skeleton пока metadata. Большая настоящая preview 16:9 (вертикальная обложка вписывается без искажения), title/duration. Segmented MP4 (Видео) / MP3 (Аудио); только актуальные options. MP4 качество: 2160p (4K), 1440p (1440p/«2K» как пользовательская метка, не заявлять точный DCI), 1080p Full HD, 720p HD, 480p SD, 360/240/144p — без лишних обозначений. Только реально доступные, без disabled фантазий, exact quality. [Т] Если нет ≤1080p и доступны только более высокие, не скрывать их и не выбирать молча иной запрос; предложить явный выбор. Если 1080 нет, выбрать максимальное из доступных ниже. Setting default изменяет целевое разрешение таким же правилом; не обещать quality unavailable. Размер только выбранного, «≈» для estimate или «Размер неизвестен». MP3: автоматическое высокое качество, никакого bitrate selector, approximate size если известно. Не рисовать технические строки без пользы.

[Т] Sheet radius top 28dp, padding 20dp, handle 32×4, header «Скачать» + close 48dp; preview radius 18, segment 48–52dp; quality grid 3 columns при достаточной ширине (2 при крупном шрифте/узком экране), cells min 48–56dp, selected high contrast. CTA capsule 52–56dp pinned safe bottom; keyboard/insets/scroll, не закрывает недоступные варианты. Без wave. Close/swipe/back dismiss without enqueue. CTA «Скачать MP4» / «Скачать MP3» доступна после валидных форматов и выбора; один tap enqueue атомарно, переход Downloads/Активные. При ошибке показать действие Retry/Edit, сохранить input. При source playlist D10: отдельная selection sheet/page после metadata, выбрать элементы, dedupe, aggregate known/estimated size + unknown count, подтвердить bulk; не пользовательские playlists, не скачивать весь плейлист молча. Не терять существующие playlist capabilities из-за отсутствия в mockup.

## 11. Загрузки (этап 05)

[У] Wave header, «Загрузки», переключатель «Активные / Завершённые», без отдельной суммарной скорости/объёма. Допустим компактный count задач, не технический dashboard. Активные — платиновые matte cards (radius 20–24dp, padding 12–16dp, gap 12dp), настоящая thumbnail 72–88×54–66 video / square audio, title max 2 lines, format/quality, progress line 4–5dp, downloaded/total, процент (только known), speed, ETA (только known). Круглая pause/resume target 48dp, overflow separate. States queued, resolving, transfer, processing, verifying/publishing, paused, waiting network/Wi-Fi/storage, interrupted, failed, cancelled, complete. Processing unknown — название этапа, не synthetic percentage. Progress updates не перестраивают список целиком. Waiting имеет правильный текст и действие; отмена с confirmation. Retry доступен только там, где имеет смысл. Details — stage, reason, sanitized diagnostics, реальная информация. FAILED остаётся в «Активных» с доступными действиями; CANCELLED не является завершённым файлом, сохраняет терминальный статус в истории задач, доступной через существующее меню раздела, без новой постоянной вкладки. Удаление записи истории — отдельное действие, не удаление медиа. Не подменять actual status. 

Completed — компактные rows с title/thumbnail/format/size, tap → player, missing file reconcile. [Т] Историю скачиваний не смешивать с playback history; отменённые/ошибочные задачи не помечать завершёнными файлами. Empty active: «Нет активных загрузок», без кнопки; empty completed: «Нет завершённых загрузок». Completion звук один мягкий, group notification; успешный статус только после verify/publish. Список и nav safe для mini-player. 

## 12. Аудиоплеер (этап 06)

[У] PLATINUM mono background, неподвижная квадратная обложка в оригинальных цветах; не adaptive blur из цветов контента. Центральная сатиновая play/pause; previous/next матовые; repeat + shuffle на основном экране. Остальные вторичные — ⋯. Нет постоянного визуализатора, вращающейся пластинки, эффекта эквалайзера на фоне, ±10с кнопок. Обложка tap zone double left/right для seek. 

[Т] Top back + ⋯ target 48, сдержанная wave; вариант logo по reference допускает небольшой wordmark, не дублировать крупное название. Cover width = available – 40dp, cap 320dp на обычном телефоне, square, radius 24–28dp. Title 24sp max 2 lines (full accessible), вторичная MP3/duration 12–13sp, heart action, центрированная композиция и visual symmetry; menu ⋯ предпочтительно вверху справа, не второй дубликат у title. Timeline тонкий 3–4dp, thumb 12–16dp visible + 48dp target, time L/R. Transport row previous/next 48dp, central 80–88dp, symmetric gap 24dp. Repeat/shuffle — две компактные симметричные иконки под transport с selected semantics (repeat modes off/one/all), ≥48dp targets. При малой высоте адаптивный scroll/compact spacing без клиппинга. Не менять обложку при паузе. В overflow: скорость (pitch preserved если поддерживается), очередь, EQ если supported, таймер сна; не дублировать repeat/shuffle. Названия и порядок не выдумывать; для unsupported EQ пояснение, отсутствие краша. 

Audio MediaSessionService/Media3 owns player; UI controller disposed independently. Play with screen off/background, system/lock-screen/Bluetooth/headset controls, audio focus/noisy (pause on unplug), calls/other apps; resume только по правилам focus и предыдущему intent. Force-stop/power-off — ОС прекращает работу, не обещать невозможное. Sleep timer на elapsed realtime, pause at deadline, no surprise resume after recreation. Queue derived current filter/list order or explicit selected IDs, stable shuffled order, skip missing with notice, previous/next handle boundary repeat/off. Position save every 5s playing + pause/seek complete/stop/background, clamp duration; near-end last min(2%,10s) mark completed, explicit replay from 0. History only meaningful playback. Duration unknown — disable percent-dependent seeking. Не сохранять каждую frame position в DB. Audio seek default ±10s, gesture on cover, configurable step S06 preserved. Fullscreen audio exit collapse without stopping. No simultaneous streams: audio→video pause/hide mini, no auto reactivation after video exit. 

## 13. Видеоплеер (этап 07)

[У] Чёрный фон в обеих темах (#09090B), без платиновой волны и тяжёлых эффектов, оригинальные пропорции при открытии (fit, letterbox), вертикальные и горизонтальные/Shorts. Авто rotate + ручная fullscreen/orientation, уважать system orientation policy и явный пользовательский режим. Center только play/pause, никаких previous/next или ±10s buttons. Overlay top back/title/format/⋯, bottom timeline/time, lock + fullscreen. Мягкое затемнение только под controls, не фильтр на видео. [Т] Control target 48dp; central 60–64dp визуально, scrim 0.35–0.65 по контрасту; safe insets; в landscape controls поверх кадра. Скрыть через 3s в playing, оставлять при pause, scrubbing, sheet, TalkBack focus; одиночный tap toggles controls. Locked: доступный unlock control, system Back; не ловить пользователя в lock. 

### 13.1 Жесты и приоритеты

| Жест | Действие [У] / инженерное уточнение [Т] |
|---|---|
| Single tap | Показать/скрыть controls; disambiguate double tap. |
| Double left/right | Seek −/+10s (default), clamp 0..duration, накопление последовательных tap без двойного запуска. |
| Hold right | Временная скорость 2× default; после release/cancel вернуть предыдущую, не жёстко 1×. |
| Hold left | Повторные seeks назад, не reverse decoding; bounded cadence ~250ms, threshold ~350ms. |
| Horizontal drag | Smooth seek после touch slop; preview throttled ≤5 fps если supported, время всегда. Commit on release, cancel restores prior position. |
| Pinch | Aspect-preserving zoom 1–3× [Т], reset original; pan при zoom если реализован безопасно. |
| Controls lock | Блокирует жесты и обычные controls; unlock/back доступен. |

Приоритет: system back/edge → lock → visible buttons/timeline → pinch → horizontal scrub → hold → double → single. Cancel hold при second pointer, drag threshold, lock, rotation/surface disposal, lifecycle stop, gesture cancellation; paused video остаётся paused. Не добавлять gestures brightness/volume. Меню: скорость 0.25×–3× где поддерживается, subtitles embedded/sidecar если доступны, масштаб/reset, информация о видео. Не показывать fictitious tracks. Смена speed не сбрасывает playhead. Preview кадра кэшируется bounded и отменяется; fallback время. Save position as in audio. Video owner foreground-scoped; на screen lock/onStop pause, no audio-only continuation, no PiP, no autoplay on unlock/return. Release decoder/surface/controller on close. Rotation не создаёт second player и не запускает paused. После end stop, сохранить watched, следующий только вручную. 

## 14. Мини-плеер (этап 08)

[У] Отдельная капсула над nav на Home/Library/Downloads и settings при active audio session. Height 64–68dp, side margins 16dp, radius 20dp, cover 48×48dp; title max 1 line + status playing/paused, satin play/pause и next matte icon, тонкая progress line 2dp снизу. Hit targets ≥48dp (не уменьшать до визуальных 28–39dp); на узком экране title truncates прежде, чем уменьшать targets. Не показывать mini для видео; при паузе видим. Tap art/title или swipe up открывает full audio. Swipe down скрывает капсулу, но не останавливает музыку; вернуть через текущий трек в главной/медиатеке или системное media notification. [Т] Hide state session-scoped, при новом явном playback показывать снова; закрытие полного плеера возвращает mini если не скрыт. Не перехватывать scroll/системные жесты; gesture slop и cancel. Transform cover/title/control при открытии и обратно, no audio interruption, no duplicate service. Когда mini скрыт, остальной layout перерассчитывается с сохранением scroll position; не перекрывает list/keyboard/modal. 

### 14.1 Воспроизведение и арбитраж жестов [Т, R25–R27, R35]

PlaybackCoordinator сериализует команды через один owner/generation: перед запуском audio приостановить/освободить video, перед video pause audio и скрыть mini; системная transport-команда для старой audio session во время video не запускает второй поток (безопасно отклонить или сначала завершить video при явном выборе пользователя). Video background latch выставляется при lock/реальном уходе с экрана; только явный play в foreground снимает, rotation отдельно сохраняет pause/position, stale callbacks не возобновляют. Audio focus gain может восстановить только прежний playing intent после transient loss, если нет manual pause/noisy/stop/timer/video; permanent loss не autoplay. Noisy pause, replug не запускает сам. Media3 service owner, system/controller commands validated, UI detach не останавливает музыку.

Очередь: snapshot стабильных IDs из текущего списка/фильтра; repeat off — конец очереди останавливает, repeat all — wrap, repeat one — automatic end повторяет текущий; явный next/prev переключает элемент и при repeat one, не зацикливает команду. Prev при позиции >3s [Т] возвращает начало текущего трека, иначе предыдущий; на первой позиции repeat off не wrap. Shuffle сохраняет текущий ID и историю пройденных, строит стабильный порядок оставшихся; выключение восстанавливает исходный порядок относительно current ID. Все missing/unplayable entries пропустить не более одного прохода, если все отсутствуют — stop и сообщение. Timer имеет приоритет над repeat/auto-next, deadline monotonic; при перезагрузке не интерпретировать старый elapsedRealtime как текущий, сбросить с понятным состоянием, не возобновлять. При process death сохранить queue/position/repeat/shuffle, восстановить paused без autoplay.

Жесты: единый reducer с owner pointer и session generation; задержка single tap только на системный double-tap timeout, long press отменяется при втором pointer/scroll/lock/lifecycle/OS cancel. Hold right сохраняет фактическую предыдущую скорость, применяет выбранную временную (по умолчанию 2×; если она ниже текущей, не ускорять ошибочно — оставить текущую и объяснить); на любой terminal event restore exactly once, не играть paused video. Hold-left bounded cadence прекращается на нуле. Scrub preview throttled ≤5fps, cancel возвращает исходную позицию, no stale preview. Pinch не запускает hold/scrub; reset доступен из меню. Auto rotate следует системному разрешению rotation, ручная fullscreen кнопка явно меняет orientation в рамках Android; выход возвращает прежний режим приложения, не переписывает OS lock. Accessibility custom actions/semantics: seek ±configured step, play/pause, unlock, zoom reset, открыть/скрыть mini — без постоянных ±10 кнопок. Скрытие controls 3s отменяется при pause/buffering, accessibility focus, dialog/scrub; locked unlock всегда достижим, Back не блокируется.

Ссылка на платформенный контракт: [MediaSessionService](https://developer.android.com/media/media3/session/background-playback). [П] Проверить permissions/actual service и внешние controls на физическом телефоне.

## 15. Настройки (этап 09)

[У] Русский только; системная тема по умолчанию, выбор Светлая / Тёмная / Системная persists, soft transition no restart/interruption. Группы: «Оформление», «Загрузки», «Приложение», «О FRAME». Header wave/back, матовые grouped rows, тонкие separators, theme previews. [Т] settings row ≥48dp, title 14–16sp, sub/value 12–13sp, group radius 18–20dp, 16–20dp horizontal; no filler. Language fixed Russian — не добавлять бессмысленный переключатель. При необходимости только read-only информация. 

| Настройка | Дефолт / контракт |
|---|---|
| Wi-Fi-only | Выкл.; разрешена mobile data. |
| Качество по умолчанию | 1080p или ближайшее ниже; сохранение выбранного setting. |
| Звук завершения | Вкл., короткий и мягкий; системный mute/DND respected. |
| Системные уведомления | Вкл. если Android permissions разрешены; открыть system settings. |
| Возобновление | Auto для network wait где возможно; не PAUSED/CANCELLED. |
| Тактильный отклик | Мягкий на важных действиях, toggle off, OS settings respected. |
| Жесты воспроизведения S06 | Сохранить прежнюю возможность настройки шага 5/10/15/30s и hold speed (2× default); компактная подстраница «Воспроизведение» [Т], не яркость/громкость. |
| Хранилище | Реальные bytes video/audio/cache, временные данные отдельно если нужно, свободное место; destination новых файлов, clear cache safe. |
| Обновления | Auto check startup без блокировки + manual, статус текущей версии и проверка downloader/app. |
| О приложении | Иконка D, FRAME, фактический versionName/versionCode (не hardcoded 1.0.0), лицензии/credits, local diagnostics при необходимости. |

Авто-проверка обновлений не делает сеть обязательной, не блокирует cold start, не разрывает активную сессию. [Б] Репозиторий private; без одобренного безопасного authenticated feed автоматический check может не получить latest version. Не вшивать PAT/пароли, не делать репозиторий public, не добавлять backend и не сообщать «последняя версия» при недоступном endpoint. Проработать безопасный check через доступный доверенный механизм, при недоступности «Не удалось проверить автоматически», manual открывает доверенную private releases page в браузере владельца. [П] Полноценная автоматическая проверка — требование, недоступность канала — честный открытый пункт, не объявлять готовым при fallback. Обновление только verified signed APK, нормальное подтверждение Android installer; без silent install, без forced update; сохранять данные, проверить signer/package/version/hash, если встроенный путь допустим. Не добавлять arbitrary updater/runtime download. 

Storage page: реальная разбивка bytes по классу (без двойного счёта), total/free, destination chooser for new jobs, cache clear с объёмом estimate/actual; не «Очистить всё». Подтверждение не обещает точный freed bytes до результата. Освобождать только cache ownership; активные задачи и медиа safe. 

### 15.1 Обновления: незакрытый архитектурный блокер [Б, R28]

Автоматическая проверка private GitHub не может использовать cookie браузера как неявную авторизацию приложения. По [GitHub REST releases](https://docs.github.com/en/rest/releases/releases) доступ к закрытым ресурсам требует авторизации с соответствующими правами. Без дополнительного решения автоматический check не считается выполненным. Не открывать исходники, не встраивать PAT/пароль/секрет, не использовать scraping или переиспользование браузерных cookies.

Допустимые варианты для отдельного решения владельца (не внедрять сейчас): (A) явная авторизация владельца с минимальными правами на чтение релизов, безопасный token lifecycle/Keystore, возможность отключения; требует согласования auth, может потребовать GitHub App и внешнюю инфраструктуру. (B) отдельно опубликованный подписанный **не содержащий приватных данных** манифест версии (только если владелец разрешит публичные метаданные), APK остаётся private, браузер открывает private release; никакого собственного сервера в приложении. Выбор не сделан. До выбора: async non-blocking попытка только при наличии одобренного канала, иначе «Автоматическая проверка недоступна» + ручной переход к private releases в браузере. Не выдавать fallback за PASS S08.

Контракт будущего канала: текущий versionCode, trusted source, last successful check/time, package/signer/hash и версия проверяются перед предложением; rate-limit/cache TTL, no duplicate prompts, offline failure nonblocking, stale metadata не «актуальная версия». Stable vs prerelease/candidate выбирать по утверждённой release policy; v0.4.0 historical prerelease baseline не повод предлагать все previews. Обновление только более нового подписанного APK; verify integrity exact bytes в CI и, если app downloads APK, на устройстве; Android installer confirmation. Отказ в доступе не мешает офлайн-плееру. Экстрактор обновляется через проверенный APK, no downloaded scripts.

## 16. Уведомления и диалоги (этап 10)

[У] Внутренние notices сверху safe area; капсула matte platinum, leading icon, краткий русский title и optional detail. [Т] обычные ~2.5s, соблюсти accessibility timeout, при наличии actionable control доступное время/ручное закрытие; не блокируют input и не перекрывают критические controls. Coalesce повторные ошибки, сохранять actionable critical status в соответствующей карточке до решения, не infinite toast. Success muted green only necessary, errors muted red only necessary. Примеры: «Загрузка завершена», «Добавлено в избранное», «Ссылка скопирована», «Кеш очищен» (actual freed), «Нет подключения», «Недостаточно памяти». Не делать marketing push. 

[У] Compact centered dialog: width screen − 40dp, max 360dp [Т], radius 24dp, scrim, restrained icon, title 20sp, короткое объяснение, two actions равного веса где уместно; destructive явно названо «Удалить» с muted red, cancel safe default, update «Позже» / «Обновить». Не закрывать destructive action без подтверждения пользователя; back/tap outside безопасно отменяют где подходит. Dialogs: single/multi delete (count, title/bytes, external original policy), cancel transfer (staging будет удалён только own), clear cache info, update, important storage permission. Invalid link inline; offline waiting in card; недостаток памяти actionable route. Простые контекстные menus/format/queue остаются bottom sheets, centered dialogs только confirmation, не конфликт с этапом 04. 

System notifications: нативный Android style, не обещать exact mock OS appearance. Foreground download progress/speed where OS supports, pause/cancel actions правильного job; media notification for audio only, metadata/art + prev/play/next, lock screen/headset via MediaSession. Group completed jobs в одно уведомление, single file title при одном, count при группе, open Downloads либо appropriate target. Не уведомлять повторно после recovery одной и той же завершённой задачи (durable completion event). Completion sound мягкий two-tone 250–400ms [Т], не звук за каждую мелкую операцию; group batch избегает каскада звуков, не дублировать custom sound + Android channel. Уважать mute/DND/channels, permissions. Вибрация только важные действия, не каждый scroll/navigation. Ни звука, ни вибрации старта. 

### 16.1 Надёжность событий и уведомлений [Т, R29]

Completion event записать в той же транзакции, что COMPLETE/index (`eventId = jobId + completionGeneration`, unique). Outbox worker с lease, устойчивый notification ID на job/group; повторный dispatch обновляет существующее уведомление, не создаёт пачку. Группировать завершения короткого окна [Т] 1–2s, не задерживать готовность файла; в одном уведомлении количество и переход к «Завершённые». Звук — только один канал/механизм, at-most-once best effort: отметить попытку звука до внешнего side-effect, crash может подавить звук, но не повторять его бесконечно; не обещать exactly-once OS delivery. Permission denied/mute/DND/channel settings уважаются. Progress notification actions include stable job ID + generation, проверять актуальность и explicit intent; stale actions не трогают новый job. Не создавать notification spam на частых progress ticks. Удаление уведомления пользователем не удаляет файл, не отменяет скачивание. Для отмены задачи из системной панели — безопасное подтверждение в приложении там, где требуется, либо открыть подтверждение; не обойти утверждённый dialog.

## 17. FRAME IDENTITY — иконка и запуск (этап 11)

[У] Только D с последнего листа (`IDENTITY_APPROVED_BOARD.png`, нижняя правая). Наклонная серебристая F с мягкой скульптурной складкой и отдельным компактным play triangle справа, на глубоком матовом графитовом tile. Не заменить A-треугольником, не добавить стрелки/плёнку/ноту, не вернуться к ранее отвергнутой F, не переделывать геометрию произвольно. Сохранять пропорции и direction света; эталон — именно изображение. Вырезка D — визуальный reference, не production icon (обрезка по внешней границе, возможны остатки фоновой презентации).

[Т] Векторизовать знак, выверить silhouette, градиенты и clear space; adaptive icon foreground/background отдельно, 108dp artboard и safe central zone (ориентир 66dp, проверить official Android mask specs на реализации); solid graphite background to full bleed, не рисовать внешнее скругление launcher mask и тень от студийного mockup. Legacy mipmap densities/monochrome themed icon (одноцветная silhouette) и отдельная system notification monochrome small icon. Сравнить с reference, test круг/сквиркл/квадрат, 24/32/48/64px, светлый/тёмный launcher. Не вставлять в APK весь лист с буквами A–D. [П] Реальные production assets и их visual parity ещё не утверждены отдельно/не созданы; при существенном отличии показать владельцу, не менять approved symbol.

Splash [У]: строго центрированный знак + wordmark FRAME, static platinum wave, no slogans/progress fake/loading/forced delay/sound/haptic. Плавное появление Home сразу готовности. Android системный SplashScreen поддерживает ограниченную композицию: system background + adaptive mark, затем полноценная волна и wordmark как первый frame приложения, без искусственной задержки. System theme defaults и сохранённая theme согласованы (без flash неправильной темы); cold/warm start test. Не удерживать splash для network update/metadata. В обложках не использовать бренд как fake media. 

### 17.1 Проверка системного запуска и иконки [Т, R20, R30]

Android SplashScreen начиная с API31 управляет системной фазой и маскированием; не обещать показывать полный логотип+wordmark+wave в системном окне. Сначала минимальный системный mark и фон, затем собственная композиция в первом кадре и переход Home без принудительной задержки; при warm start экран может не быть виден. Тема из persisted choice должна применяться к первому app frame, а системный старт по возможности синхронизировать через поддерживаемые night mode APIs; если ОС показывает другой системный фон, документировать различие, не блокировать запуск ради исправления. Иконку D сверить на masks/contrast, foreground safe zone и monochrome separate. Официальные [SplashScreen](https://developer.android.com/develop/ui/views/launch/splash-screen) и [adaptive icons](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive). Production assets — будущая работа, не заменять выбранный D.

## 18. FRAME MOTION — анимации и жесты

[У] BALANCE: плавно, точно и отзывчиво. Не CINEMA и не PRECISION. Лёгкое уменьшение и затемнение при press, мягкое возвращение. Плавно движущийся active pill navigation, transition страницы без повторной загрузки; mini↔full shared element transformation, no interruption; soft theme color interpolation. Статичные волны, неподвижные media covers (кроме трансформации при переходе), никаких постоянных частиц, неонового свечения, bouncing или чрезмерной глубины. Motion respects OS animator scale/reduced motion, power constraints. Input during animation accepted, redirect from current interpolated state; cancel/replace old transition, не queued visual lag. 

| Token / action | Длительность [Т, согласованный ориентир] |
|---|---:|
| Press feedback (scale .95–.98 + subtle darken) | 90 мс |
| Release | 180 мс |
| Filters/segmented | 180 мс |
| Page content transition | 220 мс |
| Navigation pill slide | 280 мс |
| Dialog | 240 мс |
| Format bottom sheet | 300 мс |
| Mini ↔ full | 360 мс |
| Theme | 280 мс |
| Notice in | 200 мс |
| Notice out | 180 мс |
| Video controls in/out | 160 мс |

Easing BALANCE `cubic-bezier(.2,.75,.2,1)` [Т] native equivalent, press fast-out/no overshoot; no artificial blocking. Page transition opacity + small translation ≤6dp, preserve state; no screen flying across display. Sheet from bottom translate+scrim, dialog slight scale .98→1 and fade, cancel safe. Shared artwork and title/controls reposition/resize to real measured bounds; avoid heavy per-frame layout recalculation where possible, reuse bitmap. On unsupported transition fallback short fade, never crash. Theme transition interpolates roles and preserves contrast during change, no re-init player or downloader. Reduced motion → immediate/short fade, no scale/slide. Video gestures independent of theme and UI motion. Avoid animated backdrop blur; progress uses actual values, no overshoot/fake. Animation metrics: base goal 60 FPS (16.67ms budget), 120 FPS if device supports (8.33ms), 0 artificial launch wait. Not measured yet; no guarantee across devices. 

### 18.1 Критерии движения [Т, R31]

BALANCE tokens обязательны как начальные параметры; измерять на 60/90/120Hz при animator scale 1.0, tolerance предложено ±1 кадр для заданных deterministic transitions при отсутствии system interruption, не для реального GPU под нагрузкой. При rapid input latest intent wins, cancel/rebase from current state, никакого накопления очереди анимаций. Tap feedback запускается в первый доступный кадр, бизнес-действие не ждёт окончания анимации. Sheet/modal/nav keyboard/IME focus не теряется. Reduced motion/scale 0 — убрать scale/slide/shared resize, использовать мгновенную смену или разрешённый короткий fade; не блокировать доступность. Theme switch не пересоздаёт сервис/worker и сохраняет playback/scroll; отрисовка crossfade не смешивает текст с нечитабельной подложкой. Проверка реально записанных frame traces, а не видео презентации.

## 19. QA — доказательная приёмка

Сохранить прежние QA Q00–Q10 и G0–G5, ни один тест не ослаблять. `QA_TRACEABILITY.csv` содержит 52 обязательных ID и X01; все в статусе NOT RUN для новой редакции. Добавить location реализации, конкретный test name/command, commit, device/API/ABI/build, actual outcome, evidence path. Status NOT RUN/PASS/FAIL/BLOCKED/NOT APPLICABLE (только documented truly inapplicable), SKIP только с explicit reason, не считать PASS. Mock UI может доказать UI state, не real acquisition, battery lifecycle или подпись.

| ID | Требование приёмки [П] |
|---|---|
| Q00 | Clean checkout, Gradle wrapper validation, lint/unit/build, dependency provenance/licensing, реальный native runtime probe, разрешённые Android MP4+MP3. |
| Q01 | Реальные экраны и states, Russian, offline cold start, 320/360/393/430dp, ≥1.3 font scale, dark/light, TalkBack, insets. |
| Q02 | Paste/share cold/warm, invalid/unsupported input, metadata failures/cancel, exact formats, no bitrate, known/unknown size, duplicate confirmation. |
| Q03 | Real codecs, audio+video MP4, actual MP3, local convert, duration/probe/decode, long Unicode title, collision, large/corrupt fixture. |
| Q04 | Queue persistence, permitted playlist, cancel/pause/resume, network/Wi-Fi/mobile, storage/revoke, timeout, recovery, truthful progress. |
| Q05 | Search/filter/sort/favorites/history/multiselect, import/export/rename/delete, missing file, cache safety, no folders/playlists. |
| Q06 | Video rotations, aspect fit, all gestures and cancel/multitouch, preview fallback, subtitles/zoom/reset/lock/accessibility, position. No brightness/volume gestures. |
| Q07 | Video background+screen-off pause/no autoplay/PiP, audio lock/minimize/notifications/Bluetooth/focus/noisy/timer/repeat/shuffle/speed/EQ fallback, one active stream. |
| Q08 | Process death/restart/rotation, Room migrations, signed actual N→N+1 upgrade media hash/preferences/positions/favorites/history/queue/grants, staging safe. |
| Q09 | Actual screenshots vs approved references, all states/themes/sizes, motion timings/interruptions, frame metrics, contrast, no clipping/fake media. |
| Q10 | Release signer/ID/ABI/version/hash/non-debug/secret scan, device smoke permitted-source, offline, no ads/accounts/analytics. |

### 19.1 Матрица автоматических тестов

Unit: parser malicious host/userinfo/redirect/scheme/path, format exact selection + fallback, unknown bytes, playlist dedupe, sanitize names collision/Unicode, state transition legality, bounded retry+Retry-After, attempt fencing cancel race, progress monotonic/reset, overflow storage math, journal replay, queue/shuffle/repeat/timer clock, gestures cancel/speed restoration, settings defaults, position clamp. Real Room integration: migrations, transaction races, PREPARED/PUBLISHED/INDEXED crash points, reconciliation, safe cleanup, import/export/delete partial permissions. Controlled local server network chaos: timeouts, connection switch, HTTP 200 vs 206, wrong range, stale validator, expired formats, cancellation, low storage, corrupt body, background interruption. Local deterministic authorized media: owned/generated audible video with visible frames/timecode, MP3, corrupt file, long Unicode, SRT/VTT, large fixture. Verify codec/duration/tracks, source untouched, aborted output absent. External authorized integration independent (YouTube test separate from direct URL and fixture), disclose real access refusal, no bypass.

Compose/instrumentation: real nav/back/restore, search, format selector + exact options, playlist selection, no duplicate job, state controls, all user actions, test tags/semantics, no fake data production. Check previous 20-test suite and upgrade tests retained/extended. Notification denial, theme while music/transfer, orientation locked/auto, mini hide/restore, actual gestures and input cancellation. Security: secret scan, export/controller/URI grants, malicious args, no broad permissions, native provenance, ABI and 16KB alignment, signed nondebug. CI real tests no `continue-on-error` for required checks, no weakening assertions to get green. 

### 19.2 Visual QA matrix

Screens: Home populated/empty/link/error/loading; compact Library populated/empty/no matches/selection/context; format MP4/MP3/unknown/no format/playlist; downloads all states + completed; full audio playing/paused/repeat/shuffle/overflow/long title/no cover; video portrait/landscape/vertical/lock/preview/hidden controls; mini playing/paused/hidden; settings all pages; notices, confirmations, splash, icon. Both themes, 320/360/393/430dp, font 1.0/1.3 plus accessibility larger, gesture and 3-button insets. Actual Android screenshots captured from exact build, not concept/placeholder. Compare material wave, proportions, alignment, typography, CTA/nav contrast, artwork original colors, no overdraw/cheap glow, focus/targets ≥48dp. Visual mockup mismatch: explicitly document which and why, correct before acceptance. No pixel-perfect claim from manually approximated gradients.

### 19.3 Stress / performance

Baseline historical emulator p50 ~100.48ms, p95 ~135.45ms, p95 overrun ~23.14ms, zero >700ms frames in last cited measurement; older reports differ by run. Not phone FPS. [П] Collect actual reference baseline and new on same environment before claiming improvement. Measure startup cold/warm, metadata UI response/cached/uncached, first byte, throughput/process/verify/publish p50/p95, frame duration and missed deadlines/jank/frozen frames, RAM/heap/native/bitmap/thermal/battery, CPU, disk/network. Record refresh rate, Android model, ABI, network conditions, debug/release. 60 FPS base target; 120 only compatible hardware. No absolute FPS or speed guarantee. 

Stress scenarios: 100 audio/video open-close cycles; 500 nav switches; 1000+ library rows (lazy and search); 50 network disconnect/switch toggles; 2h continuous MP3 screen-off; ≥2GB permitted fixture where storage permits; 20 cancel/retry cycles; 20 rapid seeks/holds; 20 repeated transition measurements; 24h soak if feasible on suitable device/runner. Separate quick mandatory smoke from long tests; not count unrun soak as pass. Monitor resource cleanup and no sustained memory growth after warm-up; no crash/ANR, no leaking media service/decoder/process/IO. Include low storage, battery saver, notification denied, revoked SAF, phone calls/noisy, process kill mid publish, reboot/OS timeout. Real phone: 5 min audio lock continuous, system controls; video lock/background pause target <1s, stays paused on unlock; airplane-mode local; update preserves data. User has general prior confirmation, not new QA.

### 19.4 Gates / severity

- G0 traceability all D01–D10 V01–V12 A01–A11 L01–L10 S01–S09 + X01 and new PLATINUM/MOTION/SPEED/CORE acceptance. G1 clean reproducible build/lint/tests/no secrets. G2 actual authorized-source MP4+MP3 and local conversion + audio/video lifecycle/offline. G3 actual screenshots/performance/accessibility. G4 signed exact release and real upgrade, hash/direct private link. G5 owner device smoke with reported limitations.
- P0 security/data loss/crash launch/signing mismatch/unusable acquisition/playback; P1 missing approved function, video background continues, audio background fails, broken queue/convert, severe visual/accessibility issue. P2 minor non-blocking, P3 polish. Zero unresolved P0/P1 for READY, P2/P3 explicit impact/owner acceptance. Source/device-dependent limitations explain, cannot claim real source gate if only direct HTTP passes. Build success ≠ READY. G0–G5 FAIL/BLOCKED → NOT READY/PREVIEW. 

### 19.5 Дополнительные обязательные тесты и измеримые пороги [Т/П, R18, R32, R35]

`QA_AUDIT_CASES.csv` связывает все R-риски с конкретным сценарием и evidence; `QA_APPROVALS.csv` проверяет каждый согласованный выбор U01–U31 независимо от прежних 53 ID. Никакой статус не переносится из 3.0 автоматически. Для каждого обязательного теста recorded commit, build hash, device/API/ABI, network, exact command, actual result, artifact; PASS только при утверждениях и доказательстве. NOT APPLICABLE только если условие действительно отсутствует (например EQ на конкретном устройстве), с доказанным fallback; не использовать для обязательного функционального требования. BLOCKED для источника/устройства/канала не закрывает gate.

Benchmark protocol [Т]: на одинаковом устройстве/release-like build/refresh/network/fixture провести ≥20 cold/warm UI/navigation и ≥10 сопоставимых transfer/metadata runs, чередовать baseline/candidate, фиксировать cache state, raw samples p50/p95, jank/frames deadline, CPU/RAM/PSS/native/thermal/bytes/battery; uncached external latency вариативна, отделять сервер. UI response ≤100ms p95 и warm metadata ≤500ms p95 — цели на подходящем устройстве, uncached 1–3s — favourable target, не SLA. Не объявлять ускорение без paired evidence. При ухудшении p95 >10% либо jank share +2 percentage points на сопоставимых repeatable runs [Т] — investigation и fix либо явное принятие документированного noncritical tradeoff. 0 crash/ANR/data loss/false success; no sustained memory growth: измерить после warm-up и после ≥100 cycles/idle/GC при сопоставимой нагрузке, investigate устойчивый рост и retained owners, не требовать фиктивных 0 bytes. Цель 60fps с бюджетом 16.67ms, 120fps при реальной поддержке 8.33ms. Не сравнивать эмулятор с телефоном напрямую.

Mandatory stress: прежний объём сценариев §19.3 сохранён; 24h soak — планируемая отдельная проверка, при недоступности отметить NOT RUN/BLOCKED, не считать выполненной. Physical device 5min locked audio + 2h long run, реальные Bluetooth/lock/notification, actual offline import/playback/conversion, actual authorized source smoke. N→N+1 проверка с fixture media hashes, favorites/history/queue/preferences, persisted URI grants и активной/paused задачей; отдельно owner install on real phone. Проверить media integrity и отсутствие случайного autoplay; не заменять test с ранее опубликованным APK re-sign fixture.

## 20. Реализация и релиз — только после отдельного разрешения

[У] Сейчас только документация. При разрешении на разработку: проверить baseline and docs; work on approved branch (не force push/reset/overwrite main), implement incremental, tests per step and PROGRESS.md. Поддерживать independently actionable work при реальных блокерах, не давать fake success. 

| Этап | Результат / выходной критерий |
|---|---|
| N00 Audit | exact branch/tag, source map, 52+X01, dependency/runtime check, reproduce baseline, approved reference inspection, plan migration and metrics. |
| N01 CORE | Сначала regression harness и baseline; state machine/recovery/permissions/network/atomic publication/cleanup, audio focus, state modularization, chaos tests. Gate: safe storage/transfer/lifecycle invariants. |
| N02 SPEED | Затем measure inspect/transfer/process; singleflight cache, actual format, Direct/Remux/Convert, resume tracks; compare benchmark, test regressions. Не оптимизировать ценой CORE. |
| N03 PLATINUM foundation | tokens/components/accessibility, static wave and identity vector, theme switching, actual screenshot review before full screen rollout. |
| N04 screens | Home, compact Library, format/playlist sheet, Downloads, Settings/dialogs; real data and states, Q01–Q05. |
| N05 players | Audio/Video/Mini; preserve Media3 service, gestures, repeat/shuffle main, lifecycle/offline, Q06–Q08. |
| N06 MOTION/IDENTITY | shared transitions, navigation, press, notices/theme/splash/icon; visual and perf tests, compare approved images. |
| N07 QA / release | G0–G5, owner phone and actual published N→N+1 retention, signed candidate, exact APK. |

Engineering milestones N00–N07 are plan, not instructions to modify now. Do not conflate with earlier repo P00–P07 phase numbering; maintain old requirements IDs and gate references. At each checkpoint record commands, exact revision, actual test evidence and next step; update docs after approval. Preserve working code/data and 20 instrumentation checks; no broad refactor without regression coverage. 

Release: permanent `com.frame.eclipse` + same existing owner certificate. versionCode >14 and > actual latest published baseline at implementation, versionName proposed next `1.0.0` only after verifying versioning and release scope (not pre-approved exact version). Do not generate new release key. Existing protected environment `frame-release`; secret *names* only: FRAME_SIGNING_KEY_B64, FRAME_STORE_PASSWORD, FRAME_KEY_ALIAS, FRAME_KEY_PASSWORD; public FRAME_CERT_SHA256. Never access/share secret values in chat, logs, code, artifacts. Check stable signer; mismatch STOP release, no delete existing app. Pin third-party Actions full SHA, default contents:read, release-only contents:write, no untrusted PR signing. Reconcile workflows (`frame-foundation.yml`, `release.yml`, publish and CI) with already published prerelease baseline and previous actual signed APK; old fixture-only pass insufficient. Artifact quota failure report and resolve without deleting historical artifacts without permission or weakening gates. 

Clean checkout example (confirm actual module/task names): `./gradlew --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug`; `./gradlew :app:connectedDebugAndroidTest`; release lint/build gated; `apksigner verify --verbose --print-certs`, APK analyzer package/version/ABI, `sha256sum`. Test exact published v0.4.0 or newer real baseline → exact candidate, not repacked/resigned original. Verify media hashes, settings, queue, favorites, progress/history, SAF grants, service state; check non-destructive migrations. No automatic merge/main updates unless owner authorizes. Publish exact tested non-debug APK with checksum and QA report to private GitHub release; owner signed-in phone browser taps direct APK; standard Android install permission/confirmation, no extra apps/password sharing, no forced reinstall. If only ZIP artifact, explain honestly. Preserve old `.sand`/`.preview` private media; export/import only with user permission; new package cannot access sandbox automatically. Old APK cannot safely downgrade DB by assumption. Rollback strategy forward fix + verified backups, not destructive reset. 

### 20.1 Протокол релиза без круговой зависимости [Т, R02, R33–R34, R36]

До разрешения владельца: read-only, не commit/push/merge/CI trigger/sign/publish. После разрешения: N00 фиксирует реальный remote ref и exact current head/tag/release, сверяет старые docs, workflows, package, signed baseline SHA-256 и signer, реальные dependency/engine versions, target API/ABI, тесты. Не восстанавливать прежний ключ заново, не подписывать historical APK повторно. При новом baseline обновить plan и evidence, не менять package/signer. Номер versionName 1.0.0 остаётся предложением; versionCode строго выше всех релевантных опубликованных production candidates и baseline, не переиспользовать уже опубликованную пару.

Последовательность: (1) согласованный commit + G0/G1 checks, G2/G3 tests; (2) protected signed candidate exact bytes на approved ref, secret isolation, apksigner/package/ABI/version/hash; (3) автоматический actual published N→candidate upgrade + media retention, owner install и G5; (4) после G0/G1/G2/G3/G5 PASS, предрелизной части G4 (подпись, хэш, upgrade, доступный private candidate) PASS и zero open P0/P1 — отдельная публикация того же проверенного файла. (5) сверить фактическую final release URL/hash и закрыть G4 полностью; только теперь все G0–G5 PASS и возможен READY. Candidate asset до G5 маркировать «кандидат, не финальная версия», не READY; G4 candidate evidence prerequisite до owner test, окончательная публикация после owner acceptance. Не создавать цикл «нельзя скачать до финальной приёмки». Если main ancestry требует workflow, получить approval merge, не обходить проверку. Если artifact quota недоступна, сохранить отчёт и согласованный private candidate fallback без weakening required gates; не удалять старые artifacts без разрешения.

Evidence manifest: commit SHA, tag/ref, versionCode/name, applicationId, signer SHA-256, APK SHA-256/size/ABI, build workflow run/job, dependency lock/license report, test matrix, screenshots, owner device check, known limitations. Перед publish сравнить hash candidate с asset bytes, запретить overwrite существующего release/tag asset; ошибки подписи/хэша/версии/отсутствующего baseline — STOP. Никаких секретов в prompts/artifacts. Если выпуск не готов, маркировка NOT READY/PREVIEW/BLOCKED, не выдумывать APK или ссылку. Rollback — forward fix с более высоким versionCode и совместимой migration, не uninstall/downgrade по умолчанию.

N00 сверяет официальный upstream requirements yt-dlp/FFmpeg/wrapper/Media3, pinned versions, лицензии/NOTICE и native 16KB alignment, реальный runtime probes. Отдельные deterministic fixtures, authorized direct URL и разрешённый YouTube smoke; только direct fixture PASS не закрывает внешний source gate. При source restricted/unavailable честный BLOCKED, продолжить независимые задачи, не обходить ограничения.

## 21. Открытые пункты и решения, принятые без отдельного согласования

- Редакционный аудит 3.1 завершён по содержимому исходного комплекта 3.0 и согласованным решениям; аудит исходного кода, фактический runtime и внешняя проверка CI не проводились. Не утверждать production-ready, подписанную сборку новой версии, визуальную идентичность или измеренную скорость. Никаких новых CI/QA в этом ходе. Исторические baseline сведения требуют свежей проверки перед работой.
- Точные role colors, gradient stops, dp/sp, timing curves, cache TTL/limits, checkpoint cadence, nav/history/import placement, gesture arbitration и error copy — инженерные уточнения [Т] поверх утверждённого направления. Они не были отдельно выбраны пользователем; критерии контраста/устройства важнее слепого копирования числа. Изменение эстетики или функциональности — только согласованно.
- Референс — сгенерированный макет, не файл Figma/вектор. Нужно подготовить воспроизводимые статичные волны и adaptive icon D с ручной визуальной сверкой. Полный pixel parity не доказан. Не использовать демонстрационные названия/изображения в production.
- Автообновления private GitHub требуют безопасного источника метаданных; без него честный fallback и открытый blocker, не встраивать secrets и не открывать репозиторий. Source availability/extractor/JS/codec/Android background APIs проверить по текущему upstream на реализации; не обходить запреты.
- Настройки S06 и история L04 сохранены из прежнего контракта, хотя не нарисованы в последних mockups; помещены в компактные вторичные меню, чтобы не удалять функции. Повтор/перемешивание размещены на основном audio экране по последнему явному выбору. Центральные video prev/next удалены по последнему выбору, не удалены audio queue controls.
- Старые visual specs ECLIPSE/SAND заменить согласованно при implementation, функциональные/QA инварианты не отменять. Версия 1.0.0 — предложение, фактический номер после проверки релизов. Реальные физические тесты и authorized external smoke остаются обязательными. 

## 22. Источники и порядок чтения

Основные источники требований: последовательные утверждения пользователя в этом обсуждении FRAME PLATINUM/MOTION/IDENTITY, прежние обсуждения FRAME SPEED/CORE и утверждённые изображения. Источники из GitHub прочитаны без записи:

- [AGENTS.md](https://github.com/umar3767/FRAME/blob/planning/frame-next/AGENTS.md) — операционный контракт (blob c655b6f4126089a6260f756d0eaf25e607a4c04c).
- [FRAME_MASTER.md](https://github.com/umar3767/FRAME/blob/planning/frame-next/FRAME_MASTER.md) — v2.0/v2.1, 52 IDs + X01 (blob 88c06b62f0df32541922ca696b9c81c1b931c1c4).
- [QA.md](https://github.com/umar3767/FRAME/blob/planning/frame-next/QA.md) — Q00–Q10, G0–G5, evidence (blob d991dc0584052564c5346279f9fae0367c0294e2).
- [FRAME_NEXT_PREPARATION](https://github.com/umar3767/FRAME/blob/planning/frame-next/docs/FRAME_NEXT_PREPARATION.md) — update continuity, proposals, часть статусов signing исторически устарела.
- [PROGRESS.md](https://github.com/umar3767/FRAME/blob/planning/frame-next/PROGRESS.md), [PHONE_DELIVERY.md](https://github.com/umar3767/FRAME/blob/planning/frame-next/docs/PHONE_DELIVERY.md) — historical evidence, private delivery.
- [Постоянный baseline v0.4.0](https://github.com/umar3767/FRAME/releases/tag/v0.4.0), [исторический CI](https://github.com/umar3767/FRAME/actions/runs/48521945493) — ссылки из предыдущего проектного контекста; свежий запуск не выполнялся.
- Ссылки для проверки при реализации, не заявления о текущих версиях: https://github.com/shadcn-ui/ui (принципы компонентов), https://github.com/yt-dlp/yt-dlp, https://github.com/yt-dlp/yt-dlp/wiki/ejs, https://developer.android.com/media/media3/session/background-playback, https://developer.android.com/develop/background-work/services/fgs/timeout, https://developer.android.com/guide/practices/page-sizes.

**Итог:** FRAME MASTER 3.1 фиксирует согласованную продуктовую и визуальную основу и исправленные инженерные критерии. 36 замечаний отслеживаются в AUDIT_REPORT.md; тесты в QA_AUDIT_CASES.csv, отдельные выборы в QA_APPROVALS.csv. Это финальная редакция требований, не финальное приложение и не закрытие блокеров. До отдельного разрешения — исключительно документация; после разрешения — доказательная реализация, без отсебятины и без потери данных.

## Приложение A — обязательная трассировка 52 + X01

Все строки обязательны, статус новой редакции NOT RUN. Детальные positive/negative checks и поля доказательств — в CSV.

| ID | Требование | Раздел | QA |
|---|---|---|---|
| D01 | Ввод URL, явная вставка и редактирование | 8,10 | Q02 |
| D02 | Android share target cold/warm | 7,8 | Q02 |
| D03 | Реальные title/duration/thumbnail | 4,10 | Q02 |
| D04 | Только доступные 144p–2160p | 4,10 | Q02,Q03 |
| D05 | Реальные байты/скорость/ETA/этап/прогресс | 3,4,11 | Q04 |
| D06 | Фоновая загрузка при lock/background в рамках ОС | 5,11 | Q04,Q10 |
| D07 | Durable FIFO очередь | 3,4,11 | Q04,Q08 |
| D08 | Pause/resume при поддержке | 4,5,11 | Q04 |
| D09 | Bounded retry transient | 4,5 | Q04 |
| D10 | Выбор элементов разрешённого source playlist | 10 | Q02,Q04 |
| V01 | Fullscreen и back | 13 | Q06 |
| V02 | Portrait/landscape и aspect | 13 | Q06 |
| V03 | Double tap seek | 13 | Q06 |
| V04 | Hold right 2x | 13 | Q06 |
| V05 | Hold left repeat backward seek | 13 | Q06 |
| V06 | Playback speed .25–3x где поддерживается | 13 | Q06 |
| V07 | Scrub + throttled frame preview | 13 | Q06 |
| V08 | Save/restore position | 12,13 | Q06,Q08 |
| V09 | Control lock/unlock | 13 | Q06 |
| V10 | Pinch zoom/reset | 13 | Q06 |
| V11 | Embedded/sidecar subtitles | 13 | Q06 |
| V12 | Видео pause background/lock, no auto resume | 13 | Q07 |
| A01 | Audio screen-off | 12 | Q07 |
| A02 | Audio background | 12 | Q07 |
| A03 | Media notification/lock-screen | 12,16 | Q07 |
| A04 | Bluetooth/headset transport | 12 | Q07 |
| A05 | Sleep timer | 12 | Q07 |
| A06 | Equalizer supported | 12 | Q07 |
| A07 | Audio speed/pitch | 12 | Q07 |
| A08 | Repeat off/one/all на основном экране | 12 | Q07 |
| A09 | Shuffle на основном экране | 12 | Q07 |
| A10 | Saved audio position | 12 | Q07,Q08 |
| A11 | Audio ±10s seek жестом | 12 | Q07 |
| L01 | All/video/audio filters | 9 | Q05 |
| L02 | Title search | 9 | Q05 |
| L03 | Favorites | 9,12 | Q05 |
| L04 | Playback history | 7,9,12 | Q05,Q08 |
| L05 | Sort date/name/size | 9 | Q05 |
| L06 | Multi-select | 9 | Q05 |
| L07 | Rename/delete confirmation | 5,9,16 | Q05 |
| L08 | Local import | 5,9 | Q03,Q05 |
| L09 | Export/share | 5,9 | Q05 |
| L10 | Local MP4→MP3 | 4,9 | Q03,Q05 |
| S01 | Offline playback | 5,12,13 | Q07,Q10 |
| S02 | No registration/ads | 1,15 | Q10 |
| S03 | Dark/light PLATINUM/system default | 6,15,18 | Q01,Q09 |
| S04 | Storage usage | 5,15 | Q05 |
| S05 | Destination selection | 5,15 | Q04,Q05 |
| S06 | Configurable seek step/hold speed | 13,15 | Q06,Q07 |
| S07 | Wi-Fi-only toggle | 5,15 | Q04 |
| S08 | Downloader/app update check | 15,20 | Q10 |
| S09 | In-place update data retained | 1,20 | Q08,Q10 |
| X01 | Queue previous/next + mini audio player | 12,14 | Q07,Q09 |
