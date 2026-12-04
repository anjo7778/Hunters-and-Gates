# Failure-only native entity-readiness observations

This is an unexecuted, test-only observation proposal against exact PR206 source `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`. The two affected fixture sources are byte-identical on the failed `aeef912c179447fe3463f0b4fd79538a823675fd` diagnostic. It does not repair or explain either original failure.

## Original boundary

The original `aeef` full-native report has 1,111 testcase records and four failures. This proposal addresses only the missing failure detail in these two preparation guards:

| Fixture | Original failure boundary | What has not run yet |
| --- | --- | --- |
| Roadside recovery | The 180th false entity-chunk readiness check | Publication of the original cargo automobile and the recovery assertions |
| Hidden residence | The 240th false residence readiness check | The civilian publication and actual HIDDEN/TICKING section assertions |

Both original readiness expressions require native entity loading and native position ticking. The XML does not identify the failed operand, chunk, holder state or pending native IO stage. Whole-case XML times of 1.301 and 2.085 seconds do not measure the duration of the readiness wait and do not establish a pacing, starvation or deadlock cause. The original full job-log retrieval failed once and was not repeated by this review.

The original archive and complete report are preserved separately under `docs/evidence/phase6-modern-observation-aeef912c`; this bundle links their exact source and XML identity without substituting new output for those originals.

## Proposed change

The three source paths are identified in `source-manifest.json`; `candidate.patch` contains the complete addition and both narrow call-site hunks. A shared `NativeEntityReadinessFailureObservation` runs only after an existing readiness limit has failed. The original assertions and messages execute in `finally`, so a diagnostic exception or serialization failure cannot turn the original failure into success.

The two full original fixture files can be reconstructed byte-for-byte by removing only these call-site hunks. The original short-circuit readiness checks, increments, 180/240 limits, 2,200/260 test timeouts, chunk preparation, forced tickets, held actors, publication, cleanup and all downstream assertions remain unchanged. The shared residence helper continues to serve both residence tests and the existing explicit commute test; the artifact filename includes its test-origin coordinates to keep separate failures distinguishable.

The observer reads the exact already-held chunk set, per-chunk native entity-manager load and visibility maps, pending unload flags, the existing completed-load inbox, native storage queue metadata, visible/updating holders, original ticket entries and existing full/ticking/entity-ticking futures. It records only already-held fixture-player identities, coordinates and removal facts. It does not call native loading, chunk requests, queue polling, ticking, scheduling, authority checks or movement. `getChunkNow` and `getForcedChunks` are deliberately absent because their implementations have additional cache or SavedData effects; the existing holder and ticket maps supply the required observations directly.

## Limits and interpretation

The report is capped at 64 watched chunks, 256 entries in each queue scan, eight tickets per chunk, four held actors and 128 KiB of UTF-8 JSON. Omitted entries and unavailable reads are explicit. Ordinary queues are iterated without removal; fixed-priority queue size is an existing atomic counter. No queue is driven or waited upon.

The original readiness failure is frozen before capture. Snapshot operands and future completion states are later, non-atomic reads and may include asynchronous progress during diagnostic overhead. They do not reconstruct unrecorded original short-circuit operands. Shared storage queues are context, not proof of exact per-chunk ownership or progress. The native entity manager does not retain the in-flight read future, so this observer does not invent one.

The only output is a bounded failure report in the existing `modern-native-evidence` directory and a compact file/unavailable marker. The unchanged always-run native-modern collector already uploads that directory. No workflow, collector, acceptance rule, build profile, production source or version pin changes.

## Review status

`author-review.json` records the exact original/source binding, full-file reversal checks, output limits and unchanged workflow identity. `pinned-source-manifest.json` and `native-api-review.json` bind the reflection fields and public read methods to 16 exact members of the pinned NeoForge source archive, SHA256 `cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3`. `root-review.json` preserves the independently uploaded root review. Independent peer receipts are included when final handoff is complete.

Static review is the only qualification here. No local JVM, Gradle, Minecraft or javap was used. Compilation and execution belong to the next complete source candidate and its unchanged required gates. A successful later run without a failure snapshot would not establish either prior failure's cause.
