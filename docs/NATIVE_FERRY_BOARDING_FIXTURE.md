# Native ferry boarding fixture

## Original failure and its limits

PR229 head `3821f3d5024a89c1d6d54a1b842e047c8b23c35c` produced original
artifact `15967941203`, executing merge
`5de230a234f0d4bdc638268ad1b3d874cb494578` with the same tree. Its paid
two-gold coastal ticket succeeded. The first boarding step then failed because
the disposable survival passenger drowned. It recorded no completed ferry
journey or reload. The original result, log and two pre-boarding screenshots
remain failed and retained.

The original controller continually aimed at the raw doorway center
`(2950.125, 64.05, -1672.8125)`. At client tick 1000 the passenger was within
0.011 squared metres of that target, without an observed rider. By tick 1037
the position was `(2950.1887172432675, 60.896820670033236,
-1672.6187497478863)`, below the quay after the doors closed. Subsequent samples
showed sinking and the native log recorded drowning.

The quay's seaward collision edge is `z=-1673`. With the original 0.3-metre
player half-width, the center target left only 0.1125 metres of foot overlap;
the observed overshoot left none. The controller had no arrival stop. This
demonstrates an unsafe fixture approach. It does not establish why native
boarding failed before the overshoot: the historical actual rendered pose and
any transient admission rejection were not retained.

## Original observer failure and native rotation math

PR230 head `ac53819d28265d303dc62af092d1023e85f5c081` produced original
artifact `15969468391`, executing merge
`c58996da6ab6b4b83276bb659c2a872f014cbcaa` with the same tree. The ferry
fixture failed during first boarding with `Non-unit rendered axis`. It had
completed 47 checks and purchased the two-gold ticket, but no ferry journey or
reload. This is a defect in the new observer. It does not establish that the
earlier drowning problem was resolved.

The first observer copied the forward transform's basis, required unit and
orthogonal axes within `1e-5`, and used its transpose for the backward map.
Pinned MTR narrows rotation angles to float and delegates to Minecraft's
`Vec3` rotations. Those rotations use `Mth`'s 65,536-entry float sine table.
The table indices do not guarantee either exact unit axes or exact symmetry
between positive and negative angles. The native backward operation is its
own sequence of rotations; it is not safely replaceable by the transpose or
mathematical inverse of the copied forward basis.

For example, a source-formula reconstruction at yaw `-0.7` yields a squared
axis norm of approximately `0.9999055062`, outside the observer's threshold.
That counterexample establishes the invalid assumption, not the exact pose
that failed: the original offending frame was not retained. The earlier nine
policy tests used ideal or cardinal frames and missed this native numerical
behavior. Their passes and the earlier static review remain historical
results, without qualifying the failed rendered execution.

The corrected observer copies the native forward and backward affine maps
separately from the already supplied pose. It samples the backward map around
the original world origin to limit cancellation at large coordinates.
Finite and nondegenerate checks remain required. No normalization, transpose,
mathematical inversion or widened native doorway bounds substitute for the
original operations. This correction remains confined to test observation
and input guidance; original native boarding still determines acceptance.

## Original geometry and ordinary controls

### Native render cadence

PR231 head `ed0abdcbb5dc1a41d9c364e7ba9c0d1eaf63be1f` produced original
artifact `15970858758`, executing merge
`433f024581204f9c67c6d9a41f82ccb96edd98d3` with the same tree. Its first
boarding step reached the unchanged native-schedule deadline. It completed
47 checks and bought the two-gold ticket; it recorded no native mount,
completed ferry journey or reload. The observer recorded no fault or server
rejection. In all 61 retained decisions with an original render call, the
independent backward map agreed with the original unmounted tuple with zero
reported residual. Those observations qualify the sampled tuples only.

The input history identifies a separate cadence defect. Each of 41 approach
decisions was followed by a stop for missing fresh geometry: 38 after one
client tick and three after two. Native renders were three to five client
ticks apart, while the fixture invalidated an observation after one client
tick. This repeatedly stopped an otherwise supported, grounded, crouching
approach. No original decision entered the doorway or recorded a mount.

The fixture now publishes one immutable inventory per original top-level
`RenderVehicles.render(long, Vec3)` call. Its HEAD invalidates the previous
inventory immediately. Existing per-car boarding calls populate only that
pass, and its original RETURN commits the inventory. Both pinned return
sites are required, including the early missing-world/player return. A
completed empty pass, a culled or unmatched vehicle, closed doors and an
incomplete pass cannot preserve a usable old door. Overlap, mismatched epochs
and an exceeded inventory bound are explicit observer faults.

Client ticks may consume the latest completed pass until the next original
render replaces it. Elapsed client ticks do not invent another render or
extend an arbitrary pose-age allowance. The controller also checks the
current native rejection, passenger and spectator state. Native rendering
and client controls run on the same client thread in the pinned event path;
no partial inventory is exposed. This repair requires a new original
rendered execution before actual boarding can be claimed.

