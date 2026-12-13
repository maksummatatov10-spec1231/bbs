# V0 — графический backend inventory BBS FS

**Состояние:** static inventory и общий OpenGL baseline сохранены; полный semantic caller audit и per-subsystem visual baselines остаются открытыми. Не заявлять V0 завершённым до закрытия строк и screenshot matrix.
**Срез:** `bbs-fs-source/` на `ca97646ed318a19b29dc0237c8aa134b4289bba7`, Minecraft `1.21.11`, Yarn `1.21.11+build.6`.
**Цель:** заменить backend-specific пути renderer-neutral GPU API либо изолировать их за совместимым контрактом и в конечном итоге проверить на настоящем Vulkan runtime. Этот файл — inventory, не утверждение о Vulkan compatibility.

## Static scan baseline

Повторяемый узкий source scan по `src/client/java/mchorse/bbs_mod/**/*.java` для строк с GL token families `GL11/13/14/15/20/30/31/32/33/42/43.` или `GlStateManager._` дал **217 строковых совпадений в 24 файлах**. Scan явных `org.lwjgl.opengl.*` / `com.mojang.blaze3d.opengl.*` import statements дал **53 import-строки в 25 файлах**. Счёт — только эвристика по строкам: он не равен числу вызовов и не включает все abstract API boundaries, multiline/aliased calls, integer handles и сторонние интеграции.

Команда для воспроизведения (из repo root):

```bash
python3 - <<'PY'
from pathlib import Path
import re
root=Path('bbs-fs-source/src/client/java/mchorse/bbs_mod')
call=re.compile(r'GL11\.|GL13\.|GL14\.|GL15\.|GL20\.|GL30\.|GL31\.|GL32\.|GL33\.|GL42\.|GL43\.|GlStateManager\._')
imp=re.compile(r'^import (?:org\.lwjgl\.opengl|com\.mojang\.blaze3d\.opengl)')
hits=imports=files=import_files=0
for p in root.rglob('*.java'):
    lines=p.read_text(errors='replace').splitlines()
    c=sum(bool(call.search(line)) for line in lines)
    i=sum(bool(imp.search(line)) for line in lines)
    hits+=c; imports+=i; files+=bool(c); import_files+=bool(i)
print(hits, files, imports, import_files)
PY
```

Per-file counts and mapped consumer edges are in `ci-evidence/vulkan/V0/inventory.json`. Semantic follow-up already found important indirect boundaries: `GlTexture.getGlId()` casts, `Texture.id` int handles passed to Batcher/recorder, `AdoptedTexture` constructing `GlTexture`/`GlTextureView`, raw framebuffer attachment from `GpuTexture`, `GlStateManager` cache synchronization, and Iris texture IDs. They must stay in scope even if the token counter drops to zero.

## Subsystem inventory and caller/callee map

