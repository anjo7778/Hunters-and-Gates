# Final Judgment native motion candidate

This follow-up is based on Authority source `08c406aa004dfe0594bc882ef4f923a9330572ac`. It ports the saved Final Judgment choreography into the paid native controller. It is an isolated candidate, not an installed release or a claim of complete Motion Lab visual parity.

## Behavior

The controller captures one victim and one vertical plane. Its six commands remain left, right, up, down, left, right, followed by the final downward command. Commands lead their launch poses by ten server ticks. Movement begins on the following tick and occupies at most five ordinary server ticks. The native motion executor limits each step to three blocks.

The environmental planner checks the victim's whole body against native collision shapes over a maximum of twelve blocks. It uses an eight-block floating destination only after confirming that the complete search is clear. Unloaded terrain, world-border limits, build-height limits and unavailable collision-shape neighbor reads reject the plan. It neither loads chunks nor interprets unavailable terrain as a wall.

At bone warning time, the source forecasts the current resistance-scaled destination. That warning then stays fixed. Launch rechecks native admission and declines to recapture a victim displaced from the warning's starting position. New obstacles clip or stop movement; outside movement, source removal, lost hostility, range, cover, dimension changes and Corridor crossings end the episode. Victims outside the original plane are never snapped back.

Every lift and throw uses the existing shared native diminishing and rolling control budget. Each accepted episode consumes one admission; individual movement ticks do not create fresh control. Resistance shortens both travel and custody. The six authored commands therefore do not guarantee six full-strength throws. Between accepted episodes, the victim retains ordinary native freedom. No global crowd-control limits are changed.

The initial lift replaces the old twelve-tick opening interrupt. A separately resisted short re-lift follows the downward bone strike. The final downward motion adds no seventh bone hit. Bone, volley and overhead exposure retain the existing 30/40/30 shares of the one paid package. Volley warning starts at age 154 and fires at 174; overhead warning starts at 200 and fires at 220. These twenty-tick native warnings deliberately differ from the preview's timing.

## Presentation

Surface-facing bones use a shared oriented box, authoritative axis and rendering quaternion. The licensed bone mesh is scaled to the same two-block length used by collision. Local and remote renderers and the remote warning volume use the same orientation. A fully resisted motion retains an ordinary stationary vertical bone warning.

Four ten-tick caster clips use the existing Epic Fight composite animation path and vanilla fallback. LEFT uses the real left shoulder, arm and hand. Current caster body facing selects the appropriate hand without rotating the frozen victim plane. The other arm, root and legs retain their native animation. Existing native damage handling remains responsible for victim hit reactions; bespoke full-body victim animation is not claimed.

The optional casting hint channel changes to `sans-cast-2` because new gesture IDs were appended. The matching client build is required for acceptance. Mixed-version Epic Fight registry compatibility has not been established.

## Fall consequences and cleanup

Only actual positive vertical displacement earns temporary fall-distance relief. The first subsequent native fall consumes that credit, preserving fall distance that already existed before the lift and preserving the native damage multiplier. Small landings, native fall resets, death, dimension changes and an eighty-tick limit retire unused credit. Cancellation retains only this bounded consequence grace so removing a source does not create an extra fall hit from height it already added. The motion path does not set `noGravity`, `noPhysics` or `fallDistance`.

Cleanup releases the exact source's control and caster cue, retires warning geometry and prevents future movement. It retains the original mana payment and cooldown. Constellation, Armageddon, qualification rules and ordinary three-dimensional gravity abilities retain their existing behavior.

## Validation record

The environmental implementation and extended render probe compile against the pinned production, GameTest and client-test classpaths. All 598 Java unit tests and all 593 repository Python tests passed. The Python suite includes the new directional-frame evidence rejection cases.

The execution workspace went offline as the first native test command was being launched. No result from that attempt is counted as a pass. Source files survived recovery; exact Git blobs were preserved. The complete classpath build and unit suites above ran after recovery. Separate Java 21 checks passed 7,085 choreography assertions, 9,597 native schedule/plane assertions and 2,511 gesture assertions. These are unit checks, not native gameplay or rendered acceptance.

New native cases exercise walls, ceilings, half slabs, full-body collision, unloaded boundaries, resistance, duplicate advancement, dynamic obstacles, independent displacement, source cancellation and a real natural landing after lift cancellation. Paid controller cases check the frozen plane, command lead, fixed warnings, missed impact and cleanup. Existing captured-victim, bystander, protection and finite exposure tests remain required.

The rendered probe additionally requires actual native hand matrices for all four directional caster poses, tied to the paid Final Judgment source and the current rendered frame. Existing bone/beam frames and shared-bone bystander exclusion remain required. Full-source hosted compilation, native execution and these rendered captures are acceptance gates for this candidate.