### Original alternating-berth failure

PR232 head `f7f4626db584a5c9d13f05f38351b8d090e81373` produced original
artifact `15973906118`, executing merge
`71d7279aa3374ef0dc4eb93dead66fd33cb08bbb` with the same complete tree.
The first boarding step again reached its original native-schedule deadline.
It completed 47 checks and paid two gold, with no authenticated boarding,
completed journey or reopen. The downstream acceptance verifier was skipped.

This original trace establishes a different input-control defect. Four
observed open-door approach episodes alternate between boats
`2678528336466909941` and `7772489551318326391`, at opposite ends of the
same platform. Their supported target X coordinates alternate near 2939.2
and 2950.0. Each episode ends with the controller stopping on door closure
before a recorded native containment or mount. The next boat redirects the
passenger towards the other end, abandoning the preceding approach.
The sampled approach-to-stop intervals are not measurements of the entire
native dwell; the original source still specifies a ten-second dwell.

All 264 retained decision rows show health 20 and grounded posture. The 56
sampled original native calls have checked local tuples with zero reported
residual. The last completed result reports no observer fault, mount or server
rejection. That report precedes approximately ten seconds of later retained
log samples, so its counters are not asserted as post-timeout totals. These
observations establish the alternating approach, not successful boarding or
a native admission defect.

Both boats legitimately serve the booked origin, destination and route.
`MtrTicketGuard` binds an ordinary public ticket to a vehicle when the native
request materializes the trip. The exact-vehicle restriction applies after
that binding; the first rendered boat is not a reservation. The generated
16-metre platform already accommodates the native five-metre ferry at either
end. No dock widening or timetable change follows from this failure.

The pinned MTR renderer obtains smoothed car positions. Its smoothing getter
mutates persistent smoothing state, including when called with zero elapsed
time. The fixture therefore observes the renderer's existing call instead of
requesting a second smoothed pose.

A required test-only wrapper observes the single `VehicleRidingMovement.startRiding`
instruction in the pinned `RenderVehicles.lambda$render$11`. It captures the
original player's world point before the call, then calls the original
operation exactly once with unchanged arguments. It copies the original local
player tuple, allowed door boxes, actual car pose and native rider state.
The second `PositionAndRotation` argument is the actual car pose;
the first is a different riding reference pose. A separate return observation
copies original server rejection reasons without changing their result.

For an originally unmounted, non-passenger, non-spectator call, the copied
backward map must agree with the original local tuple. Review of the pinned
caller and its intervening helpers establishes that they do not move that
player between the original world-position read and the wrapped call.
Already mounted calls use native riding offsets and are excluded from this
comparison. A bounded double-roundoff allowance applies only to observer
agreement; the original doorway containment and support checks are unchanged.
Failures retain numeric pose, original coordinates and available affine-map
coefficients and residuals for diagnosis.

The observers are enabled only by the existing modern ferry fixture selector
with its required providers present. They retain at most eight car snapshots
from one completed native render pass and sixteen recent diagnostic rows.
Snapshots must belong to the same level, player and itinerary. Missing or
unusable geometry cannot grant a ride. Observation faults are
retained as bounded reasons and fail the fixture at its normal poll.

The input controller reads collision shapes from already loaded native platform
blocks. It selects a point 0.05 metres inside the supported doorway edge and
requires at least 0.20 metres of overlap along both horizontal axes of one
actual support shape. In the original recorded geometry the selected point is
`(2950.125, 64, -1672.95)`, with 0.25 metres of support. Actual collision-top
height must satisfy the original native doorway's inclusive bounds and its
0.75-metre vertical allowance.

The controller requests the ordinary crouch key and waits for the actual
crouching posture before requesting forward input. Vanilla crouching supplies
its own edge protection. The first usable open-door observation selects one
fixed pier staging point only after the current approach is safe. The retained
record contains world feet and source vehicle/car/render-pass identifiers as
provenance. It contains no old doorway or affine frame and imposes no native
vehicle reservation. A later door must include that same point in its fresh
native bounds; the far opposite berth cannot redirect the approach.

Ordinary input may continue towards the pier point while doors are closed,
the boat is omitted, or the current render pass is unfinished. Every input
poll rechecks already-loaded native platform support and full standing-body
clearance across the straight segment. Coverage of the support intervals must
be continuous, with the same minimum 0.20-metre overlap; checking only the two
ends would miss an interior gap. Swept standing-body intersections reject
thin or overhead obstacles, and fluid occupying that body space is rejected.
The approach stays on the current level support plane within 0.65 metres of
the original boarding-platform height. It cannot add stairs, jumps or a lower
route around an obstruction.