| Subsystem / priority | Backend-boundary files | Known callers / consumers (non-exhaustive links in JSON) | Neutral target / acceptance |
|---|---|---|---|
| Texture lifecycle/upload/sampling — P0 | `graphics/texture/Texture.java`, `TextureManager.java`, `TextureFormat.java`, `AnimatedTexture.java`, `TextureLayer.java` | `TextureManager` → UI texture browser, film/image/model/form renderers, particles, Iris/PBR; `Texture.id` flows to Batcher2D, recorder/export and screenshots. | Device-owned `GpuTexture` + view/sampler, `CommandEncoder` upload/update, typed handle/identifier. Test upload/update/reload/delete, format, alpha, filtering, mipmap, animation. |
| Legacy FBO/renderbuffer/viewport — P0 | `graphics/Framebuffer.java`, `Renderbuffer.java`, `BBSRendering.java` | framebuffer consumers include form/model rendering and screen/video composition; `BBSRendering` builds capture read/draw FBO and blits. | Render targets + `CommandEncoder` render/copy passes; resize/depth/stencil and composition tests. |
| Pixel readback/state — P0 | `graphics/PixelPackState.java`, `utils/ScreenshotRecorder.java`, `graphics/texture/Texture.java`, `BBSRendering.java` | screenshot, eyedropper, video export; debug and arbitrary texture capture. Vanilla framebuffer screenshot and `ScreenPixelProbe.fulfill` are neutral paths already, not proof for the remaining custom-texture paths. | Renderer-owned readback or GPU buffer + explicit row pitch/format/fence. Validate pixel coordinates, orientation, channel order and state restoration. |
| Video/PBO capture — P0 | `utils/VideoRecorder.java` | `UIFilmRecorder`, `UIFilmPreview`, `FilmQueueExporter`, `WorldVideoExportSession`, `BBSRendering`; GL PBO map/readback and `glGetTexImage`. | GPU copy/readback contract, async synchronization, deterministic frame order/count/format. Export a clip and inspect frames. |
| Stencil form picker / hover — P0 | `ui/utils/StencilFormFramebuffer.java`, `ui/film/controller/FilmStencilPicker.java`, `ui/utils/Gizmo.java` | form/model renderers write ID/stencil targets; pointer sampling reads one pixel/region; editor selects form/bone and draws hover highlight. | Typed attachments + GPU/native readback. Test occlusion, IDs, hover, selection and region bounds. |
| Form/framebuffer composites — P1 | `forms/renderers/FramebufferFormRenderer.java`, `FormOverlay.java`, `StructureFormRenderer.java` | `BaseFilmController`, world/form/model renderers and overlay/framebuffer form consumers. Includes GL blend/scissor/state calls. | Pipeline/render pass with explicit blend/scissor/depth; test alpha and composition. |
| Debug/diagnostics — P1 | `forms/renderers/utils/FramebufferDebug.java` | Form/model/framebuffer renderer diagnostics; raw FBO attach/readPixels and reflective reads of GL/Iris state. | Diagnostic renderer abstraction or GL-specific optional adapter. Must not be required for core paths; test not to perturb active state. |
| GPU-texture interop/adoption — P0 | `graphics/texture/AdoptedTexture.java`, `graphics/FormFramebuffer.java`, `graphics/ModelPreviewRenderer.java`, `ui/utils/StencilFormFramebuffer.java`, `forms/renderers/utils/FramebufferDebug.java` | picker, model/form preview, multi-link and pixel editor use `getGlTextureView()`/`getGlId()`; wrappers assume `GlTexture`. | Remove backend casts/IDs; bridge through engine-level view/identifier and ownership contract. Validate with non-GL texture implementation. |
| Picker and preview draw consumers — P1 | `client/render/picker/BBSPickerRenderer.java`, `client/render/picker/PickingReplay.java`, `graphics/ModelPreviewRenderer.java`, `ui/framework/elements/input/multilink/UIMultiLinkEditor.java`, `ui/dashboard/textures/UIPixelsEditor.java` | Consume adopted texture views, sampler0, custom programs, `texturedBox(texture.id)` and render targets. | `RenderPipeline` + typed texture views; test pick result, previews and multi-link composition. |
| UI/model draw & texture utilities — P1 | `ui/model_editor/UIModelEditorRenderer.java`, `ui/framework/elements/utils/UIModelRenderer.java`, `ui/film/UIImageRenderer.java`, `ui/film/UIChalkboard.java`, `ui/textures/UITextureInfoPanel.java` | Model editor, film image/texture panels, chalkboard and model preview invoke fixed-function GL toggles or raw texture consumers. | RenderPipeline/DrawContext or BBS GPU façade; feature screenshot per consumer class. |
| Iris/PBR and texture identity — P1 | `utils/iris/IrisUtils.java`, `IrisPbrConstLoader.java`, `IrisTextureWrapper.java` | `TextureManager` register/delete hooks ↔ Iris `TextureTracker`/`PBRTextureManager`; wrappers expose `texture.id`. | Optional renderer-neutral material API or isolated Iris adapter; test with and without Iris and on Vulkan target. |
| Video/image texture upload — P2 | `video/VideoPlayer.java`, `ui/dashboard/textures/data/TextureLayer.java` | Decoders and pixel-layer edits update textures through current GL upload semantics. | Engine GPU upload/update contract, lifecycle and format test. |

### Per-file static counts (for triage, not severity)

