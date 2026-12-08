# City Recovery: native timber fixture validation and CI audit

Recorded 2026-12-08, America/Toronto. This is a source-bound draft verification checkpoint. The complete 51-case run in separate native worlds remains pending.

## Result and correction

The original combined timber case reproduced its recorded failure in a fresh native world. After correcting the fixture's missing employer re-entry, that same case passed in another fresh native world. Production code, existing assertions, native mechanics and the original 240-tick test bound are unchanged.

| Observation | Exact source | Root tree | Native result |
| --- | --- | --- | --- |
| Original fixture, negative control | `0ebeb7107eb847877701a44ad481d1dec83e4d51` | `fba88c589de08773e4b2711527342e37305f8b91` | One expected failure; native/Gradle exit 1; normal save and shutdown |
| Corrected fixture | `6de314d04d3943ce4fc6ea19895cdae5f323b1a4` | `9ac848da83a227bbaca11607917be745c4f853fa` | One matching passing case; native/Gradle exit 0; normal save and shutdown |

The publication equivalents are `80ec3c82e6c111bbcb1302a1c531c001bd136104` for the negative source and `bab6bf787c55a9a0de77433543aabd65a9fa063f` for the corrected source. Each has the exact corresponding root tree above. Native execution used the recorded local source IDs; publishing equivalent commit objects does not constitute another test run.

The exact case is `combinedtimbershortagerequirescompleterealseedandironsupply`. Its original failure was **“Restored full stock permits a new real collection”**. That failure is preserved, not converted into a pass. The separate positive run verifies the corrected fixture.

Withdrawing required iron legitimately releases the engineer and returns its carried seed to the civic donor. Restoring stock does not place that released engineer at its original employer, which the existing reservation rule requires. The component fixture called repair duty directly, bypassing the ordinary civilian scheduler's return-to-work behavior, and then incorrectly expected collection from the civic endpoint without a new valid reservation.

The correction first asserts that the released engineer cannot be re-reserved offsite and that custody, stock and money remain unchanged. It then declares original-employer attendance through the fixture's existing endpoint API, obtains a new reservation through the original reconstruction pass, and continues the original civic collection and downstream assertions. The original finite seed/iron supply, modified-item rejection, exact recipe consumption, no forced growth and unchanged payment assertions remain present. This is a fixture correction; production staff admission was not relaxed.

The test declares endpoint positions and finite initial stock. It does not prove the physical return journey, natural tree growth, long-term replenishment or complete city recovery. Normal shutdown is not an independent reopen, crash or power-loss test.

## Retained local native evidence

- `local/command.json` retains the exact invocation and environment for both runs.
- `local/negative/` and `local/positive/` retain the original full native/Gradle logs and single-case XML as lossless gzip files, plus the original result records.
- `summary.json` binds each result to its source/tree, exact case, original-byte hashes and stored-file hashes.

Both runs use the pinned Minecraft 1.21.1/NeoForge full-pack city/transport profile with Society present, provider preview disabled and GameTest runtime isolation checked. The existing runtime isolation task reports 299 GameTest holders. Resource limits are 2 GiB for the native JVM, 768 MiB for Gradle, two active processors and at most two Gradle workers. These are resource settings; gameplay clocks and test budgets were not accelerated or extended. The selected local launch uses the original Gradle entrypoint directly and does not spoof the batch runner's CI-only guard.

## Independent audit of the published prior head

The broader [latest CI run 48077016801](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48077016801) was compared with [prior-head run 47975649199](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47975649199). Both runs failed overall. Their source and evidence are distinct from the subsequent local timber correction.

| Run | PR head | Actual PR merge commit | Tree shared by merge and PR head |
| --- | --- | --- | --- |
| 48077016801 | `002883a8219ea61906225d3d3a9fe86b51be1801` | `9c32cee1e01835efd15a7f8fc3048ccd45253925` | `646b1ef85b874516d5e1244b7c49e9a6b3d81996` |
| 47975649199 | `afa7b9a7d60d7101d3e2b1ed01824bb0745f8d74` | `7a3e1353a075a1a0b8b84922cda60d78cd2ca686` | `89905eed4103740ea201036b63909c3b78908863` |

