# Linux native altar placement observation

This is an unlaunched, test-only observation candidate based on exact source `7bffa218beb0731a061711d7f33fb78bca28f635` (tree `eb93802788290244bbd828dc177cac9c4586bbc6`). It preserves the original Linux acquisition profile, genuine actors, original-object and custody checks, room/reach/collision/LOS predicates, attack calls, loading bounds and deadlines.

## Why this observation is needed

The original Linux record shows a live original altar at `[4116.5, 97, 3983.5]` while the authored lair has maximum Z `3979`. The fixture cannot reach that altar under its unchanged in-room and three-block eye-reach rules. Complete pinned `DivineAltars` bytecode confirms that native placement searches around the current boss and checks support, spacing and visibility; it does not enforce the fixture's authored room boundary.

That source mechanism does not establish the old creation trajectory. The old record contains 85 altar-strike attempts and 80 fixture melee attacks, but no actual placement inputs or pre/post attack velocity. Attempt counts do not establish a count of completed native placement cycles. No movement, AI, knockback or geometry repair is proposed here.

## Exact observation

The six-file patch adds one standalone, property-gated DivineAltars mixin and one helper. The NPC fixture only arms/finishes that helper and surrounds its two existing melee calls with passive pre/post observations. Both original attacks and all six wrapped native operations execute once with unchanged arguments, returned values and exceptions.

The observer retains the actual `spawnSet` input body/world, each `findSpot` offset and return, the native boss-feet getter result, and the actual primary/fallback search returns when evaluated. It records only whether the original `spawnAltar` call returned a record; it does not read NBT or discover newly created entities. Search return presence is evidence of that return, not a new admission or ownership decision.

Each retained set carries held actor positions, boss health/velocity and the latest completed original fixture melee pre/post pair. The existing first unavailable altar geometry is reused without another world, collision, target, authority or LOS query. The derived outside-room field compares the returned anchor's block coordinate with captured inclusive room min/max; it never replaces the original room predicate.

The exact fixture dungeon, arming thread and existing identity-backed original-spawn set scope the observation. The first matching body reference is held, other original bodies are counted/omitted, and its relation to the assigned fixture boss is explicitly recorded. Existing original-body acceptance remains unchanged. Any placement before arming is unobserved.

## Fixed bounds and retention

- At most 64 actual matching native set calls receive snapshots, with at most four spot records each. Later calls are counted without reconstructed data.
- Only the first set, latest captured set and first captured set selecting an outside-room anchor are retained, with duplicates removed: at most three set records.
- At most 401 original fixture melee pairs are captured; only the latest completed pair is held between placements. Native AI attacks and intervening motion are not reconstructed.
- The close-time JSON is limited to 32,768 UTF-8 bytes and 512 characters per line. Overflow or formatting failure emits a bounded unavailable marker. The original collector remains 8 MiB per file, a 2 MiB log tail and 1,024 characters per line.
- ThreadLocal scopes restore on exceptional and normal returns. Close clears the held fixture/body and retained buffers. Abnormal process termination before close cannot guarantee an observation marker.

The V8 data-shape check measured 20,322 bytes for three fully populated representative sets plus the original geometry, and 24,250 bytes for widened numeric formatting; both had a 212-character longest line. This is headroom evidence, not a universal Gson/runtime guarantee. The Java output guard remains authoritative.

## Source and profile preservation

The full ten-hunk patch reverses exactly to original NPC `72762d42e0120b09d013023c5249879dd668b4c2` and TOML `7493280884e7f75bbb4be304d01a7f8795372673`, with the four added files removed. The original God `5f9c3546d995dd169dda58a213ef009cd6caea7d` is unchanged. Neither the Windows lair-retention correction nor the CORE target extension is included.

Both optional-dependent new Java files follow the existing `NativeSociety*GameTests.java` exclusion. The standalone mixin config requires Society and Dungeons; its plugin imports no optional classes and requires both `huntersgates.npcAegisAcquisition` and `huntersgates.npcAltarPlacementObservations`. The latter is supplied only by the reviewed Linux runtime step's `JAVA_TOOL_OPTIONS`; no Gradle property forwarding is assumed or changed.

The original Linux job, strict verifier and bounded collector remain the runtime gates. This package contains static source/ABI/preservation reviews and V8 controls only. It does not claim Java compilation, Mixin application, a new native pass, an old-failure cause or completed Phase 6 qualification.

## Review and evidence

The source manifest and tree-element map identify all six exact files. The author source/target proof, pinned API binding, payload proof, independent client/CI reviews and root source review are retained alongside this document. The full pinned native disassembly and original failure identities are linked by the complete source analysis. Root owns the final diagnostic tree, source-bound launch and original-result custody.
