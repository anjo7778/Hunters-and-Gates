# Hunters & Gates — Complete Power Family Expansion

Expand the existing 74 power families and their 223 implemented abilities into complete, distinctive power systems with individual mastery progression, unique Transcendence, signature abilities, power fusion, selective Authority evolution and intelligent NPC usage.

Read the latest `main` roadmap, particularly Phase 2.5, and inspect the existing implementation before making changes.

Preserve existing abilities, stable IDs, saved progression, licensed assets, native SLR integration and the separate Hunter Society and visual development work.

The following requirements supersede earlier roadmap decisions where they conflict, particularly universal Authority eligibility and player-exclusive Authority Fragment possession. Update the relevant roadmap and design documentation to reflect these decisions without overwriting unrelated work.

## 1. Finish the existing starter-kit integration

Before expanding the power families:

- Finish verification of the existing 74-family implementation.
- Reconcile the development branch with the latest main.
- Preserve work from the Hunter Society and visual development branches.
- Resolve integration conflicts.
- Complete required tests and rendered gameplay verification.
- Follow the existing release and Test Studio delivery procedures.

Do not recreate the existing power platform or discard completed work.

## 2. Complete Power Design Catalogue

Create a detailed specification for every power family covering:

- Offensive abilities.
- Defensive abilities.
- Passive abilities.
- Movement abilities.
- Utility and support abilities.
- Crowd control and counterattacks.
- Signature attacks and ultimate abilities.
- Individual mastery progression.
- Unique Transcendence.
- Authority eligibility.
- Fusion compatibility.
- Compatible artifacts and equipment.
- NPC combat strategies.
- Models, animations, sounds and visual effects.
- Energy consumption, weaknesses, counters and limitations.

Research the original inspirations for anime-inspired powers where appropriate. Preserve their recognizable identity while adapting them to Minecraft.

Do not give every family identical abilities, mechanics or an arbitrary fixed number of abilities.

Some powers should naturally have larger movesets than others.

## 3. Six-stage individual mastery

Every power family must support six mastery stages:

| Mastery | Purpose |
|---|---|
| Beginner | Learn fundamental abilities. |
| Intermediate | Improve control and unlock additional techniques. |
| Advanced | Develop more complex applications. |
| Expert | Unlock specialized mechanics. |
| Master | Perfect advanced capabilities. |
| Transcendent | Fundamentally evolve how the power operates. |

Mastery must introduce meaningful gameplay mechanics rather than simply increasing damage, range or reducing cooldowns.

Keep mastery independent of Hunter rank, power rarity and Authority.

Implement:

- Persistent mastery progression for each acquired family.
- Individual ability unlock conditions.
- Training and combat-based progression.
- Family-specific mastery challenges.
- Appropriate progression from private training facilities when those become available.
- Protection against meaningless repetitive farming.
- Native System integration without introducing a duplicate XP, mana or progression economy.

An E-rank Hunter may possess exceptional mastery while having limited overall combat strength and energy capacity.

## 4. Large-scale signature abilities

Give applicable power families impressive high-level abilities that reflect their identity and original inspiration.

Potential examples:

| Power | Signature ability concept |
|---|---|
| Sans | Massive formations of Gaster Blasters inspired by Glitchtale. |
| Spirit Arsenal | Large coordinated formations of floating weapons. |
| Gate of Babylon | Dozens or hundreds of golden weapon portals. |
| Fire | Massive controlled firestorms and pillars of flame. |
| Ice | Glacial battlefields and enormous ice formations. |
| Lightning | Coordinated lightning storms and electrical networks. |
| Gravity | Multiple gravitational fields and controlled singularities. |
| Telekinesis | Simultaneous manipulation of numerous objects. |
| Earth | Large stone formations, walls and ground eruptions. |
| Water | Massive waves and water constructs. |
| Wind | Tornadoes and large-scale wind manipulation. |
| Plasma | Coordinated plasma beams and fields. |
| Ten Shadows | Coordinated summons and advanced summon combinations. |
| Necromancy | Organized undead armies. |
| Portals | Multiple interconnected combat portals. |
| Dimensional Manipulation | Battlefield-wide spatial distortion. |
| Time | Localized temporal domains. |
| Shrine | Advanced slashing domains. |
| Limitless | Advanced spatial defense and convergence attacks. |
| Saiyan | Advanced transformations and large-scale energy attacks. |
| Dragon | Powerful dragon transformations and breath attacks. |
| Barriers | Large protective domes and layered defenses. |
| Healing | Large allied recovery fields. |
| Creation | Complex functional constructs. |
| Adaptation | Persistent and evolving defensive adaptations. |

