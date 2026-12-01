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
| Authority evolution | Every family, including all four initial families | Native progression/evolution contract; every family has a player God-class route; power-specific Transcendent mastery is distinct from player-only progression beyond the NPC X rank ceiling; functional and rendered tests |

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

## 2.5. Power catalogue, mastery and awakening policy — planned

This phase extends the existing data-driven [power platform](POWER_PLATFORM.md);
it does not introduce a second System, mana/cooldown owner, XP economy or custom
player combat-animation pipeline. The existing family IDs, native skills and
saved progression must remain compatible. The alpha's current awakening weights
and enabled families remain unchanged until the new policy is implemented and
tested.

| Subphase | Accepted scope |
|---|---|
| 2.5.1 | Shared ability and progression contracts, native integration and validation |
| 2.5.2 | Per-family rarity, awakening probabilities, availability, exclusivity and world ownership |
| 2.5.3 | A Power Design Catalogue specifying each family's active/passive abilities, offense, defense, mobility, unlocks, costs, limits, targeting and visuals |
| 2.5.4 | Six power mastery stages and independently configurable NPC mastery restrictions |
| 2.5.5 | Unique, family-specific Transcendent mastery mechanics, independent of Hunter rank |
| 2.5.6 | Dual awakening, power combinations, fusion eligibility, hybrid abilities and fusion mastery |
| 2.5.7 | Bounded autonomous summons, attacks, defense, targeting and player overrides where appropriate |
| 2.5.8 | Licensed/reused animations and resource-pack effects, family-specific visuals and configurable colors |
| 2.5.9 | World-creation and in-game settings, persistence, balance and compatibility tests |

### Power availability and awakening probabilities

Keep three independent controls: **who can possess a power**, **how likely an
eligible awakening is to produce that power**, and **how far an NPC can master it**.
Use the shared catalogue as the source of truth; new families automatically appear
in the settings rather than requiring bespoke UI code.

- Per-family availability modes: Shared (multiple holders), Worldwide Unique
  (one holder across the entire save, including unloaded dimensions and NPCs),
  Player Exclusive (NPC-ineligible), and Disabled (not available for new
  acquisition). Optional player reservation prevents an NPC from claiming an
  eligible unique power before the player's awakening. NPC access is explicitly
  opt-in for restricted/anomalous families.
- Ordinary families such as Fire, Ice and Gravity are shared by default.
  Sans and selected exceptional anime-inspired powers default to Player
  Exclusive; if NPC access is enabled, the user can choose worldwide uniqueness
  or shared ownership separately. The unique player System itself is never
  available to NPCs.
- Configurable player/NPC awakening weights and rarity distributions are
  separate from starting rank, current strength and hidden potential. Restricted
  powers have zero NPC awakening probability by default. As initial balancing
  proposals (not current runtime values), use player rarity pools of 60% Common,
  25% Uncommon, 10% Rare, 4% Epic and 1% Restricted/Anomalous; an opted-in NPC
  restricted pool may start at 0.05%. Expose individual family weights within
  each pool and the resulting eligible odds. Filter unavailable/claimed/reserved
  entries before drawing; define deterministic fallback for empty pools.
- For the singleplayer owner, support random awakening, random awakening in a
  chosen rarity, choosing an eligible starting family and reserving a unique
  family. The planned ordinary player start is E-rank regardless of rarity;
  NPC starting ranks vary independently of their powers.
- Persist unique ownership and validate acquisition server-side across awakening,
  reawakening, copying, theft and fusion. Do not let hybrid acquisition bypass a
  restricted or unique component's policy. Do not silently replace or remove
  powers already owned when future-awakening settings change; handle legacy
  conflicts and any explicit ownership reset separately.

### NPC mastery restrictions

Expose a world-wide default (Balanced) and a per-family override (inherit global
by default, with exceptional/anime-inspired families eligible for explicit
Restricted presets). The setting is separate from availability and awakening
weight; enabling an NPC family does not automatically grant unlimited mastery.

