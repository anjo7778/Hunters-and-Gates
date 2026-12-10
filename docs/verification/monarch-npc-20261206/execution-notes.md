# Monarch verification environment and final receipts

Checkout: `/workspace/scratch/91228df107c9/hunters-monarchs`.
Helpers and archived evidence: `/workspace/scratch/91228df107c9/monarch-build-cache`.

Run **one Gradle invocation at a time**. These helpers operate only on this checkout and its disposable test worlds. No user world or installed release was changed.

## Verified executions

| Gate | Actual execution source | Result | Archive directory under the cache |
| --- | --- | --- | --- |
| Complete native core | `5d199100af46e2a45ecd12e0af2e81d5478363ff`, source `8b76038e51927b83dd22947d5fd13d803b57dc9fd5cfb992759290c71256ca7f` | 1,049 XML cases passed; complete 74-family validator passed | `all-nine-final-core-41-20261206T225333` |
| Full build plus client fixture compilation | Same `5d199100` source | 1,102 JVM cases passed; addon JAR produced | `all-nine-final-build-42-20261206T225930` |
| Complete native profile without optional Society | `a02f433f7b0b74c5daacf88df7bf7b59e7025c56`, source `9e813c261f7d3b4d73c9a6fe19d95ddf52d320b8fc4b122c842fa3193ed3bf96` | 607 XML cases passed; complete 74-family player validator passed | `all-nine-final-absence-46-20261206T231203` |
| Focused rendered Monarch integration | Original source tag `local`, content bound separately to `c9da05ef`; source `641a03ed6d0b3230387974edb16575314995945f8c3cfbf500eec126952addeb` | 19 actual player casts and 2 actual NPC Shadow casts; 332 checks; 30 hash-verified PNGs | `all-nine-final-rendered-29-20261206T211627` |

All four executions retained unchanged source-content manifests during their own run. The gallery has 807 rendered frames and 554 world frames. Its flags for complete client acceptance, natural progression playthrough and automatic human visual acceptance remain false. Root maintains a separate scoped visual review.

`source-binding-5d199100-to-a02f433f.json` and its exact patch prove that the only later core/build input change is bounded read-only diagnostic instrumentation in `SansRemoteCueGameTests`. The original +2/+7/+18 callbacks, native cast, placement, admission, expiry and cleanup assertions remain unchanged. The final full absence run exercises this committed instrumentation. Do not relabel the earlier core/build execution as `a02f433f`.

`source-binding-c9da-to-a02f433f.json` proves a four-GameTest-file delta. Production, client, catalog and the 263 tools/Python test source files are unchanged. The root-owned full 1,067-test Python receipt remains at its original `c9da05ef` execution; some Python tests scan Java inputs, so this does not claim a new full Python execution.

`FINAL_VERIFICATION_INDEX.json` lists exact receipt paths, sizes and SHA256 values, including the original 253 JUnit XML files and preserved addon artifact.

Final addon artifact: `all-nine-final-build-42-20261206T225930/artifacts/huntersgates-0.6.0-alpha.4.jar`.
Size: **21,306,002 bytes**.
SHA256: `60f8cd6d35dee6ff8fd5c475f2c68fad25c19be3a3b794957ca3c8d27993d04b`.
This is the verified build artifact, not installed-pack/release acceptance.

## Runtime and storage limits

The verified final executions used invocation-only limits, without editing repository build files or gameplay/test rules:

```sh
export GITHUB_SHA=a02f433f7b0b74c5daacf88df7bf7b59e7025c56
export HG_NATIVE_HEAP_MIB=3072
export HG_GRADLE_HEAP_MIB=512
export HG_NATIVE_PROCESSORS=2
export HG_GRADLE_WORKERS=1
```

The helpers select the verified complete Temurin Java 21 JDK at `monarch-build-cache/jdk/jdk-21.0.13.1+2`, isolated Gradle cache and current per-invocation proxy. The system Java image lacks a complete compiler toolchain. All 25 pinned full-pack runtime jars were fetched/verified without changing dependency pins. The redundant compressed JDK download was later reclaimed; the extracted verified compiler remains intact.

Each invocation archives its exact `local-native-runtime.gradle`, requested limits and actual GC summaries. Owned-process memory observations use only the launched process tree plus native PID/parent verification from this invocation's GC stream. Sampled RSS misses brief peaks and counts shared pages more than once when summed; it does not establish a kernel OOM cause.

