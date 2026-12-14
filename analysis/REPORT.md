# Selective port report: BBS 2.6 (26.3) → BBS FS 2.7 (1.21.11)

## Reference points

- Source tree: `mchorse/bbs2@26.3`, commit `4dc99776244136abd0d2bc3c5cdf9e80da8bd95b`, mod version 2.6, MIT.
- Target tree: `Wemppy4/bbs-fs@1.21.11`, commit `9fb7f936ad563b6299fba84ab2dbd211b4776543`, mod version 2.7, MIT.
- Target staged in `port/`; source tree in sandbox was `/tmp/bbs2-src` and is not included in repository.

## How to interpret the inventories

The two jars had 1,785 vs 2,024 classes, with 572 classes unique to A and 811 unique to B. Comparing source file paths at the upstream commits gives 1,471 vs 1,629 Java files, 397 source files unique to A and 555 unique to B. Neither unique-class nor unique-file counts alone prove a missing user-visible feature: some differences are version/mapping artifacts, and B has major additions absent from A. Port decisions must be made by feature and dependency/API review.

## Feature deltas to account for

| Source-only area (26.3) | Candidate capability | Action in this workspace |
|---|---|---|
| `xml/` | Lightweight XML node model/parser | Copied package into target source; review and CI validation still required. |
| `film/filters/`, `FilmBloomRenderer`, postprocessing | Film color filters and visual processing | Identified; MC/render pipeline coupling means not copied blindly. |
| `film/Marker(s)` | Film timeline markers | Already present in target as `film/markers/FilmMarker(s)` and integrated into clip/keyframe timelines; do not duplicate. |
| `KeyframeSection(s)` | Replay channel-scoped repeat/ghost ranges | Model classes added; target replay section processing/UI still needs a behavioral comparison. |
| `ReplayLayer(s)` | Weighted additive/override layers for replay keyframe channels | Not ported; substantial replay evaluation and UI integration required. Target property tracks alone are not presumed equivalent. |
| camera clips: `Filter`, `Image`, `Overlay`, `Video` | Additional camera/film clip types | Identified; filter and generic overlay execution still need render integration; image/video overlays already exist in target. |
| `ValueCurves` / `CurveClip` | Dynamic numeric and color values for shader/model consumers | Target `CurveClip` already supplies dynamic numeric and color keyframe channels (including legacy single-channel migration); no separate `ValueCurves` port appears necessary. |
| `ForwardClip` | Camera modifier that points along the motion vector from the previous tick's underlying stack evaluation | Ported, registered, and included in the successful `assemble` run `49388797387`. |
| `ui/dashboard/textures/**` | Painting tools, color analysis, palette, selection | Target has a texture painter already. Ported 2.6 `ColorAnalysis` model and persistent palette rows/order into the existing document format; document replacement/edits invalidate its derived analysis cache. GitHub Actions `assemble` passed on commit `9b7ae14`. Added a painter top-bar action to analyze the merged texture and copy a frequency-ordered hex palette (EN/RU labels); `assemble` passed on commit `16de485` (run `49392924311`). The full analyzer sidebar, selection overlay, row sorting, and manual palette controls remain unintegrated. |
| `ui/help/**` | Contextual help and welcome overlay | Identified. |
| `fonts/{GlyphSDF,SDFFont}` | SDF font rendering | Identified; graphics backend-dependent. |
| `utils/watchdog/**` | File change monitoring | Identified; Java NIO/OS integration. |
| `graphics/BBSNative*`, native picker, native mixins | Native drawing/render extensions | Identified; not suitable for blind downport due 26.3 rendering changes. |
| `settings/values/ui/layout/**` | Persisted editor layouts | Identified; BBS FS already has its own layout functionality—compare behavior before porting. |

## Existing target-only capabilities to preserve

BBS FS has substantial code absent from the 26.3 source, notably cubic/JEM and IK/physics, model editor, keyframe factories, texture/editor utilities, onboarding and its own APIs/events. Do not overwrite these or assume the 26.3 source is a superset.

## Current verification status

- Target source staging: done; verified all baseline upstream source files were preserved byte-for-byte.
- CI build workflow: `.github/workflows/build-port.yml` (Java 21). Fast path uses `assemble` (compile + package, avoiding test tasks that launch a dev client), avoids `clean` and `--no-daemon`, enables Gradle build cache/parallel execution, caches `port/.gradle` and `port/build` between runs, limits concurrent duplicate workflows, and uploads Gradle logs on failure. Fixed archive task path from absent `LICENSE` to present `LICENSE.md`. Added upstream `port/api/bbs-api.txt`; its absence caused the initial full `build` to fail at `apiCheck`.
- Local Java is unavailable; GitHub Actions `assemble` passed on commit `496a423` (Minecraft 1.21.11 code compiled and mod jar packaged). Full `build` originally failed because the copied target workspace lacked `api/bbs-api.txt`; that upstream file is now included. The optimized fast path deliberately skips the slower test/dev-client tasks.
- Observed wall-clock workflow durations: initial `assemble` about 2m04s; repeat cached run about 1m14s. Current CI uses incremental/cacheable tasks, no `clean`, and restores project build outputs between runs.
- XML, filter data model and keyframe-section model are copied but not yet wired into all UI/render/replay entry points; additional functional ports remain outstanding.

### Additional work performed in this checkout

- Added the 26.3 color-filter data model (`ColorFilter`, `ColorFilterType`, `ColorFilters`) under `port/src/main/java/mchorse/bbs_mod/film/filters/`. This provides the typed filter configuration/list and serialization model. The post-processing renderer, shader registration, and editor UI are not yet wired to it, so this is not yet the complete visible color-grading feature.
- Added the replay keyframe-section model (`KeyframeSection`, `KeyframeSections`) from 26.3. It represents channel-scoped repeated/ghost tick ranges; target UI/replay processing is not yet connected.
- Ported and registered the `forward` camera clip with a dedicated editor panel.
- Ported and registered the `movement` camera clip, including absolute/relative component masks, animated position fields, distance/dolly offsets, and an editor panel (English/Russian labels). These clips are integrated into the target factory/editor. The first CI attempts exposed target API differences in movement field tracking/context counting and UI widgets; the clip now uses BBS FS `ValueDouble` semantics and `ClipContext.count`, while its editor is rewritten to use target `UITrackpad`/`UIBitToggle` controls. The latest incremental GitHub Actions run (`49388797387`, commit `8531c74`) passed `assemble`, including this movement clip/editor.
