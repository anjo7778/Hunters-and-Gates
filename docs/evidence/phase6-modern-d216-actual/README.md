# D216 actual full-profile Modern failure: native cold generation remains incomplete at the original bound

## Outcome and custody

The complete recovered full-profile XML records exactly one failure: `huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket`. It records 1,111 testcase entries and 1,102 distinct classname/name pairs, with one failure, no errors and no skipped testcase records. The two repeated labels occur eight and three times; no silent deduplication was used. The cold-signal testcase, `coldfullsignalheadsstaygenerateduntilnativeentitytickingthencyclenormally`, has a normal self-closing testcase record. These are XML outcomes for this run, not a declaration that the complete Modern job or the final integration passed. [L1]

The actual source is D216 `d21626fbcd48edea0596330955e480b6d56af0f5`, tree `ea792b2aea6e8f422dd05c167fe636976e3e2888`, sole parent D285 `d285f20293a1d60d08a8604749ab5467f4c59d6c`. Original run 47478037348 / job 145542068938 failed its full-profile step 6. Steps 7–9, including the Society-absence run, were skipped; collector/upload succeeded. The original Actions log request failed with Transport closed and is permanently spent. It has not been retried or reconstructed. [C1]

Root recovered the complete selected artifact bytes through helper 29e2aecc1094bd38acb45eebc68bd2f33d1f2f10 / run 47483188270 / job 145558676349. The fixed archive reader reports all member CRC/hash checks, exact source binding and ten portable frames including the inspection, with no aggregate omissions. All seven absence-profile selected files are missing, consistent with the skipped profile; this is not evidence about how those tests would behave. This review read and rehashed only immutable saved Git bodies. It did not request logs, ZIPs, native inputs, refs or runtime execution. [C1]

## What the two original async records actually measured

| Observation | Landmark | Cold signal |
|---|---:|---:|
| Actual fixture chunk | 381250, 381250 | 93828, 93739 |
| Admission game time | 363587 | 362166 |
| Terminal game time | 365886 | 362931 |
| Native game-time delta | 2299 | 765 |
| Admission-return → terminal monotonic interval | 868,803,313 ns (0.868803313 s) | 354,303,050 ns (0.354303050 s) |
| Terminal fixture count | 2300 | 1366 |
| Terminal phase / ready-wait counter | 0 / 0 | 2 / 164 |
| Held entity-ticking future at terminal read | pending | completed normally |
| Binding failure / errors / wrong-thread / shared-hook errors | empty / 0 / 0 / 0 | empty / 0 / 0 / 0 |

The landmark record retains the original ticket description at both its first and last ticket reads: `slrdungeons_landmark`, level 31, original chunk key, creation game time 363587, `force ticks false`. The counter records 2,300 matching original NativeLandmarkChunks.ready returns, but only the first and latest booleans are retained; both are false. It does not count every boolean value, and this review does not claim that all intermediate returns were false. The terminal fixture reports zero builds. [L2]

The cold signal begins observation only after its original cold FULL-only phase and just before its original forced-ticket transition. Its first captured operand is `entity_ticking=false`, with the entity-loaded operand explicitly not called by the original short circuit. Its latest captured operands are both true. There are 765 first-operand returns, 164 failed readiness iterations, and therefore 601 executions of the original live branch in this captured interval. The fixture's exact source requires more than its 600-tick signal cycle plus observed vehicle-green and pedestrian-WALK states before success. This run passed that comparison; it does not resolve the older absence-profile failure. No entity-state put or entity-load request was captured for the exact fixture chunk, which is a bounded hook observation, not proof that no entity work happened elsewhere or before arming. [L3; S2]

The landmark failure-only observer has a separate admission-to-capture measurement of 877,280,903 ns. Its 20,350,574 ns capture and the subsequent serialization/output are not part of the earlier async terminal measurement. Its two work-boundary snapshots are 18,656,670 ns apart and occur after the original failure predicate was frozen. They cannot establish pre-failure throughput or eventual completion. Unlike the older original absence snapshot, this new async record includes an admission game-time baseline, so the 2299 game-time delta is directly computed; it is not an assumed global TPS or a conversion to 115 elapsed seconds. [L2; L4]

