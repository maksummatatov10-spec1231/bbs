# План 2 — перенос всех графических путей BBS FS на Vulkan-compatible GPU API

**Дата плана:** 2026-12-13  
**Цель:** убрать backend-specific OpenGL из всех собственных графических путей BBS FS и добиться воспроизводимой работы проекта с Vulkan renderer на Minecraft 1.21.11.  
**Важно:** использование `GpuTexture`, `CommandEncoder` или успешный запуск с llvmpipe само по себе не доказывает поддержку Vulkan. VulkanMod — отдельный renderer; финальное доказательство требует реального Vulkan backend и клиентского screenshot, где в логе зафиксирован этот backend.

## Цель и критерий завершения

Каждый BBS графический subsystem должен использовать renderer-neutral Minecraft GPU abstractions либо явно изолированный compatibility API, который подтверждён на целевом Vulkan renderer. По итогам инвентаря не должно оставаться незакрытых raw GL resource creation/binding/upload/readback/framebuffer calls в собственном BBS пути. Каждый subsystem проходит feature-specific test и проверку кадром.

Порт считается завершённым только когда одновременно выполнены все условия:

- весь GL-инвентарь закрыт строка за строкой и проверен повторным поиском/ревью;
- обычный Minecraft renderer baseline не регрессировал;
- тестовый клиент действительно использует VulkanMod/Vulkan, а не OpenGL fallback;
- все smoke cases запускаются, скриншоты визуально проверены и сохранены в GitHub evidence;
- shaders, textures, custom framebuffers, picking, recording, screenshots/readback, Iris/PBR и UI проверены соответствующими сценариями.

## Этапы

### V0. Полный GPU backend inventory и baseline — ЗАВЕРШЁН 2026-12-13

- Зафиксировать все прямые GL imports, calls, implicit GL-ID casts и смешанные backend boundaries; сгруппировать по subsystems и caller graph.
- Текущий узкий scan даёт 217 GL call/constant references в 24 файлах плюс 53 явных GL imports в 25 файлах; дополнить его semantic/code review, поскольку `GlTexture.getGlId()`, GL-backed wrappers и API-вызовы могут не ловиться простым grep.
- Разделить список на texture lifecycle, framebuffer/renderbuffer/viewport, upload/parameters, draw pipelines/shaders, screenshot/readback, video/PBO, stencil/picking, BBS world rendering/resize, Iris/PBR wrappers, diagnostics/debug.
- Записать текущие OpenGL baseline smoke/screenshots по каждому доступному сценарию и определить expected output для сравнения.

**Выход:** inventory/caller map и OpenGL startup baseline зафиксированы в [`VULKAN_GL_INVENTORY.md`](VULKAN_GL_INVENTORY.md), [`ci-evidence/vulkan/V0/inventory.json`](ci-evidence/vulkan/V0/inventory.json) и [`ci-evidence/vulkan/V0/manifest.json`](ci-evidence/vulkan/V0/manifest.json). V0 закрывает построение backlog и общий baseline; каждый V1–V5 перенос обязан приложить feature-specific screenshot и test evidence до принятия своего среза. Никаких GL-вызовов не удалять без замены и runtime-сценария.

### V1. Texture ownership, upload, sampling, filtering и deletion

- Перенести `graphics/texture/Texture.java`, `TextureManager`, `AnimatedTexture`, `Pixels` upload/update, filters/wrap/mipmap, ownership, hot reload and cleanup на device-owned `GpuTexture`/view/sampler и `CommandEncoder`.
- Сохранить текущие функции BBS (formats, alpha/translucency scan, filtering, animation, cache/variants, Iris lookup), но заменить raw integer texture id API на typed GPU handles/Identifier boundary.
- Найти и постепенно заменить consumers, которые напрямую используют `texture.id`, GL texture units, `GlTexture.getGlId()` или `drawAdoptedGlTexture`.

**Критерии:** загрузка/перезагрузка/deletion тестовых текстур, alpha/mipmap/filter fixtures; рендер UI, model, form, particle и PBR-примера.  
**Скриншоты:** texture browser (nearest/linear), прозрачная модель, анимированная текстура, фильтрованный material.