| Mode | NPC behavior |
|---|---|
| Restricted | Configurable mastery cap: Beginner, Intermediate, Advanced, Expert or Master. Abilities above the cap, including Transcendent abilities, cannot be unlocked or used. |
| Balanced | Full family progression subject to the NPC's individual natural potential, training, resources and energy capacity; Transcendent mastery is possible for sufficiently capable NPCs. |
| Unrestricted | No natural power-mastery ceiling; NPCs may earn all family mastery levels including Transcendent, with normal unlock, energy, cooldown and combat rules still enforced. |

None of these NPC mastery settings restrict the player. Even Unrestricted NPCs
remain subject to the human X **Hunter rank** ceiling, the unique player System
policy and ordinary native resource/AI constraints. Transcendent **power mastery**
does not confer God rank or the player-only beyond-X Authority path. Persist earned
mastery separately from the configured effective cap; lowering a cap suspends
higher abilities rather than silently erasing earned progress. Enforce the cap
on AI casts, autonomous abilities, passive effects, fusion and all other ability
activation paths; cancel newly disallowed ongoing effects safely.

### Individual power mastery and Transcendence

Use Beginner, Intermediate, Advanced, Expert, Master and Transcendent as the
shared mastery vocabulary, mapped into the existing authoritative progression
model. Each family has its own unlock progression, limitations and fundamentally
different maximum-mastery mechanics, not just damage/cooldown increases and not
universal automation. Transcendence may express autonomy, transformation,
dominion, evolution, creation or conceptual control according to the family.

For example, Sans may progress from manual blaster firing to shielding,
interception, counterattack and independent coordinated blaster offense/defense
at Transcendent mastery. Fire may instead evolve into primordial flames, and
Spatial Manipulation into advanced control of distance and portals. These are
design targets, not implemented abilities. Define each family's final kit,
including any optional automation controls, resource reserves, target filtering,
summon limits and suppression compatibility, in the Power Design Catalogue.
Preserve normal locomotion and native combat animations; reuse compatible
animations, animate summons procedurally and add licensed entity art/effects
only where necessary. No unnecessary custom player casting/locomotion animations.

### Settings and integration

Provide the same persistent world policy through world creation and
ESC > Hunters & Gates Settings, with separate Power Availability, Awakening
Probabilities, NPC Mastery Restrictions and Power Fusion pages. Changing future
availability or probabilities must not reroll existing hunters. Apply mastery
restriction changes safely to existing NPCs without granting free progression.
Use server-authoritative validation and world-owner permissions; these are
planned interfaces, not currently available menus.

Keep the existing parallel work split: main gameplay development owns shared
engine contracts, progression, policy/settings and NPC integration; Codex power
work owns individual family designs/abilities, models and entity animations;
resource-pack work owns visual assets, glow/particle/beam presets and color
customization. Validate Sans as a reference family before scaling the new
contracts to every enabled family. Keep the existing asset-license, native
GameTest, rendered-client and release promotion gates. No catalogue-only entry
counts as a finished power.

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
Phase 3 implements the persistent ownership, eligible awakening draws and NPC
mastery-policy enforcement specified in Phase 2.5 through the native NPC bridge;
no parallel progression or resource owner.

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
| V6 | Equipment materials, rarity effects and accessories | Catalog, UV material/emission, weapon sweep and preview automated tests passed; equipped hooks pending |
| V7 | Modern-world roads, architecture, shops and interiors | Expanded city/interior pack native checks passed; managed delivery and city-provider integration pending |
| V8 | Gate-world and dungeon environmental textures | Ten original material palettes (40 textures), combined native resource and fixture checks passed; actual gate-world mapping pending |
| V9 | Visual polish and icons for the native SLR/SLS UI | Original atlas, exact-JAR native resolver, packaging and actual equipped-window rendering tests passed; full skill-list navigation/human acceptance pending |
| V10 | Verified third-party resource overrides | SLR, Forgeworks and ten Epic Fight/WoM skill icons verified; three Hunter Society mount resources candidate; Dungeon Expansion entity atlases deliberately excluded |
| V11 | Iris/shader/no-shader compatibility and optional lighting/bloom | Explicit shader-free baseline evidence and test matrix prepared; Iris and real shader runs pending |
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
