# Native terminal alighting follow-up

The preserved coastal diagnostic [46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087)
completed successfully on source `526235f76c6156cf0803050df36533cb706222e6`.
Independent validation of original artifact `15628351562` accepted **179 checks,
nine original PNGs, both paid journeys, the 24,001 ms server pause, and actual
save/reopen**. All original images were decoded, hash checked and visually
inspected. The disposable observer guard canceled no mob attacks, was removed
before the checkpoint, and the original survival state survived reopen.

This run precedes the final road corner source. Its pass does not establish
combined-source acceptance. Its detailed native observations also expose a
terminal-alighting defect that the earlier report could not identify.

## Original observed defect

The return customer boarded original island-depot vessel
`2935842444020796195`. At server tick **6,490**, the boat was physically stopped
at the island terminal with doors open (`door_multiplier=1`), zero native speed,
and native `railProgress`/`stopping_point` both **312.53095851521545**. The booked
destination was native platform `5211660245127593922`. Its actual facility was
ready, exit was clear, passenger was alive and still riding the correct boat,
and squared distance to the exit was only **32.77793031460179**.

At that same stop, native display metadata reported `current_platform=0`,
`next_platform=0`, `current_route=0`, `next_route=0` and `stop_index=3`.
`MtrJourneyServer` required the nonzero destination ID in `getThisPlatformId()`
and therefore did not recognize this real final stop.

The vessel returned to its siding with the ticket still `TRAVELLING` and the
passenger still aboard. Eighteen retained samples from ticks **6,691–10,110**
show the original vessel off route with doors closed. Only its next departure
returned to the island platform with normal metadata. The customer finally
alighted at tick **10,331**. This is an observed 3,419-tick stationary interval,
not an inferred train or client-clock failure. The return journey used 4,398
ticks from authenticated boarding to arrival; outbound used 472.

The older failed push also selected the island depot, but lacked these live
predicates. Its precise cause remains unproven; this diagnostic establishes a
concrete path to the same unchanged movement watchdog without requiring a
boarding-selection, timetable or timeout change.

## Evidence and correction boundary

[The receipt](evidence/phase4-coastal-diagnostic-526235f.json) records the exact
source/tree, unchanged job, original archive digest, authenticated decoded log,
strict validation, terminal-stop sample and actual reopen. The complete
[original ZIP](evidence/phase4-coastal-diagnostic-526235f.zip) retains all nine
unaltered PNGs, report and diagnostics. The earlier pending snapshot remains
historical evidence.

## Native cause: valid final stop, exhausted display metadata

The pinned MTR dependency is `MTR-neoforge-4.1.0-beta.2+1.21.1.jar`, SHA-256
`ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa`.
Inspection of its actual `Depot`, `Siding`, `Vehicle`, `VehicleExtraData` and
`PathData` bytecode established the following ownership boundary:

1. The public ferry service registers the ordinary finite island–port–island
   route. The island depot is already at the service origin. Its native route
   cache therefore contains three platforms; this is valid adapter input.
2. `Depot.tick` passes that platform count to `Siding.generateRoute`, which tags
   the outgoing final-platform-to-siding path with stop index **3**.
3. At the exact final platform boundary, `Vehicle.simulateStopped` opens doors
   using the completed preceding path section's positive dwell. At that same
   position, the current native path is the outgoing section.
4. `VehicleExtraData.setRoutePlatformInfo` asks
   `Depot.getVehiclePlatformRouteInfo(3)` for display metadata. In this finite
   route, previous platform is the island; current and next platforms and
   routes are absent. The real final dwell and zero display IDs coexist.

The port depot has native connector services before and after the public
service. Its passenger stops can be intermediate stops with populated display
IDs. Selecting only that boat would conceal the valid island-depot defect.
No route, connector, platform order, departure, clock or native physics change
is warranted.

## Bounded production correction

