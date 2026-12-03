# Flight observer preparation and completed hosted outcomes

The reviewed flight diagnostic completed with an **earlier taxi checkpoint failure**, before the flight observer ran. The unchanged canonical ordinary recheck also completed with the **same red-return assertion failure** as attempt 1. These outcomes are retained independently; neither provides a repair or canonical acceptance.

## Completed jobs

| Job | Immutable source | Actual result |
| --- | --- | --- |
| [PR187 flight observation, run 47090594198, job 144198185034](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47090594198/job/144198185034) | Head `eb8efeee8b9c4f7905df537af37c36129d181af3`; merge `ffedc14ef9127ca6a8a55aeda02e33a4f24bcf4f`; tree `4c8248b33fedaa1ec199fab9203602574f8458ee` | **Failed** at the original 240-second `border_taxi travelled checkpoint 256m` step. 294 checks and 21 original PNG records; zero flight observer samples. Source authentication and collection/upload passed; strict journey verifier skipped after the game-command failure. |
| [Original canonical build recheck, run 47077728354 attempt 2, job 144203829352](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144203829352) | Unchanged head `325831dc42f04978855347aed131f55f88fccbf6`; merge `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`; tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f` | **Failed** the same original compound red-return assertion: 655/656 native cases passed; 648/648 JUnit and 466 Python passed. Ordinary Society absence was **not run**. |

The [hosted flight-diagnostic receipt](hosted/README.md) preserves complete original reports, source proof, logs, watchdog, selected taxi images and a manifest of all 21 original image hashes. The [canonical attempt-2 receipt](../phase7-canonical-fd144/native/attempt-2/README.md) preserves its distinct complete original artifact and logs. The original first-attempt [job inventory](../phase7-canonical-fd144/run-attempt-1-jobs.json), [normal-journey failure](../phase7-canonical-fd144/journeys/README.md) and [native evidence](../phase7-canonical-fd144/native/README.md) remain retained. The separate [hosted red diagnostic pass](../phase7-red-return-hosted/README.md) is still a non-reproduction; it does not erase either original canonical failure.

The taxi comparison records an actual 100-server-tick interval taking 93.101205 seconds, followed later by a timeout stack in native Farwatch landmark construction waiting for a chunk. The original passing taxi reached the same signal hold and later resumed. The [detailed analysis](hosted/README.md) separates those observations from unrecorded landmark readiness/ticket branches and from CPU or flight-availability explanations. No flight state is inferred from this run.

## Reviewed preparation retained separately

The original [preflight receipt](preflight/receipt.json), source authentication, independent review, compile log and authentication dry-run records preserve the exact diagnostic patch and source hashes. The dry run authenticated all 3,177 frozen original files and applied the reviewed observation-only additions. Its missing-runtime collection check launched no game or gameplay verifier. The client compile succeeded separately; those preparation results are not runtime acceptance.

The [interpretation guide](preflight/interpretation-guide.md) explains the pinned native fields, clock domains, repeated departures, route binding and server/client visibility records. It distinguishes observations that could support missing fleet, scheduled waiting, route mismatch, native nonmovement or a visibility discrepancy. The original canonical 119 flight client samples do not establish any of those causes, and the new diagnostic obtained no flight samples. Native head computation is deliberately excluded because its getter can update path caches and shared RNG.

The [artifact rerun review](preflight/rerun-artifact-review.json) records the original source/API review of fixed artifact naming across workflow attempts. Both original canonical artifact IDs, 15705161487 and 15711926985, are now retained separately. No older artifact was deleted or overwritten.

All original commands, gameplay predicates, native clocks, timetables and bounds remain unchanged: 240 seconds for the ordinary flight step, 45 minutes for the full fixture, 48 minutes for its process, 60 minutes for the hosted journey job, and the original 30-minute canonical build job. This docs-only checkpoint changes no hosted source or workflow definition and launches no new game or test.

## Historical pending checkpoint

The unchanged [checkpoint receipt](checkpoint-receipt.json) records the earlier pending observations and file hashes at local commit `0945166badf0dc77490a9708477970ffbfa86d4a`, tree `b73910832dd0188ba6d73acc41d97af0dfa82a18`. Its README hash refers to that historical version, whose exact bytes are preserved as [pending-checkpoint-README.md](preflight/pending-checkpoint-README.md). It is not a statement that the jobs remain pending. The [completion receipt](completion-receipt.json) binds this updated index to the newly retained completed outcomes.
