# Ferry endpoint scheduling correction

This is a fixture scheduling correction with local compilation and lifecycle controls. It is **not a rendered ferry acceptance result**. The complete original same-source coastal CI gate remains required.

## Original failure and scope

The published source `333af9fc5f147b9323441d98324437d46d007d69` (tree `118f56778dcdcac7e4f563658ba87e66811acabf`, tested synthetic merge `18ef0c2ec97684a781ada79dbd55576b0a28218c`) reached the original endpoint exploration step and expired after **240,041 ms**, against its unchanged **240,000-ms** bound. It did not reach the ferry platform-readiness or boarding code. Original CI artifact `15898289158` is retained separately by the CI audit agent; its ZIP SHA-256 is `bf44e1a9236e74b0680fc92817ae5043e3e1a98435b3222f0b43d9b2fe9662c1`.

All16 origin chunks completed in162.678 seconds. The first origin chunk alone took125.608 seconds and2,513 native ticks. The destination city domain then completed its native81-writer/625-terrain work in39.800 seconds; no destination FULL completion was logged before the deadline. At the watchdog, the server was in native unload processing and another thread was executing native terrain noise work. These observations do not establish a deadlock or erroneous early ticket release.

The prior `bc1e157` source completed the same24 endpoint requests in219.742 seconds before failing later at boarding. Its origin took110.445 seconds,52.233 seconds less than the new run. Endpoint selection/exploration/release and the production generation coordinators were unchanged between those sources. The two runs had different native-tick timing; this comparison is not a machine-independent performance claim.

## Candidate change

Only FERRY preparation uses two deterministic endpoint queues, with stable deduplication of the exact previously selected footprint union. Each endpoint owns at most one native FULL ticket/future. A completed endpoint request can be validated, released and replaced without waiting for its independent peer. Seed70 still selects the original16+8=24 unique chunk requests. Each returned native result must still be non-null, at the exact requested coordinate and persisted FULL.

The global1,024-request bound,240-second step,2,700-second fixture limit and35-minute process cap remain unchanged. No route corridor, platform block, native clock, production generator, shared future or boarding predicate is changed. Normal failure, abandonment and level unload close the exact owned tickets on the server thread; shared native futures are never cancelled. Native request-start failures clean their own ticket before the scheduler closes previously returned peers.

The original serial non-FERRY exploration/release and complete ferry platform, movement, boarding and timetable method bodies are byte-identical to the published source; `source-boundaries.json` contains their hashes.

Bounded in-memory observations record each pending lane, chunk, owner, request time, future state and actual count, plus native coordinator progress. They use the existing15-second report publication while a step is pending, preserving the last completed sample for the watchdog without per-frame disk work, post-timeout world queries or deadline extensions.

## Verification

The exact command is `compile-and-controls.sh`; the original unabridged output is `compile-and-controls.log`.

* Gradle exited0 after23 seconds.
* `compileClientTestJava` and `compileTestJava` executed; `compileGameTestJava` was already up to date.
* The isolation gate linked251 GameTest holders against the full pack/cities/transport runtime.
* All9 `EndpointChunkExplorationTest` controls passed in0.141 seconds, with0 failures, errors or skips. `endpoint-controls.xml` is the original XML.
* Controls cover the exact24-request union, slow-origin/fast-destination independence, two-owner bound, stable deduplication, complete-result requirements, start/readiness/validation faults, cleanup exceptions, abandonment before and during admission, and aliased-owner rejection.
* Reviewed source hashes were checked again after verification. The26 relevant compiled class files are retained with hashes in `compile-and-controls-result.json`.

No native or graphical ferry replay was launched locally. Two simultaneous endpoint requests can change peak residency and scheduling; only the original rendered gate can establish the complete journey and deadline behavior on the final source.
