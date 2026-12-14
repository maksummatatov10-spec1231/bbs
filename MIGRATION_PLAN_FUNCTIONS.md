# План 1 — полный функциональный перенос BBS → BBS FS

**Дата плана:** 2026-12-13  
**Целевая ветка проекта:** BBS FS для Minecraft 1.21.11, Java 21.  
**Исходные линии:** предоставленный `bbs-2.5-26.3.jar` (provenance указывает на `mchorse/bbs2` commit `4452865…`, ветка `26.3`) и BBS FS 2.7 / ветка `1.21.11`. Это разные версии Minecraft: копирование байткода или механическое слияние не является способом переноса.

## Цель и правило завершения

Перенести **каждое подтверждённое поведенческое отличие**, которое присутствует в исходной линии BBS и отсутствует в BBS FS, адаптировав его к API/архитектуре Minecraft 1.21.11. Уникальные имена классов, ресурсов и JSON-файлов — только подсказки для аудита, не доказательство отсутствующей функции.

План считается закрытым только когда у каждого найденного различия есть статус `Перенесено и проверено`, `Уже есть и проверено` либо согласованное объяснение `Не применимо`; нет строк со статусами `Нужно сверить`, `В работе` или `Не проверено`. Для функциональности, которой нужны клиентские действия, одной компиляции недостаточно.

## Этапы

### F0. Зафиксировать базу сравнения и протокол доказательств — ЗАВЕРШЁН 2026-12-13

- Сохранить точные SHA-256 JAR, upstream commit, FS commit, версии Minecraft/Java и состав тестового клиента.
- Сверить предоставленные архивы с исходными репозиториями; отличать изменения между BBS 2.5, BBS 2.6 и BBS FS 2.7.
- Создать единую таблицу аудита: ID, исходный commit/класс/ресурс, наблюдаемое поведение BBS, поведение FS, статус, портируемые файлы, тесты, screenshot/evidence links.
- Не переносить уникальные классы/ресурсы «по имени» без выяснения их вызывающего кода, данных и пользовательского сценария.

**Проверка/артефакт:** зафиксированные SHA и инвентарь; базовый dashboard screenshot `ci-smoke/latest-bbs-dashboard.png` остаётся ориентиром стартового клиента, а не доказательством всех функций. F0 закрыт артефактами [`FUNCTION_AUDIT_BASELINE.md`](FUNCTION_AUDIT_BASELINE.md) и [`ci-evidence/functions/F0/manifest.json`](ci-evidence/functions/F0/manifest.json). JAR pinned по его hash и metadata; upstream commit — recorded attribution, не reproducible binary claim.

### F1. Закрыть аудит изменений BBS после исходного JAR

Перепроверить все upstream commits от точного commit загруженного JAR до выбранного BBS 26.3 HEAD, затем сверить каждый с FS. В предыдущем анализе было перечислено 14 коммитов и такие темы:

- фильтры Vignette/Pixelize, Bloom, анимация параметров фильтра;
- вертикальный zoom клипов и additive Shift-selection;
- waveform sampling/coloring;
- поздний replay render;
- zoom редакторов;
- addon registration APIs;
- shutter angle, temporal stepping, held-frame screenshots/video;
- очистка MotionPath при смене мира;
- chroma block directional shade;
- положение actor toggle в replay UI.

Предварительные пометки из `JAR_ANALYSIS.md` — только гипотезы до runtime-проверки: некоторые функции перенесены ранее; waveform sampling, zoom редакторов и часть addon API уже имеют FS-эквиваленты; chroma shade выглядит реализованным в модели; actor-toggle candidate перенесён и прошёл отдельный interaction/screenshot smoke, но остальные filter/shutter и рендерные изменения требуют функциональной проверки.

**Проверка/артефакт:** для каждой строки — тест реального действия в клиенте; скриншоты до/после либо подтверждающий экран/таймлайн. Для сериализации — тест round-trip плюс screenshot соответствующего редактора.

### F2. UI, replay, timeline и привычные рабочие сценарии

- Довести все оставшиеся изменения replay list/properties и actor controls до поведения источника, сохранив доступность дополнительных FS-настроек.
- Пройти клипы, multi-selection, вертикальный/горизонтальный zoom, keyframe editor и timeline scale.
- Проверить rename, duplicate, enable/disable, playback, looping, выбор нескольких replay и редактирование каждого изменённого свойства.

