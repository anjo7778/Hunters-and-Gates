# Native train doorway guidance correction

This increment starts from unified integration head
`226649b7c32c974fc907a8d2af55724cd9cff8bd`. It changes only the disposable
rendered journey fixture's TRAIN doorway guidance and its diagnostic labels.

## Original observed failure

The prior [complete journey job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47931941637/job/147022635116)
checked out `77ebeba5b90fc0187697308573ea5eedd3e791d0`, the synthetic merge for
head `e0755649b1cef59c35c5ab5963cbc15c585ad6fc`. Its authenticated artifact
`16125286221` is 13,345,169 bytes with SHA-256
`98d644caecf7b34b705a027060397294f3f9fba0ab31e55f8ca4439ad7d17d6e`.
The [three original diagnostic lines](train-render-guidance-original-observations.json)
are extracted unchanged from the authenticated GitHub job log. The ZIP's
dedicated retained native-observations member is empty, and its later diagnostic
tail does not retain this earlier stop; the original job log is the source of
these three observations.

During the return train's first observed open-door opportunity, sample 255
at client tick 39,255 recorded:

| Observation | Original value |
| --- | --- |
| Selected native train | `7561793198618657476` |
| Raw guidance target | `[422.125, 85.05, -129.0]` |
| Actual rendered doorway target | `[422.125, 85.05, -128.07314351604145]` |
| Raw/render target separation | 0.92685648395855 m |
| Player distance squared from raw target | 0.003802662173504854 |
| Player Z in the actual native render frame | 0.951741560212014 |
| Original doorway Z bounds | -0.875 to 0.875 |
| Original rendered box contains the player | false |
| Native passenger link | absent |

The real render sample was one native tick old, matched the single original
car/model, and recorded ordinary forward input with crouch released. The player
reached the raw target while remaining outside the actual native door box.
By sample 256 the door was closing and no candidate remained selected. The
eventual boarding was a different native train at tick 49,823, roughly 8.8
minutes after the missed opportunity. This establishes the mismatched guidance
frame at that stop; it does not prove all of the complete journey's delay came
from that mismatch.

The original run ultimately failed the unchanged total watchdog at
4,500,041 / 4,500,000 ms during passenger-flight checkpoint 7,168 m. That active
step was only 15,242 / 240,000 ms old. Its failure and incomplete flights/reopen
remain unchanged historical evidence.

## Scoped correction

TRAIN now uses the existing original native render sample for both the actual
door platform predicate and ordinary walking target, as the accepted BOAT
fixture already does. The sample still requires the same vehicle object and
world, age from zero through two native ticks, exact car count and matching
model at that car index. Missing, stale or mismatched samples produce no door
candidate; there is no raw-pose fallback for TRAIN.

The observer copies the result of the original native smoothing invocation.
It does not invoke smoothing again, move a train/player, send a boarding packet,
alter the original box, or grant boarding. Actual native mounting, ordinary
movement, collision/support, paid ticket, route, door state, timetable, receipt
and all original step/total deadlines remain authoritative. AIR and the
existing ferry guidance are unchanged. The original raw/render offset remains
in the bounded diagnostics alongside the actual guidance target.

## Verification and limits

The exact original artifact hash and three retained lines were checked. The
recorded raw target remains outside the original native render door's Z extent;
the recorded player was also outside it despite being close to the raw target.
The existing strict reader regressions pass: 34 journey, 17 ferry and 18 AIR
timetable tests, 69 total. These validate evidence readers, not Java execution.
No source-string assertion or invented successful native movement is offered
as a regression result.

Java/client compilation and the complete original rendered journey remain
required on this new source. No corrected native boarding, complete journey,
combined integration acceptance, merge, release or activation is claimed here.
