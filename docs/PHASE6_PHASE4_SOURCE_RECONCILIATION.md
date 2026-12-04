# Phase 6 reconciliation of current Phase 4 native fixes

The combined Phase 6 tree contained the accepted Phase 4 foundation but was
missing a small dependency group from Phase 4 PR #52. This reconciliation uses
the immutable upstream head
[`49ba6d9b9bf1572615988ecba347857b8190ab91`](https://github.com/anjo7778/Hunters-and-Gates/tree/49ba6d9b9bf1572615988ecba347857b8190ab91),
not a merge of its unrelated branch history. The exact 35 selected files,
upstream Git blob identities, prior combined-source hashes and applied hashes
are recorded in
[`phase6-phase4-source-reconciliation.json`](evidence/phase6-phase4-source-reconciliation.json).

This records the original source reconciliation and its subsequent combined
validation. The Phase 6 v7 and v8 receipts precede these changes. Later v12
landmark/rider cases and the v16 three-case AIR run passed on their recorded
source and compiled snapshots. Complete rendered journey acceptance remains a
separate requirement; none of these native receipts substitutes for it.

## Native changes

### Keep the original landmark job and ticket through construction

The pinned Dungeons handler holds a radius-two chunk ticket, checks only the
inner radius-one region, and releases its ticket before its original builder.
Its 600-tick fallback can also begin construction after a failed readiness
check. Inspection of the actual pinned `LandmarkHandler` bytecode confirmed
these operations and their order.

`NativeLandmarkChunks` and the conditional `NativeLandmarkChunkMixin` apply
only to enabled modern worlds. They observe all 25 chunks in the existing held
region with non-loading `getChunkNow` reads, leave the native job pending until
that region is ready, and release the same ticket in `finally` after the
original native finish operation. The native handler retains construction,
placement, queue and saved-state ownership. Ordinary worlds retain the
original behavior.

The accompanying native regression begins with an unloaded region and the
actual native pending job. Its passive observer requires the native ticket and
complete region to exist inside the original builder, one real construction,
placed blocks, original saved-state completion and subsequent ticket release.
It uses the real modern generation quarantine boundary. Its registered name
is `huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket`.

### Restore only an admitted original MTR passenger's native movement flags

Pinned MTR applies its own passenger movement flags at the start of the server
tick. Vanilla `Player.tick` subsequently resets `noPhysics`. The new
`MtrPlayerTickMixin` observes that exact reset and delegates to `MtrRiderMode`.
The existing exact-version optional MTR plugin still controls loading.

The compatibility hook requires the same live current server player, actual
MTR rider registry entry, existing native rail plan, active materialized player
trip, current native route, canonical vehicle record identity, exact native
siding/vehicle reference and original simulator riding membership. Only then
does it invoke MTR's existing `updatePlayer` operation. It never creates a
ticket, boards or moves a passenger, changes money, or takes over native
dismount/logout cleanup. The registry-only negative fixture exercises denial
when the actual passenger ledger is absent; it is not positive flight proof.

### Keep opposing native AIR departures out of the same service component

`NativeTrainDispatch` now includes the existing AIR service endpoints in its
bounded dispatch topology, and aircraft use the original native departure
operation instead of instant deployment without native position reservations.
Those edges describe the already planned connection; they do not add native
rails, world paths, vehicles or motion.

This change is paired with `RailInfrastructureServer` using the new
surface-only predicate for its one-vehicle surface capacity. Both original
AIR sidings retain their authored max-two pools. Importing only the dispatch
predicate would have silently reduced AIR capacity; that incomplete change
was explicitly rejected during review. Original models, timetables, native
clocks, speed and vehicle movement remain unchanged.

## Bounded AIR observation and its required client dependencies

The exact upstream
[`PHASE4_NATIVE_AIR_WAIT_APPROVAL.md`](PHASE4_NATIVE_AIR_WAIT_APPROVAL.md)
records the native timing evidence and scoped AIR waiting decision. The
reconciliation carries the observation, independent verifier and negative
controls together with the corresponding limits:

| Boundary | Limit or invariant |
| --- | --- |
| AIR boarding native time | One immutable timetable-derived bound, at most 45 minutes |
| AIR boarding wall time | At most 45 minutes from the first boarding poll, including initial observation delay |
| Stopped native clock | Existing 240-second wall guard; a late read cannot revive it |
| Ordinary steps | Existing 240-second limit |
| Complete modern journey | 75 minutes |
| Full journey process / CI job | 78 / 90 minutes |
| Ferry-only and generation-order fixture | Existing 45-minute limit |

The AIR observer freezes the complete original component, departure slots,
full circuits, models, routes and max-two capacities. It independently binds
the actual boarded vehicle to the paid route and destination. The verifier
recomputes the original bound and rejects changed schedules or capacities,
extra/foreign bodies, identity rebinding, missing boarding, accelerated native
time, changed deadlines and stalled clocks. Surface native bounds and the
`NativeTimetableBound` implementation are unchanged. Only TRAIN's reported
enclosing full-journey budget changes to match the 75-minute journey fixture.

The required client helpers are confined to test source sets. They read the
original A320 path and geometry and guide ordinary keys across existing loaded,
supported terrain toward real native doors. Preview reads are not movement
receipts. Native car-pose comparisons use the original renderer on the client
thread; the server uses a lighting-free geometry adapter. Delayed player
positions cannot earn movement checkpoints or replace the last coherent
sample. Existing actual body-distance and speed limits remain requirements.

The two additional AIR native positive fixtures require actual unchanged
two-siding roundtrips and arrival-preview agreement with actual native bogie
positions, respectively. They explicitly check that observation does not
advance native time or mutate vehicle/path/door state. Complete paid passenger
movement, framebuffer captures and save/reopen remain rendered-client gates.

## Reconciliation safeguards

The selected bundle contains 21 new and 14 modified upstream paths, with 1,860
added and 30 removed lines before this explanatory receipt. Source hashes were
checked before applying the entire candidate. The two TOML registrations and
the two `nativeTestSupport` source-set entries were additive unions.

- The current Curios dependency and conditional workshop mixin registration
  are preserved. The upstream main TOML would otherwise remove them.
- The accepted `NativePlatformArrival` terminal observer is preserved. The
  upstream `NativeTransportMtrGameTests` copy would regress that strict BOAT
  arrival fix and was not applied.
- `NativeTimetableBound` is byte-identical to upstream and was not replaced.
- The current Phase 6 gate/cap/equipment mixins, native admission tests, God
  acquisition task/filter/source and Phase 6 workflows were left intact.
- No shared branch history was merged, and no Gradle/native/client process was
  launched by the reconciliation worker.

## Validation at application

The 45 focused Python controls in `test_air_timetable`,
`test_modern_journeys` and `test_modern_ferry` passed first against the isolated
candidate and again against the applied combined source. TOML/JSON parsing,
conditional mixin registration, preservation checks and `git diff --check`
also passed. These are validator and source checks, not live journey results.

## Combined validation and subsequent repairs

The v12 consolidated main, native and client compilation passed, including all
seven `NativePassengerObservationTest` controls. The original v12 native report
contains 56 passes and two failures. The generated landmark case and the rider
registry negative both passed; both AIR positives failed because their fixed
fixture identities collided. That original failed report remains in
[`phase6-exceptional-objectives-v12`](evidence/phase6-exceptional-objectives-v12/receipt.json).

The AIR fixtures now use bounded, independently owned native identities and
await the original simulator's queued cleanup before ending. They retain both
original sidings, authored max-two vehicle pools, public routes and geometry.
The next v14 diagnostic exposed two observation errors: display platform
metadata misses the native final stop, and display next-platform metadata does
not reliably describe the next actual immutable-path dwell. Its three failures
and one negative-control pass are retained in
[`phase6-air-red-gate-v14`](evidence/phase6-air-red-gate-v14/receipt.json).

The corrected roundtrip observer uses the existing strict
`NativePlatformArrival` check. The read-only preview identifies the next
original path dwell and its original depot route metadata, then compares that
forecast with actual native bogie arrival. Before/after serialized vehicle and
path data and the native clock must remain equal across each preview read.
This changes the fixture observer, not the original dispatch, timetable,
capacity, speed or aircraft motion.

The fresh v16 AIR run passed exactly all three required cases with native exit
0. Both original sidings completed two actual A–B–A cycles; both preview
arrivals were validated; the registry-only rider denial passed. The unchanged
64,000-tick observation bound and 65,000-tick GameTest bound remain enforced.
Original XML, log, compilation log and the full source/compiled manifest are
retained in
[`phase6-native-air-v16`](evidence/phase6-native-air-v16/receipt.json).

The packaging inspector now permits the exact conditional Dungeons mixin
configuration introduced by this reconciliation. Inspection of the actual v15
JAR passed at 6,774,201 bytes with SHA-256
`ae4ddb608ac441f210d294c62a799fb6c52e4302263f375a976c17698a29160b`;
the receipt is in
[`phase6-tooling-v16`](evidence/phase6-tooling-v16/receipt.json). This JAR was
not published by these checks.

The original 35-file receipt retains the hashes from application. Later source
repairs are recorded separately, with their own launch manifests; its original
candidate hashes are not rewritten to imply that earlier evidence tested later
files. Rendered paid transport, complete framebuffer evidence, normal saves
and the pending modern fixture reruns remain required. Their distinct hosted
failures and bounded fixture candidates are described in
[`PHASE6_MODERN_FIXTURE_REPAIRS.md`](PHASE6_MODERN_FIXTURE_REPAIRS.md).