## Exact readiness and future evidence

The failure snapshot covers all 25 chunks in the original radius-two held region. None is currently FULL; all have latest completed and persisted generation status `structure_references`. Ticket levels are the expected center 31, eight inner-ring 32, and sixteen outer-ring 33. The center's FULL, block-ticking and entity-ticking futures are pending. Its generation task remains the same observed reference before/after the capture, targets FULL, is not marked for cancellation, and has scheduled status `structure_references` with an empty scheduled layer. Ticket target status is not completion. [L4]

The existing center dependency cache is a 23×23 native cache, 529 cells, fully scanned under the unchanged 1024-cell diagnostic limit. It records 480 latest `structure_starts` and 49 latest `structure_references`, 1,107 completed-success futures, 74 pending futures and 5,167 absent status slots. The 49 cells with pending or unsuccessful futures have 16 retained examples and 33 omitted examples. The first retained example at 381247,381247 has `started_work=biomes`, while the first 25-chunk held region remains at structure references. This is an existing dependency-cache observation; it does not expand the fixture's held region or prove which holder was passed to the blocked native call. [L4]

The async observer uses four of its eight current owner/caller/kind keys for landmark. Its current records are:

| Kind / actual caller | Current coordinate | Current terminal state | Retained history limitation |
|---|---|---|---|
| entity_ticking / server thread 45 | exact center 381250,381250 | pending | One actual original return, no replacement |
| load_async / worldgen thread 123 | 381252,381252 | completed normally | 25 original returns; 24 replaced futures were pending when replaced |
| scan_chunk / Worker-Main-7, thread 125 | 381268,381268 | pending | Latest of 2709 returns on that key; previous 2708 futures completed normally when replaced |
| scan_chunk / Worker-Main-6, thread 124 | 381279,381247 | completed normally | Latest of 1024 returns on that key; previous 1023 futures completed normally when replaced |

Across the scoped kinds, there are 3,733 original scan returns, 25 original load returns and one entity-ticking return, with no captured throws-before-return or new-key omissions. Replacements are not a complete history, and a future's first observed complete time is not its actual completion instant. No cancellation/exceptional replacement was observed. The current pending scan is an actual same-worker return, but no parent old-region membership was captured for it. [L2; S1]

## I/O and worldgen activity: what is supported

The same held chunk I/O worker is open at both reads, with shutdown=false, closed-bit=false and scheduled-bit=true. Its atomic queue count rises from 16,838 at arming to 21,300 at terminal (+4,462). It records 5,482 original mailbox.run entries, 5,481 exits, no throws, and one outstanding wrapper at the terminal read. The entity I/O worker is empty and idle for landmark. The queue counter is for the entire native priority queue, not the foreground queue, and the observer does not inspect queued task contents. It cannot assign the backlog to this landmark. [L2]

The recorded overlap count is not proof of simultaneous execution of a native queue task. ProcessorMailbox.run resets scheduling and can dispatch the next run before the previous wrapper finishes; the observational wrapper also samples different fields at different times. The sampled latest-runner stack is already parked in ThreadPoolExecutor.getTask, even though an earlier read saw an outstanding wrapper. It is a racing stack of the retained thread, not proof that the worker is dead or that a particular request was lost. [L2; S4]

The failure snapshot independently observes a worker in the actual wrapped `IOWorker.isOldChunkAround` original `CompletableFuture.join`, another in `IOWorker.lambda$createOldDataForRegion$0` at its scan join, and a third idle ForkJoin worker. The worldgen mailbox is scheduled and its priority map holds 8/16/24 chunk keys; the pool's momentary active/running estimates are zero. These stacks show an actual old-data/scan wait, not a broken scheduler, deadlock, shutdown, exception, or starvation caused by addon code. The pool and I/O worker are shared. Their thread membership alone does not establish that these particular waits belong to the center dependency chain. [L4]

