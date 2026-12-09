# Hosted regional economy evidence for 80bc6297

This is a historical failure audit of PR [322](https://github.com/anjo7778/Hunters-and-Gates/pull/322). The jobs checked out merge `c8643975697815bfe9cd0538d3a75d0f4195b17d`, combining head `80bc62976a471d6522e8863e3d6518c50c7689c7` with base `1c78c08e8ee2821278e6e0290360d181b3be8420`. It does not qualify the subsequent fixes in `191a8c1119aa0c78705c43c8e8ffe4938f9ad387` or any later source.

The [main workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48229908658) completed with **20 failed and 10 successful jobs**. The [generated storefront workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48229908698) had one successful job and one failed job. Per-step conclusions and canonical job URLs are in [metadata/workflows.json](metadata/workflows.json). Skipped steps are preserved as skipped.

## Shared first failures addressed by the narrow fix

| Failure | Jobs in main workflow 48229908658 | Evidence and change |
| --- | --- | --- |
| Optional runtime holder linkage | 148050972878 (build), 148050972943 (cities), 148050973065 / 148050973414 (local supply), 148050973379 / 148050973542 (enrollment), 148050973327 (owner save failures) | `verifyGameTestRuntimeIsolation` identifies `NativeRegionalRecoveryGameTests` in a runtime without transport. Keep that holder in the supported Society + transport profile. These failures do not demonstrate an executed local-supply or save-failure case. |
| Native holder discovery without Automobility | 148050973115 (city-disabled order control) | Both normal servers throw `NoClassDefFoundError: ...AutomobileEntity` in `GameTestHooks.addGameTestMethods`; the final comparison correctly refuses incomplete control evidence. The stack does not name the holder. Its association with the unsupported recovery holder is an inference from the source and the other explicit isolation failures. |
| Incomplete detached crop catalog | 148050973355 / 148050973504 / 148050973581 (food); 148050973421 / 148050973503 / 148050973633 (Credits) | The Bamboo founding case throws `Unknown food: youkaisfeasts:udumbara_leaves` through `FoodRuntime.plantFounders`. Its detached owner omitted `NativeCropCatalog.apply`. All six profiles executed native tests and reported this failure. |
| Optional road adapter linked by ordinary Food ticks | 148050973287 (rendered food), 148050973525 (rendered Credits) | `FoodRuntime.tick:129` throws missing-`AutomobileEntity`; shutdown also fails at `stop:110`. Guard adapter entry before class linkage at both tick and stop. Society-only cleanup still runs. |

The all-food and with-Society Credits jobs also show the shutdown exception after the Bamboo failure. Their Gradle invocation reports success despite the failed native case; the existing strict evidence check correctly rejects the XML. The fix preserves that check.

Generated storefront job **148057900376** is different: its normal fresh-world run, distinct-process reopen and independent owner/source checker passed, then **all 54 required Food cases passed**. The next step asserted the obsolete count `47` and failed. The workflow now uses the existing source-derived Food verifier with `--without-food`, including exact method coverage, failures/skips, runtime pins and source attribution.

The four-file fix was first committed locally as `dac282dc5600b32488204dc425b95525798e897b`; published `191a8c1` has the same tree `45e29f9832c04216b1c33ab6b6b7033d65f981e3`. Its Python verification passed all **31** existing `test_food_results.py` checks, YAML parsing and `git diff --check`. The new verifier also accepted the original 54-case storefront XML/runtime retained here. That retrospective check is not a new native run.

## Independent failures still requiring their own qualification

| Job | Observed failure |
| --- | --- |
| 148050973400, native modern | The retained full-profile XML has **1,306 cases and one failure**: `briefheatandexitbetweenwinterpulsesresetshatterbuildup`, in the Monarch combat fixture. Its recorded pulse damage is `[1.5, 1.5, 1.5, 1.5, 1.5, 9.5]`. The subsequent without-Society profile never ran. |
| 148050973436, legacy wallet with bank | The retained XML has **1,308 cases and two failures**: `huntersgates:family_npc_destruction` (paid sovereign breath volleys/damage) and `usedcartransfersoriginalpartsandfinitegoldtonativeguildwithoutcargoduplication` (native entity IO/ticking readiness). These are unrelated to the crop catalog failure. |
| 148050973352, rendered client | First failure: timeout at **actual native NPC caster gesture screenshot**, reported by `RenderedClientSmoke:4802`. The later Food shutdown linkage error is secondary. |
| 148050973348, rendered modern journeys | The original total watchdog ends the run after approximately **75 minutes**, while waiting for a real empty charter aircraft with open doors. The run reached passenger-flight and charter-terminal stages; it did not complete the full journey/save/reopen acceptance. Exit code 124 is not a passed or skipped native test. |

These observations establish failures, not their reproducibility or a diagnosis of unrelated gameplay. No broad Monarch, vehicle, client or timetable changes are included in the narrow fix.

## Scoped successes

Main-workflow successes were the coastal ferry, both independent modern-order jobs, both independent city-order jobs, Linux and Windows legacy-save migrations, NPC locomotion, the no-food-mods profile, and native staff. Their exact job IDs and steps remain in the workflow metadata; success in these scopes does not qualify the failed groups above.

Generated storefront job **148057900666** passed its full selected scope. Its optional-Society steps were skipped by the matrix. Job **148057900376** also passed the generated-shop fresh/cold/independent-checker stages and all 54 optional-profile native cases before the stale count gate. Both complete job logs are retained.

## Contents and integrity

- [metadata/source.json](metadata/source.json) records the head, merge, base, fix and known tree hashes. [metadata/source-files.json](metadata/source-files.json) contains SHA-256 and Git blob hashes for the six relevant original source files. Their head blobs were checked against the fetched merge blobs.
- [logs/](logs/) contains **20 complete decoded GitHub job logs**, compressed losslessly with deterministic gzip headers. [metadata/logs.json](metadata/logs.json) records both original UTF-8 and compressed SHA-256 hashes and byte counts.
- [metadata/artifacts.json](metadata/artifacts.json) records the three downloaded artifact IDs, original ZIP hashes/sizes and selected entry hashes. Each full ZIP was verified against GitHub's digest. Large world artifacts and the complete ZIPs remain outside this repository bundle.
- [storefront/](storefront/), [native-modern/](native-modern/) and [legacy-wallet/](legacy-wallet/) retain the original relevant XML and source/runtime metadata. [metadata/native-results.json](metadata/native-results.json) is a mechanical inventory of their individual failures.
- The native-modern and legacy-wallet full-log endpoint returned `Transport closed`; their original artifact XML supplies the native results here. No replacement or reconstructed raw log is presented for either job.

From this directory, `sha256sum -c SHA256SUMS` verifies every bundled file. To inspect a complete log, use `gzip -dc logs/job-<id>.log.gz`. The decompressed hash can be compared with the corresponding entry in `metadata/logs.json`.