These are design directions, not restrictions on creativity.

Not every power needs a massive destructive ultimate. Defensive, healing, support and utility powers should be equally impressive in their own ways.

Use optimized shared controllers, efficient rendering, bounded collision calculations and controlled simulation for large-scale abilities.

Do not simply increase entity limits or spawn hundreds of independently ticking entities.

## 5. Complete Sans expansion

Expand Sans beyond the existing Bone Barrage, Shortcut, Gaster Blaster and initial Authority abilities.

### Gaster Blaster abilities

Implement:

- Twin Blasters.
- Quad Blasters.
- Crossfire.
- Blaster Barrage.
- Tracking Blasters.
- Blaster Shield.
- Counter Blaster.
- Orbital Blasters.
- Blaster Formation.
- Concentrated Judgment.
- Blaster Wall.
- Blaster Dome.
- Blaster Tunnel.
- Judgment Rain.

Blasters must support different offensive, defensive and autonomous behaviors.

### Glitchtale-inspired formations

Implement large formations containing dozens of simultaneously visible Gaster Blasters.

Start with a fully functional 4×6 wall of 24 blasters.

Each visible blaster must have:

- Its own skull position and orientation.
- Animated jaw movement.
- Charging effects.
- Visible and correctly aligned beams.
- Appropriate collision and damage behavior.
- Customizable appearance.

Support parallel, simultaneous, sequential, sweeping, converging and independently targeted firing.

The player should activate a formation through the native SLR skill system without manually placing individual blasters.

Allow ordinary player movement during charging and firing where appropriate.

### Optimized Blaster Formation Controller

Implement a shared server-authoritative formation controller managing:

- Individual positions and orientations.
- Formation geometry and spacing.
- Animation synchronization.
- Target acquisition and tracking.
- Beam collision and wall clipping.
- Damage calculations.
- Native mana consumption and cooldowns.
- Formation lifecycle and cleanup.

Do not remove existing safety limits indiscriminately.

Avoid uncontrolled overlapping damage and independently ticking entities for every visible blaster where shared simulation is sufficient.

### Provisional blaster capacities

| Mastery | Simultaneous capacity target |
|---|---|
| Beginner | 1 |
| Intermediate | 2–4 |
| Advanced | 4–8 |
| Expert | 8–16 |
| Master | 16–32 |
| Transcendent | 32–64 |
| Complete Authority | 64–128 |

These are provisional targets subject to actual balancing and performance verification.

Large manually activated formations may use different allocation budgets from persistent autonomous blasters.

### Bone manipulation

Implement:

- Bone Spikes.
- Bone Wall.
- Bone Prison.
- Bone Wave.
- Bone Armor.
- Blue Bones, with movement-sensitive damage.
- Bone Storm.
- Autonomous Bone Manipulation.

### Soul, gravity and movement

Implement:

- Blue Soul.
- Soul Slam.
- Gravity Reversal.
- Soul Immobilization.
- Chain Shortcut.
- Emergency Shortcut.
- Instinctive Dodge.
- Karmic Retribution.
- Judgment Domain.

### Transcendence — Absolute Judgment

At Transcendent mastery, Sans gains independent coordinated control of his powers.

Support:

- Autonomous offensive blasters.
- Automatic defensive blasters.
- Independent target tracking.
- Automatic repositioning.
- Projectile and attack interception.
- Counterattacks.
- Autonomous bone attacks.
- Instinctive dodging and eligible emergency teleportation.
- Simultaneous power usage while performing other actions.

Provide configurable offense/defense priorities, engagement range, target selection, maximum active constructs, mana reserves and manual overrides.

Massive attacks such as Blaster Wall should remain manually activated by default.

Do not summon an unnecessarily large army of blasters against weak opponents.

### Sans appearance

Preserve the existing licensed FXUndertale models, sounds and animations.

Integrate the separate appearance development branch.

Support customizable skull colors, eye glow, beams, bones, charging effects and particles, including black skulls and red glowing effects.

Do not replace high-quality existing assets with inferior placeholders.

## 6. Unique Transcendence for all 74 families

Every power family must have its own unique Transcendence.

Transcendence may involve:

- Autonomous manipulation.
- Physical transformation.
- Battlefield dominion.
- Advanced creation.
- Conceptual manipulation.
- Permanent evolution.
- Exceptional precision.
- New properties of the awakened power.

Examples:

