# F0 — функциональная база сравнения BBS → BBS FS

**Состояние:** F0 завершён — версии, JAR hashes, revisions и единый протокол аудита закреплены. Семантический аудит F1–F6 ведётся отдельно.
**Зафиксировано:** 2026-12-13 UTC.
**Целевая рабочая копия:** `maksummatatov10-spec1231/bbs`, ветка `arena/8cb1e849-bbs`, базовый snapshot `ca97646ed318a19b29dc0237c8aa134b4289bba7` (план миграции).
**Правило:** сравниваем наблюдаемое поведение, данные и пользовательские сценарии. Имена классов/ресурсов и разницы байткода — только подсказки.

## Зафиксированные артефакты и версии

| Роль | Артефакт / revision | Версии из metadata | SHA-256 | Ограничение |
|---|---|---|---|---|
| Исходный BBS | `bbs-2.5-26.3.jar` | mod `2.5-26.3`, Minecraft `26.3`, Fabric Loader `>=0.19.5`, Java `>=25`; manifest namespace `official` | `3d794eca7b30493e7879fa5a6c104185db38b4a6b858578ee0ad725a119b92d2` | JAR валиден как ZIP, 11,175,911 байт, 2,327 entries / 1,785 classes. Fabric metadata приписывает это происхождение BBS FS fork; воспроизводимость JAR из исходника отдельно не подтверждена. |
| Исходный код BBS для изменений после JAR | `mchorse/bbs2`, `26.3` | claimed JAR base `445286597d5ad7d484bf8a06830089fa88f9a72e`; выбранный HEAD `4dc99776244136abd0d2bc3c5cdf9e80da8bd95b` | source commits, не hash JAR | GitHub compare содержит 14 commits. Связь base commit ↔ конкретный загруженный бинарник — attribution, не доказательство бит-в-бит соответствия. |
| Контрольный BBS FS upstream JAR | `bbs-2.7-1.21.11.jar` | mod `2.7-1.21.11`, Minecraft `1.21.11`, Fabric Loader `>=0.19.3`, Java `>=21`; manifest namespace `intermediary` | `66a9409d105259d551ef925c1ad78d0bd4a151f0766ada0e06e2651676fa8d23` | Валиден как ZIP, 9,302,281 байт, 2,567 entries / 2,024 classes. Использовать как отдельный reference, не смешивать его с текущей рабочей копией. |
| FS upstream source ref | `Wemppy4/bbs-fs`, branch `1.21.11` | commit на момент запроса `9fb7f936ad563b6299fba84ab2dbd211b4776543` | source revision | Upstream ref — не обязательно revision, из которого собран контрольный JAR. |
| Целевая/текущая рабочая копия | `bbs-fs-source/` в этом репозитории | Minecraft `1.21.11`; Yarn `1.21.11+build.6`; Fabric Loader `0.19.3`; Fabric API `0.141.4+1.21.11`; Java target/runtime 21 | audit snapshot `ca97646ed318a19b29dc0237c8aa134b4289bba7` | Это активный FS target; внутри `bbs-fs-source` нет отдельного git repository. Сборка и screenshots могут обновляться CI отдельными коммитами. |
| Текущий локальный FS JAR | `bbs-fs-2.7-1.21.11.jar` | mod `2.7-1.21.11`, Minecraft `1.21.11`, Fabric Loader `>=0.19.3`, Java `>=21`; namespace `intermediary` | `a68958b5f84d55b341796ba99da6477cc530fd9cee07284e86137379aa6cb8fa` | Валиден как ZIP, 9,351,046 байт, 2,585 entries / 2,039 classes; содержит smoke entrypoint, поэтому не эквивалентен контрольному upstream JAR. |

### Совместимость сравнения

Исходный BBS target (`Minecraft 26.3` / Java 25) и FS target (`Minecraft 1.21.11` / Java 21) — разные runtime/API линии. Сверка **не** является бинарным diff для механического cherry-pick. Каждый candidate требует: выяснить исходный сценарий и инварианты, сопоставить API/data model, повторить поведение в FS, сохранить формат данных и проверить в целевом Minecraft. Отдельно помечать изменения, внесённые в BBS 2.6 после заявленного JAR base: они не должны ошибочно попадать в список исходных функций 2.5.

## Candidate register — upstream commits после заявленного base

Список фиксирует scope F1, а не результаты аудита. `Needs review` означает, что наличие эквивалента проверено лишь предварительно по текущему дереву/`JAR_ANALYSIS.md`; это не runtime acceptance.

