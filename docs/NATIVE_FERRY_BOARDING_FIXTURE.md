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

## Original geometry and ordinary controls

The pinned MTR renderer obtains smoothed car positions. Its smoothing getter
mutates persistent smoothing state, including when called with zero elapsed
time. The fixture therefore observes the renderer's existing call instead of
requesting a second smoothed pose.

A required test-only wrapper observes the single `VehicleRidingMovement.startRiding`
instruction in the pinned `RenderVehicles.lambda$render$11`. It calls the
original operation exactly once, with unchanged arguments. It then copies the
original local player tuple, allowed door boxes, actual car pose and native
rider state. The second `PositionAndRotation` argument is the actual car pose;
the first is a different riding reference pose. A separate return observation
copies original server rejection reasons without changing their result.

The observers are enabled only by the existing modern ferry fixture selector
with its required providers present. They retain at most eight fresh car
snapshots and sixteen recent diagnostic rows. Snapshots must belong to the
same level, player and itinerary and be from the current or previous client
tick. Missing or unusable geometry cannot grant a ride. Observation faults are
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
its own edge protection. Forward input stops as soon as the real foot position
enters the observed native doorway, or the usable boarding window disappears.
An airborne or unsupported passenger cannot continue chasing the door.

When native client boarding occurs, the controller immediately releases forward,
jump and crouch keys, before waiting for the original server acknowledgement.
This avoids holding MTR's normal shift-to-dismount control while the server
read is pending. Actual native boarding, paid admission, movement, alighting,
the return trip, clock-pause observation and saved-world reopen remain required.
All existing native deadlines and fixture/process limits remain unchanged.

This code changes test guidance and observation. It does not assign player or
vehicle position or velocity, modify a dock, issue a synthetic riding packet,
call a replacement mount method, or alter native survival, clocks or physics.
The existing rail and air input paths retain their original behavior.

## Validation contract

Nine CPU-only regression cases exercise the policy used by the controller:
the original doorway and unsupported overshoot; four quay orientations and
both sides; missing or vertically unsuitable support; native boundary
inclusivity; a shifted actual render frame; real crouch before forward and
arrival stopping; stale, future, foreign or closed observations; immediate
key release on a real rider signal; and unsupported or airborne footing.
These cases exercise input and geometry decisions, not Minecraft movement or
native boarding itself.

Each combined-source build must retain its exact frozen source, original unit
XML, relevant compiled class families and processed test mixin registration.
The original rendered ferry execution must separately establish actual native
mounting and both completed paid journeys, with its original screenshots,
normal shutdown and same-world reload. Compilation and static callsite review
alone cannot qualify those outcomes.

Original source analysis, class hashes, callsite bytecode, failure evidence and
execution records are retained under
`native-weapon-contract-validation/signal-ferry-preparation/` and
`native-weapon-contract-validation/hosted-pr229/`. Later results do not
reclassify the original drowning failure.
