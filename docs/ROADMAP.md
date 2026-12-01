# Hunters & Gates development scope

This records the accepted direction separately from implementation status.
The first implementation is the player-power alpha described in POWERS_ALPHA.md.
The published active pack is `0.3.0-alpha.1`; the combined native hunter growth
and combat/settings source candidate is `0.4.0-alpha.1` and has separate promotion gates.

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
| Kinetic | Confirmed player guards and native NPC block reactions; bounded charge, decay and target-directed release; native defense countdown restored; expanding shockwave | Human Epic Fight/WoM weapon-and-guard playtest and natural NPC encounter balance |
| NPC integration candidate | Stable native profile family/cooldowns and earned mastery; capture before presence removal; growth-owned hidden ceiling and progression to X; native fatigue/action hook for all four implemented families; selective cap enforcement and target/team protection | Broader squad tactics, encounter balance and release promotion |
| World settings candidate | Creation/ESC editor; separate availability, eligible odds and NPC mastery; typed saved ownership and owner-only revisioned edits; legacy preservation | Full old-world ownership reconciliation, crash recovery, fusion controls, physical playtesting and release promotion |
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
| Authority evolution | Every family, including all four initial families | Native progression/evolution contract; every family has a player God-class route; power-specific Transcendent mastery is distinct from player-only progression beyond the NPC X rank ceiling; functional and rendered tests |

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

## 2.5. Power catalogue, mastery and awakening policy — partial implementation candidate

This phase extends the existing data-driven [power platform](POWER_PLATFORM.md);
it does not introduce a second System, mana/cooldown owner, XP economy or custom
player combat-animation pipeline. The existing family IDs, native skills and
saved progression must remain compatible. The source candidate now implements
availability, eligible player/NPC draws, persistent typed ownership, six earned
NPC mastery stages and world-creation/ESC settings. The four existing kits remain
the only enabled families; managed NPC Kinetic now has confirmed native guards
and native AI release, with new assignments limited to native classes that can block. The active pack retains its published behavior until
promotion. See [POWER_POLICY.md](POWER_POLICY.md) for implemented rules, validation
boundaries and the older-world unique-ownership safeguard.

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
  powers have zero NPC awakening probability by default. The candidate uses raw
  player rarity weights of 6000/2500/1000/400/100 and NPC weights of
  7000/2400/500/95/5. These represent the full-pool proposals of player
  60%/25%/10%/4%/1% and an opted-in NPC restricted pool of 0.05%; actual odds
  renormalize over nonempty eligible groups. The editor exposes individual family
  weights and the resulting eligible random odds. Filter unavailable/claimed/reserved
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

The candidate provides the same persistent world policy through the fourth
world-creation tab and ESC > Hunters & Gates Settings, with Power Availability,
Awakening Odds and NPC Mastery pages. The Power Fusion page remains planned. Changing future
availability or probabilities must not reroll existing hunters. Apply mastery
restriction changes safely to existing NPCs without granting free progression.
The server validates edits by the integrated owner's UUID and revision; LAN
operator permission does not grant world ownership. Stale edits preserve the
draft until explicit Reload. Dedicated-server editing is outside this
singleplayer-first scope. Planned catalog rows are visible but inactive.

Keep the existing parallel work split: main gameplay development owns shared
engine contracts, progression, policy/settings and NPC integration; Codex power
work owns individual family designs/abilities, models and entity animations;
resource-pack work owns visual assets, glow/particle/beam presets and color
customization. Validate Sans as a reference family before scaling the new
contracts to every enabled family. Keep the existing asset-license, native
GameTest, rendered-client and release promotion gates. No catalogue-only entry
counts as a finished power.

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

The optional combat adapter now offers Sans, Lightning, Spirit Arsenal and Kinetic powers
inside the native decision window, after canonical-vessel priority. It uses
native fatigue and global-action pacing, protected native targets and shared
effects with validated aim, own-stat damage and lifecycle cleanup. First binding
adopts valid legacy family/cooldown data and reconciles initial potential into
the native growth authority. Kinetic observes actual SLR block reactions, stores
bounded transient energy and releases it through normal native AI. The adapter
also restores the native defensive countdown suppressed by managed presence AI,
without running a second action loop.

Human ranks are E, D, C, B, A, S, SS, SSS, EX and X. Starting strength, current
strength, registered rank and fixed potential are different values. No NPC gains
a limitless System or scales automatically to the player. Native rank fields
retain E..S, with higher extension ranks represented through numeric power.
Only the player has the planned path beyond the human ceiling to God.

See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md) for provisional balance,
native growth and validation boundaries, and
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) for the implemented combat
contract. Compilation/JUnit, the combined native runtime and the separate run with
Hunter Society absent passed locally. The rendered fixture checks a normal native
NPC cast, damage and save/rejoin; CI evidence is recorded per source revision in
[PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5).
Broader squad tactics, additional family kits, expanded encounter/loot mappings,
visible extended ranks, balance and physical client/population testing remain.
The current candidate does not declare all of Phase 3 complete.

Additional combat, visual, city, economy and gate mods are tracked separately in
[MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md), with their Phase 2/4 placement,
dependencies and candidate status. Their availability does not mark Phase 3 done.

The source candidate now enforces Phase 2.5 availability, typed worldwide
ownership, eligible awakening draws and NPC mastery through the native bridge.
Existing families and earned mastery are preserved. Older worlds without a
complete ownership index block new unique grants; corrupt saves are preserved
in quarantine. Normal save/rejoin is covered, not crash-atomic transactions
across native/player/chunk files. Power-mastery stages remain distinct from
Hunter rank and do not introduce another progression or resource owner.
Family-specific Transcendence, fusion, the remaining power kits and broader
society behavior remain planned.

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
