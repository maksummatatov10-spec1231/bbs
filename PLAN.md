# BBS 26.3 → BBS FS 1.21.11 — port tracking

Пользовательская цель: перенести в BBS FS 2.7 / Minecraft 1.21.11 все функции из BBS mod 2.6 / Minecraft 26.3, которых в BBS FS нет. Делать всё возможное сразу в рамках доступного лимита, без этапов/планирования этапов. Текущая сессия продолжается; перенос не завершён.

## Проверенные источники

- Target: `Wemppy4/bbs-fs`, branch `1.21.11`, commit `9fb7f936ad563b6299fba84ab2dbd211b4776543`. MIT; Minecraft 1.21.11, Yarn `1.21.11+build.6`, Fabric Loader `0.19.3`, Fabric API `0.141.4+1.21.11`. Upstream sources are staged under `port/`.
- Feature source: `mchorse/bbs2`, branch `26.3`, commit `4dc99776244136abd0d2bc3c5cdf9e80da8bd95b`. MIT; project `mod_version=2.6`, Minecraft 26.3, Fabric Loader 0.19.5, Fabric API `0.161.0+26.3`.
- User clarified to use the **2.6 source**, not the older 2.5 jar reference as the definitive feature source. The local `bbs-2.5-26.3.jar` remains useful for cross-checking but does not define scope.
- Local checkout in `/tmp/bbs2-src` is temporary (not part of delivered workspace). `port/` is the target source checkout; keep upstream MIT notices.

## Current direct work

- `port/` includes the 1,629 upstream Java files for BBS FS 1.21.11 plus the directly added 26.3 model classes.
- Added `.github/workflows/build-port.yml`, which runs the real Fabric Gradle build on Java 21 and uploads the resulting jar. Optimized for turnaround: no clean build, no forced no-daemon process, build cache/parallel workers, cached `.gradle` and build outputs, and concurrency cancellation for duplicate runs. Failing build logs are uploaded and compiler diagnostics surfaced as annotations.
- Copied 26.3 XML parser/model (`port/src/main/java/mchorse/bbs_mod/xml/`) and film color-filter value model (`film/filters/{ColorFilter,ColorFilterType,ColorFilters}.java`).
- Copied replay section model (`film/replays/{KeyframeSection,KeyframeSections}.java`) for channel-scoped repeated/ghost tick ranges.
- Ported and registered the `forward` camera clip in `BBSMod` (`forward` id); it tracks the underlying camera's previous tick and aims along movement. Added its generic editor panel registration; the latest successful `assemble` includes this implementation.
- Ported and registered `MovementClip` (`movement` id), preserving component masks and distance/dolly movement, and added its value editor panel plus EN/RU section label. CI caught API differences: `ValueDouble` has no embedded animation track, context clip count is `count`, and upstream UI widgets differ; adapted model and editor to target APIs; GitHub Actions `assemble` passed on commit `8531c74`.
- Ported the `ColorAnalysis` model into the texture document (`palette` key in the existing `.dat` sidecar); this preserves row/order choices and invalidates derived analysis data on document replacement or edits. GitHub Actions `assemble` passed on commit `9b7ae14`. Added a texture-painter top-bar action that analyzes the merged texture and copies its frequency-ordered hex palette; English/Russian labels are included. GitHub Actions `assemble` passed on commit `16de485` (run `49392924311`). Full analyzer sidebar, selection callbacks/overlay, sorting and manual palette editing remain unintegrated.
- `FilterClip` is not yet ported: the 2.6 path depends on filter-pass collection plus a multi-target bloom/color post-processing pipeline and editor UI. The target's `ScreenQuadPass` alone is not equivalent, and its 1.21.11 shader pipeline no longer accepts the source-era shader-program/uniform setup. Do not register a nonfunctional clip; porting needs an adapted render-pass implementation and verification.
- Replay keyframe sections remain data-only; identify the target replay processing/UI contract before wiring them in. Source 2.6 also adds weighted/additive/override `ReplayLayers` that are not in the target replay model; BBS FS uses `FormProperties`/track behaviors, so an adapted compositor is required rather than copying the source implementation.
- These additions are not yet connected to every source-side UI/render/replay entry point; no completed feature claim until CI and behavior integration pass.
- Verified every original target source file under `port/src/` is byte-for-byte identical to the `Wemppy4/bbs-fs@1.21.11` checkout. During the first copy attempt, target storage classes were restored and incompatible extra storage contexts removed.

## Inventory findings (names, not proof of feature behavior)

Jar class inventory had 572 A-only and 811 B-only class names. Comparing source file paths at the checked upstream commits gives 397 Java files only in 26.3 and 555 only in 1.21.11. These counts differ because jars and source revisions are not identical representations. A-only source includes color filters/postprocessing, markers and replay sections/layers, camera clips, watchdog, help UI, texture editor tools, SDF fonts, XML, and newer rendering/mixin code. B-only source includes BBS FS-specific model editor, IK/physics/layout/editor features. Thus this is a selective port, not a bulk replacement.

## Build and limits

- Compile/test target in GitHub Actions (Java 21). Java/Minecraft 26.3 runtime requires Java 25.
- No local Java runtime is installed, so local Gradle compilation is unavailable. GitHub Actions `assemble` passed (commit `496a423`): 1.21.11 sources compile and package. The full `build` had first failed at `apiCheck` because the target repo's `api/bbs-api.txt` was not staged; it is now included. The fast CI path skips full test/dev-client tasks.
- Speed work: removed `clean` and `--no-daemon`, enabled incremental/cache/parallel builds, cross-run cache for project outputs, and canceled duplicate workflow runs. Observed runtime decreased from roughly 2m04s on the initial run to 1m14s for the immediate cached repeat.
- API differences between MC 26.3 and 1.21.11 are substantial; direct copy of MC-facing classes is unsafe. Preserve target-specific features and adapt each source addition to 1.21.11 APIs.
- Avoid copying all 397 files as a single batch: that would replace or conflict with BBS FS's unique capabilities and likely fail compilation. Make concrete compatible additions directly, run CI, and continue within available tool/time budget.