| ID | Commit / тема | Предварительная FS заметка | Статус |
|---|---|---|---|
| F1-01 | `c8e52c3362f1` — Vignette filter | Тип/UI/shader заявлены ранее перенесёнными; проверить вывод, параметры, сериализацию. | Needs runtime review |
| F1-02 | `98a0f1b7316d` — Pixelize filter | Тип/UI/shader заявлены ранее перенесёнными; проверить вывод и значения параметров. | Needs runtime review |
| F1-03 | `7557a53ab733` — vertical clip scaling | Заявлено в `UIClips`; проверить UX и scale/selection края. | Needs runtime review |
| F1-04 | `ca89de19d621` — waveform coloring | FS имеет `WaveformEnvelope`; подтвердить совпадающее визуальное/выборочное поведение. | Needs review |
| F1-05 | `a50d6d9e1b5a` — late replay render | В FS есть `Replay.renderLate` / `BaseFilmController.renderLate`; проверить порядок прохода, Iris и blend. | Needs runtime review |
| F1-06 | `87913ab2e839` — additive Shift+LMB selection | Изменение заявлено перенесённым в `UIClips`; проверить multi-select сценарии. | Needs runtime review |
| F1-07 | `ca5ef2fae8b0` — keyframe/clip editor viewport scaling | В FS присутствует масштабирование; проверить взаимодействия/границы. | Needs runtime review |
| F1-08 | `1f25351a4f80` — mixed changes (registration/events, replay/UI, shader options, Iris, timeline section, etc.) | Требует разбора patch по файлам и каждой семантической теме; не сводить к одному статусу. | Needs audit |
| F1-09 | `0564be973251` — chroma block shading | JSON выглядит эквивалентным; требуется рендер-сцена и визуальная проверка. | Needs runtime review |
| F1-10 | `221ef25f8aee` — memory-leak changes / MotionPath and texture GUI lifecycles | Часть эффектов касается lifecycle/cache, проверить callers и cleanup циклом. | Needs audit |
| F1-11 | `dcf298ae0f72` — version bump 2.6 | Release metadata; установить, есть ли функциональное поведение сверх номера версии. | Needs review |
| F1-12 | `ffc6e1d0ce49` — actor toggle moved to replay list | FS actor toggle находится в properties; отличие расположения UI известно, проверить требования и сохранить actor-pickup controls. | Needs decision/runtime review |
| F1-13 | `31b221f481c0` — README update | Документация; проверить, описывает ли новый пользовательский/API контракт. | Needs review |
| F1-14 | `4dc997762441` — merge master into 26.3 | Merge может включать дополнительные изменения; отдельно перечислить tree diff merge и проверить, не дублирует ли предшествующие commits. | Needs audit |

## Обязательный протокол для каждой audit row

1. **Provenance:** записать source commit/class/resource и, если доступен, функцию/сцену. Сохранять diff/link, но не считать class-name-only evidence достаточным.
2. **Behavior spec:** описать действие пользователя, исходные данные, ожидаемое изменение состояния и визуальный/сохранённый результат. Отдельно указать default, edge cases, locale, optional mods.
3. **FS mapping:** конкретный FS class/resource и call chain. Сравнивать semantics, включая порядок/время вызова, state lifecycle и формат сериализации.
4. **Decision:** `Already present`, `Port required`, `Not applicable` (с обоснованием) или `Unresolved`; не закрывать задачу без reviewer-visible reasoning.
5. **Verification:** подходящие unit/round-trip tests и реальный client action на Minecraft 1.21.11. Для изменений с визуальным output сохранить feature-specific PNG/video, не generic dashboard.
6. **Evidence manifest:** `ci-evidence/functions/Fx/manifest.json` фиксирует source/FS commit, GitHub Actions run URL/ID, client/mod versions, scenario, test log, screenshot path + SHA-256 и human visual-review status.
7. **Acceptance:** скриншот открывается и проверен визуально; тест доказывает заявленный behavior; в той же записи ссылки на изменение и evidence. Build-only — не acceptance.

## Стартовое evidence

`ci-evidence/functions/F0/dashboard-opengl-854x480.png` — копия общего BBS FS dashboard кадра с существующего client smoke run `49147942095` (commit `d74afe895b860bc49fe05acef1c3bbf2d771be5a`), SHA-256 `672d0209fe35293045b4a71a715dcf6971d79be3ca70dda9703e31688f1ff991`. Это подтверждает только обычный OpenGL smoke/dashboard startup и не принимается за проверку отдельных функций. Детали backend и границ доказательства находятся в `ci-evidence/functions/F0/manifest.json`.

**F0 завершён:** версии, хеши исходных файлов, заявленные source revisions и повторяемый protocol закреплены. Исходный JAR идентифицируется по его SHA-256 и Fabric metadata; attribution к upstream commit сохранена как заявленная связь, а не как воспроизводимый bit-for-bit build. Это достаточная неизменяемая база для F1: при появлении независимого release checksum сравнение можно дополнить, не меняя зафиксированный артефакт.