**Критерии:** сохраняемое состояние не теряется после закрытия/повторного открытия; настройки отражаются в рендере; нет регрессий selection и hotkeys.  
**Скриншоты:** список replay, изменённый properties panel, timeline до/после, playback кадр.

### F3. Film render pipeline и графические функции BBS

- Сверить полный набор фильтров, порядок применения, ключевые параметры, blending/color-space и поведение отключённых фильтров.
- Проверить Bloom, Vignette, Pixelize и остальные перенесённые filters по нескольким значениям параметров; проверить анимацию `enabled`/strength/параметров на таймлайне.
- Проверить chroma materials/shading и все перенесённые render overrides.
- Отдельно записать runtime-отличия Iris/Sodium и корректную работу без них.

**Критерии:** совпадение контрольных кадров с upstream-эталонами в пределах заранее описанных tolerances; корректная сериализация анимированных параметров; отсутствие чёрных/пустых targets и ошибок shader compilation.  
**Скриншоты:** один общий контрольный film frame, кадры каждого эффекта на известном тестовом материале, UI параметров и keyframes.

### F4. Модели, формы, cubic/editor, constraints/IK/physics

- Из class/resource diffs составить список кандидатных behavior clusters: model editor/undo/format/repository, constraints, IK, physics, armor/model config, CEM, forms/renderers и thumbnail/cache lifecycle.
- Для каждого кластера определить, есть ли эквивалент в FS с тем же поведением; «нет класса с таким именем» не означает «нет функции».
- Переносить только подтверждённые пропуски, по одному функциональному кластеру, с адаптацией сериализации и обратной совместимости данных.

**Критерии:** тесты на load/save существующих assets, воспроизводимая сцена/модель, корректная работа gizmo/editor и runtime renderer.  
**Скриншоты:** исходная/отредактированная модель, UI инструмента, результат в игре; для IK/physics — несколько кадров/короткий capture плюс логи, а не только статичный dashboard.

### F5. Addon/API, actions, data migration, localization и ресурсы

- Проверить все upstream addon extension points/events, keybinds, settings, forms, imports/exporters, model loaders и renderer hooks против FS API.
- Сверить настройки, действия/клипы, legacy identifiers, localization keys, shaders/assets/JSON и migration behavior.
- Проверить старые пользовательские проекты/films и сохранения после загрузки/повторного сохранения.

**Критерии:** addon API tests и compile fixture; round-trip и миграционные тесты; нет пропавших UI labels или `missing texture` в проверяемых сценариях.  
**Скриншоты:** экраны регистрации/настроек, локализованные UI-примеры, загруженные сцены/ассеты.

### F6. Интеграционная приёмка полного функционального переноса

- Пройти реальный сценарий: открыть существующий проект → редактировать модели/replays/keyframes/filters → сохранить → закрыть/перезапустить → открыть снова → воспроизвести экспортируемый кадр/клип.
- Запустить все unit/round-trip tests, build, client smoke и feature-specific UI/visual test matrix.
- Закрыть каждую строку audit matrix, прикрепить доказательство и отметить явно неприменимые upstream-изменения.

**Выход:** итоговый `JAR_ANALYSIS.md` с таблицей `функция → решение → проверка → evidence`; только после этого можно сказать, что полный перенос BBS→FS закрыт.

## Обязательный протокол GitHub и скриншотов для каждого этапа F1–F6

1. Код и тесты остаются в текущей ветке Arena; никаких рабочих изменений в другой ветке.
2. Каждый этап выполняется отдельным набором небольших изменений, но этап принимается только целиком после всех относящихся к нему тестов.
3. На каждый этап CI сохраняет Actions artifact **и** постоянное evidence в репозитории: `ci-evidence/functions/Fx/` — PNG(и), лог smoke, manifest с commit SHA, run ID, сценарием и версиями. Текущий `ci-smoke/latest-*` оставляется для последнего общего smoke; он не заменяет исторические snapshots.
4. Если feature имеет визуальный результат — скриншоты до/после и при необходимости промежуточные состояния. Если визуально показать внутреннее поведение нельзя — screenshot тестового UI плюс unit/round-trip logs. Не заявлять этап пройденным по одному build.
5. После теста screenshot проверяется человеком/визуально до отметки `Принято`; dashboard screenshot не засчитывается за проверку фильтра, модели, replay или другого не показанного поведения.

