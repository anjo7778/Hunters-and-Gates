# Supported rail approach diagnostic — exact 06a1c43a

**Status: source review complete; fresh compilation and the full rendered journey are still required.** This is a test-controller correction on parent `27bbf4d52f3482081e20ab9ba9ec24e554003828`, not production acceptance.

| Item | Exact Git blob |
| --- | --- |
| Rendered passenger fixture | `06a1c43aa7100a55e47b015c2b4623e658e6b92c` |
| Patch against parent’s original 1f5 source | `867c1268aadad170993a56011c3c4c92c78a1f7b` |
| Original full-job wrapper | `70bd5d858b127936b35aa62ecaf07625844d1c68` |
| Independent final source review | `0bcd4192bdf17e7129b6fc9cd5cbcfbd5c97f34e` |

The fixture first binds the actual selected vehicle, model and door before any ordinary guidance input can board it. Original native riding acknowledgment remains authoritative. A crouched passenger recovers only onto an actual loaded collision top already intersecting its current body. Ordinary path movement begins after the full footprint fits and the unchanged bounded planner finds a route to the same revalidated native door. Normal walking and jumping permit the planner’s existing one-block rail-bed transitions. Actor, door, local segment and support changes invalidate the guide.

Six bounded first-event records distinguish selected door, crouched support recovery, firm support before release, ordinary path input, airborne path input and final standing forward input. They record requested input; they do not stand in for actual boarding or movement.

The original native selection/admission checks, paid ticket and body ownership, no-door height guard, all deadlines, platform geometry, clocks, capture/verifier requirements and complete AIR implementation remain intact. The wrapper contains the byte-identical original 1,936-byte `rendered-journeys` job: full city/transport runtime, seed 24, 90-minute job and 78-minute command limits, unchanged strict verifier and always-run original evidence collection.

This exact review **supersedes the cf1953c7 candidate and 4f8afb03 clearance**. The preserved successful opposite-flank METRO episode rules out the superseded flat/platform-only route restrictions.

The fresh release6db failure is still unresolved. Its original samples show an open opposite-side door, forward approach, a legitimate one-block bed descent and a later closed-door observation. They do not record the first selected/forward callback or remaining native open time. Authored dwell is not remaining door-open time. This correction makes no guarantee of completing a crossing before closure; the unchanged no-door height rejection remains possible. The failed original full job log is immutable Git blob `de334b0ad73b4f1835012d8018e6cc8a2dcbd285`; its complete terminal posture line is blob `ec44d403e5d029b37c20d20cd20c4d9346bea64b` in this repository.

Only root may create the diagnostic ref. Earlier passing source-specific journeys do not qualify this candidate. No runtime, production-repair, collision-cause or remaining-window claim is made by this preparation record.
