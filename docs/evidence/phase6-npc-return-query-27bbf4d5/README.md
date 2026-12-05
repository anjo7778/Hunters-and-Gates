# Native NPC return-query correction after original 27bb failure

This is a source correction and bounded diagnostic handoff. The original native acquisition remains failed; the candidate has not yet been compiled or exercised in a fresh native journey.

## What the original actually recorded

The exact diagnostic source was `27bbf4d52f3482081e20ab9ba9ec24e554003828`, tree `8335716642a51dc1a482b9d3d803edde14bce6cc`, in run `47253572949`, CORE job `144775143748`. Original artifact `15804756950` is 816,463 bytes with SHA256 `9280ff14a145b1a1e752b56fff130d7eda98f96797b7ffd5e914a0e74e0513d9` and is preserved as Git blob `1c5c7b5223f6371fcbc098a293fbf8d2760b2a9e`. The complete original inspector report is blob `8b3ec8ee16dc119255c94e0e6f5a22a9ba5bb39b`.

The original NPC case failed its unchanged 4,000-native-tick post-discovery bound at phase 0. Its cached records account for every one of the 3,999 earlier wait returns:

| Original branch | Observations | Home ticks | Helper ticks |
|---|---:|---|---|
| Missing original core lot | 26 | 2687–2712 | 2594–2619 |
| Empty scoped portal query | 3,973 | 2713–6685 | 2620–6592 |
| Bounded party movement pending | 0 | None | None |

The original core was observed in NPC escrow at tick 2713. The helper continued ticking and remained alive and loaded. The terminal entrant was active. The dedicated log reports one native keepalive handler call arising from an actual successful outbound challenge; this is not an independent pending-state-clear assertion.

The original did **not** record the native exit coordinates, a portal object or location, entry entity visibility, or native completion/suppression state. An empty player-centered query does not prove that no portal existed elsewhere, nor does it establish why that query was empty.

## Candidate change

Only `NativeSocietyNpcAegisAcquisitionGameTests.java` changes. Its existing query box is translated to the original instance's current stored native exit when that exit exists and its dimension matches the original dungeon. Missing exits or a dimension mismatch retain the exact original player-centered box. The current box dimensions, 192-block inflation, original instance UUID filter and uniqueness assertion are unchanged.

The actual selected native portal still owns the subsequent interaction. The original controlled party movement, at most four blocks per ordinary tick, original actors and ownership, sixteen-ticket cap, 4,000-tick custody bound, 10,000-tick combat bound, 400-attack cap, 16,000-tick test bound and 240-second wall bound are unchanged. The changed query and observation code never creates, moves, repairs, loads or requests a portal or its chunk. It adds no native completion, collection or recovery call; existing navigation remains unchanged.

The already-computed AABB and native-anchor-used flag are copied into an immutable scalar record after the actual query returns. Existing first/last failure observations retain that record with `portalQueryEvaluated: true`. A missing-core return explicitly reports no query and cannot inherit an earlier query's bounds. The existing 8,192-character/512-character-line serialization limits and frozen original failure predicate/message remain unchanged. No additional native policy, authority, clock, completion, suppression or readiness query is used for this observation.

## Why this location is authoritative

The pinned native generator persists the original entrance return marker as `instance.exit`. Native completion and deferred reconciliation use that stored exit, with native safe-position adjustment preserved. Native dimension and exit getters are pure field reads; the exit getter additionally wraps its field in `Optional.ofNullable`.

The independent native-owner report binds the exact pinned 42,573,194-byte SLR JAR and 89,310,737-byte Dungeons JAR, six original class hashes, fourteen relevant bytecode references, the complete getter bodies, and the entrance marker resource. Its reproducible reader uses Python only. It does not infer this failed run's exit position or suppression state. The correction removes the fixture's unsupported assumption that the return exit is close to the combatant; it does not claim that the original run measured an out-of-range portal.

## Verification and remaining gate

The original NPC and God fixture bytes were independently checked against the recovered original source manifest. The candidate has only the query-anchor and cached-observation hunks; other gameplay, native authority and acceptance logic remain unchanged. Added lines have no trailing whitespace. An independent peer reconstructed the final source byte-for-byte from the original and reviewed the exact final hunks (receipt `7b0f745942a7d70862e812b1349c634624f2d0cb`). No local JVM, Gradle, Minecraft or javap execution was performed for this work.

Final candidate Git blob: `6eee99cf19975263c312f864a4fc42140fe37fc0` (85,115 bytes; SHA256 `6a51515cb3dd2d4efce3e35da20aca3a8c222d3ba5328fcc765f96fb37608632`). Exact combined patch: `d99e617aba70065a8647128312690b5fdc37619a` (SHA256 `c45bb7693de7e65e8f1b6e6c0c7115cb33ce4027d5cbba9e18c69938322a2d32`). The earlier anchor-only draft `d1d09763` is superseded and is not the final source.

Compilation and a complete fresh native acquisition under the original strict gates remain required. Neither this source review nor the separate successful original 27bb CITY/MODERN leaves overrides the failed original NPC acquisition.