### V2. Custom render targets, framebuffer/renderbuffer, stencil/picking

- Заменить собственный `Framebuffer`/`Renderbuffer` FBO lifecycle на `GpuTextureView` attachments + `CommandEncoder.createRenderPass`, включая resize, clear, viewport, depth/stencil requirements.
- Перенести `StencilFormFramebuffer` color/depth/index/highlight targets, picking и формы framebuffer; удалить private raw read FBO и любые `GlTexture` cast после эквивалентной GPU buffer/native image readback.
- Перестроить `BBSRendering`/`WindowFramebuffer` resize/replace/composite так, чтобы backend не зависел от `glBindFramebuffer`, `glFramebufferTexture2D`, `glBlitFramebuffer` и raw `glViewport`.

**Критерии:** корректное depth occlusion, selectable form/bone, hover outline, UI offscreen target, world/interface composition и resize/window scaling.  
**Скриншоты:** модель-панель с highlight, film picker, Gizmo, framebuffer form, игровой кадр до/после resize.

### V3. Draw pipelines, custom shaders и все BBS GUI/world/model графические пути

- Свести собственные draw operations к RenderPipeline/RenderPass/DrawContext/typed GPU texture views; мигрировать `Batcher2D`/adopted textures и custom draw layers.
- Проверить и адаптировать `BBSRendering`, `BBSShaders`, `ScreenQuadPass`, `BBSPickerRenderer`, `ModelPreviewRenderer`, `FramebufferFormRenderer`, `FormOverlay`, debug viewers, video/image/film rendering и все shader assets.
- Сверить blend state, depth, stencil, sampler modes, color spaces, shader defines, attachment formats и pass ordering на обоих renderer backends.

**Критерии:** no missing/black textures, no shader compile errors, screen composition order correct, no accidental GL-only pipeline calls.  
**Скриншоты:** dashboard/UI, model editor, form preview, particle preview, replay viewport, film filter output и custom world render.

### V4. GPU readback, screenshot, picker pixel, video capture/export

- Довести `ScreenshotRecorder` произвольной BBS texture overload с текущего `glGetTexImage` до GPU/native readback API; сохранить clipboard/file/downscale semantics.
- Заменить `VideoRecorder` GL pixel-pack buffers/map/readback на backend-neutral GPU buffer/copy/fence pipeline с нужной row pitch/format, frame ordering и cancellation semantics.
- Мигрировать remaining `ScreenPixelProbe`, stencil/form picker region reads, `FramebufferDebug`, screen capture/composition in `BBSRendering` без GL framebuffer attachment/readback.
- Учесть throttling/readback latency; не переносить полноэкранные CPU copies в каждый frame. Прямой one-pixel `copyTextureToBuffer` prototype ранее прошёл compile, но smoke обнаружил backend validation на staging buffer; prototype не считается готовым и не оставлен в рабочем коде.

**Критерии:** pixel sample matches screenshot coordinate, image orientation/channel order validated, video exact frame count/duration/alpha and no dropped/frozen frames in deterministic test.  
**Скриншоты/видео:** screenshot file, pixel-probe comparison log, короткий exported clip + representative frame(s), picker region result.

### V5. Iris/PBR, Sodium/renderer integrations и cleanup

- Изолировать или переписать `IrisPbrConstLoader`, `IrisTextureWrapper`, material variant IDs/cache and texture lifecycle so BBS does not cast GPU resource to `GlTexture`.
- Проверить behavior с Iris/Sodium, без них, и на Vulkan renderer; иметь feature gates only where integration API is truly unsupported.
- Удалить obsolete GL helpers/imports (`PixelPackState` etc.) только после того, как все consumers migrated; оставить dependency-specific compatibility layer отдельно.

**Критерии:** PBR sample assets отображаются правильно на поддерживаемых renderer sets; корректные ошибки/disabled UI для неподдерживаемой optional integration, без crash.

