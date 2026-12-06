# Native signal fixture preparation

## Original failed outcomes

PR229 head `3821f3d5024a89c1d6d54a1b842e047c8b23c35c`, tree
`7a17f8aee9f3047665bce7aa8838755b01b0e447`, produced two original failures of
`coldFullSignalHeadsStayGeneratedUntilNativeEntityTickingThenCycleNormally`:

| Original hosted artifact | Native profile | Original result |
|---|---|---|
| `15967851651` | Main, without city or transport | 1,073 cases, one failure; signal case 3.441 seconds |
| `15968016225` | City, without transport | 1,114 cases, one failure; signal case 2.113 seconds |

Both failed at the original assertion that native signal entity-chunk readiness
must complete after the ordinary forced ticket. The repaired cohort case passed
in those same invocations, in 19.509 and 11.817 seconds respectively. This signal
change does not modify that cohort work. The original artifacts and failure
messages remain failed and retained.

The signal fixture and `RoadFurnitureServer` are byte-identical between PR227
head `ddaf8abebad301045e324ef49a5935dc5e250cb7` and PR229 head `3821f3d5`.
The XML location prefix is the GameTest anchor; the signal itself comes from the
existing remote fixture at origin `(1_501_280, 1_500_000)`.

## Source-backed preparation gap

The original fixture holds a radius-zero native FULL ticket and explicitly loads
the center chunk. It proves for 601 ordinary fixture ticks that the same physical
heads remain constructed red/black while the chunk is not entity-ticking. Only
then does it force the center chunk and poll native entity readiness.

The pinned Minecraft/NeoForge source uses
`ChunkMap.prepareEntityTickingChunk` to request a radius-two range of
`ChunkStatus.FULL` prerequisites. This is a 5-by-5 neighborhood for one center.
The original fixture did not explicitly complete that neighborhood after the
forced-phase transition. The existing Tournament fixture already completes
the same finite prerequisite union through ordinary
`level.getChunk(x, z, ChunkStatus.FULL, true)` calls, then checks actual native
entity readiness.

The failure XML does not identify which chunk-holder future or entity-storage
task remained pending, and the attempted original main-job log retrieval was
unavailable. Missing explicit prerequisite completion is a source-proven gap;
its contribution to the particular historical stalls remains an inference.
The signal controller itself correctly requires both `areEntitiesLoaded` and
`isPositionEntityTicking` before changing a head. These failures occurred before
the fixture's live signal-cycle assertions and do not establish a controller bug.

## Bounded correction

After the unchanged cold-cycle proof and original center force, the fixture
makes exactly **25 ordinary FULL requests**, with offsets `-2..2` on both chunk
axes. It still forces only the original center. It retains the FULL-only ticket
through both phases and leaves all existing cleanup and active-controller
restoration unchanged. Ordinary native requests may use their normal temporary
loading tickets; no additional explicit forced chunk or custom ticket is added.

The two native readiness predicates, **4,000 readiness callbacks**, **6,000 outer
GameTest ticks**, original signal tick calls and live-cycle assertions remain
unchanged. Both the cold and live observations still exceed the original
600-tick signal cycle. No world clock, entity tick, native scheduling rule,
readiness return or production signal behavior is overridden. Synchronous
FULL preparation occurs at the existing transition; it is not a new wall-time
acceptance bound or an extension of the callback budget.

Three bounded `HG_NATIVE_SIGNAL_PREPARATION` records describe the transition:
`begin`, `full_complete`, and, if reached, `entity_ready`. They contain the
actual native game tick, helper tick, fixture tick, readiness-wait count, center
chunk, number of returned FULL requests out of 25, forced state and both native
readiness predicates. The original timeout message retains its wording and
adds the same compact state. These observations supplement the original
assertions; a completed FULL-request count alone cannot qualify entity readiness
or a successful signal cycle.

## Evidence and validation status

The source analysis and hashes are retained externally in
`native-weapon-contract-validation/signal-ferry-preparation/`. Relevant source
owners are `RoadFurnitureGameTests`, `RoadFurnitureServer`, the existing
`NativeSocietyTournamentGameTests.completeNativeChunkDependencies`, and the
pinned native `ChunkMap`, `ServerChunkCache`, `DistanceManager` and `ServerLevel`.

Each new original execution must bind the frozen fixture source and compiled
holder before launch, retain its native XML and phase records, and record its
process result and shutdown. Validation outcomes are recorded alongside those
original artifacts. This source change alone does not establish acceptance or
reclassify either previous failure.