## The exact missing relationship

The old-check part of the observer is spatially filtered to ±2 chunks around its fixture center. It records `near_fixture_old_checks=0` and `outside_old_checks=1` during landmark. Only admitted near-fixture old calls establish the ThreadLocal context that lets the REGION return and original region-join hooks retain identities. Consequently, the zero REGION returns and zero region-join counters mean no admitted parent context; they do not establish absence of the native calls seen in the failure stack. There are no eight-key cap omissions here. The coverage gap is the earlier context filter. [L2; S1]

The first BIOMES dependency example is offset(-3,-3), outside that filter. That proves the exact dependency cache can contain relevant work outside the held radius; it does not prove that this was the unretained old-check argument or the particular blocked holder. No exact task/holder/old-check/region-future reference chain was retained. The source supports such a chain, but source possibility and runtime membership remain separate. [L4; S5]

## Native call ordering explains the snapshot without proving a defect

The preserved source establishes this sequence: ChunkGenerationTask schedules a layer by applying each actual dependency holder; GenerationChunkHolder marks the target status before the synchronous applyStep call returns; ChunkMap applies the native ChunkStep; generateBiomes constructs a WorldGenRegion and calls Blender.of before calling the generator's createBiomes. Blender asks the world's old-chunk check. That delegates through ChunkStorage to IOWorker, whose original isOldChunkAround joins a cached/created region future. The native region producer runs on the background executor and sequentially calls and joins scanChunk for the region. IOWorker submits scans to its I/O mailbox, which runs on the separate I/O executor. [S3–S6]

An applyStep call blocked inside that sequence has not yet returned its future to scheduleChunkInLayer. scheduleNextLayer has not yet assigned the new scheduledStatus, and the parent's scheduledLayer may still be empty. This is consistent with the observed previous-layer status, first BIOMES started-work marker and blocking stacks. An empty pending-generation-task list is also not proof that no work is outstanding: ChunkMap clears that list after dispatching existing tasks to the worldgen mailbox, and future-driven continuation occurs separately. [S5]

The generated source used for ChunkStorage, WorldGenRegion, Blender and Util is the exact retained current regenerated 21.1.259 pipeline source. Those four bodies are not independently historical archive members. Other native source selections are individually matched historical size/SHA members. Neither category is newly verified installed runtime bytecode, and the whole historical cc2300 archive was not recovered. This review keeps those provenance distinctions. [S0]

## Original clocks, assertions and cleanup

The native GameTestServer override of waitUntilNextTick only runs queued tasks; the ordinary MinecraftServer implementation also managed-blocks until its wall-time predicate is exhausted. This test runtime therefore does not promise a 50 ms interval per game tick. The exact D216 measurements demonstrate the practical consequence: the original 2300 observation bound expires in less than one elapsed second while cold generation futures are still pending. This is evidence about the test's schedule and oracle, not a claim that the original guard should pass. [L2; S7]

The production NativeLandmarkChunks.ready check reads the original 25 already-present FULL chunks and correctly returns false when they are not ready. The production mixin retains the original pending job and native ticket, applies the same non-loading guard at initial admission, and releases the native ticket after actual finish. This run never reached finish. No production ticket loss or erroneous early success is supported by the recorded state. [S8; L4]

At failure the unchanged fixture cleanup clears its own pending native job if still matching, releases its original ticket, restores saved fixture state and the prior active-world state, and clears the passive scope. There is no post-failure continuation witness. Observing completion only after ordinary cleanup would not establish how the original retained ticket would have behaved; no future callback or extra wait is proposed. [S2]

## Actionable conclusion and approved next preparation

No evidence-backed gameplay or production-loading repair has been identified. The supported failure is that required cold generation was incomplete at the fixed unpaced test bound. The data does not distinguish ordinary completion after that bound from an exact lost/blocked dependency, and it does not justify changing original deadlines, pacing, admission, ticket policy, terrain, donor generation or any forced state. The cold-signal pass must remain separate.

