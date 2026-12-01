# Hunters & Gates development scope

This records the accepted direction separately from implementation status.
The first implementation is the player-power alpha described in POWERS_ALPHA.md.
The published active pack is `0.3.0-alpha.1`; the combined native hunter growth
and combat source candidate is `0.4.0-alpha.1` and has separate promotion gates.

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

## 1. First playable power slice — shipped 0.2.0-alpha.2 baseline

- Native skill registration, mana/cooldown ownership and saved player family.
- Sans: bones, manual short teleport and one charged blaster.
- Lightning: reinforcement and a limited chain attack.
- Spirit Arsenal: a small coordinated floating-weapon formation.
- Kinetic: verified guard-energy storage and an aimed release.
- Native GameTests, reproducible build and a verified permanent prerelease.
- Managed Test Studio delivery code, hashed addon/dependency pins and journaled rollback.
- Studio 0.5.1 is published and the eight-mod alpha pack is active in the shared
  `MTS-Hunters-and-Gates` Prism instance.
- The 0.2.0-alpha.2 baseline added actionable awakening/help/status feedback and
  regression coverage for first-use commands and shared-instance delivery.
- A disposable, rendered Minecraft client check must pass alongside native
  GameTests before the next powers release is published. The verified release
  must then be pinned and pass the distributable-pack compatibility check.

Phase 1 shipped item-model effects. The published 0.3.0-alpha.1 platform replaces
those prototypes with licensed animated Sans constructs and three Quaternius
weapon meshes. Its source, tests and promotion gates are described below.
Automated rendered-client evidence is kept separate from human physical-input
playtesting and acceptance of camera/combat feel.

## Power platform waves — current implementation status

The [platform contract](POWER_PLATFORM.md) and [asset library](../asset-library/)
are the foundation for 100–200 families. Current capacity is 256. All 74 requested
families have stable catalog entries and an Authority route. Only four are
enabled for awakening; entries alone are not implemented powers.

| Milestone | Implemented | Remaining gate |
|---|---|---|
| Shared engine | Immutable validated JSON catalog; 15 reusable operations; native player resources; lifecycle/allocation limits | Live definition sync/reload, wider operator-specific visual presets and large-battle profiling |
| Sans | Existing bones/loaded-ground Shortcut/charged wall-clipped beam; extracted animated skull, bone, eyes and charge/fire audio; no donor mod/items; alignment reviewed in actual Minecraft captures | Human camera/audio/combat acceptance; no claim that every Undertale ability exists |
| Lightning | Original attribute mantle and protected chain damage; emissive aura/arcs | Dedicated sound pass and human crowded-combat polish |
| Spirit Arsenal | Original orbit/retract/release collision behavior; three CC0 3D blades | Weapon variety, family-specific formation upgrades, crowded-fight review |
| Kinetic | Existing confirmed vanilla/Epic guard accumulation, deduplication, decay and discharge; expanding shockwave | Human Epic Fight/WoM weapon-and-guard playtest, broader NPC guard contract |
| NPC integration candidate | Stable native profile family/cooldowns; one growth-owned hidden ceiling; earned progression to X; native fatigue/action hook for Sans, Lightning and Spirit Arsenal; native target/team protection | Rendered-client evidence, native Kinetic guard contract, broader squad tactics and encounter balance |
| Delivery | Existing immutable release, exact source gates, hashed pack pin and Studio rollback protocol retained; licensed notices verified in the JAR | Promote only after build, GameTests and rendered client pass for exact source, then test released pack/Studio sync |

The suite includes JVM rule tests, native GameTests with and without optional
Hunter Society, and rendered player/NPC fixtures with save/rejoin. Record the
actual completed run and source before calling any release verified. Performance
evidence is a bounded cast-spam check and capped-client frame intervals, not a
claim that 200 simultaneous families run smoothly.