GitHub's commit metadata establishes merge-tree equality; the retained artifacts bind their contents to those merge commits. All downloaded ZIP hashes matched GitHub's artifact digests. `ci/audit.json` retains artifact IDs, original ZIP hashes, XML hashes and the bounded classification of failures. The relevant original native XML files and original System result reports are retained as gzip files. These files were copied from the downloaded ZIPs without editing their contents.

| Native profile | Prior testcase nodes / failures | Latest testcase nodes / failures |
| --- | --- | --- |
| System integration | 1239 / 20 | 1240 / 21 |
| Full modern runtime | 1349 / 4 | 1350 / 5 |
| Optional city runtime | 1280 / 22 | 1281 / 24 |

All **51 required recovery names occur exactly once in each latest native profile: 50 have passing XML entries and the combined timber case fails**. The original 50 names occur once on the prior source, with 49 passing and the same timber failure. The new finished-stock freight regression passes in each latest profile. These shared full-suite observations do not satisfy the separate-world batch contract, and a passing entry within a failed run is not a clean full-suite pass.

The broader XML repeats two unrelated testcase names eight and three times, producing nine entries beyond the distinct-name count. The table counts original XML testcase nodes; required recovery cases are checked separately and are not duplicated.

Each run's original JUnit XML independently reports **1065 tests across 253 suites, zero failures, zero errors and zero skips**. `ci/latest-system/junit-xml.tar.gz` and `ci/base-system/junit-xml.tar.gz` retain all exact original XML bytes. Each archive includes a generated `manifest.json` containing the original member names, byte hashes and parsed counts. These are CI results on the recorded prior heads; no fresh 1065-test run is claimed on the corrected timber source.

### Failure scope

- **City Recovery, preexisting on both CI heads:** the combined timber case fails with the same collection assertion in all three profiles. The fresh local negative reproduced it, and the fixture-only correction passed. The old failed CI results remain failed.
- **Broader failures present on both heads:** nineteen missing `AutomobileEntity` class/dependency failures in the System and optional-city profiles; the full-modern household physical-arrival window failure; and failed genuine God/NPC receipt-verification workflow steps. The large build-job logs could not be retrieved, so this record does not assert exact causes for those receipt-verifier failures.
- **Additional broader failures on the latest observations, with causation unproven:** Sans-eye capture-window verification, metro passenger/vehicle position divergence, lectern descent budgets, a builder-death custody assertion, a courier callback exception, a removed construction body and a native weapon transaction gold-conservation assertion. Some prior gate timeouts disappeared. That variability does not establish that the freight change caused or repaired unrelated paths.

## Complete matrix and remaining qualification

Commit `0ebeb7107eb847877701a44ad481d1dec83e4d51` adds a push trigger only for the existing `review/city-recovery-regional-leather-20261207` draft branch, excluding documentation-only changes. Explicit dispatch remains available in the file. The runner, exact source check, CI-only execution guard, profiles, 13 shards, per-case fresh-world requirement, 35-minute process bounds, 150-minute job bounds and exact XML acceptance are unchanged. `required-cases.json` preserves the current 51-case inventory and order.

The 51 separate-world matrix is **pending at this checkpoint**. Its future result must be read against the actual published commit that triggers it. The shared-suite CI observations and the selected local timber positive cannot be added together and presented as a completed matrix.

Physical intercity freight, independent restart/crash qualification, sustained finite replenishment, generated-city/disaster recovery and combined food/native-locker integration also remain open. This verification does not activate the companion locker endpoint, merge main, create a release, change Test Studio or alter player saves.

The earlier [restoration record](../city-recovery-restoration-20261208/README.md) remains a historical account of the workspace loss and reconstruction. Its missing earlier raw artifacts have not been recreated. The evidence in this directory comes from the new executions and independently downloaded CI artifacts described above.
