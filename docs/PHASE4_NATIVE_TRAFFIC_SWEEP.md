# Native traffic braking sweep

Source `c910dafe3407bd766590812fffa084fe76eab31b` corrects a reproducible false traffic obstruction in `CityAutopilotAttachment`. The original driver queried the axis-aligned rectangle surrounding a native hitbox translated along the vehicle's heading. At a diagonal heading that rectangle also contains empty corners outside the actual translated body. Two vehicles in separate four-block lanes could therefore stop for each other indefinitely.

The driver retains the same native hitboxes, padding, bounded nearby query and braking distance (`3 + forward speed × 9`). It now performs an exact continuous translated-box check on candidates returned by that query. This is the usual Minkowski-expanded obstacle and center-segment intersection. Existing overlap and obstacles in the actual forward sweep still stop the vehicle. Automobility continues to own all movement, steering response, suspension, collisions and passenger bodies.

## Executed native proof

The added `diagonalNativeBodiesPassOutsideTheActualForwardSweep` case places two real native city taxis in opposing four-block lanes at a 45-degree heading. It uses ordinary native ticks and driver commands after initial placement. Both original identities must remain present, retain their lanes, never intersect native hitboxes, and keep native vehicle-collision counters at zero. The actual broad rectangles must overlap during the pass, so the case exercises the defect.

| Execution | Result |
| --- | --- |
| Original production driver, same added diagonal fixture | Failed its unchanged 580-driving-tick bound. Both original vehicles remained stopped, each reporting the other as its obstruction; native collision counters remained zero. |
| Corrected driver, diagonal native fixture | Passed in 147 driving ticks, with broad-rectangle overlap observed and both original bodies preserved. |
| Existing opposing straight-lane native case | Passed. |
| Existing occupied same-lane native case | Passed; the real stationary car remained an obstacle. |
| Java tests and client compilation | 381 tests in 59 suites, zero failures/errors/skips; `compileClientTestJava` passed. |

Original native XML, complete compressed logs, source hashes and the complete JUnit XML archive are retained in [the source-specific evidence manifest](evidence/phase4-native-traffic-sweep-c910daf.json). The negative fixture predated the additional explicit native collision-counter assertion in the corrected fixture; its retained native trace independently records zero collision counters throughout the failure.

## Rendered failure boundary

The final normal push run `46905261225` stopped before its first 256-block taxi checkpoint. Its original server observations showed a live native automobile obstruction while pavement, loading and route checks remained valid. The final PR run `46905279725` stopped at the same checkpoint farther along the route because its physical signal gate remained closed. Those reports did not retain enough heading, blocker or signal detail to prove that the sweep defect explains either complete generated-world failure.

Read-only diagnostics now retain the current native heading and hitboxes, one blocking vehicle's body/driver/ticket state, and the exact signal decision. The signal diagnostic shares the production decision path and records actual head state and at most eight blocking pedestrian identities. It grants no new movement permission. The paid route, ordinary NPC traffic, native body identities, physical clearance, signal behavior, checkpoint assertions and timeouts remain unchanged.

This focused proof uses disposable flat pavement to isolate native driver geometry. Full generated-world passenger acceptance still requires an actual rendered replay of the complete journey.