Core41 completed at the 3 GiB native cap. The earlier 2 GiB run had an actual Java heap OOME; earlier exits137 remain explicitly unproven causes. These are separate from failed semantic assertions in prior attempts.

The scratch runners now record `filesystem-space-before.json` and refuse to start below **1.5 GiB free disk space**. Absence43 encountered an actual native assertion and then ENOSPC; its partial source-after capture and separate recovered capture remain distinct. Preflight45 refused before any native execution. Closed owned test worlds were losslessly archived with all regular-file bytes, sizes and modes verified before removing expanded copies. The archives and `.archive.json` manifests retain restoration paths. No other worktree or user world was touched.

## Complete profile commands

Use the actual code commit as `GITHUB_SHA`. Original receipt tags must remain unchanged; create a separate content binding if a later commit contains the same inputs.

```sh
python /workspace/scratch/91228df107c9/monarch-build-cache/run_full_checkpoint.py build --label full-build

python /workspace/scratch/91228df107c9/monarch-build-cache/prepare_fresh_native_world.py core
python /workspace/scratch/91228df107c9/monarch-build-cache/run_full_checkpoint.py core --label full-core

python /workspace/scratch/91228df107c9/monarch-build-cache/prepare_fresh_native_world.py absence
python /workspace/scratch/91228df107c9/monarch-build-cache/run_full_checkpoint.py absence --label full-absence
```

Run the fresh-world helper only for the profile about to start. It checks the fixed checkout-owned world and session lock, preserves the entire original world, and records original level/unique-ledger hashes. The native Aegis fixture issues a one-time world claim; do not run it in isolation and reuse that world for a complete gate. Never reset a ledger to make the test pass. Copy the exact fresh-world JSON into the resulting archive as `fresh-world-setup.json`.

The full wrapper requires a fresh actual XML count matching native discovery, zero failures/errors/skips and the strict complete family evidence validator. Existing repeated method names are recorded and all XML nodes counted. A successful Gradle exit alone is insufficient.

## Focused native diagnostics

```sh
python /workspace/scratch/91228df107c9/monarch-build-cache/run_native_cases.py --label monarch-behaviors --compile-client MonarchResourceAndRouteGameTests NativeSocietyCreationMaterialGameTests NativeSocietyPlagueMonarchGameTests NativeSocietyMonarchLineageGameTests

python /workspace/scratch/91228df107c9/monarch-build-cache/run_native_cases.py --label monarch-claims NativeSocietyShadowRetinueGameTests MonarchVesselSelectionGameTests

python /workspace/scratch/91228df107c9/monarch-build-cache/run_native_cases.py --label sans-cues --without-society SansRemoteCueGameTests

python /workspace/scratch/91228df107c9/monarch-build-cache/run_native_cases.py --label judgment-matrix --name huntersgates:family_player_sans --name huntersgates:family_npc_sans
```

The exact-case runner extracts annotated methods, checks the exact selected set/count and excludes stale receipts. `--units` adds JVM tests; `--compile-client` adds compilation of client fixtures. Split groups if the native selector exceeds its existing 4,096-character bound.

Annotated classes using `@PrefixGameTestTemplate(false)` have unprefixed lowercase names. Generated family matrices use literal names such as `huntersgates:family_player_ice`; class-name-only patterns do not select those matrices.

For progress without repeated shell jobs:

```sh
python /workspace/scratch/91228df107c9/monarch-build-cache/watch_checkpoint.py /absolute/checkpoint-directory
```

## Focused rendered integration

```sh
python /workspace/scratch/91228df107c9/monarch-build-cache/run_full_checkpoint.py gallery --label monarch-gallery
python tools/verify_monarch_gallery.py --evidence /absolute/archived/client-evidence --source local
```

The gallery wrapper explicitly selects all 21 authored Monarch techniques. It uses actual native qualification/casting, an integrated-server real NPC fixture for the two NPC-only Shadow abilities, and actual client rendering. It archives result JSON, PNG bytes/hash checks and current-frame exact manifestation-mode markers. The default lower-level gallery helper still selects the original four Frost/Iron techniques; use the full wrapper for all 21.

These are focused integration proofs. Complete client/reconnect, installed-pack acceptance, natural progression and polished visual acceptance require their separate gates. No additional gallery or Python rerun was needed for the final diagnostic-only GameTest delta.
