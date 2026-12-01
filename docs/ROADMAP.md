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
| NPC foundation | Saved family/independent hidden ceiling; X maximum policy; native target/resource adapter fails closed when mana state is absent | Verified native NPC mana/cooldown/guard bridge, autonomous teamwork and actual expanded-rank progression |
| Delivery | Existing immutable release, exact source gates, hashed pack pin and Studio rollback protocol retained; licensed notices verified in the JAR | Promote only after build, GameTests and rendered client pass for exact source, then test released pack/Studio sync |

The current local regression suite comprises 24 JVM tests, 40 Minecraft GameTests
and a rendered client with 116 behavioral steps/10 frame captures. Record the
actual run and source before calling any release verified. Performance evidence
is a bounded cast-spam check and capped-client frame intervals, not a claim that
200 simultaneous families run smoothly.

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

## V. Resource packs and visual identity — parallel development track

This track runs alongside gameplay and power development, not after the entire
world is complete. The visuals branch is `development/visuals`. See
[Visuals workspace and integration contract](../visuals/README.md).

| Stage | Scope | Initial status |
| --- | --- | --- |
| V1 | Shared emissive/tintable material and effect profile contract | Data, cast snapshot API and shared renderer; native Sans integration verified |
| V2 | Power Appearance Studio: presets, independent colors, per-player saved cosmetics | Standalone preview + native editor/save protocol verified in rendered client |
| V3 | Power-specific beams, particles, trails and impact effects | Static/animated galleries and actual Sans beam/charge hookup verified |
| V4 | Match ability effects to Codex's models, native animations and licensed sounds | FxUndertale model tint, Crimson beam, bone emission and Shortcut sync tests passed; Soul/eye pending |
| V5 | Gate visuals by rank and type, readable threat telegraphs | Base/Omega/stabilization galleries and read-only inspection verified; native gate hook pending |
| V6 | Equipment materials, rarity effects and accessories | Independent appearance catalog, attached rune/socket masks and preview candidate; equipment provider pending |
| V7 | Modern-world roads, architecture, shops and interiors | Planned |
| V8 | Gate-world and dungeon environmental textures | Planned |
| V9 | Visual polish and icons for the native SLR/SLS UI | Planned |
| V10 | Verified third-party resource overrides | Planned |
| V11 | Iris/shader/no-shader compatibility and optional lighting/bloom | Planned |
| V12 | Low, Balanced, High and Cinematic presets; client/performance regression evidence | Local shared-renderer quality preference implemented; performance tests pending |

Sans is the reference implementation: classic, crimson/black, void, divine,
frost and free custom colors. Independent skull material, eye, charge, beam
core, beam glow, aura, bone material/glow, soul aura and shortcut trail colors.
Changing colors is cosmetic only: native mana, cooldown, rank, skills, damage,
awakening, and mechanical warning colors are unchanged. Dark materials use
contrasting emissive accents, not an assumption that black emits light. No
grinding or rank prerequisite for cosmetic colors. Preserve the existing
SLR/SLS status and skill interfaces, and reuse the approved HD skin renderer.

Core visual assets needed by abilities belong in the addon at integration time.
Optional environment/compatibility packs remain separately installable.
No third-party models, textures, sounds or binaries may be copied without an
asset-level license/attribution check. Codex owns combat and animated assets;
this track owns visual profile data, original effect textures, appearance UI,
and client presentation. The main gameplay track owns simulation and progression.
Use pull requests and a shared appearance adapter contract rather than
concurrent edits to combat files. Compilation or a successful server boot does
not prove effect rendering, shader compatibility or physical-input playability.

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
