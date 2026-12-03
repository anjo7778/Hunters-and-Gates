# Phase 6 reconciliation of current Phase 4 native fixes

The combined Phase 6 tree contained the accepted Phase 4 foundation but was
missing a small dependency group from Phase 4 PR #52. This reconciliation uses
the immutable upstream head
[`49ba6d9b9bf1572615988ecba347857b8190ab91`](https://github.com/anjo7778/Hunters-and-Gates/tree/49ba6d9b9bf1572615988ecba347857b8190ab91),
not a merge of its unrelated branch history. The exact 35 selected files,
upstream Git blob identities, prior combined-source hashes and applied hashes
are recorded in
[`phase6-phase4-source-reconciliation.json`](evidence/phase6-phase4-source-reconciliation.json).

This is a source reconciliation receipt. The Phase 6 v7 and v8 native receipts
precede these changes and do not certify the newly combined native or rendered
transport behavior. The imported upstream component reports describe their
own source snapshots; combined-source compilation, native tests and complete
rendered journey acceptance remain distinct requirements.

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

The new `NativePassengerObservationTest` contains seven JVM controls. Its
execution, Java/client compilation, the native landmark and three AIR cases,
and complete rendered journey remain pending the consolidated root-owned
validation run. Source additions alone do not close Phase 4 or Phase 6 release
acceptance.
