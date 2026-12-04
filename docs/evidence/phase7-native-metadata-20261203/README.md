# Native metadata correction after Phase 6 / Phase 7 reconciliation

Two city jobs in run [47254840622](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47254840622), on head `c5d1f2570e7fc3a600eecbee4bfc64af79aaef7c` and checkout merge `a9626b8a97c82debd47cb0990e84025433e99d51` (tree `ee43c6f2956106808089349ebd3373bf0f7628d4`), stopped before gameplay. NeoForge rejected a second registration of `huntersgates.game_test.landmark.mixins.json` with the exception `Decoration with key 'fabric-modId' already exists`.

## Correction

- Remove the duplicate GameTest TOML registration, retaining one registration with the unchanged `requiredMods=["slrdungeons"]` guard.
- Retain one `injectors.defaultRequire=1` block and one occurrence of each production mixin class in `huntersgates.mixins.json`. Four classes and the injectors block were duplicated by the merge.
- Retain `HunterCombatResourceObservationMixin` in its Society client configuration and remove its redundant SLS registration. This duplicate already existed in both parents; it is not claimed as the observed startup failure's cause. The other three SLS/client observations remain registered.
- Add regression checks for unique TOML registrations, duplicate JSON keys, and unique qualified mixin classes in each available source profile and execution side. The addon main/client-test/native-test combinations are checked together. Generated Wukong provider main resources are outside this static-source check; the unchanged canonical provider template was separately audited.

The change preserves every distinct mixin class, optional-mod guard, and required injection count. It changes no Java implementation, native boarding predicate, admission packet, simulation clock, timber assertion, fixture timeout, or workflow bound.

## Evidence and limits

The original decoded logs for both failed jobs are retained as deterministic gzip files. `failed-city-jobs.json` records their exact decoded-log hashes, compressed hashes, and matching exception lines. The parent comparison separates newly introduced merge duplication from the inherited client duplication.

`regression-before.log.gz` records the new targeted gate rejecting the still-duplicated JSON and client registration. `regression-after.log.gz` records all 24 pack tests passing after correction. `preflight.json` and the full Python log record the final local check and corrected source hashes.

Earlier reconciliation compilation, 975 JVM tests, asset verification, and generated-family verification remain in `../phase7-phase6-reconciliation-20261203/`. They are prior local results; Java sources are unchanged by this metadata correction. Local checks do not establish native gameplay acceptance. A fresh hosted run of the corrected source is still required.

The approved full journey bounds remain 120 minutes for the fixture, 123 minutes for the process, and 135 minutes for CI, with separate 45-minute AIR windows and unchanged 240-second guards.
