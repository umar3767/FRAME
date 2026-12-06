# Приёмка функций FRAME

«Открыт» означает, что полный положительный и отрицательный сценарий ещё требует подтверждения. Имена тестов обозначают покрываемую часть. Результаты CI и устройства приведены в [отчёте](release-report.md).

| ID | Требование | Реализация | Проверка | Приёмка |
|---|---|---|---|---|
| D01 | Explicit paste from clipboard; editable single URL field; keyboard submit and accessible trailing action. | [MainActivity.kt](../../app/src/main/java/com/frame/eclipse/MainActivity.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D02 | Android share target for text URLs; warm/cold launch routes once, rejects ambiguous input. | [MainActivity.kt](../../app/src/main/java/com/frame/eclipse/MainActivity.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D03 | Resolve thumbnail, title, duration before download; unavailable metadata handled. | [FormatSheet.kt](../../app/src/main/java/com/frame/eclipse/ui/FormatSheet.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D04 | MP4 available resolutions 144p–2160p; no imaginary options or silent downgrade. | [FormatSheet.kt](../../app/src/main/java/com/frame/eclipse/ui/FormatSheet.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D05 | Estimated bytes, speed, ETA, stage and determinate/indeterminate progress. | [TransferService.kt](../../app/src/main/java/com/frame/eclipse/acquisition/TransferService.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D06 | User-initiated download continues with screen locked/background within OS limits. | [TransferService.kt](../../app/src/main/java/com/frame/eclipse/acquisition/TransferService.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D07 | Durable ordered queue, persisted independently of UI. | [TransferService.kt](../../app/src/main/java/com/frame/eclipse/acquisition/TransferService.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D08 | Pause/resume where supported; otherwise show stop/restart honestly. | [TransferService.kt](../../app/src/main/java/com/frame/eclipse/acquisition/TransferService.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D09 | Bounded retry on transient network failure, not on restrictions. | [TransferService.kt](../../app/src/main/java/com/frame/eclipse/acquisition/TransferService.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| D10 | Authorized source playlists, preview/select items, dedupe and confirm aggregate size. | [FormatSheet.kt](../../app/src/main/java/com/frame/eclipse/ui/FormatSheet.kt) | Q02/Q04 · AuthorizedSourceTest / CatalogTest | Открыт |
| V01 | Fullscreen video and exit/back behavior. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V02 | Portrait/landscape and correct aspect ratio. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V03 | Double tap left/right seek. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V04 | Hold right temporary 2x default. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V05 | Hold left repeated backward seek. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V06 | Playback speed 0.25x–3x where supported. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V07 | Scrub with throttled frame preview where supported. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V08 | Save/restore position and duration. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V09 | Lock controls with discoverable unlock. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V10 | Pinch zoom and reset. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V11 | Available embedded/sidecar subtitles. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| V12 | Screen-off/background video pause, no automatic resume. | [VideoScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/VideoScreen.kt) | Q06/Q07 · DeviceFlowTest | Открыт |
| A01 | Audio continues with screen locked. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | 301443 мс при погашенном экране, Android 15. Ожидается телефон. |
| A02 | Audio continues in background. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A03 | Media notification and lock screen controls. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A04 | Bluetooth/headset playback controls. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A05 | Sleep timer. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A06 | Equalizer on supported devices. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A07 | Speed with pitch preserved where supported. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A08 | Repeat one/all/off. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A09 | Shuffle. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A10 | Saved audio position. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| A11 | Audio ±10s seek. | [AudioService.kt](../../app/src/main/java/com/frame/eclipse/playback/AudioService.kt) | Q07 · PlaybackLifecycleTest / DeviceFlowTest | Открыт |
| L01 | All/video/audio filters. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L02 | Search title. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L03 | Favorites. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L04 | Playback history. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L05 | Sort date/name/size. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L06 | Multi-select. | [CollectionScreens.kt](../../app/src/main/java/com/frame/eclipse/ui/CollectionScreens.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L07 | Rename/delete with appropriate confirmation. | [MediaRepository.kt](../../app/src/main/java/com/frame/eclipse/data/MediaRepository.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L08 | Import local files. | [MediaRepository.kt](../../app/src/main/java/com/frame/eclipse/data/MediaRepository.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L09 | Export/share local files. | [MainActivity.kt](../../app/src/main/java/com/frame/eclipse/MainActivity.kt) | Q03/Q05 · DeviceFlowTest / CatalogTest | Открыт |
| L10 | Real local MP4→MP3 conversion. | [Engine.kt](../../app/src/main/java/com/frame/eclipse/acquisition/Engine.kt) | Q03 · EngineTest | Android 15, собственный MP4→MP3 и ffprobe прошли. Сквозная проверка очереди запущена. |
| S01 | Offline playback. | [MainActivity.kt](../../app/src/main/java/com/frame/eclipse/MainActivity.kt) | Q01/Q08/Q10 | Открыт |
| S02 | No registration/ads. | [MainActivity.kt](../../app/src/main/java/com/frame/eclipse/MainActivity.kt) | Q01/Q08/Q10 | Открыт |
| S03 | Dark ECLIPSE/light adaptation. | [Eclipse.kt](../../app/src/main/java/com/frame/eclipse/ui/Eclipse.kt) | Q01/Q08/Q10 | Открыт |
| S04 | Storage usage. | [PreferencesScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/PreferencesScreen.kt) | Q01/Q08/Q10 | Открыт |
| S05 | Supported destination selection. | [PreferencesScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/PreferencesScreen.kt) | Q01/Q08/Q10 | Открыт |
| S06 | Configurable seek step and hold speed. | [PreferencesScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/PreferencesScreen.kt) | Q01/Q08/Q10 | Открыт |
| S07 | Wi-Fi-only toggle. | [PreferencesScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/PreferencesScreen.kt) | Q01/Q08/Q10 | Открыт |
| S08 | Check downloader/app updates. | [PreferencesScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/PreferencesScreen.kt) | Q01/Q08/Q10 | Открыт |
| S09 | In-place APK update without losing media. | [Catalog.kt](../../app/src/main/java/com/frame/eclipse/data/Catalog.kt) | Q08 · CatalogTest / проверка обновления APK | Установленное preview 2→3 прошло. Постоянная релизная подпись ожидается. |
| X01 | Audio queue and mini-player | [AudioScreen.kt](../../app/src/main/java/com/frame/eclipse/ui/AudioScreen.kt) | Q07 · DeviceFlowTest | Открыт |
