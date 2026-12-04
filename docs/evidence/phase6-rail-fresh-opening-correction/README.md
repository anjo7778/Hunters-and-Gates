# Phase 6: prepare a supported rail goal before a fresh opening

This is a test-controller correction proposed from the original `9e12006541ef97a888b330ed24735e2aef48b819` Metro failure. Native execution and the complete final-source qualification are pending. No production guard, door geometry, native clock, timetable bound, ticket rule, verifier or workflow is changed by this source delta.

## Observed failure

Original report `4c9239e6e81711e31002952c567da549c1bcbe37` records the actual native position packet and the first-party rejection. In Metro context 3, sequence 62 returned false with `door_multiplier=-1`; the preceding captured availability, departure-cycle, platform, readiness and distance conditions passed. The later next-platform and route comparisons were short-circuited and are not claimed. Server disembark, client Exit and native ID clearing are retained in the same trace.

The original supported approach had seven nodes with a one-block rail-bed descent and ascent. Selection to native timer arm took 3.188519169 seconds; the native send followed 1.023143094 seconds later. The original authority saw closed doors. The original first supported goal was reached before that send. The two earlier successful TRAIN approaches each had three nodes at Y85.

The full original report was independently hashed; the complete original log is preserved as `493f939b0b6258a527e96bce955233814e67e6d3`. The analysis file in this bundle retains the exact Metro event and guide selections, their source bindings, final waiting state and observation limits. A possible local recapture after Exit remains conditional native-source reasoning, not an observed second admission.

## Correction

Only a returned original supported path with a height change greater than 0.02 metres arms the new phase. Flat paths retain their prior entry behavior.

The passenger first reaches the original platform goal using the unchanged bounded pathfinder and ordinary movement keys. The new hold requires the exact original player, a full body footprint on the same retained collision top, the actual goal position, actual crouch, and forward/jump keys off. The controller positively reads a nonpositive door multiplier on the same currently visible native vehicle. Merely losing the selector is insufficient.

After that closure, the original open/stopped/itinerary/platform selection must freshly match the same vehicle, car, model, native door box and world target. The original guide, posture update, native entry and authoritative riding acknowledgement still decide the outcome. The existing no-door height guard remains exact; a window closing during an incomplete crossing is not waived. The original native-wait entry and deadline are not reset.

The final two holds explicitly keep forward and jump off and crouch on. They do not call the general stop helper, which would unnecessarily release and reapply the crouch key within one callback.

## Bounded evidence and limits

The normal report retains the latest eight phase transitions with preparation identifiers and total/omission counts, even when optional protocol observation is off. Only the first eight transitions are additionally logged. Existing failure cleanup drops the new held-player references.

Waiting for a fresh opening can consume another native rotation and the existing global budget. The code does not guarantee a further usable opening or successful completion. Actual full-source gates are required. Earlier physical native entry still follows the unchanged native-riding branch; this phase is not a general boarding override.

## Exact source

- Baseline controller: `69ee539cb66487dc453908b208e4a183b89d9d8b`.
- Final controller: `11acf67e99fc799ce3a67b1ddc10859eefd2dac5`, 124586 bytes, SHA256 `0df2fe46d742350f17b74f93e9c9b0648cd2528a964bdcd0a5ee60b22a23dd8b`.
- Full nine-hunk patch: `ae13b5cc8bd0ff5c2bf9c9f0c5fc328d0fe85e2a`, 13733 bytes, SHA256 `f0e0fd1cdea4170719e0d084ab9796f804e7089431978af270d48dec92ff6ab0`.
- The initial `c718cd2d` candidate is superseded only by the two explicit held-input expressions. Its review is retained with that scope; final peers bind the final source separately.

Strict forward application reproduces the final controller; strict reverse application reproduces the complete baseline. The original selection predicates, no-door branch, native-wait method, rider-input/floor logic and complete AIR/remainder suffix are preserved.