| Power | Transcendence concept |
|---|---|
| Sans | Absolute Judgment |
| Fire | Primordial Flame |
| Lightning | Living Lightning |
| Gravity | Sovereign Gravity |
| Adaptation | Perfect Evolution |
| Spirit Arsenal | Infinite Blade Dominion |
| Illusions | Manifested Illusion |
| Regeneration | Eternal Body |
| Dimensional Manipulation | Absolute Space |
| Time | Temporal Sovereignty |
| Ten Shadows | Shadow Dominion |
| Telekinesis | Dominion of Matter |

Define actual gameplay mechanics for each Transcendence.

Do not make every power autonomous.

Not every Transcendence requires an active ultimate attack, transformation or new character animation.

Provide individual configuration controls only where relevant to the family.

## 7. Selective Authority eligibility

Revise the previous requirement that every family must receive an Authority.

All 74 families must have Transcendence, but true Authority should be reserved for selected exceptional powers.

Authority must represent something fundamentally beyond ordinary mastery.

Initial Authority candidates:

| Power | Proposed Authority |
|---|---|
| Sans | Authority of Judgment |
| Time | Authority of Time |
| Dimensional Manipulation | Authority of Dimensions |
| Reality | Authority of Reality |
| Gravity | Authority of Gravitation |
| Creation | Authority of Creation |
| Destruction | Authority of Destruction |
| Soul Manipulation | Authority of Souls |
| Probability | Authority of Fate |
| Adaptation | Authority of Evolution |
| Limitless | Authority of Infinity |
| Vector Manipulation | Authority of Vectors |
| Necromancy | Authority of Death |
| Divine Energy | Divine Authority |
| Ability Theft | Authority of Acquisition |
| Copy | Authority of Replication |

This is an initial candidate list, not an immutable restriction. Evaluate whether additional families genuinely deserve Authority based on their mechanics and evolution potential.

Ordinary powers such as Fire, Water, Earth and Lightning can remain extremely powerful at Transcendent mastery without possessing Authority.

Exceptional evolutions and compatible power fusions may unlock new Authority eligibility where explicitly designed.

Do not delete the 74 existing Authority abilities. Reclassify appropriate noneligible abilities as high-mastery signature abilities or ultimate techniques while preserving stable IDs and existing earned progression.

Keep Authority eligibility data-driven and individually configurable.

## 8. Authority Fragments

Introduce rare Authority Fragments as genuine artifacts that exist within the world.

They may be discovered through:

- Exceptional dungeon raids.
- Hidden gates.
- Powerful boss encounters.
- Dimensional expeditions.
- Rare treasure discoveries.
- Exceptional achievements.
- System quests.
- Ancient ruins and special encounters.
- Trading and Hunter auctions.

Authority Fragments must not be easily farmable ordinary materials.

### Fragment categories

| Fragment | Potential compatibility |
|---|---|
| Judgment | Sans |
| Space | Eligible spatial and dimensional powers |
| Time | Time |
| Dominion | Eligible Gravity, Telekinesis or Vector evolutions |
| Existence | Creation, Destruction and Reality |
| Soul | Soul Manipulation and Necromancy |
| Evolution | Adaptation |
| Fate | Probability |
| Replication | Copy and Ability Theft |
| Divine | Divine Energy and eligible divine evolutions |
| Unidentified | Attunable to an eligible power under defined conditions |

Compatibility alone must not grant Authority eligibility to an otherwise ineligible power.

Design fragment acquisition, ownership, trading, attunement and consumption with persistent records.

Possessing a fragment does not automatically unlock its powers.

Prevent duplication, unrestricted farming and bypassing progression through trading or fusion.

## 9. Partial and Complete Authority

Introduce two distinct stages beyond ordinary Transcendent mastery.

### Partial Authority

A compatible Hunter successfully harnesses a portion of an Authority Fragment.

Partial Authority may unlock:

- Limited Authority abilities.
- Unique passive effects.
- Advanced properties of an existing power.
- Temporary manifestations.
- Specialized combat mechanics.

Partial Authority does not automatically grant God-class Hunter rank.

### Complete Authority

A fully eligible Hunter completes the required progression, attunement and Authority trials.

Complete Authority should introduce fundamentally new capabilities rather than simply larger attacks or increased damage.

Define family-specific requirements and trials.

For example, Sans's Authority of Judgment must offer more than additional Gaster Blasters. It should introduce new judgment, soul manipulation and battlefield-control mechanics.

Reconcile the new Authority progression with the existing native System ownership and level-100 requirements. Preserve previously earned abilities through a safe migration.

