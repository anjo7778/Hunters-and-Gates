# Bounded active server tick observations

This is an unexecuted diagnostic source candidate against exact `6a64c571c609a5d9c7c17ddfe90481d7fe7f669d` / tree `0cedcdf4c9ab3ebf23e0984ba834586d1c69733f`. It does not establish a slowdown cause, repair a journey, or grant Phase 6 acceptance.

## Reason and measured boundary

The original 6a64 job ended at its unchanged external 78-minute command limit. Its last report was still running the public AIR leg at the 2,560 m checkpoint. Eighteen original AIR observations bind one original vehicle and ticket: 914 server ticks and 45,700 native milliseconds advanced over 572.252536851 seconds of recorded wall time. One observed interval advanced a single server tick over 60.774140522 seconds. The original cost probe also retained a 140.668288-second maximum active tick across the complete JOURNEYS window. It did not retain a phase-specific stack for that maximum.

Those facts establish slowdown, not its owner. Transport-pass timings have narrower scope than the native MTR engine, world and chunk work. The original source/runtime reviews did not establish a reporting or driver correction. [The AIR review](air-timing-source-review.json) preserves these limits and the precise original sources.

## Source and integration

Only `ModernRuntimeCostProbe.java` and the new test-only `ModernSlowTickObservation.java` are in this source map. The existing HEAD/RETURN mixin, native operations, cost timestamps, histograms, resource observations, production code, journey guards, clocks, geometry, actors and deadlines remain unchanged.

The existing modern-smoke arm additionally requires `-Dhuntersgates.modernSlowTickObservation=true`. Without that exact opt-in, the helper creates no daemon and adds no report payload. The original probe supplies its already-read session, window, game tick and start timestamp. Only a current Thread reference is retained in a live token; retained samples contain scalar/string values.

The separately reviewed client source `5f88e379828f77953f1d3787cb11d54bd2a48624` calls the new public cleanup accessor only for passed/failed reports, immediately before the existing cost snapshot. Running snapshots do not close observation. The report field is `runtime_cost.slow_active_ticks`. Existing report publication preserves it; no extra logger, archive collector or output file is introduced.

## Finite observation limits

| Boundary | Limit |
|---|---:|
| Daemon threads | 1 |
| Live session slots | 4 |
| Sampled window | JOURNEYS only |
| Daemon cadence | At least 1 second between iterations |
| Initial open-tick age | At least 2 seconds |
| Requests per open tick | At most 2 |
| Delay from first to second request | At least 8 seconds |
| JVM stack requests per fixture | At most 64 |
| Requested frames per stack | At most 64 |
| Retained samples | First 4 and latest 12 |
| Retained text per frame | At most 192 UTF-16 units |
| Retained frame text per sample | At most 4,096 UTF-16 units |

Only the daemon calls the public Java 21 `ThreadMXBean.getThreadInfo(long,int)` API. It requests one held platform thread, without CPU/contention-monitor enablement or all-thread/owned-monitor dumps. No application lock is held across that request, and no server-thread wait or join is introduced.

The exact active token and liveness are checked before and after the request and again before retention. A retained stack must include the native `MinecraftServer.tickServer` frame and omit the RETURN observer. Original HEAD/RETURN has no thrown-exit hook, so missing or depth-limited native frames are omitted and counted rather than mislabelled. A completed or replaced token cannot authenticate a later stack.

Original RETURN clears the matching token after the original end timestamp. Terminal cleanup disables publication, clears live references and interrupts only the daemon, without joining it. The publication path rechecks closure after a possible race. A JVM request already in flight can outlive terminal cleanup until it returns; its count and daemon liveness are reported. The daemon also stops and clears references on request-budget exhaustion or an observation error.

## Interpretation and costs

Each sample records its own original HEAD context, daemon wall time, monotonic capture interval, tick age, actual thread state and bounded frame/lock-label values. IDs and nanosecond values are decimal strings. Thread state and stack are instant observations, not proof of the owner of an entire stall or a CPU profile. The published game tick is the existing cost probe's HEAD read, not an additional native clock query.

Sampling can perturb the measured process. The original elapsed-tick calculation is not adjusted or redefined; small publication overhead can therefore contribute to it. JVM request duration is reported separately, but its latency is not guaranteed by this source. A finite request budget may be exhausted before later events, and only first/tail accepted samples survive. Stale, missing, return-hook, error, eviction, truncation and in-flight facts remain explicit; unobserved work is not reconstructed.

## Review and validation

The exact two source blobs and patch are bound by [source-manifest.json](source-manifest.json). [native-api-binding.json](native-api-binding.json) records the public Java 21 declarations and unchanged original mixin. [control-results.json](control-results.json) contains 15 V8 source-reconstruction and finite-state/cap arithmetic checks, with reproducible inputs and code. These checks are not Java compilation, JVM concurrency execution, native qualification or an overhead benchmark.

Root's independent source review, the client terminal-cleanup composition review, and CI's final independent source/patch/API review are retained separately. All three cleared these exact source bytes for diagnostic composition. Java compilation and the actual native run remain unperformed. Root owns complete-tree composition and any later hosted run; this handoff changes no ref or launch.