`NativePlatformArrival.matches` is shared by the existing paid player and NPC
arrival owners. A normal populated destination ID remains accepted while the
native vehicle is stopped, on route and opening its doors. Its fallback is
limited to the actual finite terminal boundary:

- Current and next platform **and route** display IDs are all zero, while the
  previous platform ID equals the requested booked destination.
- The finite native stopping point lies exactly at the completed path's end
  and outgoing path's start. The completed path has a positive platform dwell,
  the exact destination saved-rail ID, and both actual platform endpoints.
- The outgoing stop index is exactly one after the completed stop and agrees
  with the live native display cursor. Motion, closed doors and off-route
  siding state reject arrival.

The helper only reads existing native state. It does not ask a rail cache or
Minecraft to load anything. `MtrJourneyServer` retains the exact paid trip and
native rider identity, destination proximity, actual facility readiness and
`MtrTicketGuard.exit` collision checks. `MtrNpcPassengers` retains its existing
trip/fleet/rider binding, destination readiness, safe-exit and body ownership.
The boarding gate is unchanged. Private charters use the player arrival owner;
freight remains excluded from these passenger owners and retains its separate
trip/sender/cargo escrow contract.

## Native negative and positive proof

The [regression receipt](evidence/phase4-native-terminal-regression.json)
retains exact source/tree identities, complete native observations, log hashes,
JUnit XML and all attempted invocations. The fixture uses real MTR registration
and generation of isolated straight remote rails, one finite automatic native
vehicle per depot, and the same A–B–A route. After generation, it never changes
the original clock, doors, position, route, departure or fleet.

| Check | Baseline `c2a1d8060eb252fa68cc9cacb4834e26b0ca6b9b` | Correction `e3c8141ce38fdc7561219a064f5835ed675c402a` |
| --- | --- | --- |
| Native TRAIN first final stop | Rejected at tick 1,721 | Recognized at tick 1,714; same vehicle reaches siding at 2,023 |
| Native BOAT first final stop | Rejected at tick 2,633 | Recognized at tick 2,626; same vehicle reaches siding at 2,944 |
| Required native tests | 2 exact expected failures | 2 passes, zero failures |
| Normal initial/intermediate stops | Accepted before final failure | Accepted |
| Wrong platform, actual motion, depot return | Wrong platform and motion rejected before final failure | All rejected, no remote chunk loaded |

The baseline extracts the unchanged production predicate into the shared helper
and fails exactly on the first real open-door final dwell. Both native paths
show completed destination stop index **2**, ending at distance **512.0**, and
the outgoing section starting at **512.0** with index **3**. The correction
recognizes that same native boundary before the original vehicle's first depot
return; it cannot pass by waiting for a later departure.

Each corrected circuit also runs **15 detached inconsistent-state rejection
controls**. The unmodified detached copy must first be accepted. Changes to
doors, motion, on-route state, current/next/previous metadata, completed native
platform, dwell, endpoint, exact boundary, or stop cursor must then reject
arrival. The only reflective test write restores the native transient cursor
on detached deserialized copies; it never writes to the actual simulation.

The initial class-name diagnostic filter selected zero tests because this
fixture disables class-name prefixes. A subsequent corrected invocation reused
the negative run's disposable world, and both original-identity assertions
failed during re-registration before reaching the terminal checks. Both logs
are preserved and excluded from positive claims. The final successful run uses
the same corrective commit and a fresh disposable GameTest directory, matching
CI's initial condition. No assertion, timeout or native setting was weakened.

The existing
`civilianWalksBoardsActualTrainRejoinsSavedNativeRideAndLeavesAtItsRealPlatform`
GameTest also passes unchanged on corrective source `e3c8141`: **one native test,
zero failures**. It exercises the second arrival caller with an actual paid NPC
journey, native boarding, saved ride restoration and real destination exit.
Its original XML and complete log are linked by the same regression receipt.

These synthetic native controls establish the exact terminal predicate and
full native cycle. They do not replace paid rendered player journeys, generated
coastal geometry, pause/save/reopen evidence, or final combined-source CI.