Do not silently equate Authority ownership, Transcendence and Hunter rank.

## 10. NPC Authority and Authority Fragment ownership

Authority Fragments must not be exclusively reserved for the player.

Eligible NPCs may discover, own, trade and attempt to harness Authority Fragments.

NPCs may:

- Discover fragments during autonomous raids.
- Store fragments in their inventories.
- Sell fragments through auctions.
- Donate them to guilds.
- Purchase fragments from other Hunters.
- Research their properties.
- Attempt compatible Authority trials.
- Unlock Partial Authority when permitted.

Powerful NPCs with Partial Authority may become exceptional rivals.

Provide separate world configuration settings:

| Setting | Proposed default |
|---|---|
| NPC Authority Fragment discovery and ownership | Enabled |
| NPC fragment trading | Enabled |
| NPC Partial Authority | Enabled, extremely rare |
| NPC Complete Authority | Disabled |
| Authority eligibility | Selected exceptional powers |
| Authority eligibility through exceptional evolutions and fusions | Configurable |
| Authority Fragment rarity | Configurable |
| Per-family NPC Authority access | Configurable |

NPCs must still respect their power availability, mastery restrictions, compatibility, potential and resource limitations.

An NPC cannot obtain Sans through an Authority Fragment if Sans is configured as player-exclusive.

The default human NPC Hunter-rank ceiling remains X. Partial Authority does not bypass it.

Complete NPC Authority may be enabled explicitly as an optional exception, but must not automatically grant the unique player System or bypass the configured Hunter-rank ceiling. Any beyond-X NPC progression must require a separate explicit world-policy decision.

Integrate Authority discoveries with Hunter Society, guild competition, auctions, research and public news when discoveries are known.

Do not create a second NPC identity, inventory, economy or progression owner.

## 11. Multiple powers and power fusion

Implement support for:

- Multiple acquired powers.
- Independent mastery progression for each family.
- Combined attacks.
- Authored hybrid powers.
- Compatible fusion paths.
- Fusion-specific mastery.
- Fusion-specific Transcendence.
- Selective Authority eligibility for exceptional fusions.

Preserve access to original abilities where the fusion design permits.

Use data-driven compatibility rules and authored hybrid mechanics rather than implementing every mathematically possible combination.

Examples:

- Sans + Shadow Manipulation: shadow-infused blasters and bone constructs.
- Fire + Lightning: advanced Plasma manipulation.
- Gravity + Dimensional Manipulation: Singularity-based powers.
- Ice + Time: Eternal Stasis.
- Regeneration + Adaptation: advanced adaptive regeneration.

Fusions must have their own identities and limitations.

Prevent fusion, copying, ability theft or transformation from bypassing worldwide uniqueness, player exclusivity, NPC mastery restrictions or Authority eligibility.

## 12. Power availability and NPC mastery

Respect the existing roadmap's independent configuration systems.

### Power Availability

Support:

- Shared.
- Worldwide Unique.
- Player Exclusive.
- Disabled.
- Optional player reservation.

Exceptional anime-inspired powers such as Sans should remain player-exclusive by default unless the world owner enables NPC access.

### Awakening Probabilities

Support configurable player and NPC awakening weights, rarity pools and actual eligible probabilities.

Power rarity must remain independent of Hunter rank and maximum mastery.

### NPC Mastery Restrictions

Support:

- Restricted: Configurable maximum mastery below Transcendence.
- Balanced: Progression subject to individual natural potential and training.
- Unrestricted: Eligible NPCs can potentially reach all mastery stages.

Support global defaults and per-family overrides.

Newly added powers must automatically appear in configuration menus.

NPC behavior must adapt to the family, available abilities, mastery, resources, enemies, personality, teammates and combat circumstances.

Do not make NPCs randomly activate abilities without meaningful tactical decisions.

## 13. Power-specific artifacts and equipment

Design compatibility hooks for artifacts and equipment that enhance individual families.

Examples:

- Judgment Core for Sans.
- Thunderheart for Lightning.
- Singularity Core for Gravity.
- Dimensional Prism for spatial powers.
- Evolutionary Catalyst for Adaptation.
- Primordial Ember for Fire.
- Soul Resonator for soul-based powers.

Artifacts should introduce interesting optional mechanics, not only statistical bonuses.

Do not require equipment to use an awakened power.

Artifacts cannot bypass acquisition restrictions, mastery caps or Authority eligibility.

Coordinate item ownership, crafting, auctions and equipment progression with the main development work rather than introducing competing systems.

