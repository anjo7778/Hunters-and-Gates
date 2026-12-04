# Native civilian boarding rollback

The same new native regression fails against the original road owner and passes with the narrowly scoped AI rollback. This establishes an independent owner-transition defect: a real NeoForge mount cancellation could leave a newly published civilian with AI disabled. It does not establish the identity or cause of the earlier rendered taxi obstruction, and it does not replace the full Phase 7 acceptance gates.

## Results

| Code under test | Required native results | Process result |
| --- | --- | --- |
| Original `RoadTrafficServer` from `47ddf7f054d64a4809f417082ce95631ba898459`, plus the new regression | 1 selected, 1 expected failure at “A rejected new passenger remains the same living native civilian with its ordinary AI enabled”; testcase 2.738 seconds | Required-test failure and XML completed. Final world saving then stalled; the failed process was explicitly interrupted, exit 130. This is a failed negative control, not a passing run or clean shutdown. |
| Corrected road owner, identical regression, existing successful boarding/reload and living-body controls | All 3 required tests passed; native suite 12.49 seconds | Gradle exit 0, build successful in 82 seconds. Native saving completed normally in about 9 seconds, with all dimensions saved and normal game-test server shutdown. |

The corrected run passed `nativeAutopilotPreservesALivingBodyWithoutSignalAssistance` (2.931 seconds), `rejectedNativeCivilianBoardingPreservesItsOriginalAiAndPaidTicket` (3.722 seconds), and `actualCivilianTripBoardsItsExistingViewAndSurvivesTheRoutineAndNativeReload` (3.175 seconds).

Both runs used the identical compiled regression class, SHA256 `35ed497c5b108215eea94f00e618d58a48c1fd8f32c2602dd3aedd82fb1ed2ee`. Source and compiled production hashes are recorded in the observations and receipt. An independent source review found no blocking issue in the exact corrected source and regression recorded here.

## Preserved boundaries

The production owner now restores the prior no-AI flag when real native mounting returns false or throws. It preserves the same living body and paid ticket. Successful mounting keeps its existing no-AI policy. The new regression uses targeted native event cancellation and callback exceptions, exercises both prior AI values, and checks body identity, health, position, vehicle occupancy, ticket identity, civilian gold and the complete transport ledger. Removing the listener then permits one successful boarding of the same body. The two deliberately thrown callback exceptions appear in the native event-bus log and are caught and identity-checked by the test.

The original 260-tick boarding fixture limits and 1600-tick living-body fixture limit remain unchanged. Both processes retained a 20-minute cap, full pinned pack/city/transport runtimes, JDK 21, offline verified dependencies and two Gradle workers. No native collision predicate, simulation clock, travel counter, fare, ticket, ownership guard or existing assertion changed. A read-only same-process-namespace watchdog was prepared for a final-save stall longer than 30 seconds in the corrected run; it did not trigger.

## Evidence

- `original-code-results.xml` and `fixed-code-results.xml` are the exact native XML outputs.
- The corresponding `.log.gz` files contain losslessly compressed complete Gradle/native stdout logs.
- `production-fix.patch` and `native-regression.patch` contain the complete scoped changes against base commit `47ddf7f054d64a4809f417082ce95631ba898459`, tree `caa03e813bd27b2941aa07d634740104fb8dead7`.
- `source.json`, both `*-observation.json` files and `receipt.json` bind the baseline, tested source, compiled classes, process outcomes and packaged evidence hashes.
- `run-fixed.sh` and `observe-native-shutdown.py` preserve the exact corrected-run launcher and read-only watchdog. Their paths describe the execution environment; they are evidence, not a portable test entry point.

Complete original and corrected worlds, exact source snapshots, and the preceding parent native world remain retained outside the repository under `phase7-road-boarding-proof`. A concurrent release-description prose edit is recorded separately from the tested native source. No commit, push, workflow dispatch or release action was performed as part of this component proof.