| Direct token lines | Java source path |
|---:|---|
| 68 | `forms/renderers/utils/FramebufferDebug.java` |
| 29 | `graphics/texture/Texture.java` |
| 22 | `client/BBSRendering.java` |
| 18 | `utils/VideoRecorder.java` |
| 14 | `graphics/Framebuffer.java` |
| 13 | `graphics/PixelPackState.java` |
| 10 | `ui/utils/StencilFormFramebuffer.java` |
| 6 | `graphics/Renderbuffer.java` |
| 6 | `graphics/texture/TextureFormat.java` |
| 4 | `graphics/texture/TextureManager.java` |
| 4 | `forms/renderers/FramebufferFormRenderer.java` |
| 3 | `ui/textures/UITextureInfoPanel.java` |
| 3 | `utils/iris/IrisPbrConstLoader.java` |
| 2 | each: `ui/dashboard/textures/UIPixelsEditor.java`, `ui/dashboard/textures/data/TextureLayer.java`, `ui/film/UIImageRenderer.java`, `ui/model_editor/UIModelEditorRenderer.java`, `utils/ScreenshotRecorder.java`, `utils/iris/IrisTextureWrapper.java` |
| 1 | each: `graphics/texture/AnimatedTexture.java`, `forms/renderers/utils/FormOverlay.java`, `ui/framework/elements/utils/UIModelRenderer.java`, `ui/utils/UIChalkboard.java`, `video/VideoPlayer.java` |
| 0 direct lines, GL import still present | `forms/renderers/StructureFormRenderer.java`, `ui/film/controller/FilmStencilPicker.java` |

`FramebufferDebug` is high-count because it includes extensive readback/state diagnostics; do not infer it is the production render hot path from count alone.

## Existing neutralized slices — regression scope only

- `ScreenPixelProbe.fulfill()` uses Minecraft `ScreenshotRecorder.takeScreenshot(Framebuffer, Consumer<NativeImage>)`, with 80 ms throttling; earlier CI compared sampled pixel `(2,2)` against the same screenshot pixel.
- Main screen screenshot path uses Minecraft screenshot API.
- `OffscreenTarget`, parts of hover/picker/form render paths, and `GpuTextureBridge` already wrap some engine GPU objects.
- **Still backend-dependent:** custom texture upload/lifecycle; arbitrary BBS texture capture; VideoRecorder PBO/readback; legacy FBO/renderbuffer; stencil pixel/region readback; parts of BBSRendering; FramebufferDebug; GL texture-ID consumers; Iris/PBR wrappers.

These are inventory facts at the pinned snapshot; not VulkanMod runtime results.

## Baseline evidence and gaps

`ci-evidence/vulkan/V0/dashboard-opengl-854x480.png` is the preserved dashboard screenshot from existing CI smoke run `49147942095` / source commit `d74afe895b860bc49fe05acef1c3bbf2d771be5a`. Workflow explicitly launches Xvfb + Mesa `llvmpipe` with `LIBGL_ALWAYS_SOFTWARE=1`, therefore this is an **OpenGL baseline only**. It is a useful startup/dashboard reference and exercises the existing screenshot path. It is not a per-subsystem visual baseline and does not prove any Vulkan support.

Not captured yet: texture browser/upload/filter, film viewport and color effects, model editor, form/bone picker + hover/stencil, framebuffer form, recording/exported video, Iris/PBR with and without Iris, window resize, and debug/readback paths. For each accessible scenario, capture a dedicated PNG/video, attach a manifest and human review. Do not relabel the generic dashboard to fill those gaps.

## V0 exit checklist

- [x] Pin target version/revision and reproduce the narrow token scan.
- [x] Map discovered GL families to subsystem boundary and initial callers/replacement contract.
- [x] Preserve a real existing OpenGL client screenshot and state the exact limit of what it proves.
- [ ] Review all indirect handles and callers to closure (the table is a first-pass graph, not complete).
- [ ] Capture and inspect feature-specific OpenGL baselines across the subsystem matrix.
- [ ] Attach run IDs/logs and screenshots per subsystem, resolve missing evidence, then mark V0 complete.

Vulkan runtime proof belongs to V6 and must record an actual Vulkan device/backend; neither this OpenGL baseline nor a successful build/smoke can satisfy it.