## 14. System integration and automation controls

Retain native SLR progression and the authoritative System.

Provide integration hooks for:

- Power mastery tracking.
- Ability loadouts.
- Power archives.
- Fusion compatibility.
- Authority Fragment attunement.
- Authority trials.
- Combat analysis.
- Training records.
- Suppression controls.
- Family-specific autonomous ability configuration.

Where applicable, autonomous ability settings should include:

- Offensive and defensive toggles.
- Target preferences.
- Engagement range.
- Maximum active summons or constructs.
- Minimum mana reserves.
- Ally protection.
- Manual overrides.
- Emergency behavior.

Do not create a duplicate System or progression economy.

Coordinate full UI and training-facility integration with the main development branch.

## 15. Assets, animations and visual effects

Reuse existing licensed assets, native Epic Fight animations, Weapons of Miracles movesets and procedural effects wherever appropriate.

Coordinate with the separate visual development branch.

Add family-specific:

- Summon models.
- Entity animations.
- Transformations.
- Charging effects.
- Beams.
- Projectiles.
- Auras.
- Impact effects.
- Sounds.
- Environmental effects.
- Customizable colors where appropriate.

Avoid unnecessary custom player animations.

High-level powers should remain compatible with ordinary walking, running, jumping and native combat wherever their mechanics permit.

Respect asset licenses and provenance.

Do not use unlicensed assets or bundle unnecessary donor mods.

## 16. Combat balancing and optimization

Balance every family across its complete progression.

Verify:

- Mana and energy consumption.
- Cooldowns.
- Damage and defenses.
- Targeting.
- Resistances and counters.
- Movement and collision.
- Summon limits.
- Authority interactions.
- Fusion interactions.
- NPC restrictions.
- Tournament suppression.
- Protected allies and civilians.
- Lifecycle cleanup.

Use shared formation controllers and optimized rendering for large-scale abilities.

Prevent uncontrolled overlapping damage, recursive effects, infinite resource generation, permanent unintended invulnerability and unbounded entity creation.

Test crowded battles involving multiple high-level Hunters and different power families.

Powerful abilities should feel genuinely powerful without making Minecraft unstable.

## 17. Verification and acceptance

Maintain a detailed implementation and verification matrix for all 74 families.

For each family, verify:

- Complete intended moveset.
- All six mastery stages.
- Unique Transcendence.
- Authority eligibility where applicable.
- Authority progression and trials where eligible.
- Fusion compatibility.
- NPC combat behavior.
- NPC mastery and availability restrictions.
- Actual models, animations and visual effects.
- Native SLR and Epic Fight compatibility.
- Save/reload.
- Lifecycle cleanup.
- Combat balance.
- Performance.

For large formations, test progressively larger sizes and record server tick time, client frame performance, memory usage and actual rendered gameplay.

For Sans, test 1, 4, 8, 16, 24, 32 and 64 blasters. Investigate 128 only after smaller formations pass.

Apply equivalent performance testing to large weapon formations, portal formations, summons, domains and other applicable powers.

Run compilation, JVM tests, native Minecraft GameTests, rendered client tests and performance checks.

Capture actual rendered evidence of signature abilities.

Do not mark a family complete solely because its catalogue entries compile, its starter abilities work or the server boots.

## 18. Development strategy

Implement and validate the shared mastery and evolution contracts before expanding all families.

Use multiple reference families:

- Sans for large formations, autonomous constructs and defensive interception.
- Fire for elemental progression.
- Spirit Arsenal for large weapon formations.
- Gravity for advanced battlefield control.
- Limitless for defensive and spatial mechanics.
- Ten Shadows for intelligent summon coordination.
- Regeneration for passive and recovery-focused progression.
- Saiyan for transformations.
- Time for conceptual manipulation and Authority trials.

Once the framework is proven, expand the remaining families in manageable waves.

Keep the existing parallel development responsibilities intact:

**Codex:** Individual power families, abilities, mastery content, unique Transcendence, Authority mechanics, fusion content and associated power assets.

**Main development:** Shared gameplay systems, Hunter Society, authoritative progression contracts, world simulation, property and training facilities, economy and world integration.

**Visual development:** Shared visual effects, appearance, rendering and customization.

Coordinate overlapping changes. Do not overwrite unrelated work or introduce duplicate authoritative systems.

The final objective is 74 genuinely complete and distinctive power families, each with its own mastery and Transcendence, while reserving true Authority for exceptional eligible powers.

Continue until the implementation and verification requirements are satisfied, reporting any remaining blockers honestly.