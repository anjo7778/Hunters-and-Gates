# Ferry retained-goal release-pad review

## Scope and source

This is a static source and saved-evidence review, not a source change or native run. It binds the complete current controller `80ffc0f45a90187ec178e5febd05187f184dc074`, unchanged planner `c6efb9b63eae6a4a19d939bb70f09158f75ec603`, and recovered original report `701d29e1d95ef8092914d21ac61d72f54be2bea2`. Exact source spans, UTF-8 offsets, identities, the report's complete retained eight-row preparation history and arithmetic are preserved in `ac8d4c5c37d291c144b5d78fcc332c8e2a4ec249`.

The selected-door churn is a separate observed failure being analyzed by the client owner. This review addresses a prospective release failure that could remain after retaining a valid prepared door.

## Direct findings

The planner accepts platform-center goals inside the original horizontal radius of 1.8 blocks and the original vertical band. It returns the first reachable goal selected by its unchanged bounded search; it does not reserve an additional arrival or stopping margin (planner lines 44–65).

Preparation one retained goal [2939.5, 64, -1674.5] for door target [2938.875, 64.05, -1672.8125]. Its nominal squared horizontal distance is 3.23828125, inside the unchanged 1.8² bound. Its radial margin is only 0.00047749388900397705 blocks.

The preparation-one reset record instead contains actual position [2939.5301547924855, 64, -1674.5]. Its squared horizontal door distance is 3.276884052116743, outside that bound, while its squared error from the goal is 0.0009093115098446863, inside the existing <0.01 support-match tolerance. The record retains exact same actor/world, original support [2939,63,-1675] / collision top [2939,63,-1675,2940,64,-1674], observed crouched hold and positive closure, with fresh_window_released=false. It was reset as selected_door_or_context_changed, not as an entry-pad failure.

Current ferrySupportMatches requires on-ground, goal proximity, height proximity and the exact full retained support but does not require the actual door-pad radius (controller 697–704). The hold then stops forward/jump and records actual crouch (706–717). Thus the measured actual position is consistent with the existing hold predicates while failing the later entry radius.

Current releaseFerryEntry first requests standing, requires support, and waits for actual crouch to end. Once standing, it checks the original 1.8² radius and vertical band. On failure it explicitly resets the preparation as entry_pad_or_posture_invalidated and returns false (728–738). This is a possible reset/reprepare cycle, not an indefinite held state. No such release is claimed to have occurred in preparation one.

The other seven retained rows, belonging to preparations two and three, remain inside the original radius. This review does not reconstruct the three earlier rows omitted from the report's bounded history.

## Smallest proposed correction for review

Keep the planner, original goal, original support, actor, world, paid ticket, leg, exact native vehicle/car/model/door identity, all native selectors and final release guard unchanged. Add only an ordinary-input preparation state for horizontal drift:

1. Preserve the existing context/full-support invalidation. If actual pad readiness has been lost for a nonplatform block or vertical-band change, reset as before; do not classify every false pad predicate as horizontal drift.
2. Recenter only while the actual body remains fully on the exact retained support, the nominal retained goal still satisfies the original pad/support criteria, and the actual radius alone is outside the existing bound. The translated horizontal body at that goal should also fit the same retained collision top; no neighboring platform or new waypoint is selected.
3. Keep jump off and request crouch. Wait for actual crouch before yawing toward the same retained goal and applying ordinary forward input. This does not assign position, velocity, native riding state, packets, doors or clocks.
4. While recentering, keep held=false and conservatively discard the old closure authorization. Do not observe a new closure until an actual valid hold is restored.
5. Carry the recenter result through the original fleet enumeration and diagnostics, then return before the selected-null or guide branches can overwrite that input. The original native wait/deadline and attachment checks occur earlier and remain unchanged.
6. Once the actual position passes the existing pad check, stop forward/jump and resume the existing actual crouch hold, positive same-vehicle closure, original fully filtered exact-door selection, and actual standing release. Keep the final radius/height test and reset behavior intact.

This is a proposal only. Its purpose is to restore the already-required actual readiness using normal input, not to make a nominal goal substitute for actual readiness. It gives no guarantee of movement convergence or successful boarding within the original deadline. The measured selection churn remains the original failure finding; the release-pad issue is a source-supported prospective risk.

## Preservation and limitations

No source, ref, original endpoint, artifact acquisition, native execution or acceptance result was changed. No radius, planner radius/expansion bound, path tolerance, deadline, ticket, native floor, admission guard, packet or timer is proposed to be widened. Native physics and the authoritative admission result continue to decide boarding. The raw original report remains authoritative; the accompanying proof contains a labeled derived selection and arithmetic only.
