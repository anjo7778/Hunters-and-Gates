# Cold traffic signal authorization

## Correctness gap

A physical head is deliberately not updated in a native FULL-only chunk. A previously saved green or WALK block can therefore still be visible even though the chunk is not eligible for entity simulation. Previously the crossing decisions checked the game-time phase and the physical lamp, but not the same native readiness conditions as lamp updates. A stale allowed color could authorize a new crossing without live signal simulation.

## Scoped change

`RoadFurnitureServer` now uses the same `areEntitiesLoaded` and `isPositionEntityTicking` contract for lamp updates and for the vehicle and pedestrian authorization decisions. A loaded but not entity-ready head holds vehicles (diagnostic `head_chunk_not_entity_ready`) and refuses new pedestrian entry, even during a normally allowed phase. The controller does not load or force chunks, change signal timing, repair lamps, change road geometry, or stop pedestrians already in the protected crossing-clearance region. Existing missing-head, red-phase, native-body and pedestrian checks remain in place.

The new native component regression `staleColdGreenAndWalkLampsNeverAuthorizeNativeCrossings` uses an actual distant FULL-only ticket, real placed stale lamp blocks and an unchanged native clock. It asserts the selected authored crossing is unique, observes both ordinary allowed phases, verifies that the cold lamps remain unchanged, and restores original cells and the original registry/ticket state. It does not claim a naturally generated rendered journey or independently qualify live vehicle movement. The original cold-to-live readiness case and all existing bus/marked-crossing tests are unchanged and remain mandatory. The previous intermittent readiness timeout is not proven fixed by this change.

## Acceptance

Run the unchanged native System and modern City profiles, inspect the exact named new case in each applicable original XML, and preserve the original results including failures. Existing physical bus journeys, cold-to-live signal cycles, clocks, and all broader integration gates remain required. Java syntax/source checks are not native qualification. This draft succeeds PR246; do not merge overlapping drafts independently, publish or activate the overhaul before combined acceptance.