The concrete defect in this diagnostic is narrower: it fails to retain actual dependency provenance when a native dependency holder lies outside the center's held-radius filter. Root has approved preparation of an observability-only refinement on exact D216. The intended refinement is to capture an already-original held-center generation task identity and its actual dependency-holder argument, and admit only the nested original old-check carrying that exact owner/task/holder provenance. It must retain the original worker calls, existing eight-future/two-scope/history/output caps, nested masking, cleanup and exception behavior. It must not replace object identity with proximity, add queries/polls/callbacks/tasks, widen the fixture region, or reinterpret a diagnostic pass as a fix. The exact code, ABI and peer gates remain separate and were not completed by this analysis.

If that exact relationship is not witnessed within the original lifetime, the result must remain explicitly unobserved. With all original clocks, cold-start contract and asynchronous producers fixed, this evidence does not provide a deterministic way to force completion before 2300 ticks without violating the present constraints. No such behavioral change was authored here.

## Evidence bindings

- C1: root recovery `350530560994f73d1ce144252ec93ccc2f497860`; complete host inspection `b15364c14808ccbdc87b0d2c0c64a070c8edebe1`.
- L1: full XML `d7635d338a031e3946c024521fb127149e05f2ed`; source record `14ae112bff8c97aa43cdf1b723b96276fd4889b7`.
- L2: complete landmark async original `b99dd603917bf08eb2d2abeacbd0ecdc2d4a34f8`.
- L3: complete cold-signal async original `3b71fe518ee949512c9166839ba9d5e5fed6a79c`.
- L4: complete landmark failure original `a4d4f6c663ad3be5a6e5919c6fef20b76a7be70c`.
- Complete literal/arithmetic bundle: `09ee9bd3a65e8d33b60e34bb25e4f42444db8cdc` (contains both complete async JSON originals and the complete failure JSON, exact XML cases/offsets, all omission fields).
- S0–S8: exact 18-source/38-span source selection `a33c1c87e291fba66352bef091fbbaa5c3f0fc50`, with full original source identities, UTF-8 offsets and selected-byte hashes.
- S1 helper: `59d7a30842d3322d06ce0ea763815a80081d99d2`.
- S2 fixtures: landmark `803a89f0ccf33341666dafa799b0b8ef805581c7`, signal `b2c5790fe3d7250d5582f113ce040fb7e1121d7e`.
- S3 IOWorker `58ebd6e97c3369e0bf611c59df95e737ae6ea6ca`; S4 ProcessorMailbox `c0f9dd4aecd93d4339650071ed071129015894d5`.
- S5 ChunkGenerationTask `d275cda3a58671dbce77bc5bf8383e06924a1f75`, GenerationChunkHolder `fa22a330ac97eeeba5335a648c43008f6b50cbfd`, ChunkMap `69683598ada39f97dfd83ee0670676cfca578951`.
- S6 ChunkStatusTasks `300db52caabe5cb65a157800f8b4f669f4c10064`, plus current regenerated ChunkStorage `377670f9c5ac99164397e5dc8c07c38c6afb2f1e`, WorldGenRegion `c696b0508540719384627edda37193054153c72a`, Blender `0fec70ebb61e8fe92ec241f884f531fb3980807d`, Util `e2b2462c2cee2b3bd71f891d200950daf667aea4`.
- S7 GameTestServer `ec294885cd08771f95868e14e29e5d4df08d4258`, MinecraftServer `1367e4404138c5b86921ed7c31aabde6b25a4729`.
- S8 NativeLandmarkChunks `4c60973e20236762a46971b275fe17c2f550739c`, NativeLandmarkChunkMixin `a90a6992b0d8f41df17d4a9dea2f136f27890b81`, ServerChunkCache `124b918e9ad650c910343b884d8a880decdc91e0`.
