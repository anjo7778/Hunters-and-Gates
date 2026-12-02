# Generated single-track train and ferry dispatch

The generated railway and ferry routes have bidirectional tracks and terminal
reversals, without passing loops. Their public vehicles therefore share one
departure slot per connected physical track component. Separate components
operate concurrently. Depots on a shared component take turns after the active
vehicle actually returns to its siding.
This limits throughput to one complete native circuit at a time on that component;
adding passing tracks would require a different generation and dispatch policy.

The need is demonstrated by the full native regression: two automatically deployed
trains stopped 4.37 blocks apart on the same rail, facing opposite directions. The
civilian was still alive, aboard the correct native train, with its paid ticket and
checkpoint binding intact. Native collision checks correctly prevented movement.
MTR's instant-deploy operation had seeded the conflicting trains by simulating
sidings with its vehicle-position collision map absent.

The same native collision mechanism applies to BOAT: the pinned engine gives both
TRAIN and BOAT non-continuous movement and eight blocks of stopping space, and the
generated waterway supplies one bidirectional curve per accepted connection. The
same guard therefore covers both modes before a ferry can encounter this conflict.

Automatic generated TRAIN and BOAT depots now spawn their finite vehicle through
ordinary native ticks and retain one native vehicle per siding. They do not call instant
deployment. An exact-version optional mixin admits the native `Vehicle.startUp`
call only when its actual track component has no vehicle on route. It leaves the
native departure time, route, vehicle identity, fuel/motion calculations, doors,
stops, rider records and collision checks in the engine. A denied departure waits
for another real native timetable opportunity; it does not move the train or mark
a ticket complete. Existing unrelated native depots and AIRPLANE depots keep
their normal behavior.

Component connectivity comes from both endpoints of each immutable generated TRAIN
or BOAT rail, including shared physical junctions and depot rails. Building the component
map is bounded by the existing 131,072-section plan limit and happens once per active
plan. Native occupancy is read once per attempted component and native simulation
quantum, with a 4,096-train observation bound. A same-quantum admission reservation
prevents two callers from acting on the same idle snapshot. Fairness advances only
after the original native startup reports that its vehicle is on route. On a
component with no successful departure yet, the first actual eligible native
startup claims the empty track. This avoids holding an empty component for a
lower-ID depot's later timetable slot: the native diagnostic observed available
slots 30.8 seconds and 147.5 seconds away, respectively. After the first successful
start, depots strictly rotate in siding-ID order. A failed startup does not advance
that rotation. Runtime
fairness state is transient; reopening observes the saved fleet before admitting
another departure, preserving every existing native vehicle and passenger binding.

The dispatch policy participates in the rail-plan fingerprint. A saved operational
network from a different policy is rejected and preserved rather than silently
redeployed or rewritten.

The native NPC regression now connects two actual generated depots to one line. It
requires a real walking/boarding civilian, native movement, exact paid-ticket and
body checkpoint restoration, actual destination doors, the original train's full
return to its original siding, and a subsequent native departure from the other
depot. Every observed tick enforces at most one train on the component. Pure tests
also cover branches, independent concurrent components, stale same-quantum
observations, unsuccessful startup and depot fairness. A separate native ferry
regression requires both real finite vessels at two production-configured depots
to complete their native circuits and return to their original sidings, with no
opposing departures or remote Minecraft chunk loading. This simulator regression
does not replace the natural-water and physical-quay rendered gate.

The component scope is deliberately broader than a single booked connection. A
large connected capital network can operate only one train at a time, while a
disconnected ferry network operates independently. The configured headway remains
an opportunity to request departure, not a promised arrival interval: actual wait
includes another depot's full circuit and the next native timetable opportunity.
Journey acceptance must allow that wait and the complete trip; faster throughput
requires constructed passing sections and a separate occupancy policy, not more
vehicles on the same single track.


## Focused verification

The final initial-departure change passed all 285 unit tests and the five-case
focused native run, including the full civilian train sequence and both ferry
circuits. The three other cases in that run test native terrain bounds. These
are focused checks; complete final-source and rendered acceptance remain separate.

The same finite native circuits measured 81,250 ms and 133,897 ms. Before the
initial-slot improvement, the full train sequence finished at tick 7,290; after
it, the original train returned at tick 2,255 and the second depot departed at
tick 2,958. Native timetables, fares and physical movement were unchanged. The
12,000-tick integration ceiling retains every checkpoint, arrival and full-return
assertion while allowing genuine finite timetable waits.

The shared aircraft fixture independently waits for native entity-chunk readiness.
Its helicopter flight waits for continuing grounded native ticks: the diagnostic
recorded real movement on first contact despite zero velocity, followed by an
actually settled aircraft six native ticks later. Normal storage then preserved
the exact native fuel, luggage, UUID and registration through recollection.

[The evidence record](evidence/phase4-native-dispatch.json) includes source-input
hashes and the original source, compiled-output, XML and log archive hashes. It
retains the earlier failed short timetable deadline as well as the successful
reruns. These runs used captured working-tree snapshots, not clean-commit CI.
