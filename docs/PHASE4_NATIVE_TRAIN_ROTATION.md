# Native TRAIN rotation diagnostic

The focused native control at source `1ea336e` passed one real GameTest. It
measured **418,800 ms (6 minutes 58.8 seconds)** between observation entry and
the next matching public train's open-door stop. The original competing train
physically returned to its own siding after **356,050 ms**. Production native
registration, route sequencing, timetable, motion and single-track admission
were unchanged.

This is evidence for a legitimate finite wait longer than the rendered rail
step's existing **240,000 ms** watchdog. It does not change that watchdog or
grant rendered acceptance. The normal diagnostic remains failed until the
saved acceptance policy is resolved and the actual rendered gate passes.

## Original generated-world observation

[Normal diagnostic run 46921282208](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46921282208)
on `750ca6faee56216090312724d22fda3fa6667682` passed its earlier bus and border
taxi journeys, then failed the unchanged international-train boarding step.
Its alive protected observer stood on the generated platform. The native
component contained one short-service train in its siding and another train
moving through a longer finite service circuit. Neither was within the
client's normal 80-block vehicle view during the retained wait samples.

The actual recorded native schedules had a 189,780 ms short circuit with
200,000 ms departure gaps, and a 593,584 ms long circuit with 600,000 ms gaps.
The active train had already passed the requested public service and was on
the later positioning and local-service routes of its seven-route sequence.
The trace ended before its return. That trace therefore demonstrated ongoing
native movement, but did not itself measure the next available public stop.

The pinned native `Siding` considers a departure only at its real scheduled
opportunity. A rejected departure is not a new queued departure. The existing
single-track owner rejects another depot while any original train remains
on route. No client-delivery, timetable or admission defect is established by
an empty client vehicle list when both actual trains are out of range.

## Focused control and measured result

The new test
`actualNativeTrainRotationWaitsOver240SecondsThenReachesThePublicPlatform`
uses four remote synthetic native platforms in a line, with ordinary maximum
240-metre connecting spans inside the existing 256-metre construction bound.
One country's short depot serves A–B–A. The other country's depot serves
A–B–A, B–C–B and C–D–C, together with the ordinary positioning routes created
by production `NativeServiceSequencer`. Production registration creates the
same finite, automatic, one-vehicle-per-siding service policy; production
admission owns every departure.

The observation starts only after the long train has visited B on the public
route, returned to the actual open A platform, and moved onto the following
nonpublic connector. The test then checks every native tick for the first
matching public A-to-B stop. It must occur after 240,000 ms and after the long
train's actual siding return. The candidate must be the original short train,
on route, stopped, with doors open and matching current/next native platform
and public route metadata.

| Native event | Test tick | Native milliseconds | Elapsed after entry |
| --- | ---: | ---: | ---: |
| Observation entry | 12,755 | 1,796,230,181,758 | 0 |
| Original long train physically returns to its siding | 19,876 | 1,796,230,537,808 | 356,050 ms |
| Original short train reaches the matching public stop | 21,131 | 1,796,230,600,558 | 418,800 ms |

The short circuit was 142,957 ms and the long circuit 646,460 ms. Their
maximum native departure gaps were 150,000 ms and 650,000 ms. The frozen
finite-timetable diagnostic bound was 2,266,050 ms after entry. Actual success
occurred before that bound. All observed native elapsed time matched actual
server ticks at 50 ms per tick, with no simulated clock jump.

The test continuously rejected opposing active trains and replacement fleet
identities. It periodically revalidated the original route/platform lists,
native paths and departure slots, and required the same snapshot at success.
The remote origin chunk remained unloaded. It performed no native movement,
door, route, clock, schedule or admission writes after ordinary setup.

This is a native dispatch and timetable control. It is not the exact seed-24
generated graph, a rendered door-validity test, a paid passenger receipt, a
save/reopen receipt, or full Phase 4 acceptance. It does not prove the precise
next-stop time of the original failed rendered run.

## Preserved attempts

All attempts are retained in the [evidence record](evidence/phase4-native-train-rotation/record.json):

- `c28c8de` stopped during fixture setup because an unsubdivided synthetic
  connection exceeded the existing native rail span bound. No native rotation
  was registered. The correction subdivided straight connections without
  changing their endpoints, services or production bound.
- `911113c` ran actual complete native circuits, but its entry observer
  incorrectly required the public route ID to remain at the final return
  platform. MTR had already switched its display metadata to the outgoing
  connector. This was a fixture observation failure, not a production dispatch
  failure. The correction uses the witnessed public destination followed by
  the actual return platform and subsequent nonpublic departure.
- `1ea336e` passed the focused native control with the measured result above.
  The compiled holder linked against the selected full native runtime, one
  test ran, and the native XML has zero failures, errors or skips.

The record stores exact source/tree identity, command, original logs, native
XML, source snapshot, extracted native trace and file hashes. The five
production files governing registration, sequencing, admission and clock are
byte-identical to the original normal diagnostic source. No canonical
workflow, existing timeout, validator, active pack pin or release state was
changed by this diagnostic.