The shape query is bounded to the existing 64-metre approach reach, 4,096
already-loaded block positions and at most 128 support and 128 obstruction
shapes. Missing chunks, an exceeded bound, changed height, missing support or
blocked standing clearance stop forward input. No chunks are loaded by this
check. Support and clearance are recomputed; a formerly safe saved point is
not authority to cross changed or unloaded terrain.

At the pier point, a 0.10-metre navigation brake stops closed-window approach.
That tolerance is not a native doorway expansion. If a fresh matching door
opens while the actual feet remain just outside its thin box, safe ordinary
input resumes until the exact original containment predicate is satisfied.
Only then does the controller stop for the original native mount operation.
An airborne or unsupported passenger cannot keep approaching. Staging belongs
to one leg, level and player; acknowledgement, normal cleanup, failure cleanup
or a changed level/player clears it, and the return leg starts independently.

When native client boarding occurs, the controller immediately releases forward,
jump and crouch keys, before waiting for the original server acknowledgement.
This avoids holding MTR's normal shift-to-dismount control while the server
read is pending. Release also applies to an unexpected actual rider, which
remains unqualified. A different boat can be recorded as the leg's actual
vehicle only when a completed original matching-itinerary boarding call
reports that same native rider and the current client still identifies it.
This is observation of an original operation, not adoption from an arbitrary
riding ID. The unchanged server check must still authenticate the materialized
paid ticket and exact native vehicle before boarding completes.
Actual native boarding, paid admission, movement, alighting,
the return trip, clock-pause observation and saved-world reopen remain required.
All existing native deadlines and fixture/process limits remain unchanged.

This code changes test guidance and observation. It does not assign player or
vehicle position or velocity, modify a dock, issue a synthetic riding packet,
call a replacement mount method, or alter native survival, clocks or physics.

## Validation contract

CPU regression cases exercise the policy used by the controller:
the original doorway and unsupported overshoot; four quay orientations and
both sides; missing or vertically unsuitable support; native boundary
inclusivity; a shifted actual render frame; real crouch before forward and
arrival stopping; superseded, future, missing, foreign or closed passes; immediate
key release on a real rider signal; and unsupported or airborne footing.

Five render-inventory regressions cover sparse client ticks, replacement of
omitted cars and empty passes, closed-door replacement, unfinished or
mismatched passes, immutable snapshots and overflow without publishing a
usable partial inventory. These cases do not advance any native clock.

Eight staging regressions retain all nineteen preceding policy cases. They
cover the original alternating berths without replacing the fixed point;
capture only from a complete open supported observation; a different boat at
the same berth without turning provenance into a reservation; current
posture, safe geometry and actual-rider input release; the 0.075-metre landward
case where the pier brake lies outside the thin native doorway; continuous
support gaps despite safe endpoints; swept thin and overhead obstructions;
and the original landward geometry, unchanged level plane and finite shape
bounds. Missing or stale native geometry can guide navigation to an already
validated pier point, but cannot produce `INSIDE_NATIVE_DOOR` or grant a ride.

Native-math regressions use the actual mapped Minecraft `Vec3`/`Mth` operations
with MTR's pinned order and float angle conversion: forward roll, pitch, yaw
and translation; backward negative translation, yaw, pitch and roll. Signed
noncardinal and mixed rotations are checked at translated origins and points
other than the samples. They cover the rejected `-0.7` counterexample,
independent backward results, support and exact native containment, rejection
of the former transpose and inconsistent tuples, and nonfinite or degenerate
samples. The original orientation cases also use this native numeric path.

These cases exercise input and geometry decisions, not Minecraft movement or
native boarding itself. They do not instantiate MTR's client-lighting pose or
replace the live original-tuple comparison and rendered acceptance gate.

Each combined-source build must retain its exact frozen source, original unit
XML, relevant compiled class families and processed test mixin registration.
The original rendered ferry execution must separately establish actual native
mounting and both completed paid journeys, with its original screenshots,
normal shutdown and same-world reload. Compilation and static callsite review
alone cannot qualify those outcomes.

Original source analysis, class hashes, callsite bytecode, failure evidence and
execution records are retained under
`native-weapon-contract-validation/signal-ferry-preparation/` and
`native-weapon-contract-validation/ferry-transform-preparation/`, with original
CI results under `hosted-pr229/`, `hosted-pr230/`, `hosted-pr231/` and
`hosted-pr232/`. The
render-pass callsite and cadence records are in
`hosted-pr231/ferry-failure-15970858758/independent-boarding-review/`.
The original alternating-berth audit is in
`hosted-pr232/ferry-failure-15973906118/independent-review/`, and the scoped
staging source review is in `boarding-attribution-preparation/`.
Later results do not reclassify the original drowning, observer or deadline
failures.
