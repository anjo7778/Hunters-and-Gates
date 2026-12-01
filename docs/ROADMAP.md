# Hunters & Gates development scope

This records the accepted direction separately from implementation status.
The first implementation is the player-power alpha described in POWERS_ALPHA.md.

## Project boundaries

- Minecraft 1.21.1 / NeoForge; singleplayer first.
- Keep SLR's System/status window and one authoritative progression model.
- Use Epic Fight and native Weapons of Miracles combat; add compatible ParCool /
  Epic ParCool traversal after testing the exact versions together.
- Reuse existing animations. No custom player combat animation pipeline.
- This is independent from the SAO gameplay project. No SAO wheel, floor system,
  stance framework or separate mastery tree is part of this initial scope.
- The approved shared appearance work is the standalone 8K skin/custom-body
  renderer. Its extraction and Epic Fight validation are still pending here.

## 1. First playable power slice — completion candidate 0.2.0-alpha.2

- Native skill registration, mana/cooldown ownership and saved player family.
- Sans: bones, manual short teleport and one charged blaster.
- Lightning: reinforcement and a limited chain attack.
- Spirit Arsenal: a small coordinated floating-weapon formation.
- Kinetic: verified guard-energy storage and an aimed release.
- Native GameTests, reproducible build and a verified permanent prerelease.
- Managed Test Studio delivery code, hashed addon/dependency pins and journaled rollback.
- Studio 0.5.1 is published and the eight-mod alpha pack is active in the shared
  `MTS-Hunters-and-Gates` Prism instance.
- The completion candidate adds actionable awakening/help/status feedback and
  regression coverage for first-use commands and shared-instance delivery.
- A disposable, rendered Minecraft client check must pass alongside native
  GameTests before the next powers release is published. The verified release
  must then be pinned and pass the distributable-pack compatibility check.

Phase 1 shipped item-model effects. The 0.3.0-alpha.1 platform candidate replaces
those prototypes with licensed animated Sans constructs and three Quaternius
weapon meshes. Its source, tests and promotion gates are described below.
Automated rendered-client evidence is kept separate from human physical-input
playtesting and acceptance of camera/combat feel.

## All-family platform — current 0.4 development

All 74 requested families now have authored development kits: 149 starters and
74 player-only Authorities, registered through native SLR skills. All families
are enabled in the isolated development build. The active installed pack remains
the verified release pin until promotion; source definitions are not deployment.

The [complete 74-row implementation table](FAMILY_STATUS.md) records each kit and
its actual local gameplay/render evidence. The [engine contract](POWER_PLATFORM.md)
covers all 26 operators, native ownership, progression, safety limits and cleanup.
The [asset library](../asset-library/) contains 35 licensed records from FxUndertale,
Kenney, Quaternius and Wings, with source hashes, authors and packaged notices.

| Milestone | Current implementation | Required verification / continuing work |
|---|---|---|
| Universal engine | Data-driven kits, reusable movement/control/defense/summon/form operators, source-specific production renderers | Complete native matrix, rendered gallery, safety/performance gates |
| All family starters | Two or more starters per family; existing Sans/Lightning/Arsenal/Kinetic identities retained | Every player and NPC kit must pass actual native gameplay tests |
| All Authorities | One real upgraded composition per family; native System + level 100 gate | Every player Authority tested; every NPC Authority denied; further unique moves/balance remain development |
| Forms and visual library | Standalone Sans model/animation/audio, 3D blades, licensed textured wing rigs, distinct procedural family effects and native summons | Review actual captures, clipping/readability, sound and crowded-fight polish |
| Native NPC use | Cooldown-only native NPC contract, target AI retained, bounded support recovery, stable hidden potential | NPC autonomy/copy/control tests; society growth/identity branch integration remains separately tracked |
| Delivery | Immutable source/build gates, manifest pins, Studio synchronization/backups/rollback retained | Publish only verified artifact, test exact pack and Studio delivery, then activate pin |

These are starter kits and evolution foundations. Broader fictional move sets,
bespoke summon rigs where needed, full sound design, multiplayer adversarial
coverage, large battles and human combat-feel acceptance remain explicit follow-up
work for every family. No family is called visually complete from a catalog row,
cooldown change or server boot alone. The original 0.3 verification remains in
[its historical report](VERIFICATION_0_3_0.md).

## 2. Combat, appearance and movement baseline — planned

Pin a tested Epic Fight/WoM/SLR bridge combination, then parkour. Verify normal
walking, running, turning, weapon transitions, spell use, narrow interiors and
camera behavior. Integrate the standalone 8K skin and custom torso/chest geometry
against the selected Epic Fight skeleton before adding unrelated graphics mods.

## 3. Hunter society — planned

NPCs receive stable coherent power profiles and develop toward an individual
hidden absolute ceiling. Starting strength, current demonstrated rank and
potential are different values. Ordinary training and rare reawakening can unlock
capacity within that original ceiling. Human NPCs cannot exceed X or gain a
limitless System. Only the player has the path beyond the human ceiling to God.

Proposed rank ladder: E, D, C, B, A, S, SS, SSS, EX, X, Omega/God. These expanded
labels require encounter, loot and integration mappings; they are not currently
implemented by the power alpha. No automatic world-wide scaling to the player's
rank. NPC ability use needs actual AI for targeting, resources and teamwork.

## 4. Living world and gates — planned

Modern cities, hunter registration, guilds, contracts, raids, rescue/extraction,
gate breaks, emergency response and reconstruction. Use existing structures and
mods where verified; avoid puzzle-dependent dungeons. Persist offscreen outcomes
and NPC identity. Singleplayer world time stops while the game is closed.

Keep native dungeon content and identify overlapping campaign/skill/guild systems
before integration. Death/injury, replacement hunters, recruitment and recovery
must let society continue without making individual lives meaningless.

## 5. Tournaments and suppression — planned

Official tournaments use knockout/surrender/ring-out rules and effect cleanup.
Separate genuine newcomer events from rank-limited open events. A powerful player
can enter the latter with enforced effective-power limits. Suppression must cover
damage, health, mana, speed, defenses, equipment, summons and lingering effects,
and cannot create healing/mana by toggling. Concealment is a separate information
effect. Releasing the limiter during an eligible event disqualifies the entrant.

## Further family expansion

Expand the authored starter kits in the [family table](FAMILY_STATUS.md) while
retaining native progression and the shared engine. Future families up to the
100–200 long-term target need distinct kits, verified art and actual Minecraft
evidence. Existing family rarity must not become a maximum-strength ceiling.

## Evidence standards

Compilation, rule tests, native GameTests, pack startup and client playtesting are
different checks. Report each honestly. Never replace missing visual/gameplay
evidence with a successful server boot. Keep test worlds and third-party binaries
out of source control, and preserve existing player progress in Studio updates.