### V6. Настоящий Vulkan CI/client acceptance

- Подготовить отдельный client runtime job с Vulkan-capable runner. Сначала проверить доступность Vulkan ICD/driver и запустить тестовый Vulkan renderer; если hosted runner не имеет hardware Vulkan, изучить software Vulkan ICD (например, Lavapipe) либо отдельный self-hosted GPU runner. Нельзя подменять это `LIBGL_ALWAYS_SOFTWARE=1`/llvmpipe: это OpenGL.
- Установить фиксированную совместимую версию Minecraft 1.21.11 + VulkanMod/renderer, записать renderer/device/API/driver/version и доказать в логе отсутствие OpenGL fallback.
- Пройти stage-specific client matrix V1–V5, сравнить ожидаемые UI/scene/film output, снять кадры и подтвердить, что тестовый кадр получен именно под Vulkan.
- Если нет возможности получить Vulkan-capable GitHub runner, это блокер для заявления о полной Vulkan-совместимости; перед финальным завершением настроить и использовать self-hosted/доступный Vulkan runtime, не закрывать пункт статическим анализом.

**Критерии:** clean launch, smoke cases pass, actual Vulkan renderer logged, screenshot artifacts per feature, no GL-only path errors, визуальная проверка кадров.

## Обязательный протокол GitHub и screenshot evidence для каждого этапа V0–V6

- В текущую ветку добавляются код, проверки и постоянные screenshots: `ci-evidence/vulkan/Vx/`; `ci-smoke/latest-bbs-dashboard.png` — лишь latest generic smoke и не заменяет per-feature proof.
- GitHub Actions для каждого этапа сохраняет PNG/log/video/manifest как artifact, публикует summary с commit SHA/run ID/backend/device/test case и, после успешной проверки, коммитит snapshots в текущую ветку. Секреты/токены в логах и manifest не сохраняются.
- Каждый screenshot получает предсказуемое имя: `<scenario>-<backend>-<resolution>.png`; в manifest включаются hash, renderer, version, feature, expected result, test result и run URL.
- В OpenGL smoke screenshot отмечается как baseline; в Vulkan acceptance — только screenshot из подтверждённого Vulkan renderer. Для каждого существенного графического изменения должны быть кадры UI и соответствующей функции, а не только dashboard.
- Человеческий визуальный review является gate после CI. Build success без работающего client smoke и screenshot не принимает этап.

## Текущий статус и ограничения

