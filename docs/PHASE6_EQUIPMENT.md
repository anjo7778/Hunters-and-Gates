# Phase 6.2–6.4 equipment and materials lane

Independent lane for the Hunters & Gates project. Phase 4 physical infrastructure and Phase 2.5 powers stay with their existing owners. This document extends the scope in ROADMAP.md; it does not declare it finished.

## Reuse first
SLR 1.3.3 owns the six E–S mana-crystal items and existing loot and money. Forgeworks 1.0.0 owns ranked fang, horn, bone, carapace, gem shard, leather, alloy, workstations, armor and native weapon assembly; its boss fallback is already implemented. Audit exact registry/recipe contracts before adding equivalent content. Native high threats SS/NATIONAL/GOD still yield native S crystals. Human ranks, equipment grades, gate threats and rarity are independent. Phase 3 owns commissions, actual item escrow and trading. Epic Fight/WoM own compatible weapon movement. No new money, XP, power ownership, reward loop or blacksmith replacement.

## Planned catalogue
The versioned JSON seed under data/huntersgates/equipment/catalog.json records proposed material names, grade bands, prototype IDs and explicit disabled features; it is descriptive metadata, not a runtime rank/effect loader yet.
- Ores: review Mana Iron against existing native alloys; Argentite, Mithril, Adamantite, Orichalcum, Aetherium, Abyssium, Astralite, Voidsteel, Primordium and Divine Alloys are proposed specialties, not a simple strict damage ladder.
- Native mana crystals remain the normal economy. Future differentiated components: elemental, resonance, reinforcement, spatial, corrupted and origin crystals; boss essence/dungeon cores only with unique acquisition contracts. No exchangeable duplicate native mana-crystal currency.
- Weapons: swords, greatswords, katana, dual weapons, daggers, claws, bladed tonfa, axes, hammers, polearms, bows and caster equipment. Reuse models and animations before authoring new ones.
- Armor: light, medium, heavy, tactical and specialist armor, shields; accessories include rings, necklaces, bracelets, cloaks and masks. Curios integration remains conditional.
- Artifacts: Mana Heart, Phantom Cloak, Guardian Pendant, Soul Anchor, Dimensional Ring, Spatial Compass, Regeneration Ring, Suppression Bracelet, Kinetic Gauntlet, Eternal Aegis and Monarch's Crown are design candidates; none are enabled as gameplay effects. Preserve native mana, ownership and access constraints. Truly Unique artifacts require authoritative world identity and transfer auditing.
- Equipment grade E–X/Omega/God is independent from rarity Common/Uncommon/Rare/Epic/Legendary/Mythical/Unique/Divine. Grade is not a new human rank and cannot bypass human ceilings. Evolving equipment may have Dormant/Awakened/Resonant/Ascended/Transcendent states.

## First prototype
Registers Argentite Ore, Raw Argentite, Argentite Ingot, Argentite Sword and Resonance Crystal. Provides vanilla-compatible placeholder models, creative tabs, simple ore drop, smelting, sword crafting, and a component recipe consuming a native C crystal. Sword uses standard SwordItem and a bounded tier with argentite repair; no custom powers or automatic rank buffs. Ore has no configured worldgen/loot injection; survival mining access is not activated. The initial ore drop has no silk-touch/fortune integration. Resonance Crystal is a component only. No release or pack pin change. The resource pack lane can replace the placeholder model/texture paths without changing IDs.

## Next acceptance gates
1. Compile and run native GameTests and exact-version recipe loading; verify actual mining, tool tiers, fortune/silk touch, crafting, repair, persistence and rendered assets.
2. Inspect Forgeworks JAR/registries, recipes and workstation interfaces. Move suitable prototype recipes to compatible native forging hooks; maintain one manufacturing owner.
3. Add bounded, seed-stable ore placement to supported native gate instances only, with finite mining reserves and no duplicate raid rewards. Verify player and NPC recovery, unload and save/reload; do not add random overworld generation.
4. Implement runtime grade/rarity metadata and native gear requirements/stats, Epic Fight/WoM mappings, profession/commission pricing, stock and NPC equipment preference. Validate actual player and NPC attacks and repair.
5. Build distinct resource families and armor/accessories, then artifact lifecycle/ownership and progression with server-side transfer checks, final art, performance and integration tests.
6. Promote only after existing native, rendered, packaging and exact pack acceptance gates. Main chat retains delivery/release coordination.

Parallel work: this lane owns item/material IDs, recipes, ore acquisition, catalogue and gear contracts; resource pack lane owns visual polish; power lane owns power contracts; main lane owns gate/city/shared integration and pack promotion.

## Expanded artifact and runestone roadmap

See [Phase 6 artifacts and runestones](PHASE6_ARTIFACTS_AND_RUNESTONES.md) for the accepted long-term targets, native skill-learning audit requirements, and first three equipment socket runestones. Preserve original artifact and equipment ownership contracts. Target counts are not implemented content counts.

## Expanded economy, ownership and historical discovery

The accepted Phase 6.1–6.12 continuation is specified in [PHASE6_ECONOMY_AND_DISCOVERY.md](PHASE6_ECONOMY_AND_DISCOVERY.md). The first native-gold appraisal candidate covers existing registered gear, materials and equipment runestones. X is the manufacturing ceiling for finished equipment; authentic Omega and God gear must originate from verified exceptional discoveries. NPC ownership and compatible use are independent of the human X-rank ceiling. The existing Aegis frame-only attunement must be corrected before that policy is considered implemented. Coordinate real regional supply and era availability with Phase 3.16/3.17; do not add a parallel economy or history owner.
