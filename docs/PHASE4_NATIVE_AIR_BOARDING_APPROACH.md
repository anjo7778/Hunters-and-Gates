# Native AIR boarding approach correction

The failed local f787f2c AIR replay bought its original ticket and observed an
actual aircraft open at the booked origin. The input driver then walked directly
off the first jetbridge toward the other existing stairway, falling three blocks.
The native clock and aircraft were progressing; extending the wait was not a fix.

The revised test driver forecasts only the next usable passenger departure from
the original native immutable path. It samples the pinned native car/bogie
geometry without advancing or mutating the aircraft. It then follows a bounded,
loaded-only supported route through the already generated stairs with ordinary
forward/jump input. Forecasts grant no boarding or journey receipt. Actual open
doors, native platform/route/ticket/vehicle checks, native riding, paid travel,
arrival and same-world reopen remain required. Production geometry, service
capacity, native movement, timetable, dwell and clocks are unchanged.

Native support code belongs only to GameTest and client-test source sets. The
native model/access case checks both generated runway layouts and both stopping
directions. The forecast case observes the real original aircraft from each
source siding, requires less than 0.25 metres of bogie-position error at actual
arrival, and rejects vehicle/extra-data/clock mutations or remote chunk loads.
Both cases pass with Hunter Society absent; the individual full-profile cases
also pass. Earlier terminal-return and incorrect-stop forecast failures are
retained separately and are not accepted evidence.

The actual corrected client replay is still required. Native geometry proof
alone does not establish boarding or complete Phase 4. The ordinary 240-second
boarding limit, 45-minute AIR diagnostic and approved 75-minute complete journey
are unchanged. No final-source release, publication or activation is claimed.

## Delayed passenger observation discovered in the next actual replay

The c656852 replay paid, boarded and passed the 256-metre checkpoint, then failed
at the 512-metre stage. Original server records show a delayed player position
about 44 metres behind the vehicle at tick 3370; the catch-up was 51.0546 metres
at tick 3371 (the unchanged one-tick limit is 20). The original vehicle/rider
identity was retained and the final player/head separation was 5.162 metres.
This failed result is preserved, including normal world shutdown and raw logs.

The next test-only observer requires the actual server player to match the
original native non-gangway rider/car transform within eight metres before the
sample can update its previous position/time or count towards a checkpoint.
A delayed sample cannot acquire progress. The last coherent time remains the
reference; an actually coherent one-tick teleport still fails the original
8 + 12 * elapsedTicks bound. The original 62-metre head guard is also unchanged.
There is no fixture movement, replacement passenger, native packet fabrication,
clock change or production modification. A permanently incoherent body makes no
progress and remains subject to the original 240-second step deadline.

The recorded delayed/catch-up sequence, genuine one-tick jump and permanently
lagging negatives are covered by JVM regressions. Actual rider-transform
alignment and the complete corrected real flight remain unaccepted until replay.

A source audit caught that the original render constructor also reads client
lighting. The f9d95eb attempt was explicitly interrupted before paid travel and
is not acceptance. The server observer now uses only the pinned native vector
and car/bogie geometry in NativeAirCarPose, with no renderer/client/world access.
A client-thread startup comparison covers 54 yaw/pitch/roll/direction cases and
three local rider points against the actual original render constructor. Actual
flight checkpoints also compare current car transforms on that client thread.
Neither comparison can grant movement progress or replace the real flight.

The 8736588 replay passed the 54 startup comparisons with zero error, boarded,
and matched the actual renderer at the 256-metre checkpoint. It then failed the
original 62-metre head guard: an old server movement packet lagged by 79.425m,
while the client remained at the actual native aircraft. This result is retained
as failed. The coherent-view gate now precedes both continuity guards; delayed
positions cannot update history or earn any progress. Raw head-distance maxima
remain reported. The unchanged 62m and 8 + 12 * elapsedTicks checks apply to all
accepted samples; a coherent out-of-body record and a genuine one-tick teleport
remain required failures. Permanent lag still hits the unchanged step deadline.
There is no production movement/synchronization change or acceptance claim.

Only one coherent position may advance a completed native game tick. Repeated
asynchronous polls of that same tick retain the previous accepted position/time;
a real next-tick jump is still checked against the unchanged original bound.

Client pose comparisons apply while the leg is travelling. If the existing
server observer has already confirmed native arrival, later distance checkpoints
retain their existing completed behavior and do not wait for a disembarked player
to resume riding. The original actual alighting and reload checks still follow.


## Native passenger mode ordering

The f182aa9 real flight passed the earlier 512m point and reached cruise height
and over 3.2km before its original 240-second watchdog failed. The server stack
was handling a native passenger movement packet through vanilla Entity.move's
collision chunk loading. MTR 4.1.0-beta.2 applies its own passenger mode during
ServerTick.Pre; vanilla Player.tick then resets noPhysics to isSpectator.

An exact-version optional compatibility hook now reapplies the original native
MTR updatePlayer operation immediately after that vanilla reset. It requires the
current live ServerPlayer, MTR's existing rider registry, a materialized canonical
player passenger trip, the same dimension-specific fleet record, the original
siding's actual vehicle and actual simulator rider membership. It creates no
passenger, ledger, mover, chunk request, clock, flag-cleanup registry or fare.
Original native dismount/logout remain the lifecycle owner.

A real native regression purchases the ticket with native gold, boards through
the original authenticated MTR packet and survives eight ordinary player body
ticks before original native dismount restores normal collision and gravity.
Removing only the new hook makes the identical test fail exactly at the vanilla
reset; restoring it passes. A separate current-but-unadmitted rider case passes
with Society present and physically absent. These focused cases certify the
ordering boundary only. The full flight, complete journey and final release
gates remain pending; the earlier failed world and watchdog remain preserved.
