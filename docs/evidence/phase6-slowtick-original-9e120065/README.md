# Actual 9e slow-tick and Metro pacing review

The original 9e journey failed at the unchanged Metro leg 1 native-schedule deadline before the passenger-flight journey. This review identifies three real stack samples; it does not establish a source correction for the boarding failure.

## Measured observations

| Samples | Exact active tick | Observed native stack | Interpretation |
| --- | --- | --- | --- |
| 1 and 2 | Session 1, server thread 2701, game tick 2200, same start token; ages 2.423 and 10.437 seconds | HunterPresenceManager.findDryHunterSpawn → Level.getHeight → ServerChunkCache.getChunk → managedBlock | Native ambient hunter spawn selection was synchronously acquiring chunks at both sampled instants. CI's literal log bracket places these samples in bus-direction setup. It does not prove one uninterrupted chunk wait. |
| 3 | Session 1, server thread 2701, game tick 44999; age 2.453 seconds | GateSeeding.standable/findGround → Level.getFluidState → ServerChunkCache.getChunk → managedBlock | A native gate-ground query was synchronously acquiring a chunk during the Metro wait. Adjacent progress spans 36 ticks / 1.800 native seconds / 5.146 wall seconds. |

All three samples retain their complete 29/30 returned frames. The sampler reports zero errors, stale-token omissions, missing-tick omissions, depth omissions or evictions. It used 3 of its 64 allowed JVM requests; measured request time totals 11.641 ms. Its 1-second polling and 2-second minimum tick age deliberately leave shorter/intervening work unobserved, and request timing does not measure every overhead or perturbation.

## Why these samples do not explain the full failure

The complete retained Metro history contains 1,090 readings, all with an empty native riding identity. It advances 44,137 server ticks and 2,206,850 native milliseconds over 2,210,173 wall milliseconds, about 19.970 TPS. Every adjacent native interval is exactly 50 milliseconds per server tick. The longest excess wall interval brackets sample 3; the overall excess is only 3.323 seconds. The full record therefore shows ordinary long-run native progress with localized hitches, not a measured 36.8-minute server stall.

Across 69,642 completed JOURNEYS ticks, the maximum recorded HEAD-to-RETURN duration is 10.550641 seconds and the mean is 6.821 ms. The source retains aggregate histograms, not per-tick completed durations, so no exact completed duration is assigned to a particular sampled call here. The narrower first-party transport-pass maximum is 9.065 ms; that scope excludes other native MTR/world/chunk work.

## Timeout and cache boundary

The watchdog records reason `native-schedule`, 786 completed checks and 36 capture keys. The native schedule deadline and all original guards remain unchanged. The 66 ms `step_elapsed_ms` is the elapsed time since the latest native-progress heartbeat, not the total boarding wait. The last retained native row is 250 native milliseconds before the deadline; the watchdog can retain an earlier completed report than the observation that expired it.

The watchdog rewrites the last completed JSON report without new world/probe queries. Consequently its retained sampler `running=true` / `stop_reason=running` fields predate the watchdog path and do not demonstrate a daemon leak. In the separately timed watchdog stack, server thread 2701 is in `waitUntilNextTick`, with no `tickServer` frame. That instant shows between-tick scheduling, not a deadlock. The render thread's separate GL/MTR frames provide no duration attribution.

## Evidence and limits

`slow-tick-selection.derived.json` preserves all three original sample maps and exact watchdog server-thread excerpt, plus arithmetic derived from the complete report. `independent-review.json` binds the original report/watchdog and four exact 9e source leaves. The full original report and watchdog remain authoritative in their separately preserved Git blobs. The two bus-step brackets are explicitly attributed to the CI peer's already-held original-log selection.

No AIR passenger-journey or reopen coverage, general performance acceptance, specific chunk/worker cause, new native execution, source correction or ref change is claimed. Client-owned protocol/controller analysis remains separate.
