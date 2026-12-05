# Independent outboard fixture source review

Status: CLEAR for source preservation and a scoped fixture candidate-selection correction. Runtime efficacy and actual complete candidate-tree qualification remain pending.

## Bound source

- Baseline parent: fdd40ab7f0aa90de1e4deb5d190e5e27c6b88263; immutable tree 033e9a191c22eaa45ee6f5fd6e9b49e72cdd81be.
- Source: addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java.
- Exact baseline: 986d661a0b758f5a9c7f1a160f7838e8338827db, 85,612 bytes.
- Exact candidate: 64d51c6247e8d9c8aa1d693a2ba38b1505bb3107, 85,947 bytes; SHA256 226a4362aea3d5a5bb92f72141a080db8ccc37ad04fbb64ed26f5fcc84f70bdc.
- Patch: ffcbfb8a0f379203d17cf87aa1876e86bac24a25.
- Indexed derivation: 65ec199e1186c386afab8ae774764c9a11e716f2.
- Manifest/source map: 9b29e0b085ab4944d0b01a57949d888238643d95 / 01382cf15a8364402a50fe648aa4930d57d06708.
- Independent proof: 12485726941fe67a9b525ee5ca5d514bcd581c72; checker: 7bfc32474a8f69ec6ca0dd739eb0708261ff90f6.

All frozen input bytes were independently rehashed. The baseline source path/size/mode/hash was checked against our previously fetched, completely reencoded immutable fdd40 tree (full-tree peer ff725e87f070fe0898479f9a9035699f806c768b). This review does not substitute for the forthcoming actual candidate tree review.

## Exact preservation

The independent checker passes 84 source/text checks. All three indexed edits and all three unified hunks apply forward and reverse with exact context, reproducing the entire candidate and baseline. Only npcMeleeApproach changes: its diagnostic array grows from seven to eight, one primitive filter is inserted, and the rejection counter is reported. The complete 34,423-byte prefix and 46,085-byte suffix are unchanged.

The original authored NPC offsets, player offsets and height set are exact. Existing room, reach, collision and NPC sight predicates remain. The new filter runs after the existing player room predicate and before its collision query. Therefore excluded candidates intentionally do not reach that collision query; this is not a claim that every candidate-evaluation call count remains unchanged. Eligible candidates retain the original query and predicate order. The original nearest-to-prior-player comparator remains unchanged, as do null/unavailable handling and ordinary native rechecks.

All following movement, admission, combat, drop, pickup, escrow, observation, deadline and cleanup method bodies are byte-identical. No new teleport, target clear, inventory manipulation, pickup owner/delay mutation, attack, health mutation, actor suppression, native guard or clock change is introduced. The resulting diagnostic Map.of has ten unique pairs, within its existing Java API overload set; no import or new library API is introduced.

## Intended geometry and its limits

The exact source constructs npc = boss.position() + offset + vertical height and player = npc + playerOffset. It now rejects a nonpositive horizontal dot product of playerOffset and offset. For retained candidates, the horizontal squared distance to the boss increases by 2*(offset dot playerOffset) + |playerOffset| squared, which is positive. Thus the predicate has the intended outboard meaning at candidate construction.

This algebra does not establish a native pickup envelope, exclusion of item drift, later actor positions, sufficient combat progress or successful custody. The candidate set is smaller and may become empty in constrained geometry; existing finite failure/wait behavior remains authoritative. No native model was simulated and no compilation, JVM, GameTest or gameplay execution occurred.

## Evidence connection

Our independent current-episode analysis 7fd29ac9f19a145285a2a27bd4478fdbe727fd60 and whole literal proof 4466cfbe8bd938cb9f77593bcd0e7090c7b2db52 bind the fdd40 original player-reference/UUID-matched Post callback, then the held original item leaving DISCARDED on the native ItemEntity.playerTouch -> discard call path at item tick 433. The final custody assertion was not reached because no NPC lot was created.

Those observations support removing an inward supporting-participant placement from the existing fixture choices. They do not establish a production requirement for exclusive physical ground pickup. Custom NPC provenance and later escrow/awakening authority remain unchanged. The current callback counts are not independently measured inventory balance, and current item-tick-433 pickup is not transferred to the older db6 item-tick-10 disappearance. Continued native live-target combat remains a separate possible impediment.

No source edits, refs, original Actions logs, ZIP endpoints, native JAR acquisition or runtime actions were performed for this review.
