# Parallel content expansion handoff

The user approved parallel development of new equipment, ores, crystals, artifacts, monster families, bosses, loot and related crafting. This lane extends Phase 6.2–6.4 and provides Phase 6.1 bestiary inputs; it is not another gate generator.

## Ownership

- Phase 6 content lane: stable IDs, item/material/gear rules, bestiary definitions, monster mechanics and animation-state selection, resource acquisition/loot design, native craft/repair integration.
- Main city/gate lane: native gate instance lifecycle, placement, encounter scheduling, access/exit, society economy and release integration. No separate gate engine, raid loop or currency from this branch.
- Resource-pack / visual gear integration lane: existing EquipmentAppearance, EquipmentUvMesh, native appearance renderer, texture/material layers, glow and preview UI. Do not duplicate their renderer or overwrite shared asset-library/manifest.json. Coordinate actual imported mesh/texture paths and rig mapping with those owners.
- Power lanes: existing family engines, effects, native mana/progression, player/NPC casting and power ownership. No duplicate item-granted exclusive awakening.
- Universal Animation Library is available as a source asset only. Native Epic Fight/WoM remains the player movement owner. Retarget NPC/monster clips only through reviewed compatible paths.

## Source audit

Nine supplied archives have exact SHA-256 records and bundled license provenance in asset-library/phase6-upload-inventory.json. Eight have CC0/MIT notices. Keep the actual MIT notice in any distributed Cleannrooster derivatives. RPGWeapons_Free.zip is held pending license confirmation. Standard/free archives do not include paid-only assets; never claim they do. MedievalItems README/license identifies AI-generated assets. Raw user archives are not committed or distributed by this change.

## Bestiary

The design catalog contains 170 named candidate entries, including 24 explicitly labeled bosses. 23 candidates have checked source glTF paths and named animation clips from the Ultimate Monsters pack, not finished entity implementations. The long-term combined target is 455 across the twelve content threat classes. Existing native entities should be reused rather than recreated: audit exact registered IDs, actual gate assignments, combat and drops for SLR, Dungeon Expansion, Forgeworks, and other dependencies before adding duplicates. Optional mods stay optional until pinned and tested.

Threat class is not a native gate rank or human Hunter rank. The native E–SS/NATIONAL/GOD gate API is preserved. SSS, EX, X and Omega content needs explicit native encounter integration before spawning. Do not infer a rank mapping from enum ordinals. Omega/God exceptional entities must have persistent unique encounter identities and cannot be farmed. No catalog entry here is spawn-enabled.

First monster prototype targets Green Slime, Orc Warrior and Young Dragon across blob/humanoid/flying rig archetypes. Validate geometry, materials, hitboxes, locomotion, attack windup/hit/recovery, death, AI, native damage attribution, gate lifecycle, client rendering and bounded performance. Goleling assets are flying rigs; a grounded stone golem needs a different verified model or locomotion adaptation. Flying Demon has only Flying_Idle; not a combat-ready candidate.

## Deliverables and promotion

1. Audit exact native items/mobs/recipes and merge-safe stable IDs.
2. Convert reviewed asset subsets into a staging area and retain source/archive/member hashes and licenses. Do not publish the original archive bulk.
3. Prototype native gate encounter integration and a finite mineral deposit through the main lane; preserve native mining and reward owners.
4. Expand tested combat profiles and resource families; then equipment/accessories, specialist crafting, NPC purchases, ownership and enhancement.
5. Validate native GameTests, real rendered client behavior and exact pack compatibility before a release. No pack lock/version change is authorized by this handoff.

The catalog and source inventory are design/source metadata; no runtime reader, monster registrations, model conversion or gameplay verification is implied.
