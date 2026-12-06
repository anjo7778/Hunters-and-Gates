# Native cohort preparation and regional work observation

## Original failure and evidence boundary

PR228's original city-profile native run failed
`sustainedNativeCohortKeepsIdentityResourcesWorkAndCleanupBounded` before creating
the cohort. Artifact **15965427132**, from run **47596970797**, retains the original
XML: 1,114 cases, one failure. The arena had 13 of 25 chunks ready, 15 with entity
data loaded and 13 entity-ticking, after 2,000 preparation ticks and 2,522 ms.
The rendered client and its acceptance verifier were skipped. This result does
not measure the active cohort workload or establish a rendering failure.

The fixture, its bridge and the city workflow were unchanged from PR227's prior
passing city run. That earlier result does not erase this failure. The retained
XML identifies pending entity readiness, but does not record the exact native
chunk future or entity-storage task that remained incomplete.

## Bounded preparation change

The configured native `ChunkMap.prepareEntityTickingChunk` requires a radius-two
neighbourhood of FULL chunks. The original population fixture explicitly loaded
and forced only its 5×5 arena. It did not explicitly finish the surrounding FULL
dependencies before waiting for entity readiness.

[`NativeSocietyPopulationGameTests`](../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyPopulationGameTests.java)
now uses the existing preparation pattern in
[`NativeSocietyTournamentGameTests`](../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTournamentGameTests.java):
form the unique native radius-two dependency set and request each chunk through
`level.getChunk(x, z, ChunkStatus.FULL, true)`.

For the fixed arena this is **81 FULL block chunks**, coordinates 6396–6404 on
each horizontal axis. The original **25 forced arena chunks**, coordinates
6398–6402, remain the only chunks this fixture explicitly forces. The extra
requests are ordinary native loading operations, which may use native temporary
loading tickets; they do not create a new forced-ticket owner.

Completing FULL block chunks is a preparation prerequisite, not evidence that
entity storage or entity ticking is ready. Every original arena chunk must still
pass both `areEntitiesLoaded` and `isPositionEntityTicking` before the existing
48-member cohort and observer are created. The source gap is established; the
original artifact does not prove that a particular missing FULL neighbour caused
its timeout.

## Preserved timing and workload

| Existing bound | Value |
|---|---:|
| Preparation admission | 2,000 GameTest ticks |
| Minimum warmup | 120 ticks |
| Active observation | 1,200 ticks |
| Outer GameTest timeout | 12,000 ticks |

The helper-tick origin and monotonic preparation timestamp remain captured before
`prepare()`. The added synchronous native requests therefore occur inside the
same preparation interval, and the elapsed-millisecond diagnostic includes them.
No timer is moved later. The original reset after population still establishes
the warmup interval. GameTest ticks are not a fixed wall-clock duration; the
existing fixture has no separate wall-clock assertion, and this change adds none.

The actor count, native identities, resources, reconciliation budgets, workload
and cleanup assertions are unchanged. Cleanup still releases only the original
arena tickets that were absent from the pre-fixture forced set. The change does
not manually tick actors, advance a clock, override admission or increase a test
deadline.

`HG_POPULATION_ARENA_PREP` records the beginning and completion of FULL dependency
preparation and the later successful entity-readiness boundary. It includes the
original forced-chunk count, completed/required FULL requests, helper ticks and
elapsed milliseconds. Failure diagnostics retain the original readiness and
pending-chunk details and append the dependency counts. These observations do
not turn an incomplete preparation or failed test into a pass.

## Measure the worker's actual budget

The first focused city run of the preparation correction, source
`aac0864e79c5d49bc718d17eff1b5d825ebd68b0`, reached entity readiness after two
preparation ticks and 571 ms, with all 81 FULL dependencies completed. Its one
native case still failed: the subsequent country assertion observed 24 added
citizens and compared that number with the regional worker's 16-profile budget.
The original process returned 1 and its failed XML remains retained.

That comparison measured the wrong quantity. The regional loop processes up to
16 native identities, including already registered citizens and removed-profile
tombstones. Separately, `SocietyServices.tick()` gives `CivicService.advance()` an
existing eight-profile budget; civic observation may call country reconciliation
for a missing citizen. The fixture's next callback observes the combined global
ledger growth. A total of 24 is consistent with these two paths, but the failed
run did not record enough writer attribution to prove an exact 16-plus-eight
split.

The GameTest-only `NativeCountryWorkObservationMixin` observes the original
regional `tick()` at HEAD and RETURN. It reads the existing pending-list
reference, cursor and next-sweep timestamp without writing them. For an unchanged
queue it measures the cursor difference. For a new queue it verifies that the old
queue was exhausted and its sweep due, then measures the new cursor. Both paths
count work on existing and removed identities as well as newly registered ones.

The observer requires paired boundaries on the owning server thread, the same
native tick and canonical country ledger, valid cursor and sweep transitions,
and one complete scheduled call for each observed tick. Each call and the total
for a native tick must stay within **16 processed identities**. Missing, repeated,
malformed or overflowing observations fail the fixture. Completion also requires
at least the existing 1,200 active ticks of observations and nonzero actual work;
an inactive observer cannot pass.

All observation occurs outside the original one-millisecond processing loop.
The observer does not call a worker, pre-enroll profiles, supply progress, change
native clocks or enlarge a budget. Sixteen remains a cap, not a promised minimum
throughput. Global citizen additions remain a separately named diagnostic; they
are not compared with a new 24-citizen allowance or attributed to one worker.

The fixture retains at most 12,000 immutable method-boundary rows, matching its
existing outer tick bound, and permanently rejects overflow. Cleanup emits the
observation summary and faults as `HG_POPULATION_COUNTRY_WORK`, with original
boundary values in indexed `HG_POPULATION_COUNTRY_WORK_ROWS` groups of at most 64
rows. It does this on native failure too, and removes the active observer. The schema-2
`HG_POPULATION_BENCH` summary distinguishes actual regional processing from global
ledger additions. Existing actor, identity, resource, activity, forced-chunk and
cleanup checks remain in force.

## Execution evidence

This document explains the preparation contract; it is not an execution result.
Exact-source original XML, process outcomes and run records establish whether a
candidate compiled, completed the native cohort and passed its full city profile.
The original city failure remains failed, and no retry or downstream verifier can
replace it. Rendered-client and complete-city acceptance require their own
original results after native admission succeeds.
