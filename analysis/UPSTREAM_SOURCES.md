# Upstream source reconnaissance

## Target: BBS FS for Minecraft 1.21.11
- Repository: https://github.com/Wemppy4/bbs-fs
- Branch: `1.21.11`
- Commit checked: `9fb7f936ad563b6299fba84ab2dbd211b4776543` (2026-09-20)
- License: MIT (`LICENSE.md`)
- Properties: Minecraft 1.21.11, Yarn 1.21.11+build.6, Fabric Loader 0.19.3, Fabric API 0.141.4+1.21.11, mod_version 2.7
- Local working copy staged under `port/` (source sets `src/main` + `src/client`; 1,629 Java files).

## Feature source: BBS mod for Minecraft 26.3
- Repository: https://github.com/mchorse/bbs2
- Branch: `26.3`
- Commit checked: `4dc99776244136abd0d2bc3c5cdf9e80da8bd95b` (2026-12-04)
- License: MIT (`LICENSE.md`)
- Properties at that commit: Minecraft 26.3, Java 25 minimum by target platform, Fabric Loader 0.19.5, Fabric API 0.161.0+26.3, mod_version 2.6
- Local temporary checkout used for reconnaissance: `/tmp/bbs2-src` (not persisted).
- **Important mismatch:** input jar is named `bbs-2.5-26.3.jar`, while current branch source says mod_version 2.6. The repository is the correct upstream lineage and exposes source for feature study, but do not assume it exactly reproduces the jar until comparing class/resource inventories and embedded git commit. If exact 2.5 source is not present in history, decompile only the differing classes or inspect jar bytecode as necessary.

## Consequence
Use the upstream Java source as the primary reading/reference source, not wholesale decompilation. Port feature behavior selectively into `port/`, retaining target-side functionality absent from the 26.3 source. Keep attribution/license notices when adapting code.