| Wave | Families / scope | Acceptance before enabling |
|---|---|---|
| 1 | Fire, Water, Earth, Wind, Ice, Nature, Healing, Barriers, Reinforcement | Distinct licensed visuals/sounds; native costs; target/ally/wall tests; rendered player and NPC fixtures |
| 2 | Lava, Crystal, Weather, Super Strength, Super Speed, Regeneration, Poison, Ki, Chakra, Nen, Light, Darkness, Plasma, Absorption | Reuse verified operators, avoid native SLR duplicates, balance against all four initial families |
| 3 | Teleportation, Portals, Gravity, Magnetism, Telekinesis, Spirit Contract, Beast Summoning, Puppet Master, Weapon Projection, Weapon Morphing, Gate of Babylon | Loaded-dimension/ownership/navigation budgets, summon lifecycle, distinct coherent meshes and effects |
| 4 | Bloodcraft, Adaptation, Ultra Instinct, Predator, Soul Manipulation, Necromancy, Cursed Energy, Shrine, Illusions, Telepathy, Mind Manipulation, Ten Shadows | Native guard/target/AI contracts, resistances, agency/control limits, NPC resource parity |
| 5 | Saiyan, Phoenix, Dragon, Devil, Angel, Titan, Elemental Body, Beast Transformation, Destruction, Creation, Divine Energy | Licensed rigs/forms, Epic Fight/WoM skeleton compatibility, transformation cleanup and no borrowed native progression |
| 6 | Vector Manipulation, Limitless, Dimensional Manipulation, Time, Probability, Reality, Copy, Ability Theft, Sealing, Reflection, Intangibility, Purification, Nullification | Server-authoritative constraints, bounded interactions/copy rules, multiplayer and performance coverage |
| Authority evolution | Every family, including all four initial families | Native progression/evolution contract; every family can reach God-class; player-only transcendence beyond NPC X ceiling; functional and rendered tests |

Each enabled family needs: an ability kit and native progression mapping; a full
licensed visual/sound set; player/NPC targeting/resources; lifecycle and failure
tests; compilation/GameTests; rendered gameplay review; crowded-battle metrics;
and an immutable verified release consumable by Studio. Acquisition research
continues per wave and can mix high-quality assets from multiple sources.

## 2. Combat, appearance and movement baseline — planned

The full-pack development fixture now includes hash-pinned WoM 2.0.178 with
Epic Fight 21.17.3.1; WoM is not in the active eight-mod pack. Finish testing the
Epic Fight/WoM/SLR combination before promotion, then add parkour. Verify normal
walking, running, turning, weapon transitions, spell use, narrow interiors and
camera behavior. Integrate the standalone 8K skin and custom torso/chest geometry
against the selected Epic Fight skeleton before adding unrelated graphics mods.

## 3. Hunter society — native growth and combat integration candidate

The branch now extends existing Hunter Society character records with stable
hidden potential, earned training, rare capacity unlocks and delayed public rank
evaluation. Identity follows the native hunter profile rather than a presence
entity. Inline native persistence keeps growth, family, cooldowns and activity
checkpoints together; duplicate observations do not award native XP or extension growth twice, and
malformed extensions are preserved in quarantine without replacing the character.

First enrollment waits for native bootstrap, population migrations, canonical
initialization and initial world history to finish. Existing native outcomes are
checkpointed. Native classes, mastery, equipment, injuries, scheduling and combat
AI retain their ownership; the extension projects earned numeric power through
native recalculation. These changes are not yet a new active pack release.

The optional combat adapter now offers Sans, Lightning and Spirit Arsenal powers
inside the native decision window, after canonical-vessel priority. It uses
native fatigue and global-action pacing, protected native targets and shared
effects with validated aim, own-stat damage and lifecycle cleanup. First binding
adopts valid legacy family/cooldown data and reconciles initial potential into
the native growth authority. Kinetic remains assigned but cannot release until
a native blocked-hit/guard-energy contract is verified.

Human ranks are E, D, C, B, A, S, SS, SSS, EX and X. Starting strength, current
strength, registered rank and fixed potential are different values. No NPC gains
a limitless System or scales automatically to the player. Native rank fields
retain E..S, with higher extension ranks represented through numeric power.
Only the player has the planned path beyond the human ceiling to God.

See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md) for provisional balance,
native growth and validation boundaries, and
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) for the implemented combat
contract. Compilation/JUnit, the combined native runtime and the separate run with
Hunter Society absent passed locally; rendered-client verification remains pending.
Broader squad tactics, additional family kits, expanded encounter/loot mappings,
visible extended ranks, balance and physical client/population testing remain.
The current candidate does not declare all of Phase 3 complete.

Additional combat, visual, city, economy and gate mods are tracked separately in
[MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md), with their Phase 2/4 placement,
dependencies and candidate status. Their availability does not mark Phase 3 done.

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

## Later power candidates — not part of the initial build

Bloodcraft, spatial manipulation, marked teleportation, resonance, seals/wards and
other selected coherent families. Rarity describes the kind of power; rank and
potential determine its strength. New effects should plug into the same native
System, not introduce another XP economy or skill tree.

## Evidence standards

Compilation, rule tests, native GameTests, pack startup and client playtesting are
different checks. Report each honestly. Never replace missing visual/gameplay
evidence with a successful server boot. Keep test worlds and third-party binaries
out of source control, and preserve existing player progress in Studio updates.