- V0 завершён как inventory + generic OpenGL startup baseline; per-feature visual checks обязательны в migration slices V1–V5.
- V1 начат: renderer-neutral `TextureFormat` descriptor отделён от GL enum mapping через `GlTextureFormat`; `TextureFormatSemanticsTest` входит в Gradle `check`: проверяет descriptor, legacy raw-GL mappings RGBA8/RGB8/RGBA16F/depth, а также parsing под Turkish default locale, без реальной GPU allocation; текущая full build/check [run 49283025569](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49283025569) прошла. Следующий узкий consumer cleanup: `VanillaParticlePreview` больше не приводит texture atlas GPU view к `GlTexture`/GL id, а передаёт стабильный atlas `Identifier` в typed Batcher overload; build [run 49293849497](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49293849497) прошёл, dashboard smoke [49293849452](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49293849452) тоже, но он не открывает particle preview. Отдельный particle-preview screenshot ещё нужен, поэтому этот consumer срез пока compile/source-level, не feature acceptance. Остальной texture lifecycle/upload/consumer path всё ещё GL-backed; Vulkan acceptance не заявляется.
- В проекте уже есть ранние backend-neutral targets/bridge (`OffscreenTarget`, `GpuTextureBridge`, часть picker/form GPU render-pass пути), но они не покрывают все потребители BBS texture/framebuffer API. В текущем V2-срезе `FormFramebuffer` больше не извлекает `GlTexture.getGlId()`: каждая pooled device target получает стабильный Identifier и регистрируется через `GpuTextureBridge`, а при уничтожении registration удаляется прежде GPU views/textures. Build [49296086588](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49296086588) прошёл; целевой `form-framebuffer` client smoke [49298948231](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49298948231) подтвердил pool release/re-lease, ту же target instance и стабильность Identifier, обнаружил 22,013 cyan samples от deferred GUI sampling и регистрацию removal при pool close. Повторный smoke [49333782010](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49333782010) на исправленной lifecycle assertion прошёл: подтвердил 128×128 → 256×128 allocation, re-lease прежнего Identifier, deferred GUI output (22,013 cyan samples) и удаление регистрации при закрытии пула; актуальный manifest/logs находятся в `ci-evidence/vulkan/V2/`. Screenshot `ci-evidence/vulkan/V2/form-framebuffer-registration-opengl-854x480.png` проверен визуально (видна cyan framebuffer patch). Оба feature-run — OpenGL/llvmpipe, не Vulkan acceptance. В текущем V2 срезе `StencilFormFramebuffer` больше не создаёт дублирующие legacy `Framebuffer`/`Renderbuffer` allocation для picker: размеры хранятся как target metadata, а color/depth attachments уже создаются через device render pass. Это прошло compile/build [49349068111](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49349068111), generic dashboard smoke [49349068182](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49349068182) и отдельно feature-specific `form-framebuffer` smoke [49349082422](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49349082422) (128×128 → 256×128, deferred GUI sample, unregister при pool close). Последний сценарий проверяет `FormFramebuffer`, но не picker/STencilFormFramebuffer. Остальные V2 пункты (private raw read FBO + `glReadPixels`/`GlTexture` cast в picker, renderbuffer/stencil semantics, BBSRendering framebuffer replace/composite/resize) остаются открыты, поэтому V2 не завершён.
- V3 продолжен небольшим слоем: `ModelPreviewRenderer` больше не вытаскивает concrete `GlTexture.getGlId()` из device-owned preview target. `UIModelRenderer` передаёт стабильный texture-manager `Identifier` в premultiplied GUI path через `GpuTextureBridge`; ownership остаётся за preview renderer. Это закрывает только один concrete cast на стыке world-phase preview → deferred GUI; build run [49287840194](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49287840194) прошёл, общий dashboard smoke [49287840278](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49287840278) прошёл, но dashboard не является доказательством model-preview пути. Добавлен отдельный `model-preview` client-smoke scenario. Первая feature run [49289399390](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49289399390) загрузила `player/steve` и texture, но завалилась на слишком общем пороге насыщенности PNG (52 sampled colors при minimum 64); сохранённый кадр показывает только миниатюру, большой viewport пуст. Это не принятие изменения: следующий запуск явно выбирал model-geometry editor и ждал preview texture, но title-screen fixture не вызывает `UIScreen.renderInWorld`, поэтому live preview pass так и не запускался до timeout 7200 ticks ([run 49290217027](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49290217027)). Теперь smoke явно вызывает тот же preview-target pass на client render thread до GUI recording, после чего требует texture ready и цветные пиксели в основном viewport; это проверяет draw/blit путь, но не заменяет in-world hook acceptance. Следующий запуск [49292207276](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49292207276) подтвердил `ready=true` после явного прохода, но обнаружил persisted split layout: main preview viewport имел ширину всего 7 UI px, а цветные samples внутри viewport были вне screenshot crop; smoke корректно упал. Fixture теперь принудительно нормализует editor splitters для достаточной ширины viewport и преобразует UI coordinates в framebuffer pixels. Обновлённый feature smoke [49292873806](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49292873806) прошёл: build [49292868218](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49292868218) успешен, `player/steve` и его texture загрузились, explicit preview pass сообщил `ready=true`, framebuffer/UI screenshot probe совпал, а в основном viewport найдено 4668 цветных sampled pixels; сохранённый кадр проверен агентом — модель и ground grid видны. Manifest/screenshot/logs находятся в `ci-evidence/vulkan/V3/`. Это OpenGL/llvmpipe evidence, не Vulkan; сценарий явно вызывает render pass на title-screen fixture, поэтому in-world event hook ещё требует отдельной проверки, human visual review остаётся pending, и V3/V6 не закрываются. Повторный feature-run [49329209965](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49329209965) на текущем runner снова подтвердил загрузку `player/steve`, вызов preview target pass и deferred GUI Identifier blit; OpenGL screenshot сохранён в `ci-evidence/vulkan/V3/` и визуально показывает модель в основном viewport. Это продолжает V3, но не подтверждает in-world hook, Vulkan и не снимает `visual_review: pending human inspection`. Остальная texture/framebuffer/render path остаётся открытой. Обычный OpenGL build/smoke, если пройдёт, не означает Vulkan acceptance.
- Открытый filter precision gap: upstream film post-processing intermediate/bloom targets используют `RGBA16_FLOAT`; FS `OffscreenTarget` сейчас фиксирован на `RGBA8` и используется не только `FilmColorRenderer`, но и selection/multilink/gizmo UI targets; allocator должен задавать format per target, а не глобально менять все offscreen targets на float16: film/bloom targets (`bbs:film_color_first/second`, `bbs:film_bloom_down_*`, `bbs:film_bloom_up_*`) — кандидаты на RGBA16_FLOAT; `bbs_selection_ants`, `bbs_multilink_filter_*` и `bbs_gizmo_interface` должны сохранить подходящий для UI UNORM8. В Minecraft 1.21.11 public `TextureFormat` enum не содержит float16, поэтому это требует renderer/backend-neutral allocation path или документированного precision compromise; RGBA8 intermediate targets теряют значения за [0, 1], так что precision/reference acceptance следует проверять на цепочке Exposure → Bloom с ярким high-range patch (например, sRGB 0.8 при Exposure +2 EV даёт примерно 1.47 до записи target; Bloom threshold 0.7 даст около 1.97 linear prefilter при сохранённом headroom против 0.55 после RGBA8 clipping), а не только на isolated shader branches; у BBS есть отдельный legacy `RGBA_F16` → OpenGL `GL_RGBA16F` mapping только для raw-GL `Texture`, но production caller-а для `RGBA_F16` сейчас нет, а тест проверяет только enum mapping; этот путь не связан с текущим `GpuTextureView` film-pass chain. `FilmColorRenderer` теперь следует upstream render path: первый pass samples world texture прямо в intermediate target, финальный identity shader pass пишет обратно в world target, без начального/final `copyTextureToTexture`; так film path не зависит от неподтверждённой переносимости межформатного copy, а identity pass может служить явной точкой shader conversion. Это не реализует и не подтверждает RGBA16F target allocation или backend capability. llvmpipe smoke gap не закрывает; отдельный client smoke [49212120119](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49212120119) зафиксировал `TextureFormat` enum values `RGBA8`, `RED8`, `RED8I`, `DEPTH32` и `minecraft_texture_format_enum_has_rgba16_float: false`, что подтверждает только public Minecraft 1.21.11 enum, не Vulkan/runtime compatibility.
- Обычный screenshot path и throttled eyedropper path используют API Minecraft и проходят текущий software-OpenGL smoke. Arbitrary BBS texture capture, video PBO/readback, legacy texture lifecycle, custom FBO/renderbuffer, parts of `BBSRendering` и Iris/PBR wrappers остаются незакрытыми.
- Текущие GitHub runners запускали Xvfb + Mesa llvmpipe/OpenGL; они не доказывают поддержку VulkanMod. Feature-specific color-filter smoke [49217944377](https://github.com/maksummatatov10-spec1231/bbs/actions/runs/49217944377), на исходнике после обновления film ping-pong/render path, подтвердил 12 shader ветвей через film timeline только на OpenGL, проверил output каждой ветви по порогам mean delta ≥2.5 и ≥10% sample share, записал per-branch метрики в manifest и сохранил отдельные кадры; evidence в `ci-evidence/filters/` не закрывает chained Exposure → Bloom precision comparison, Vulkan или reference-scene parity и не закрывает V3/V6.
- Полный Vulkan перенос не завершён и не будет объявлен завершённым до V6.