## Текущий статус

- F0 завершён; полный audit и перенос **ещё не завершены**.
- F1 начат: candidate из upstream 26.3 `actor` toggle перемещён из replay properties в панель replay list; отдельный клиентский сценарий проверил выбор двух replay, переключение их actor off/on, сохранение actor-pickup и screenshot. Run [49154351882](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49154351882) прошёл; evidence/manifest: [`ci-evidence/functions/F1/actor-toggle-manifest.json`](ci-evidence/functions/F1/actor-toggle-manifest.json). Скриншот просмотрен: toggle и обе тестовые строки видны. `ColorFilterSemanticsTest` проверяет neutral shader slots, model/shader ID agreement, finite inputs, list/unknown-type round-trip, nested animated parameter serialization/interpolation и генерацию filter pass; build/check [49156144947](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49156144947) успешен.
- Дополнительно color-filter runtime прошёл отдельную настоящую клиентскую проверку через film editor timeline runner: run [49166193852](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49166193852) изолированно применил все 12 типов через `FilterClip` → `FilmColorRenderer` на OpenGL/Mesa llvmpipe и сохранил отдельный OpenGL screenshot каждой ветви (`color-filter-<type>-opengl.png`). Smoke требует для каждого branch mean delta ≥2.5 и ≥10% sampled pixels с суммарным RGB delta ≥3; для повышения визуальной заметности hue, temperature, vibrance и vignette параметры fixture были усилены. Manifest содержит per-branch метрики (для этого run mean channel delta 3.78–32.45, changed sample share 17.7–100%). GPU readback и upright orientation общего кадра прошли (mean delta 32.45, 98.5% видимых изменений, direct correlation 0.917 против flipped 0.012). Все 12 branch screenshots визуально просмотрены агентом: fish-eye, chromatic aberration, pixelize, colorize, hue/temperature/vibrance и vignette эффекты заметны, хотя часть цветовых изменений тоньше геометрических. Это OpenGL synthetic-film UI fixture, не кадр содержательной игровой сцены/upstream-reference и не Vulkan; manifest намеренно оставляет `visual_review: pending human inspection`. Другие upstream filter/shutter и рендерные изменения F1/F3 остаются открытыми. Повторный F3 client smoke [49358137233](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49358137233) на последнем коде снова прошёл 12 изолированных shader branches, ordered Exposure → Colorize, pixel/readback/orientation checks; evidence обновлено в `ci-evidence/filters/`. Это всё ещё synthetic OpenGL fixture: chained Exposure → Bloom headroom/reference parity и human review остаются открытыми. Работа F3 продолжена: run [49330084319](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49330084319) поверх полного набора изолированных 12 shader branches добавил настоящий упорядоченный `FilterClip` chain `exposure → colorize`, проверил порядок emitted passes через film timeline и сравнил chain screenshot с baseline; manifest с PNG находится в `ci-evidence/filters/color-filter-manifest.json`. Новый chain smoke прошёл на OpenGL/llvmpipe; screenshot открыт и визуально показывает выраженный red-blue chain result на UI fixture, но human review остаётся pending. Он остаётся synthetic, без upstream reference-scene parity, animated enabled/strength checks и Vulkan.
- F2 частично проверен. Расширенный client run [49328360477](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49328360477) в настоящем film/replay editor выбрал два replay, проверил actor off/on, enabled и rename fan-out на оба, дублирование двух строк с новым стабильным identity/сохранённой меткой и доступность actor-pickup; run прошёл, screenshot и manifest находятся в `ci-evidence/functions/F2/`; agent просмотрел кадр — видно film/replay editor, несколько новых строк `CI renamed replay` и timeline (OpenGL/llvmpipe, human visual review всё ещё pending). Более ранние actor checks — [49299934308](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49299934308). Добавлен `TimelineScaleSemanticsTest`, проверяющий изменение масштаба и сохранение значения под cursor для горизонтальной (clip/keyframe) и inverse-vertical осей; build/check [49329685650](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49329685650) прошёл уже с явной проверкой, что zoom действительно изменил scale на ожидаемое значение. `ReplayWorkflowSemanticsTest` покрывает стабильную identity после reorder/save-load, rename/enable/category/keyframe persistence, duplicate identity/content, looping tick и disabled state round-trip. Новый feature run [49333776702](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49333776702) прошёл на коде из `5be4b2d` (manifest source SHA `72c61bd`): client UI проверил двухклипный copy/paste, runner play/advance/pause и replay loop tick 13→1; новый compressed `FilmManager` save/reopen assertion также прошёл, подтвердив edits, replay stable IDs, loop state и camera clips/durations после повторной загрузки. Build [49333764994](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49333764994) на этом коде успешен; обновлённые логи/manifest/screenshot сохранены в `ci-evidence/functions/F2/`. В этом раннем run ещё отсутствовали UI проверки clip multi-selection/hotkeys, горизонтального и inverse-vertical zoom, keyframe editing и полного пользовательского UI close/reopen lifecycle; эти runtime gaps впоследствии покрыли расширенные runs [49347240287](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49347240287) и [49350235912](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49350235912), но недостающие отдельные timeline/playback screenshots и обязательный human visual review остаются. Все эти smoke используют OpenGL/llvmpipe и не подтверждают Vulkan. Run [49327199810](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49327199810) упал из-за ошибочной smoke-проверки количества одинаково названных duplicate-моделей, а не из-за production кода; после исправления assertion [49328360477](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49328360477) прошёл. Последние расширенные client runs [49347240287](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49347240287) и повторный [49350235912](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49350235912) прошли все F2 проверки, перечисленные в manifest на клиенте: multi-select, actor/enable/rename/duplicate/pickup, multi-clip copy/paste, реальный keyframe create/select/edit, горизонтальный и inverse-vertical zoom, runner play/loop/pause и compressed save/reopen с сохранением стабильных ID/состояния. Run [49350235912](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49350235912) также загрузил повторно сохранённую модель в реальный film editor и восстановил replay/keyframe UI, но пока не нажимал пользовательские UI close/open действия; добавляю отдельные кадры playback и keyframe editor, а UI navigation screenshot остаётся дополнительным acceptance gap. Build [49349068111](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49349068111) успешен на последнем коде, manifest/log/screenshot — `ci-evidence/functions/F2/`. Агент визуально осмотрел единственный актуальный screenshot: список и properties panel видны; Добавленный screenshot harness прошёл повторный `actor-toggle` client run [49361211473](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49361211473): основной кадр снят при активном playback, отдельный кадр показывает paused keyframe editor с восстановленным выбранным ключом и открытой property panel; оба PNG, manifest и logs записаны в `ci-evidence/functions/F2/`. Это OpenGL/llvmpipe evidence. Агент проверил оба кадра: на playback screenshot видна активная кнопка pause и timeline, на paused кадре видны восстановленный ключ (tick 21, value 2.5) и property editor. Feature run [49382537828](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49382537828) теперь действительно закрыл `UIScreen`, убедился, что Minecraft вернулся на `TitleScreen`, выдержал client ticks, открыл dashboard тем же `UIScreen.open` путём, проверил восстановленные Film/replay/keyframe editor/property editor, сохранил отдельный reopened UI кадр и лишь затем возобновил playback. Лог подтверждает `PASS: closed and reopened BBS UI`; manifest и три OpenGL/llvmpipe screenshots записаны в `ci-evidence/functions/F2/`. Агент осмотрел все три кадра: playback, paused selected keyframe/property editor и reopened dashboard с тем же сохранённым editor state отображаются; human visual acceptance пользователя ещё требуется, поэтому F2 пока не закрываю.
- Есть отдельные ранее сделанные переносы по replay/timeline/filter и client-test harness; точные детали/ограничения остаются в `JAR_ANALYSIS.md`.
- Latest dashboard smoke показывает только запуск и BBS FS dashboard. Pixel-probe sample дополнительно сравнивается с тем же пикселем screenshot; это проверяет один GPU readback path, не полный набор UI-функций.
- Known remaining items: сравнение film-filter output на содержательной тестовой сцене с upstream-reference кадрами/несколькими параметрами, расследование точности intermediate targets (upstream RGBA16_FLOAT против FS RGBA8; MC 1.21.11 TextureFormat не даёт float16, а существующий BBS `RGBA_F16`/`GL_RGBA16F` mapping относится только к отдельному raw-GL `Texture` path и не подключён к film-pass цепочке `GpuTextureView`), runtime-проверка chroma shading, остальные feature clusters и финальная матрица F1 ещё требуют закрытия; actor-toggle candidate проверен как отдельный срез, см. F1 manifest.
