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

## Complete-suite ferry timetable follow-up

The first complete candidate CI exposed a separate fixture deadline error: both
original ferries departed, but the second could not finish its native circuit
within the former 6,400-tick test limit. A diagnostic rerun retained that limit
and recorded the first departure at tick 1,688, its return at 3,358, and the second
departure at 5,688. The second vessel's native circuit takes 149,218 ms. At the
old deadline it had been travelling only 35,600 ms and had physically moved
194.22 blocks. The shared track remained free of opposing traffic.

The ferry fixture now reads the two actual generated native timetables. Its
completion budget sums each vessel's maximum cyclic departure gap and native
circuit duration, with 10 seconds of stopping grace per vessel. The observed
gaps are 100,000 and 150,000 ms and the circuits are 84,436 and 149,218 ms, giving
a 503,654 ms budget. A fixed 12,000-tick outer ceiling remains; initialization is
separately limited to 1,000 ticks and a generated schedule above 540,000 ms is
rejected. Each departed vessel also has its own native circuit plus grace
deadline, so the combined allowance cannot conceal a stopped vessel.

The exact corrected source passed the six-case focused run with main, native
test and client compilation. The original second vessel physically returned to
its own siding at tick 8,658. Both identity, occupancy and real return assertions
remain in force. No production timetable, physics, clock, or rendered watchdog
changed. [The follow-up evidence](evidence/phase4-native-ferry-timetable.json)
preserves the original failed CI, the unchanged-deadline diagnostic, the passing
source hash and the captured native event timings. Those figures describe the
earlier fixture version; the shared calculator below also accounts for native
50 ms quantization. Final complete-source and rendered acceptance remain separate gates.

## Rendered ferry waiting uses the actual native clock

The `d893876` coastal push reached a genuine outbound arrival, then exhausted
240 seconds of wall time waiting for the return boat. Its same-tree PR run
completed both paid journeys and the actual world reopen, but return boarding
took 238.400 seconds of wall time. That successful run recorded the return
ticket at server tick 1,700 and its first authenticated onboard sample at tick
5,009. The failed run stopped with only 3,790 total server ticks. These observations
show why client-extrapolated ticks and a fixed boarding wall deadline cannot
represent this finite native timetable reliably. They do not establish a new
coastal timetable value; that must be read from each actual running world.

Only the rendered **ferry boarding wait** now reads a frozen schedule from the
authoritative server. It uses the existing generated physical component and
requires every member's original automatic BOAT siding, one valid original
vehicle, a complete native path, finite repeating slots, and at least one
route that serves the exact adjacent origin and destination platforms. It
retains all native slot values and revalidates component membership, native
identity, route order, path length and timetable on every observation. A
missing or changed member fails the wait; it never reduces the frozen budget.

For each eligible siding, the allowance is its maximum cyclic departure gap
plus full native circuit, 10 seconds of stopping grace and one 50 ms native
quantum. The calculator sums one complete fair siding rotation. If a boat is
already on route, it also allows that boat's full remaining-circuit upper
bound before the rotation: the boat may already have passed the requested
platform. The final sum is rounded up to a 50 ms boundary and frozen at entry.
More than one active boat, invalid or overflowing slots, an absent itinerary,
or a bound above the unchanged 45-minute Java fixture ceiling is rejected.

The observer submits at most one read-only server request at a time, at most
once per two seconds. It never claims dispatch admission, changes native time,
loads a corridor, buys a ticket or moves a passenger. A real native clock
advance can refresh the original **240-second no-progress guard** only for
the same current step and before the previous guard expires. Equal or late
observations cannot revive a stalled wait. The original 35-minute coastal
process wrapper, 45-minute Java limit and 45-minute workflow job limit remain.
Train, metro, aircraft and ordinary fixture waits keep their prior behavior.

Every original native door, platform, fare, movement, alighting and reopen
assertion remains. The receipt includes the entry timetable, computed bound,
each observed native/server clock pair, the final re-read timetable and the
first server-confirmed native riding identity. The original client riding
acknowledgement is still required. An independent Python check recomputes the
bound from the retained native slots rather than trusting the declared limit.

The shared calculator's three unit cases passed as part of the 367-test Java
suite, along with the five separate-process watchdog checks in focused run 22.
Native holder isolation linked all 85 holders.
The real two-depot test used the same calculator, verified the concrete finite
siding prerequisites, and retained both original boats through complete native
circuits. Its budget was 503,800 ms; departures occurred at ticks 1,951 and
5,951, and the original boats returned at ticks 3,621 and 8,917. The final
client-only cleanup stops scheduling reads after native boarding is confirmed;
its separate compilation is recorded with the evidence. These are focused
checks, **not a completed rendered replay of the new wait policy**.
[The focused evidence record](evidence/phase4-native-ferry-wait-focused-22.json)
retains exact source and compiled archive hashes, original native XML/logs,
and the final client-only compilation's distinct source hash.
