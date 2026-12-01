# Complete power design catalogue

This is the authored target for the 74-family expansion. **A design entry is not an implemented or verified power.** Actual status and proof are tracked in [EXPANSION_STATUS.md](EXPANSION_STATUS.md). Existing IDs, earned unlocks, native resources, SLR controls, Epic Fight/WoM combat and both shared development lanes remain authoritative.

B/I/A/E/M/T denote the six independent mastery stages. Each stage must change available tactics; neither Hunter rank nor awakening rarity grants it. Existing native costs and cooldowns are retained for registered skills. New fundamentals provisionally use LOW, control/support MEDIUM, sustained fields HIGH, and signatures APEX native cost bands; exact per-skill durations, costs, cooldowns and outcome tests must be recorded with implementation. These provisional bands are not balance acceptance.

Every family keeps ordinary native movement and weapon combat. A family with no dedicated movement technique grants no unrelated dash. Utility/support/control can be its primary offensive contribution instead of an invented damage spell. Artifacts are optional, cannot grant a family or bypass mastery/availability/Authority, and must use the shared item/inventory/economy owners.

Large attacks use bounded shared controllers, loaded terrain, native friendly-fire/visibility and a shared per-victim exposure budget. No arbitrary world-block replacement, permanent unowned entities, rewards from temporary summons, infinite reflection or free resource loops are permitted.

Every family has authored mastery milestones in `mastery_challenges.json`. New moves must receive individual unlock prerequisites and family-specific native outcome proofs; full six-stage playthrough remains an acceptance requirement. Native System/archive/training adapters expose the existing owner records, not a second progression economy.

True Authority is initially limited to the 16 routes below. All existing `_authority` skill IDs remain; noneligible ones become signatures/ultimates. Legacy earned techniques do not silently create new Partial/Complete Authority ownership. Fragments, attunement and trials are separate from mastery and rank.

## Sans

**Identity and unique Transcendence — Absolute Judgment.** Coordinate independent offensive and defensive skulls, bone hazards and eligible evasions while the actor moves or attacks. Allocate a small threat-appropriate persistent squad, track targets independently, intercept real threats, obey reserve/priority controls, and leave massive wall attacks manual by default.

**Existing registered techniques (preserved):** Bone Barrage (`bone_barrage`, LOW, 60 ticks); Hunter Shortcut (`shortcut`, LOW, 100 ticks); Gaster Blaster (`gaster_blaster`, HIGH, 240 ticks); Hunter Sans Authority (`sans_authority`, APEX, 600 ticks); Blaster Wall (`sans_blaster_wall`, APEX, 280 ticks); Hunter Twin Blasters (`sans_twin_blasters`, LOW, 100 ticks); Hunter Quad Blasters (`sans_quad_blasters`, MEDIUM, 130 ticks); Hunter Crossfire (`sans_crossfire`, MEDIUM, 140 ticks); Hunter Blaster Barrage (`sans_blaster_barrage`, HIGH, 200 ticks); Hunter Tracking Blasters (`sans_tracking_blasters`, HIGH, 180 ticks); Hunter Blaster Shield (`sans_blaster_shield`, HIGH, 220 ticks); Hunter Counter Blaster (`sans_counter_blaster`, MEDIUM, 180 ticks); Hunter Orbital Blasters (`sans_orbital_blasters`, HIGH, 240 ticks); Hunter Blaster Formation (`sans_blaster_formation`, APEX, 280 ticks); Hunter Concentrated Judgment (`sans_concentrated_judgment`, APEX, 260 ticks); Hunter Blaster Dome (`sans_blaster_dome`, APEX, 320 ticks); Hunter Blaster Tunnel (`sans_blaster_tunnel`, APEX, 340 ticks); Hunter Judgment Rain (`sans_judgment_rain`, APEX, 440 ticks); Hunter Bone Spikes (`sans_bone_spikes`, LOW, 110 ticks); Hunter Bone Wall (`sans_bone_wall`, HIGH, 200 ticks); Hunter Bone Prison (`sans_bone_prison`, HIGH, 220 ticks); Hunter Bone Wave (`sans_bone_wave`, MEDIUM, 160 ticks); Hunter Bone Armor (`sans_bone_armor`, MEDIUM, 200 ticks); Hunter Blue Bones (`sans_blue_bones`, HIGH, 220 ticks); Hunter Bone Storm (`sans_bone_storm`, APEX, 300 ticks); Hunter Autonomous Bone Manipulation (`sans_autonomous_bone_manipulation`, APEX, 280 ticks); Hunter Blue Soul (`sans_blue_soul`, MEDIUM, 160 ticks); Hunter Soul Slam (`sans_soul_slam`, HIGH, 180 ticks); Hunter Gravity Reversal (`sans_gravity_reversal`, HIGH, 220 ticks); Hunter Soul Immobilization (`sans_soul_immobilization`, HIGH, 200 ticks); Hunter Chain Shortcut (`sans_chain_shortcut`, HIGH, 220 ticks); Hunter Emergency Shortcut (`sans_emergency_shortcut`, HIGH, 300 ticks); Hunter Instinctive Dodge (`sans_instinctive_dodge`, HIGH, 220 ticks); Hunter Karmic Retribution (`sans_karmic_retribution`, HIGH, 260 ticks); Hunter Judgment Domain (`sans_judgment_domain`, APEX, 360 ticks); Hunter Absolute Judgment (`sans_absolute_judgment`, APEX, 800 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Twin Blasters | offense | Registered `sans_twin_blasters`; full family acceptance pending |
| Intermediate | Quad Blasters | offense | Registered `sans_quad_blasters`; full family acceptance pending |
| Intermediate | Bone Spikes | control | Registered `sans_bone_spikes`; full family acceptance pending |
| Intermediate | Bone Armor | defense | Registered `sans_bone_armor`; full family acceptance pending |
| Advanced | Crossfire | offense | Registered `sans_crossfire`; full family acceptance pending |
| Advanced | Blaster Barrage | offense | Registered `sans_blaster_barrage`; full family acceptance pending |
| Advanced | Tracking Blasters | offense | Registered `sans_tracking_blasters`; full family acceptance pending |
| Advanced | Blaster Shield | defense | Registered `sans_blaster_shield`; full family acceptance pending |
| Advanced | Counter Blaster | counter | Registered `sans_counter_blaster`; full family acceptance pending |
| Advanced | Bone Wall | control | Registered `sans_bone_wall`; full family acceptance pending |
| Advanced | Bone Prison | control | Registered `sans_bone_prison`; full family acceptance pending |
| Advanced | Bone Wave | offense | Registered `sans_bone_wave`; full family acceptance pending |
| Advanced | Blue Bones | control | Registered `sans_blue_bones`; full family acceptance pending |
| Advanced | Blue Soul | control | Registered `sans_blue_soul`; full family acceptance pending |
| Advanced | Soul Slam | control | Registered `sans_soul_slam`; full family acceptance pending |
| Expert | Orbital Blasters | offense | Registered `sans_orbital_blasters`; full family acceptance pending |
| Expert | Blaster Formation | offense | Registered `sans_blaster_formation`; full family acceptance pending |
| Expert | Concentrated Judgment | offense | Registered `sans_concentrated_judgment`; full family acceptance pending |
| Expert | Gravity Reversal | control | Registered `sans_gravity_reversal`; full family acceptance pending |
| Expert | Soul Immobilization | control | Registered `sans_soul_immobilization`; full family acceptance pending |
| Expert | Chain Shortcut | movement | Registered `sans_chain_shortcut`; full family acceptance pending |
| Expert | Emergency Shortcut | movement | Registered `sans_emergency_shortcut`; full family acceptance pending |
| Expert | Instinctive Dodge | defense | Registered `sans_instinctive_dodge`; full family acceptance pending |
| Expert | Karmic Retribution | passive | Registered `sans_karmic_retribution`; full family acceptance pending |
| Master | Blaster Wall | offense | Registered `sans_blaster_wall`; full family acceptance pending |
| Master | Blaster Dome | defense | Registered `sans_blaster_dome`; full family acceptance pending |
| Master | Blaster Tunnel | control | Registered `sans_blaster_tunnel`; full family acceptance pending |
| Master | Bone Storm | offense | Registered `sans_bone_storm`; full family acceptance pending |
| Master | Autonomous Bone Manipulation | utility | Registered `sans_autonomous_bone_manipulation`; full family acceptance pending |
| Master | Judgment Domain | control | Registered `sans_judgment_domain`; full family acceptance pending |
| Transcendent | Judgment Rain | offense | Registered `sans_judgment_rain`; full family acceptance pending |
| Transcendent | Absolute Judgment | passive | Registered `sans_absolute_judgment`; full family acceptance pending |

**Counters and resource limits.** Warm-up, occlusion, mana reserves and simultaneous node budgets matter; stationary victims evade blue-bone damage; dodges require a loaded collision-safe destination.

**Autonomous NPC plan.** Use native threats and squad protection; prefer small counters to weak enemies, reserve large formations for groups, and respect frontline/retreat intent for Shortcuts. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Judgment Core — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Umbral Judgment.

**Selective Authority.** Authority of Judgment. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Judge meaningful hostile actions and soul/control commitments; do not reward slaughter of neutral or temporary entities. Complete rule: Impose a bounded, counterable judgment rule with visible warning, proportional sentencing and protected exceptions.

**Models, animation, sound and effects.** Retain licensed MIT FxUndertale skull/bone meshes, jaw/charge/fire animations and sounds, the saved ten-channel palette and shared beam/charge effects. The 24-wall has native/rendered evidence; the full intended moveset does not.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Lightning

**Identity and unique Transcendence — Living Lightning.** Traverse only a bounded owned conductor network and re-route the next arc through eligible marks. Grounding sacrifices a network branch to intercept a projectile; losing a branch removes its travel route.

**Existing registered techniques (preserved):** Lightning Mantle (`lightning_mantle`, MEDIUM, 320 ticks); Hunter Arc Lightning (`arc_lightning`, MEDIUM, 100 ticks); Hunter Lightning Authority (`lightning_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Conductive Mark | passive | Planned |
| Intermediate | Flash Step | movement | Planned |
| Advanced | Grounding Rod | defense | Planned |
| Advanced | Thunder Spear | offense | Planned |
| Advanced | Arc Network | control | Planned |
| Expert | Return Stroke | counter | Planned |
| Expert | Storm Sense | utility | Planned |
| Master | Coordinated Thunderstorm | offense | Planned |
| Master | Faraday Shelter | defense | Planned |
| Transcendent | Living Lightning | passive | Planned |

**Counters and resource limits.** Insulating cover, unloaded gaps and grounded wards break routes; no actual weather strike or terrain fire is required; traversal keeps native collision checks.

**Autonomous NPC plan.** Chain through exposed threats, ground a lane to protect allies, and reserve charge routes for an actual escape rather than blinking into melee as a backliner. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Thunderheart — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Storm Plasma.

**Authority classification.** Preserve `lightning_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Spirit Arsenal

**Identity and unique Transcendence — Infinite Blade Dominion.** Reassign a finite formation of licensed projected weapons between interception, pinning and coordinated attack. A recalled blade vacates its old role; a shared exposure budget and conserved allocation prevent every visible weapon multiplying damage.

**Existing registered techniques (preserved):** Hunter Spirit Arsenal (`spirit_arsenal`, MEDIUM, 160 ticks); Hunter Arsenal Guard (`arsenal_guard`, MEDIUM, 240 ticks); Hunter Spirit Arsenal Authority (`spirit_arsenal_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Blade Guard | defense | Planned |
| Intermediate | Arsenal Recall | utility | Planned |
| Advanced | Guided Volley | offense | Planned |
| Advanced | Pinning Lances | control | Planned |
| Advanced | Blade Step | movement | Planned |
| Expert | Parrying Constellation | counter | Planned |
| Expert | Escort Blades | support | Planned |
| Master | Thousandfold Phalanx | offense | Planned |
| Master | Arsenal Citadel | defense | Planned |
| Transcendent | Infinite Blade Dominion | passive | Planned |

**Counters and resource limits.** Cover, interception, disarm pressure and native energy remain counters; projections cannot become permanent inventory items, mine blocks or inherit arbitrary weapon passives.

**Autonomous NPC plan.** Keep a defensive reserve, concentrate a small volley on a real threat, and protect an ally with a few blades before committing a large manual formation. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Arsenal Heart — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `spirit_arsenal_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the existing licensed CC0 Quaternius weapon meshes with source-specific portal, trail and impact effects. Native Epic Fight/WoM remains responsible for equipped weapon animation; large projections use shared controllers.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Kinetic

**Identity and unique Transcendence — Closed Momentum Cycle.** Preserve provenance for stored momentum from real confirmed blocks. Transfer a bounded part to an ally's brace or to an impulse step, then release the remainder directionally; re-absorbing one's own release is forbidden.

**Existing registered techniques (preserved):** Kinetic Release (`kinetic_release`, LOW, 100 ticks); Impact Brace (`kinetic_brace`, MEDIUM, 240 ticks); Hunter Kinetic Authority (`kinetic_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Impact Screen | defense | Planned |
| Intermediate | Impulse Step | movement | Planned |
| Advanced | Momentum Anchor | utility | Planned |
| Advanced | Redirected Blow | counter | Planned |
| Advanced | Shared Brace | support | Planned |
| Expert | Focused Impulse | offense | Planned |
| Expert | Residual Recovery | passive | Planned |
| Master | Momentum Field | control | Planned |
| Transcendent | Closed Momentum Cycle | passive | Planned |

**Counters and resource limits.** Energy decays, cannot be generated by fake guard animations or friendly attacks, and cannot exceed the native guard/cap policy; storage is transient across save/rejoin.

**Autonomous NPC plan.** Brace for a real incoming hit, spend only the required impulse, preserve an emergency movement reserve, and keep native tank/fighter guard restrictions. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Inertial Core — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `kinetic_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Crystal

**Identity and unique Transcendence — Perfect Lattice.** Route a beam through a limited graph of owned prisms. Splits divide a single damage budget, while sacrificing a prism changes the graph and opens a protected line for an ally.

**Existing registered techniques (preserved):** Hunter Prism Lance (`crystal_1`, MEDIUM, 100 ticks); Hunter Prism Aegis (`crystal_2`, MEDIUM, 100 ticks); Hunter Crystal Authority (`crystal_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Prism Anchor | utility | Planned |
| Intermediate | Resonant Facet | passive | Planned |
| Advanced | Crystal Cage | control | Planned |
| Advanced | Refracted Lance | offense | Planned |
| Advanced | Clear Resonance | support | Planned |
| Expert | Facet Return | counter | Planned |
| Master | Prismatic Citadel | defense | Planned |
| Master | Sevenfold Refraction | offense | Planned |
| Transcendent | Perfect Lattice | passive | Planned |

**Counters and resource limits.** Prisms require clear paths and can break; splitting never duplicates full damage; tuning occupies finite nodes and cannot produce harvestable crystal blocks.

**Autonomous NPC plan.** Build a short useful graph, favor clear angled shots over random prisms, and sacrifice outer facets when defending a teammate. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Prism Seed — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `crystal_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Earth

**Identity and unique Transcendence — Worldbearing Foundation.** Link temporary stone structures into a load-bearing network. A defended sector can transfer a bounded incoming impulse to another prepared sector, where it raises a counter-rampart instead of multiplying damage.

**Existing registered techniques (preserved):** Hunter Stone Spear (`earth_1`, MEDIUM, 100 ticks); Hunter Earth Bastion (`earth_2`, MEDIUM, 100 ticks); Hunter Earth Authority (`earth_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Stone Rampart | defense | Planned |
| Intermediate | Grounded Stance | passive | Planned |
| Advanced | Fault Line | control | Planned |
| Advanced | Stone Step | movement | Planned |
| Advanced | Seismic Survey | utility | Planned |
| Expert | Rising Bastion | counter | Planned |
| Expert | Stone Fist | offense | Planned |
| Master | Terraced Battlefield | control | Planned |
| Master | Mountain Keep | defense | Planned |
| Transcendent | Worldbearing Foundation | passive | Planned |

**Counters and resource limits.** Needs loaded ground and preparation; airborne enemies bypass low faults; breaking a support severs that network section; structures expire without drops or terrain replacement.

**Autonomous NPC plan.** Establish cover before advancing, preserve lanes for allies, and use the native navigation intent rather than trapping its own squad in a circular wall. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Foundation Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `earth_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Fire

**Identity and unique Transcendence — Primordial Flame.** Separate marked hostile combustion from allied warmth. Recycle extinguished owned flame zones into short-lived firebreaks and redirect a storm's safe corridors without creating terrain fire or free mana.

**Existing registered techniques (preserved):** Hunter Cinder Lance (`fire_1`, MEDIUM, 100 ticks); Hunter Flame Front (`fire_2`, MEDIUM, 160 ticks); Hunter Fire Authority (`fire_authority`, APEX, 600 ticks); Hunter Firebreak (`fire_firebreak`, MEDIUM, 180 ticks); Hunter Flame Jet (`fire_flame_jet`, LOW, 140 ticks); Hunter Flame Pillar (`fire_flame_pillar`, MEDIUM, 180 ticks); Hunter Ash Veil (`fire_ash_veil`, MEDIUM, 200 ticks); Hunter Kindled Mark (`fire_kindled_mark`, LOW, 100 ticks); Hunter Backdraft Counter (`fire_backdraft_counter`, HIGH, 240 ticks); Hunter Warmth Transfer (`fire_warmth_transfer`, LOW, 140 ticks); Hunter Crown of Embers (`fire_crown_of_embers`, APEX, 320 ticks); Hunter Controlled Firestorm (`fire_controlled_firestorm`, APEX, 380 ticks); Hunter Primordial Flame (`fire_primordial_flame`, APEX, 500 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Firebreak | defense | Registered `fire_firebreak`; full family acceptance pending |
| Intermediate | Flame Jet | movement | Registered `fire_flame_jet`; full family acceptance pending |
| Advanced | Flame Pillar | offense | Registered `fire_flame_pillar`; full family acceptance pending |
| Advanced | Ash Veil | control | Registered `fire_ash_veil`; full family acceptance pending |
| Advanced | Kindled Mark | passive | Registered `fire_kindled_mark`; full family acceptance pending |
| Expert | Backdraft Counter | counter | Registered `fire_backdraft_counter`; full family acceptance pending |
| Expert | Warmth Transfer | support | Registered `fire_warmth_transfer`; full family acceptance pending |
| Master | Crown of Embers | offense | Registered `fire_crown_of_embers`; full family acceptance pending |
| Master | Controlled Firestorm | control | Registered `fire_controlled_firestorm`; full family acceptance pending |
| Transcendent | Primordial Flame | passive | Registered `fire_primordial_flame`; full family acceptance pending |

**Counters and resource limits.** Water/ice and missing line of sight disrupt ignition; wet targets resist marks; sustained fields spend native energy and cannot turn into permanent world fire.

**Autonomous NPC plan.** Shape fronts away from allies, use pillars on clustered threats, extinguish an owned zone to protect a wounded teammate, and keep an escape corridor. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Primordial Ember — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Storm Plasma.

**Authority classification.** Preserve `fire_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ice

**Identity and unique Transcendence — Absolute Winter.** Partition a glacial field into brittle, slick and insulating cells. Reassign a cell's function on a bounded cadence; shattering a marked cell creates a temporary route instead of permanent block debris.

**Existing registered techniques (preserved):** Hunter Frost Lance (`ice_1`, MEDIUM, 100 ticks); Hunter Frozen Ground (`ice_2`, MEDIUM, 160 ticks); Hunter Ice Authority (`ice_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Ice Screen | defense | Planned |
| Intermediate | Brittle Mark | passive | Planned |
| Advanced | Ice Prison | control | Planned |
| Advanced | Frost Bridge | movement | Planned |
| Advanced | Thermal Reading | utility | Planned |
| Expert | Shatter Counter | counter | Planned |
| Expert | Layered Frost | defense | Planned |
| Master | Glacial Battlefield | control | Planned |
| Master | Glacial Spearfall | offense | Planned |
| Transcendent | Absolute Winter | passive | Planned |

**Counters and resource limits.** Heat breaks layers, stationary braced targets resist sliding, and frozen control has escape windows; the field cannot grief terrain or freeze entire chunks.

**Autonomous NPC plan.** Use containment on an isolated threat, keep friendly footing stable, and shatter a safe route when its squad retreats. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Winter Heart — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Eternal Stasis.

**Authority classification.** Preserve `ice_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Lava

**Identity and unique Transcendence — Living Mantle.** Cycle a finite heat allocation between solid protective crust and damaging molten vents. A cracked crust makes a vent vulnerable and the actor must choose where to cool and rebuild.

**Existing registered techniques (preserved):** Hunter Molten Spear (`lava_1`, MEDIUM, 100 ticks); Hunter Magma Crucible (`lava_2`, MEDIUM, 160 ticks); Hunter Lava Authority (`lava_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Cooling Crust | defense | Planned |
| Intermediate | Heat Pressure | passive | Planned |
| Advanced | Magma Channels | control | Planned |
| Advanced | Volcanic Vent | offense | Planned |
| Advanced | Molten Tempering | utility | Planned |
| Expert | Crust Rupture | counter | Planned |
| Master | Caldera Field | control | Planned |
| Master | Basalt Carapace | defense | Planned |
| Transcendent | Living Mantle | passive | Planned |

**Counters and resource limits.** Water and cooling interrupt pressure; slow deployment and finite thermal allocation prevent simultaneous maximum offense/defense; no placed lava or free ore.

**Autonomous NPC plan.** Prepare a defensive crust, vent away from friendly paths, and cool one lane before repositioning. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Mantle Core — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `lava_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Nature

**Identity and unique Transcendence — Worldroot Concord.** Join temporary roots, scouts and recovery patches into one bounded organism. Send recovery toward a wounded ally or convert a branch to restraint; severed branches cannot keep acting autonomously.

**Existing registered techniques (preserved):** Hunter Thorn Bind (`nature_1`, MEDIUM, 100 ticks); Hunter Verdant Sanctuary (`nature_2`, MEDIUM, 100 ticks); Hunter Nature Authority (`nature_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Root Snare | control | Planned |
| Intermediate | Living Ground | passive | Planned |
| Advanced | Briar Screen | defense | Planned |
| Advanced | Vine Traverse | movement | Planned |
| Advanced | Seed Scout | utility | Planned |
| Expert | Thorn Reprisal | counter | Planned |
| Expert | Shared Sap | support | Planned |
| Master | Worldroot Grove | control | Planned |
| Master | Season of Renewal | support | Planned |
| Transcendent | Worldroot Concord | passive | Planned |

**Counters and resource limits.** Fire, barren gaps and severed links reduce coverage; healing consumes native energy and recent meaningful wounds; growth creates no farmable crops or wood.

**Autonomous NPC plan.** Protect a healer route, bind pursuing threats, and prune dangerous branches around civilians. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Worldroot Seed — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `nature_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Water

**Identity and unique Transcendence — Endless Current.** Move a finite shared water volume between wave, shield and restraint roles. Breaking a shield returns only its remaining volume; a prison and a recovery wash compete for that same allocation.

**Existing registered techniques (preserved):** Hunter Undertow (`water_1`, MEDIUM, 100 ticks); Hunter Tidal Break (`water_2`, MEDIUM, 100 ticks); Hunter Water Authority (`water_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Water Screen | defense | Planned |
| Intermediate | Pressure Thread | utility | Planned |
| Advanced | Current Ride | movement | Planned |
| Advanced | Water Prison | control | Planned |
| Advanced | Cooling Wash | support | Planned |
| Expert | Returning Current | counter | Planned |
| Expert | Pressure Lance | offense | Planned |
| Master | Great Wave | control | Planned |
| Master | Flowing Citadel | defense | Planned |
| Transcendent | Endless Current | passive | Planned |

**Counters and resource limits.** Limited volume, freezing and evaporative pressure constrain the cycle; prisons break under enough force; no placed water, infinite buckets or resource generation.

**Autonomous NPC plan.** Assign volume to protect the most threatened ally, release a prison before raising another expensive shield, and use undertow only on valid native threats. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Tidal Vessel — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `water_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Weather

**Identity and unique Transcendence — Atmospheric Balance.** Move bounded warm/cold and high/low pressure fronts relative to one another. Their interactions produce rain, hail or gust lanes while a deliberately maintained refuge remains safe.

**Existing registered techniques (preserved):** Hunter Storm Front (`weather_1`, MEDIUM, 160 ticks); Hunter Pressure Squall (`weather_2`, MEDIUM, 100 ticks); Hunter Weather Authority (`weather_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Pressure Reading | utility | Planned |
| Intermediate | Windbreak | defense | Planned |
| Advanced | Rain Curtain | control | Planned |
| Advanced | Hail Front | offense | Planned |
| Advanced | Storm Draft | movement | Planned |
| Expert | Pressure Rebound | counter | Planned |
| Master | Four Fronts | control | Planned |
| Master | Clear Sky Refuge | support | Planned |
| Transcendent | Atmospheric Balance | passive | Planned |

**Counters and resource limits.** Requires setup and visible regional coverage; fronts cannot stack all outcomes in the same cell or alter global weather; interior shelter counters it.

**Autonomous NPC plan.** Choose fronts for terrain and allies, keep a refuge, and change only a few useful sectors per decision window. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Barometer Stone — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `weather_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Wind

**Identity and unique Transcendence — Still Air Sovereign.** Maintain a calm inner corridor inside a rotating storm. Redirect approaching projectiles into the outer flow and route allied movement through the calm corridor while enemies fight crosswinds.

**Existing registered techniques (preserved):** Hunter Wind Cutter (`wind_1`, MEDIUM, 100 ticks); Hunter Slipstream (`wind_2`, MEDIUM, 100 ticks); Hunter Wind Authority (`wind_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Air Step | movement | Planned |
| Intermediate | Crosswind Screen | defense | Planned |
| Advanced | Pressure Funnel | control | Planned |
| Advanced | Gale Lance | offense | Planned |
| Advanced | Tailwind Lane | support | Planned |
| Expert | Shear Reversal | counter | Planned |
| Expert | Pressure Sense | passive | Planned |
| Master | Eye of the Tempest | control | Planned |
| Transcendent | Still Air Sovereign | passive | Planned |

**Counters and resource limits.** Shelter and walls break continuous flow; large bodies resist displacement; the calm corridor is finite and storm control is interrupted by suppression.

**Autonomous NPC plan.** Choose a storm axis that leaves friendly ranged fire clear; protect retreat lanes and avoid pushing enemies into allies. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Zephyr Knot — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `wind_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Adaptation

**Identity and unique Transcendence — Perfect Evolution.** Persist a bounded set of learned threat categories but activate only a few adaptations. Switching protections incurs a delay and sacrifices an existing slot; adaptation learns from meaningful hostile exposure rather than granting universal invulnerability.

**Existing registered techniques (preserved):** Hunter Adaptive Carapace (`adaptation_1`, MEDIUM, 100 ticks); Hunter Adaptive Recovery (`adaptation_2`, MEDIUM, 100 ticks); Hunter Adaptation Authority (`adaptation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Damage Reading | utility | Planned |
| Intermediate | Resistance Memory | passive | Planned |
| Advanced | Adaptive Layer | defense | Planned |
| Advanced | Targeted Recovery | support | Planned |
| Expert | Predicted Response | counter | Planned |
| Expert | Trait Selection | passive | Planned |
| Master | Reset Adaptation | utility | Planned |
| Transcendent | Perfect Evolution | passive | Planned |

**Counters and resource limits.** Unseen mixed damage, suppression and adaptation switching remain counters; protections have ceilings and do not increase native human potential/rank.

**Autonomous NPC plan.** Study the main threat, protect a current weakness, and change one adaptation deliberately instead of equipping all resistances. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Evolutionary Catalyst — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Adaptive Regeneration.

**Selective Authority.** Authority of Evolution. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Survive mixed meaningful threats with a limited adaptation set and real switching weaknesses. Complete rule: Rewrite one learned adaptation rule after a trial; never activate universal immunity or raise NPC rank ceilings.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Bloodcraft

**Identity and unique Transcendence — Living Blood Dominion.** Connect bounded hostile tethers and voluntary allied recovery links. Convert a tether between restraint and recovery only after a real paid health cost; heal-back cannot exceed legitimate damage and the configured conversion cap.

**Existing registered techniques (preserved):** Hunter Crimson Lance (`bloodcraft_1`, MEDIUM, 100 ticks); Hunter Sanguine Tether (`bloodcraft_2`, MEDIUM, 100 ticks); Hunter Bloodcraft Authority (`bloodcraft_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Coagulated Edge | passive | Planned |
| Intermediate | Blood Screen | defense | Planned |
| Advanced | Sanguine Threads | control | Planned |
| Advanced | Blood Sense | utility | Planned |
| Advanced | Crimson Pull | movement | Planned |
| Expert | Coagulation Counter | counter | Planned |
| Master | Crimson Network | control | Planned |
| Master | Life Circuit | support | Planned |
| Transcendent | Living Blood Dominion | passive | Planned |

**Counters and resource limits.** Finite health costs, cleanse, separation and suppression break the circuit; cannot use civilians or self-harm loops as a source of free health/mana.

**Autonomous NPC plan.** Avoid lethal self-cost, drain an eligible threat to stabilize a wounded ally, and sever links when a teammate needs to retreat. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Sanguine Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `bloodcraft_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Poison

**Identity and unique Transcendence — Adaptive Venom Library.** Keep a small learned toxin profile set and select effects for observed resistance. An antidote profile reserves a safe allied corridor; switching profiles replaces the prior poison lease instead of stacking every debuff.

**Existing registered techniques (preserved):** Hunter Venom Fang (`poison_1`, MEDIUM, 100 ticks); Hunter Toxic Miasma (`poison_2`, MEDIUM, 160 ticks); Hunter Poison Authority (`poison_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Venom Profile | passive | Planned |
| Intermediate | Antidote | utility | Planned |
| Advanced | Adhesive Venom | control | Planned |
| Advanced | Corrosive Spit | offense | Planned |
| Advanced | Repellent Screen | defense | Planned |
| Expert | Reactive Toxin | counter | Planned |
| Master | Selective Miasma | control | Planned |
| Transcendent | Adaptive Venom Library | passive | Planned |

**Counters and resource limits.** Cleansing, immunity and distance counter exposure; no permanent attribute loss, instant universal poison or farmable potion duplication.

**Autonomous NPC plan.** Identify resistant threats, protect allies with antidote routing, and avoid refreshing a useless toxin every decision. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Venom Codex — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `poison_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Predator

**Identity and unique Transcendence — Apex Pursuit.** Maintain a tactical prey dossier and intercept routes from observed motion. Exchange a mark between pursuit, feint and ally-warning roles; gain openings from observation instead of permanent damage bonuses against everything.

**Existing registered techniques (preserved):** Hunter Prey Mark (`predator_1`, MEDIUM, 100 ticks); Hunter Predatory Rush (`predator_2`, MEDIUM, 100 ticks); Hunter Predator Authority (`predator_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Trail Sense | utility | Planned |
| Intermediate | Prey Study | passive | Planned |
| Advanced | Harrier Mark | control | Planned |
| Advanced | Predatory Feint | defense | Planned |
| Advanced | Cutoff Pounce | movement | Planned |
| Expert | Exposed-Opening Strike | counter | Planned |
| Master | Hunting Ground | control | Planned |
| Transcendent | Apex Pursuit | passive | Planned |

**Counters and resource limits.** Line breaks, decoys, changed routes and suppression invalidate predictions; protected/neutral targets cannot become prey.

**Autonomous NPC plan.** Pick the most useful hostile mark, cut off a runner, and release a chase that would leave the squad unprotected. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Hunter's Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `predator_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Regeneration

**Identity and unique Transcendence — Eternal Body.** Maintain a bounded record of actual hostile wounds and repair the most dangerous wound category first. A costly, limited stabilization can avert one eligible lethal outcome after earned preparation; it cannot repeatedly reset death for free.

**Existing registered techniques (preserved):** Hunter Accelerated Recovery (`regeneration_1`, MEDIUM, 100 ticks); Hunter Second Wind (`regeneration_2`, MEDIUM, 100 ticks); Hunter Regeneration Authority (`regeneration_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Wound Memory | passive | Planned |
| Intermediate | Toxin Recovery | utility | Planned |
| Advanced | Emergency Stabilization | defense | Planned |
| Advanced | Shared Recovery | support | Planned |
| Expert | Scar Adaptation | passive | Planned |
| Master | Full Reconstitution | support | Planned |
| Transcendent | Eternal Body | passive | Planned |

**Counters and resource limits.** Suppression, sustained bursts, exhaustion and unrecoverable periods remain meaningful; friendly/self damage and temporary enemies provide no recovery-training credit.

**Autonomous NPC plan.** Retreat when overwhelmed, prioritize survival over offensive casting, and spend a stabilization only on a real lethal threat. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Vital Seed — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Adaptive Regeneration.

**Authority classification.** Preserve `regeneration_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Super Speed

**Identity and unique Transcendence — Stillness at Velocity.** Enter brief controllable sprint intervals with planned braking points. Preserve normal steering between intervals and turn residual momentum into afterimages; collision-safe rescue uses only a willing/eligible ally.

**Existing registered techniques (preserved):** Hunter Velocity Burst (`super_speed_1`, MEDIUM, 100 ticks); Hunter Afterimage Rush (`super_speed_2`, MEDIUM, 100 ticks); Hunter Super Speed Authority (`super_speed_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Momentum Reading | passive | Planned |
| Intermediate | Brake Step | defense | Planned |
| Advanced | Slipstream Trip | control | Planned |
| Advanced | Rapid Rescue | utility | Planned |
| Advanced | Passing Strikes | offense | Planned |
| Expert | Afterimage Counter | counter | Planned |
| Master | Seven-Step Circuit | movement | Planned |
| Transcendent | Stillness at Velocity | passive | Planned |

**Counters and resource limits.** Walls, narrow corridors and bad braking choices matter; no permanent time dilation or movement-packet bypass; sustained sprinting spends energy.

**Autonomous NPC plan.** Use short flank/retreat routes, stop before allies, and avoid running its full distance into a target that has already moved. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Runner's Anchor — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `super_speed_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Super Strength

**Identity and unique Transcendence — Perfect Leverage.** Redirect force through an explicitly braced contact and controlled follow-through. Catch a heavy attack, anchor briefly, then choose a throw, a protective shove or a focused break; raw rank still limits total output.

**Existing registered techniques (preserved):** Hunter Seismic Blow (`super_strength_1`, MEDIUM, 100 ticks); Hunter Overpower (`super_strength_2`, MEDIUM, 100 ticks); Hunter Super Strength Authority (`super_strength_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Braced Leverage | passive | Planned |
| Intermediate | Controlled Lift | utility | Planned |
| Advanced | Ground Grapple | control | Planned |
| Advanced | Crushing Guard | defense | Planned |
| Advanced | Power Leap | movement | Planned |
| Expert | Returned Impact | counter | Planned |
| Master | Atlas Break | offense | Planned |
| Transcendent | Perfect Leverage | passive | Planned |

**Counters and resource limits.** Requires contact and footing; unbraced air movement cannot exert infinite force; failed catches expose recovery windows and never grant permanent strength stats.

**Autonomous NPC plan.** Close through native frontline movement, brace against a heavy threat, and shove an enemy away from an ally rather than scattering targets at random. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Atlas Grip — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `super_strength_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ultra Instinct

**Identity and unique Transcendence — Effortless Awareness.** Separate limited reflex defense from the actor's chosen offense. Respond to a small number of actual incoming trajectories, spend reserves per useful evasion, and counter only when a safe opening remains.

**Existing registered techniques (preserved):** Hunter Autonomous Evasion (`ultra_instinct_1`, MEDIUM, 100 ticks); Hunter Reflex Counter (`ultra_instinct_2`, MEDIUM, 100 ticks); Hunter Ultra Instinct Authority (`ultra_instinct_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Threat Reading | passive | Planned |
| Intermediate | Instinctive Guard | defense | Planned |
| Advanced | Reflex Step | movement | Planned |
| Advanced | Opening Counter | counter | Planned |
| Advanced | Quiet Mind | utility | Planned |
| Expert | Multi-Angle Evasion | defense | Planned |
| Master | Independent Reflex | passive | Planned |
| Transcendent | Effortless Awareness | passive | Planned |

**Counters and resource limits.** Exhaustion, overlapping threats, terrain and suppression defeat perfect evasion; it never replaces native Epic Fight/WoM attack animation or grants permanent dodge immunity.

**Autonomous NPC plan.** Prioritize lethal threats, keep a reserve, and favor native retreat when no safe side-step exists. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Stillwater Charm — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `ultra_instinct_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Vector Manipulation

**Identity and unique Transcendence — Absolute Vector Calculus.** Define a local reference frame and selectively rewrite bounded incoming/outgoing velocity components. Redirect only acquired trajectories, cap transferred momentum, and choose allies exempt from the frame.

**Existing registered techniques (preserved):** Hunter Vector Reversal (`vector_manipulation_1`, MEDIUM, 100 ticks); Hunter Vector Impulse (`vector_manipulation_2`, MEDIUM, 100 ticks); Hunter Vector Manipulation Authority (`vector_manipulation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Vector Read | utility | Planned |
| Intermediate | Directed Step | movement | Planned |
| Advanced | Directional Ward | defense | Planned |
| Advanced | Vector Pin | control | Planned |
| Advanced | Vector Cut | offense | Planned |
| Expert | Momentum Reversal | counter | Planned |
| Expert | Ally Deflection | support | Planned |
| Master | Vector Frame | control | Planned |
| Transcendent | Absolute Vector Calculus | passive | Planned |

**Counters and resource limits.** Unknown vectors, area effects, line breaks and finite calculation/energy slots remain counters; no infinite acceleration or passive universal reflection.

**Autonomous NPC plan.** Protect a directional lane, redirect a dangerous projectile, and use a pin only when it will not pull a threat into allies. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Vector Compass — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Vectors. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Resolve a multi-angle vector trial without infinite momentum or recursive reflection. Complete rule: Change one supported local vector-frame relation with conserved bounds and protected exclusions.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Absorption

**Identity and unique Transcendence — Selective Conversion.** Keep provenance for a small set of legitimately intercepted hostile energy types and convert a bounded share into one authored discharge or allied reserve transfer. Unaccepted damage types still hurt.

**Existing registered techniques (preserved):** Hunter Absorption Mantle (`absorption_1`, MEDIUM, 100 ticks); Hunter Siphon Pulse (`absorption_2`, MEDIUM, 100 ticks); Hunter Absorption Authority (`absorption_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Energy Profile | passive | Planned |
| Intermediate | Selective Absorption | defense | Planned |
| Advanced | Discharge Filter | utility | Planned |
| Advanced | Stored Discharge | offense | Planned |
| Advanced | Reserve Transfer | support | Planned |
| Expert | Overload Rejection | counter | Planned |
| Master | Absorption Field | control | Planned |
| Transcendent | Selective Conversion | passive | Planned |

**Counters and resource limits.** Conversion losses, native resource caps, decay and overload prevent positive-energy loops; self, ally and reflected-own attacks cannot refill it.

**Autonomous NPC plan.** Accept a useful threat type, reject overload, and transfer only a reserve the native resource owner permits. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Conversion Crucible — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `absorption_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Chakra

**Identity and unique Transcendence — Inner Path Harmony.** Allocate separate control channels to threads, a limited clone and body reinforcement. Precision channels improve coordination and utility while total energy remains native; disrupting a channel frees its targets immediately.

**Existing registered techniques (preserved):** Hunter Chakra Threads (`chakra_1`, MEDIUM, 100 ticks); Hunter Chakra Spiral (`chakra_2`, MEDIUM, 100 ticks); Hunter Chakra Authority (`chakra_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Chakra Control | passive | Planned |
| Intermediate | Chakra Sense | utility | Planned |
| Intermediate | Surface Step | movement | Planned |
| Advanced | Chakra Guard | defense | Planned |
| Advanced | Thread Net | control | Planned |
| Advanced | Targeted Chakra Care | support | Planned |
| Advanced | Spiral Palm | offense | Planned |
| Expert | Chakra Clone | utility | Planned |
| Expert | Thread Reversal | counter | Planned |
| Master | Chakra Lattice | control | Planned |
| Transcendent | Inner Path Harmony | passive | Planned |

**Counters and resource limits.** Suppression, severed threads and divided concentration matter; clones grant no XP/loot and cannot own fragments or copy powers.

**Autonomous NPC plan.** Use threads to support the squad, keep one utility channel free, and dismiss a clone when fatigue becomes dangerous. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Chakra Spindle — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `chakra_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Creation

**Identity and unique Transcendence — Living Blueprint.** Maintain a bounded library of authored functional blueprints and allocate a shared construct budget among cover, repair, scouts and utility. Changing a blueprint retires the prior function; constructs cannot create saleable materials.

**Existing registered techniques (preserved):** Hunter Guardian Fabrication (`creation_1`, MEDIUM, 160 ticks); Hunter Mend Matter (`creation_2`, MEDIUM, 100 ticks); Hunter Creation Authority (`creation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Tool Construct | utility | Planned |
| Intermediate | Fabricated Cover | defense | Planned |
| Advanced | Support Drone | support | Planned |
| Advanced | Binding Frame | control | Planned |
| Advanced | Construct Step | movement | Planned |
| Advanced | Pattern Memory | passive | Planned |
| Expert | Functional Blueprint | utility | Planned |
| Expert | Replacement Shell | counter | Planned |
| Master | Workshop Field | control | Planned |
| Master | Repair Array | support | Planned |
| Transcendent | Living Blueprint | passive | Planned |

**Counters and resource limits.** Preparation, maintenance and total budget limit scope; copied recipes do not bypass acquisition, crafting owners or economy; no arbitrary code/command execution.

**Autonomous NPC plan.** Build the missing squad function, repair actual used gear, and recycle an idle scout before constructing urgent cover. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Maker's Compass — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Creation. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Build, sustain, repurpose and retire authored functional constructs without material duplication. Complete rule: Change a construct blueprint's lawful function with conserved allocation and explicit ownership.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Darkness

**Identity and unique Transcendence — Living Umbra.** Join nearby owned shadows into a bounded network for scouting, binding and short travel. Illuminate or sever a connection to break its route; a shared shadow construct cannot act outside that network.

**Existing registered techniques (preserved):** Hunter Umbral Bind (`darkness_1`, MEDIUM, 100 ticks); Hunter Nightfall (`darkness_2`, MEDIUM, 160 ticks); Hunter Darkness Authority (`darkness_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Shadow Affinity | passive | Planned |
| Intermediate | Umbral Screen | defense | Planned |
| Intermediate | Shadow Step | movement | Planned |
| Advanced | Dark Scout | utility | Planned |
| Advanced | Shadow Tendrils | control | Planned |
| Advanced | Umbral Lance | offense | Planned |
| Expert | Shadow Double | counter | Planned |
| Master | Night Kingdom | control | Planned |
| Transcendent | Living Umbra | passive | Planned |

**Counters and resource limits.** Strong illumination, separated cover, suppression and finite shadow nodes disrupt control; no universal invisibility or travel through unloaded terrain.

**Autonomous NPC plan.** Scout before advancing, protect withdrawal routes, and use only shadows the native threat/visibility rules permit. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Umbral Lantern — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Umbral Judgment.

**Authority classification.** Preserve `darkness_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Destruction

**Identity and unique Transcendence — Selective Unmaking.** Mark and unmake a limited category of eligible temporary constructs/effects while preserving chosen allies and terrain. Unmaking is a counter interaction with bounded targets, not deletion of arbitrary entities, items or saves.

**Existing registered techniques (preserved):** Hunter Erasure Ray (`destruction_1`, MEDIUM, 100 ticks); Hunter Annihilation Pulse (`destruction_2`, MEDIUM, 100 ticks); Hunter Destruction Authority (`destruction_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Unmaking Sight | utility | Planned |
| Intermediate | Disintegration Screen | defense | Planned |
| Advanced | Weak-Point Sever | control | Planned |
| Advanced | Focused Erasure | offense | Planned |
| Expert | Interrupted Construct | counter | Planned |
| Master | Quiet Annihilation | control | Planned |
| Transcendent | Selective Unmaking | passive | Planned |

**Counters and resource limits.** Strong wards, mixed targets, resistant bosses and missing sight counter selection; it cannot erase player inventories or permanent world ownership.

**Autonomous NPC plan.** Dismantle a dangerous construct, open one line for the squad, and avoid indiscriminate area casts. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Unmaking Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Destruction. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Unmake only eligible hostile constructs while preserving protected targets and terrain. Complete rule: Sever one authored hostile dependency rather than deleting arbitrary entities or save records.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Divine Energy

**Identity and unique Transcendence — Providence Covenant.** Choose a finite covenant protecting eligible allies against one observed threat category. A boon on one ally consumes covenant allocation and opens a different weakness; righteous damage is selective rather than a universal multiplier.

**Existing registered techniques (preserved):** Hunter Sanctified Ray (`divine_energy_1`, MEDIUM, 100 ticks); Hunter Divine Grace (`divine_energy_2`, MEDIUM, 100 ticks); Hunter Divine Energy Authority (`divine_energy_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Sanctified Presence | passive | Planned |
| Intermediate | Divine Ward | defense | Planned |
| Advanced | Benediction | support | Planned |
| Advanced | Consecrated Ground | control | Planned |
| Advanced | Grace Step | movement | Planned |
| Expert | Judicious Reprisal | counter | Planned |
| Master | Sanctuary of Dawn | support | Planned |
| Transcendent | Providence Covenant | passive | Planned |

**Counters and resource limits.** Broken line of protection, incompatible covenants, suppression and native reserves limit support; no automatic resurrection or free rank advancement.

**Autonomous NPC plan.** Guard a threatened teammate, focus an undead/hostile threat when useful, and preserve an emergency support allocation. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Providence Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Divine. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Honor a covenant's protection and restriction across a meaningful raid or rescue trial. Complete rule: Enforce one authored covenant on eligible participants without granting System ownership or automatic rank.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ki

**Identity and unique Transcendence — Perfect Circulation.** Route native energy between a charged attack, protective screen and short movement burst. Releasing or abandoning one channel changes the others; cancellation returns no more than an explicitly refundable unused portion.

**Existing registered techniques (preserved):** Hunter Ki Volley (`ki_1`, MEDIUM, 100 ticks); Hunter Focused Wave (`ki_2`, MEDIUM, 100 ticks); Hunter Ki Authority (`ki_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Ki Sense | utility | Planned |
| Intermediate | Ki Screen | defense | Planned |
| Intermediate | Ki Dash | movement | Planned |
| Advanced | Focused Lance | offense | Planned |
| Advanced | Pressure Ring | control | Planned |
| Advanced | Energy Circulation | passive | Planned |
| Expert | Wave Clash | counter | Planned |
| Master | Spiral Wave | offense | Planned |
| Master | Ki Bastion | defense | Planned |
| Transcendent | Perfect Circulation | passive | Planned |

**Counters and resource limits.** Interruptible charge, native reserves and conflicting channels limit output; no charge-cancel mana multiplication or permanent flight.

**Autonomous NPC plan.** Charge behind native cover, cancel an unsafe channel to defend, and avoid large beams against weak lone targets. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Ki Focus — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `ki_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Light

**Identity and unique Transcendence — Prismatic Continuity.** Route a bounded ray through temporary light facets, choosing an illumination, rescue marker or attack branch. Splitting divides exposure and a branch cannot simultaneously conceal and reveal the same target.

**Existing registered techniques (preserved):** Hunter Radiant Lance (`light_1`, MEDIUM, 100 ticks); Hunter Radiant Flash (`light_2`, MEDIUM, 100 ticks); Hunter Light Authority (`light_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Revelation | utility | Planned |
| Intermediate | Light Screen | defense | Planned |
| Intermediate | Prism Step | movement | Planned |
| Advanced | Blind Angle | control | Planned |
| Advanced | Refraction Beam | offense | Planned |
| Advanced | Guiding Ray | support | Planned |
| Expert | Prismatic Return | counter | Planned |
| Master | Radiant Lattice | control | Planned |
| Transcendent | Prismatic Continuity | passive | Planned |

**Counters and resource limits.** Opaque cover, disrupted facets and finite branches limit it; blinding respects bounded duration and accessibility settings.

**Autonomous NPC plan.** Reveal a dangerous hidden threat, keep allies informed, and route a clean shot around friendly lanes. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Dawn Prism — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `light_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Nen

**Identity and unique Transcendence — Perfect Personal Hatsu.** Choose one authored vow with a real mechanical restriction and one matching expression. Violating the vow disables its benefit for a bounded period; precision allocates defense/offense without creating another energy pool.

**Existing registered techniques (preserved):** Hunter Ren (`nen_1`, MEDIUM, 100 ticks); Hunter En (`nen_2`, MEDIUM, 100 ticks); Hunter Nen Authority (`nen_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Ten | passive | Planned |
| Intermediate | Zetsu | utility | Planned |
| Intermediate | Gyo Strike | offense | Planned |
| Advanced | Ken | defense | Planned |
| Advanced | Ryu Step | movement | Planned |
| Advanced | In | utility | Planned |
| Advanced | Shu Binding | control | Planned |
| Expert | Ko Counter | counter | Planned |
| Expert | Authored Vow | passive | Planned |
| Master | En Territory | control | Planned |
| Transcendent | Perfect Personal Hatsu | passive | Planned |

**Counters and resource limits.** Vow restrictions, concealment counters, limited En radius and concentration prevent a universal toolkit; Native mana pays each expression.

**Autonomous NPC plan.** Pick a role-fitting vow, maintain En only when useful, and avoid exposing its unguarded side during a Ko commitment. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Hatsu Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `nen_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Plasma

**Identity and unique Transcendence — Stable Starfire.** Sustain several contained channels with finite shared heat. Vent one channel to prevent overload or reshape it into a cutting plane; overheated channels temporarily lose precision instead of giving free damage.

**Existing registered techniques (preserved):** Hunter Plasma Lance (`plasma_1`, MEDIUM, 100 ticks); Hunter Ionized Burst (`plasma_2`, MEDIUM, 100 ticks); Hunter Plasma Authority (`plasma_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Ion Trace | passive | Planned |
| Intermediate | Containment Shell | defense | Planned |
| Intermediate | Ion Step | movement | Planned |
| Advanced | Magnetic Channel | control | Planned |
| Advanced | Plasma Cutter | offense | Planned |
| Expert | Overload Vent | counter | Planned |
| Expert | Controlled Tempering | support | Planned |
| Master | Stellar Array | offense | Planned |
| Transcendent | Stable Starfire | passive | Planned |

**Counters and resource limits.** Insulating cover, cooling, broken containment and suppressed concentration impose clear downtime; no world fire or free material conversion.

**Autonomous NPC plan.** Maintain safe channels, vent away from allies, and use a cutting plane only against a line of eligible threats. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Starfire Containment Ring — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `plasma_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Dimensional Manipulation

**Identity and unique Transcendence — Absolute Space.** Partition a bounded loaded battlefield into authored spatial cells and alter adjacency only between valid paired boundaries. Occupants keep identity and collision; breaking an anchor restores ordinary adjacency safely.

**Existing registered techniques (preserved):** Hunter Rift Lattice (`dimensional_manipulation_1`, MEDIUM, 100 ticks); Hunter Folded Refuge (`dimensional_manipulation_2`, MEDIUM, 100 ticks); Hunter Dimensional Manipulation Authority (`dimensional_manipulation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Spatial Survey | utility | Planned |
| Intermediate | Fold Screen | defense | Planned |
| Advanced | Rift Anchor | control | Planned |
| Advanced | Folded Step | movement | Planned |
| Advanced | Planar Cut | offense | Planned |
| Expert | Pocket Refuge | utility | Planned |
| Expert | Angle Inversion | counter | Planned |
| Master | Folded Battlefield | control | Planned |
| Master | Refuge Corridor | support | Planned |
| Transcendent | Absolute Space | passive | Planned |

**Counters and resource limits.** Finite cells, explicit supported dimensions, seals and clear exits constrain it; no arbitrary new dimension generation or inaccessible player prisons.

**Autonomous NPC plan.** Build a safe corridor, cut a hostile lane, and preserve an obvious exit for its own squad. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Dimensional Prism — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Singularity Weave.

**Selective Authority.** Authority of Dimensions. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Maintain and close a valid spatial network while evacuating every eligible occupant. Complete rule: Rewrite a bounded adjacency relation with paired safe exits and an explicit dimension policy.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Gravity

**Identity and unique Transcendence — Sovereign Gravity.** Set a few finite field anchors with independent attractive/repulsive axes and safe allied exclusions. Transfer a target between fields deliberately; a singularity controls trajectories and exposure without consuming world blocks.

**Existing registered techniques (preserved):** Hunter Gravitic Well (`gravity_1`, MEDIUM, 160 ticks); Hunter Repulsion (`gravity_2`, MEDIUM, 100 ticks); Hunter Gravity Authority (`gravity_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Mass Reading | passive | Planned |
| Intermediate | Gravity Screen | defense | Planned |
| Advanced | Lift Field | control | Planned |
| Advanced | Gravitic Step | movement | Planned |
| Advanced | Falling Star | offense | Planned |
| Expert | Orbit Capture | counter | Planned |
| Expert | Weight Relief | support | Planned |
| Master | Three-Field Conjunction | control | Planned |
| Master | Controlled Singularity | offense | Planned |
| Transcendent | Sovereign Gravity | passive | Planned |

**Counters and resource limits.** Anchors, range, force ceilings, suppression and native boss resistance constrain control; fields cannot cause unbounded velocity, chunk loading or instant terrain collapse.

**Autonomous NPC plan.** Choose useful axes, protect squad footing, and release control when a target would collide with a friendly formation. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Singularity Core — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Singularity Weave.

**Selective Authority.** Authority of Gravitation. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Coordinate attraction, repulsion and safe allied footing without runaway velocity. Complete rule: Assign a local reference mass/field relationship while preserving finite acceleration and safe exclusions.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Limitless

**Identity and unique Transcendence — Discriminating Infinity.** Allocate spatial defense to chosen incoming trajectories while manually admitting allied actions and ordinary movement. Interleave separate pull/repel anchors; a convergence attack spends those anchors and exposes a defense window.

**Existing registered techniques (preserved):** Hunter Infinity Veil (`limitless_1`, MEDIUM, 100 ticks); Hunter Convergence (`limitless_2`, MEDIUM, 160 ticks); Hunter Limitless Authority (`limitless_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Spatial Reading | passive | Planned |
| Intermediate | Selective Admission | utility | Planned |
| Advanced | Reversal Red | offense | Planned |
| Advanced | Spatial Step | movement | Planned |
| Advanced | Blue Anchor | control | Planned |
| Expert | Convergence Counter | counter | Planned |
| Expert | Infinity Priority | defense | Planned |
| Master | Hollow Convergence | offense | Planned |
| Master | Bounded Void | control | Planned |
| Transcendent | Discriminating Infinity | passive | Planned |

**Counters and resource limits.** Energy drain, threat count, suppression, domains and space-disrupting counters remain effective; no permanent universal invulnerability or instant kill.

**Autonomous NPC plan.** Protect against the most dangerous trajectory, preserve native melee openings, and withdraw if too many threats overload its finite defense allocation. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Infinity Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Infinity. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Protect selected lanes, admit friendly interactions and defeat a convergence challenge while reserves remain finite. Complete rule: Define a local spatial approach rule with an authored bypass, visible limit and finite protected interactions.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Magnetism

**Identity and unique Transcendence — Magnetic Dominion.** Assign a bounded set of eligible equipment/construct polarities and alter their relations. Disarming uses explicit permitted equipment interactions and returns ownership; inert or nonmetal targets ignore magnetic restraint.

**Existing registered techniques (preserved):** Hunter Magnetic Grip (`magnetism_1`, MEDIUM, 100 ticks); Hunter Rail Spike (`magnetism_2`, MEDIUM, 100 ticks); Hunter Magnetism Authority (`magnetism_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Metal Sense | passive | Planned |
| Intermediate | Polar Screen | defense | Planned |
| Advanced | Polarity Mark | control | Planned |
| Advanced | Magnetic Traverse | movement | Planned |
| Advanced | Rail Burst | offense | Planned |
| Expert | Polarity Reversal | counter | Planned |
| Expert | Disarm Eligible Metal | utility | Planned |
| Master | Polar Lattice | control | Planned |
| Transcendent | Magnetic Dominion | passive | Planned |

**Counters and resource limits.** Material eligibility, insulating wards, broken lines and finite polarity slots matter; no arbitrary inventory theft or permanent gear deletion.

**Autonomous NPC plan.** Identify actual metal, pin an armed threat, protect allies from incoming metal and avoid wasting casts on ineligible targets. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Polarity Gyre — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `magnetism_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Portals

**Identity and unique Transcendence — Interlinked Thresholds.** Maintain a bounded graph of paired portals for actors and explicitly supported trajectories. Closing a node invalidates all dependent routes; portal traversal preserves source ownership and cannot duplicate projectiles.

**Existing registered techniques (preserved):** Hunter Gate Step (`portals_1`, MEDIUM, 100 ticks); Hunter Rift Crosscut (`portals_2`, MEDIUM, 100 ticks); Hunter Portals Authority (`portals_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Linked Pair | utility | Planned |
| Intermediate | Portal Shutter | defense | Planned |
| Advanced | Crossfire Gates | control | Planned |
| Advanced | Evacuation Pair | support | Planned |
| Advanced | Portal Chain | movement | Planned |
| Expert | Returned Trajectory | counter | Planned |
| Master | Gate Network | control | Planned |
| Master | Folded Bulwark | defense | Planned |
| Transcendent | Interlinked Thresholds | passive | Planned |

**Counters and resource limits.** Every endpoint needs loaded clearance and a valid dimension policy; closed pairs, seals and finite graph slots counter travel; no infinite portal recursion.

**Autonomous NPC plan.** Use a short useful graph, keep an evacuation pair clear, and shutter a compromised node before allies enter. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Threshold Key — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `portals_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Probability

**Identity and unique Transcendence — Causal Ledger.** Declare a limited set of combat outcomes and track actual resolved risks. Spend a bounded success allocation to influence an eligible future interaction, then accept an authored drawback; repeated rolls cannot force certainty.

**Existing registered techniques (preserved):** Hunter Fortune Ward (`probability_1`, MEDIUM, 100 ticks); Hunter Misfortune Field (`probability_2`, MEDIUM, 160 ticks); Hunter Probability Authority (`probability_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Risk Reading | passive | Planned |
| Intermediate | Declared Outcome | utility | Planned |
| Advanced | Weighted Ward | defense | Planned |
| Advanced | Unlucky Opening | control | Planned |
| Advanced | Shared Fortune | support | Planned |
| Expert | Consequence Transfer | counter | Planned |
| Master | Field of Possibilities | control | Planned |
| Transcendent | Causal Ledger | passive | Planned |

**Counters and resource limits.** Finite scope, explicit event types, diminishing repeated targets and a consequence ledger prevent universal luck, reroll loops or loot duplication.

**Autonomous NPC plan.** Choose one high-value risk, protect an ally, and accept a conservative fallback when the declared interaction never happens. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Fate Die — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Fate. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Resolve declared risks and accept the required consequence without repeat-roll abuse. Complete rule: Bind an eligible future combat outcome to an explicit condition and conserved consequence.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Reality

**Identity and unique Transcendence — Consistent Reality.** Choose one authored local rule with explicit actors, limits and a visible boundary. Both its benefit and restriction apply consistently; changing the rule ends the old one and requires a new paid setup.

**Existing registered techniques (preserved):** Hunter Rule of Stillness (`reality_1`, MEDIUM, 160 ticks); Hunter Restorative Rewrite (`reality_2`, MEDIUM, 100 ticks); Hunter Reality Authority (`reality_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Clause Reading | utility | Planned |
| Intermediate | Consistent Ward | defense | Planned |
| Advanced | Declared Constraint | control | Planned |
| Advanced | Local Restoration | support | Planned |
| Advanced | Contradiction Strike | offense | Planned |
| Expert | Rejected Clause | counter | Planned |
| Master | Rule-Bound Theatre | control | Planned |
| Transcendent | Consistent Reality | passive | Planned |

**Counters and resource limits.** Rules cannot target arbitrary save data, inventories, ownership or commands; incompatible clauses, boundary breaks and suppression create counterplay.

**Autonomous NPC plan.** Select a rule that fits its squad's objective, honor friendly exclusions, and cancel a rule that would endanger civilians. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Axiom Shard — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Reality. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Maintain a consistent authored clause through both its advantage and its drawback. Complete rule: Enforce one visible local rule with symmetric limits, expiry and a break condition.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Telekinesis

**Identity and unique Transcendence — Dominion of Matter.** Allocate a bounded shared weight/precision budget across held objects, temporary matter and eligible targets. Use one controller for coordinated paths; releasing one hold frees its budget and restores native behavior.

**Existing registered techniques (preserved):** Hunter Psychic Grip (`telekinesis_1`, MEDIUM, 100 ticks); Hunter Psychic Throw (`telekinesis_2`, MEDIUM, 100 ticks); Hunter Telekinesis Authority (`telekinesis_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Force Grip | passive | Planned |
| Intermediate | Psychic Screen | defense | Planned |
| Advanced | Multi-Object Hold | utility | Planned |
| Advanced | Force Step | movement | Planned |
| Advanced | Orbiting Debris | control | Planned |
| Advanced | Rescue Grip | support | Planned |
| Expert | Redirected Missile | counter | Planned |
| Master | Commanded Matter Field | control | Planned |
| Master | Coordinated Throw | offense | Planned |
| Transcendent | Dominion of Matter | passive | Planned |

**Counters and resource limits.** Mass, target resistance, sight and suppression impose limits; block debris is cosmetic/authored and cannot duplicate or steal world resources.

**Autonomous NPC plan.** Hold only useful objects, protect a threatened ally, and choose controlled paths rather than scattering projectiles through its squad. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Psychic Fulcrum — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `telekinesis_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Teleportation

**Identity and unique Transcendence — Perfect Arrival.** Preserve a few validated arrival frames with position, facing and collision clearance. Choose an eligible anchor to escape or intercept; moving geometry invalidates an arrival instead of allowing clipping.

**Existing registered techniques (preserved):** Hunter Blink Strike (`teleportation_1`, MEDIUM, 100 ticks); Hunter Return Anchor (`teleportation_2`, MEDIUM, 100 ticks); Hunter Teleportation Authority (`teleportation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Safe Anchor | utility | Planned |
| Intermediate | Blink Guard | defense | Planned |
| Advanced | Linked Blink | movement | Planned |
| Advanced | Rescue Step | support | Planned |
| Advanced | Displaced Strike | offense | Planned |
| Expert | Return Counter | counter | Planned |
| Master | Instant Circuit | movement | Planned |
| Transcendent | Perfect Arrival | passive | Planned |

**Counters and resource limits.** Anchor limits, unloaded areas, hostile seals and blocked destinations prevent universal escape; no forced ally teleport or dimension bypass.

**Autonomous NPC plan.** Keep a retreat anchor, use native approach intent for strikes, and rescue only an eligible ally to clear ground. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Wayfinder Pin — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `teleportation_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Time

**Identity and unique Transcendence — Temporal Sovereignty.** Allocate a bounded temporal budget between local slowing, delayed releases and a few position/velocity snapshots. Rewind only validated actor motion; damage, items, death rewards, XP, cooldown ownership and world saves are not rewound.

**Existing registered techniques (preserved):** Hunter Temporal Lock (`time_1`, MEDIUM, 160 ticks); Hunter Borrowed Moment (`time_2`, MEDIUM, 100 ticks); Hunter Time Authority (`time_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Temporal Reading | passive | Planned |
| Intermediate | Brief Reprieve | defense | Planned |
| Advanced | Time Snare | control | Planned |
| Advanced | Actor Snapshot | utility | Planned |
| Advanced | Borrowed Step | movement | Planned |
| Expert | Delayed Strike | counter | Planned |
| Expert | Rescue Moment | support | Planned |
| Master | Localized Chronosphere | control | Planned |
| Master | Rewind Position | utility | Planned |
| Transcendent | Temporal Sovereignty | passive | Planned |

**Counters and resource limits.** Finite duration, resistant targets, broken domains and suppression counter it; cannot duplicate loot, remove paid costs or freeze the server tick loop.

**Autonomous NPC plan.** Buy a real escape moment, delay a dangerous hostile action, and avoid spending a whole domain on a weak lone target. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Chronicle Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Eternal Stasis.

**Selective Authority.** Authority of Time. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Resolve a temporal trial without duplicating damage, loot, costs, XP or cooldowns. Complete rule: Choose causal delay/ordering within an explicit local event window; settled economy and save data remain irreversible.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ability Theft

**Identity and unique Transcendence — Law of Acquisition.** Win an authored contested technique window and temporarily deny only the supported hostile expression while holding a bounded echo. Persistent acquisition requires a separate valid path and cannot overwrite the original owner's identity or uniqueness ledger.

**Existing registered techniques (preserved):** Hunter Seize Technique (`ability_theft_1`, MEDIUM, 100 ticks); Hunter Stolen Echo (`ability_theft_2`, HIGH, 100 ticks); Hunter Ability Theft Authority (`ability_theft_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Seizure Analysis | utility | Planned |
| Intermediate | Captured Slot | passive | Planned |
| Advanced | Contested Seizure | control | Planned |
| Advanced | Refined Stolen Echo | offense | Planned |
| Expert | Acquisition Counter | counter | Planned |
| Master | Bounded Repertoire | utility | Planned |
| Transcendent | Law of Acquisition | passive | Planned |

**Counters and resource limits.** Resistance, source rules, timeout and finite slots matter; no stealing System, rank, private data, unearned mastery or unrestricted permanent powers.

**Autonomous NPC plan.** Seize the most dangerous eligible expression, keep a safe replay, and release a powerless target rather than spamming theft. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Acquisition Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Acquisition. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Win a permitted contested expression, use it lawfully and surrender an invalid acquisition. Complete rule: Change a supported acquisition permission through an explicit trial while preserving uniqueness, exclusivity and original identity.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Copy

**Identity and unique Transcendence — Faithful Replication.** Keep a bounded repertoire of validated observations with explicit source policy and mastery provenance. Replay a permitted technique with its original weaknesses; copying a pattern never copies ownership, rank, System, fragments or trials.

**Existing registered techniques (preserved):** Hunter Observe Technique (`copy_1`, MEDIUM, 100 ticks); Hunter Replay Technique (`copy_2`, HIGH, 100 ticks); Hunter Copy Authority (`copy_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Technique Analysis | utility | Planned |
| Intermediate | Pattern Retention | passive | Planned |
| Advanced | Counterstudy | defense | Planned |
| Advanced | Refined Replay | offense | Planned |
| Expert | Authored Combination | utility | Planned |
| Master | Perfect Observation | passive | Planned |
| Transcendent | Faithful Replication | passive | Planned |

**Counters and resource limits.** Worldwide uniqueness, player exclusivity, disabled powers, source caps and replay limits apply continuously; recursive copying and Authority theft are denied.

**Autonomous NPC plan.** Observe a useful eligible technique, choose a role-fitting replay, and discard an invalid source rather than inventing a substitute power. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Replication Codex — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Replication. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Reproduce eligible techniques faithfully while preserving weaknesses, costs and source restrictions. Complete rule: Replicate an authored interaction rule within a bounded repertoire; cannot copy Authority, System, rank or ownership records.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Cursed Energy

**Identity and unique Transcendence — Refined Cursed Expression.** Choose an authored cursed expression and coordinate timed melee, reinforcement and limited reverse recovery. A domain changes that expression's interactions within a visible boundary instead of granting every cursed technique.

**Existing registered techniques (preserved):** Hunter Black Flash (`cursed_energy_1`, MEDIUM, 100 ticks); Hunter Cursed Reinforcement (`cursed_energy_2`, MEDIUM, 100 ticks); Hunter Cursed Energy Authority (`cursed_energy_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Cursed Flow | passive | Planned |
| Intermediate | Residual Sense | utility | Planned |
| Advanced | Divergent Strike | offense | Planned |
| Advanced | Focused Reinforcement | defense | Planned |
| Advanced | Binding Residue | control | Planned |
| Expert | Precision Black Flash | counter | Planned |
| Expert | Reverse Recovery | support | Planned |
| Master | Personal Domain | control | Planned |
| Transcendent | Refined Cursed Expression | passive | Planned |

**Counters and resource limits.** Timing, finite reserves, broken domains and suppression matter; no automatic Black Flash, universal healing or copying native progression systems.

**Autonomous NPC plan.** Use native attack timing, reinforce before exposure, and spend reverse recovery on a real wound rather than idle health manipulation. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Cursed Focus — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `cursed_energy_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Illusions

**Identity and unique Transcendence — Manifested Illusion.** Give a limited set of authored illusions temporary interaction: one can draw a projectile or provide fragile cover, but interacting reveals its nature and consumes its allocation. Preserve actual entity identity and server targeting.

**Existing registered techniques (preserved):** Hunter Mirror Images (`illusions_1`, MEDIUM, 100 ticks); Hunter False Horizon (`illusions_2`, MEDIUM, 100 ticks); Hunter Illusions Authority (`illusions_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Perception Reading | passive | Planned |
| Intermediate | Illusory Marker | utility | Planned |
| Advanced | False Cover | defense | Planned |
| Advanced | Mirage Corridor | control | Planned |
| Advanced | Displaced Silhouette | movement | Planned |
| Expert | Mirror Counter | counter | Planned |
| Master | Theatre of Mirrors | control | Planned |
| Transcendent | Manifested Illusion | passive | Planned |

**Counters and resource limits.** Sensing, contact, area attacks and suppression reveal illusions; no fake ownership, inventory items or irreversible client deception.

**Autonomous NPC plan.** Redirect a real threat, cover an ally's retreat, and move an exposed illusion rather than spawning endless identical decoys. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Mirage Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `illusions_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Mind Manipulation

**Identity and unique Transcendence — Bounded Cognition.** Assign short, explicitly authored distraction/interrupt states to eligible hostiles and a voluntary calming signal to allies. Maintain a bounded attention budget and restore the previous native AI state on expiry.

**Existing registered techniques (preserved):** Hunter Discord Command (`mind_manipulation_1`, MEDIUM, 100 ticks); Hunter Psychic Interdiction (`mind_manipulation_2`, MEDIUM, 100 ticks); Hunter Mind Manipulation Authority (`mind_manipulation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Mental Reading | passive | Planned |
| Intermediate | Psychic Boundary | defense | Planned |
| Advanced | Conflicting Command | control | Planned |
| Advanced | Memory Echo | utility | Planned |
| Advanced | Calming Signal | support | Planned |
| Expert | Command Reversal | counter | Planned |
| Master | Mental Theatre | control | Planned |
| Transcendent | Bounded Cognition | passive | Planned |

**Counters and resource limits.** Resistance, contact, wards and suppression counter control; no permanent personality rewrite, forced player agency or guild/identity ownership changes.

**Autonomous NPC plan.** Interrupt a dangerous foe, calm a threatened ally only where permitted, and prefer native hostility rules over arbitrary mind-control targets. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Cognition Knot — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `mind_manipulation_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Necromancy

**Identity and unique Transcendence — Deathless Host.** Coordinate a small number of active leaders and shared formation representations for a larger visual host. Assign guard, ranged and restraint roles; losing a leader disables its formation until reconstituted at a real cost.

**Existing registered techniques (preserved):** Hunter Skeletal Retainer (`necromancy_1`, MEDIUM, 160 ticks); Hunter Grave Grasp (`necromancy_2`, MEDIUM, 100 ticks); Hunter Necromancy Authority (`necromancy_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Grave Sense | passive | Planned |
| Intermediate | Bone Sentinel | defense | Planned |
| Advanced | Deathly Scout | utility | Planned |
| Advanced | Grave Circle | control | Planned |
| Advanced | Retainer Mending | support | Planned |
| Expert | Grave Archer | offense | Planned |
| Expert | Sacrificial Guard | counter | Planned |
| Master | Ordered Legion | control | Planned |
| Master | Command Hierarchy | utility | Planned |
| Transcendent | Deathless Host | passive | Planned |

**Counters and resource limits.** Summons have no loot/XP, fragment ownership or infinite on-death chains; control range, suppression and leader loss matter; no duplication of native SLR shadow progression.

**Autonomous NPC plan.** Use role-based formations, keep allies' paths clear, and recall a weak unit rather than replacing native shadow extraction or rewards. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Grave Standard — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Death. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Maintain an organized temporary host, lose a leader and recover without farming deaths or replacing SLR shadows. Complete rule: Assign a bounded death/retainer covenant with explicit expiry and no copied identities or permanent reward loops.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Shrine

**Identity and unique Transcendence — Surgical Shrine.** Assign cuts to a bounded set of exposed hostile surfaces within a controlled domain. A focused cutting line sacrifices area coverage; friendly and structural exclusions remain authoritative.

**Existing registered techniques (preserved):** Hunter Dismantle (`shrine_1`, MEDIUM, 100 ticks); Hunter Malevolent Shrine (`shrine_2`, MEDIUM, 160 ticks); Hunter Shrine Authority (`shrine_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Cut Reading | passive | Planned |
| Intermediate | Cleave | offense | Planned |
| Advanced | Crosscut Lanes | control | Planned |
| Advanced | Severing Screen | defense | Planned |
| Expert | Measured Reprisal | counter | Planned |
| Master | World-Cutting Line | offense | Planned |
| Transcendent | Surgical Shrine | passive | Planned |

**Counters and resource limits.** Occlusion, domain breaks, suppression and finite cut cadence permit escape; no arbitrary world slicing, infinite hits or automatic deletion of bosses.

**Autonomous NPC plan.** Choose a narrow useful lane, maintain friendly exclusion, and avoid domains around civilians. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Shrine Measuring Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `shrine_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Soul Manipulation

**Identity and unique Transcendence — Sovereign Soul Boundary.** Maintain explicit bounded soul links with different hostile restraint and allied protection permissions. Sever a dangerous link to prevent spillover; stabilization preserves identity and never creates a copy of a player or hunter.

**Existing registered techniques (preserved):** Hunter Soul Tether (`soul_manipulation_1`, MEDIUM, 100 ticks); Hunter Soul Ward (`soul_manipulation_2`, MEDIUM, 100 ticks); Hunter Soul Manipulation Authority (`soul_manipulation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Soul Reading | passive | Planned |
| Intermediate | Soul Boundary | defense | Planned |
| Advanced | Soul Pin | control | Planned |
| Advanced | Spirit Stabilization | support | Planned |
| Advanced | Echo Trace | utility | Planned |
| Expert | Soul Reversal | counter | Planned |
| Master | Soul Constellation | control | Planned |
| Master | Shared Soul Ward | support | Planned |
| Transcendent | Sovereign Soul Boundary | passive | Planned |

**Counters and resource limits.** Consent/ally rules, finite links, cleanse, suppression and resistance matter; it cannot rewrite personality, steal identities or create indefinite immortality.

**Autonomous NPC plan.** Protect one vulnerable ally, disrupt a dangerous hostile link, and avoid exposing the squad to a shared damage route. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Soul Resonator — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Selective Authority.** Authority of Souls. Partial manifestation follows compatible attunement and a partial trial; Complete requires an additional family-specific trial. Stabilize an eligible ally and sever a hostile link while preserving identity and consent. Complete rule: Choose a bounded soul-boundary rule that redirects only explicitly eligible interactions.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Telepathy

**Identity and unique Transcendence — Shared Awareness.** Share bounded threat observations and warnings between eligible squad members. The network improves reaction choice and coordination while each hunter keeps native personality, target rules and agency.

**Existing registered techniques (preserved):** Hunter Hunter Sense (`telepathy_1`, MEDIUM, 100 ticks); Hunter Mind Lance (`telepathy_2`, MEDIUM, 100 ticks); Hunter Telepathy Authority (`telepathy_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Intent Reading | passive | Planned |
| Intermediate | Shared Warning | support | Planned |
| Advanced | Linked Awareness | utility | Planned |
| Advanced | Focused Interruption | control | Planned |
| Advanced | Psychic Quiet | defense | Planned |
| Expert | Thought Reprisal | counter | Planned |
| Master | Squad Mindlink | support | Planned |
| Transcendent | Shared Awareness | passive | Planned |

**Counters and resource limits.** Range, line interruptions, mental wards and suppression break communication; no reading private player text, controlling allies or exposing hidden potential.

**Autonomous NPC plan.** Warn the ally facing a real threat, interrupt an exposed hostile action, and avoid issuing a competing squad scheduler. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Thought Beacon — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `telepathy_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Beast Summoning

**Identity and unique Transcendence — Wild Concord.** Maintain a bounded pack with distinct scout, guardian and harrier roles. Shared signals coordinate one hunt/retreat plan while each living summoned unit has limited independent behavior; changing roles incurs a real command delay.

**Existing registered techniques (preserved):** Hunter Hunting Pack (`beast_summoning_1`, MEDIUM, 160 ticks); Hunter Beast Bond (`beast_summoning_2`, MEDIUM, 100 ticks); Hunter Beast Summoning Authority (`beast_summoning_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Pack Signals | passive | Planned |
| Intermediate | Beast Scout | utility | Planned |
| Advanced | Guardian Beast | defense | Planned |
| Advanced | Harrier Pack | control | Planned |
| Advanced | Pack Rescue | support | Planned |
| Expert | Alpha Pounce | offense | Planned |
| Master | Coordinated Hunt | control | Planned |
| Master | Pack Sanctuary | support | Planned |
| Transcendent | Wild Concord | passive | Planned |

**Counters and resource limits.** Finite pack capacity, range, suppression and disrupted leadership matter; no loot/XP breeding loops or replacing native pet ownership.

**Autonomous NPC plan.** Keep a scout ahead, interpose a guardian for the healer, and withdraw damaged summons instead of feeding endless replacements. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Pack Totem — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `beast_summoning_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Gate of Babylon

**Identity and unique Transcendence — Royal Treasury Dominion.** Coordinate a large shared portal/weapon formation and choose authored armament roles. Portal and weapon slots share finite allocation; releasing a special weapon retires its support portal instead of creating permanent gear.

**Existing registered techniques (preserved):** Hunter Royal Treasury (`gate_of_babylon_1`, MEDIUM, 100 ticks); Hunter Golden Bulwark (`gate_of_babylon_2`, MEDIUM, 100 ticks); Hunter Gate of Babylon Authority (`gate_of_babylon_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Treasury Catalogue | utility | Planned |
| Intermediate | Golden Shutter | defense | Planned |
| Advanced | Crossfire Treasury | offense | Planned |
| Advanced | Weapon Gate Net | control | Planned |
| Advanced | Royal Cover | support | Planned |
| Expert | Returned Armament | counter | Planned |
| Master | King's Procession | offense | Planned |
| Master | Vault Rampart | defense | Planned |
| Transcendent | Royal Treasury Dominion | passive | Planned |

**Counters and resource limits.** Warm-up, native reserves, occlusion and per-victim exposure budgets matter; projected weapons cannot be collected or sold.

**Autonomous NPC plan.** Use a small useful volley against ordinary threats, interpose a shutter for an ally, and reserve broad arrays for a crowded fight. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Treasury Key — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `gate_of_babylon_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the existing licensed CC0 Quaternius weapon meshes with source-specific portal, trail and impact effects. Native Epic Fight/WoM remains responsible for equipped weapon animation; large projections use shared controllers.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Puppet Master

**Identity and unique Transcendence — Distributed Puppetry.** Share a finite control budget between a few functional puppets and cosmetic formation members. Transfer a control channel deliberately; cutting a thread pauses that puppet and releases its restraints.

**Existing registered techniques (preserved):** Hunter Marionette (`puppet_master_1`, MEDIUM, 160 ticks); Hunter Binding Strings (`puppet_master_2`, MEDIUM, 100 ticks); Hunter Puppet Master Authority (`puppet_master_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Thread Capacity | passive | Planned |
| Intermediate | Scout Marionette | utility | Planned |
| Advanced | Interposing Puppet | defense | Planned |
| Advanced | Armed Marionette | offense | Planned |
| Advanced | String Field | control | Planned |
| Expert | Puppet Exchange | counter | Planned |
| Expert | Control Transfer | utility | Planned |
| Master | Marionette Theatre | control | Planned |
| Transcendent | Distributed Puppetry | passive | Planned |

**Counters and resource limits.** Line breaks, thread cuts, finite channels and suppression counter it; no commandeering player bodies, native inventories or permanently owned NPCs.

**Autonomous NPC plan.** Keep its own body protected, use the right puppet role, and recall a severed puppet rather than leaving unowned AI behind. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Master's Spindle — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `puppet_master_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Spirit Contract

**Identity and unique Transcendence — Concordant Pact.** Choose a small set of authored spirit terms with mutual benefits and restrictions. A guardian can spend its remaining manifestation on intercession, ending that contract's active support until legitimately restored.

**Existing registered techniques (preserved):** Hunter Bound Guardian (`spirit_contract_1`, MEDIUM, 160 ticks); Hunter Pact Blessing (`spirit_contract_2`, MEDIUM, 100 ticks); Hunter Spirit Contract Authority (`spirit_contract_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Spirit Counsel | utility | Planned |
| Intermediate | Pact Terms | passive | Planned |
| Advanced | Oath Guardian | defense | Planned |
| Advanced | Binding Covenant | control | Planned |
| Advanced | Shared Benediction | support | Planned |
| Expert | Protective Intercession | counter | Planned |
| Master | Spirit Council | support | Planned |
| Transcendent | Concordant Pact | passive | Planned |

**Counters and resource limits.** Pact terms, manifestation slots, native reserves and suppression prevent every boon at once; no forced contracts or unlimited resurrection.

**Autonomous NPC plan.** Choose terms matching its role, protect the most threatened ally, and honor a term's drawback when deciding to retreat. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Pact Tablet — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `spirit_contract_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ten Shadows

**Identity and unique Transcendence — Shadow Dominion.** Assign different shikigami roles and coordinate authored combinations through one bounded shadow command system. A defeated summon leaves a documented inheritance choice; a major adaptation summon requires its own trial and cannot supply universal immunity.

**Existing registered techniques (preserved):** Hunter Divine Dogs (`ten_shadows_1`, MEDIUM, 160 ticks); Hunter Nue (`ten_shadows_2`, MEDIUM, 160 ticks); Hunter Ten Shadows Authority (`ten_shadows_authority`, APEX, 600 ticks); Hunter Round Deer (`ten_shadows_round_deer`, HIGH, 300 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Shadow Channel | passive | Planned |
| Intermediate | Rabbit Escape | utility | Planned |
| Advanced | Toad Bind | control | Planned |
| Advanced | Great Serpent | offense | Planned |
| Advanced | Round Deer | support | Registered `ten_shadows_round_deer`; full family acceptance pending |
| Advanced | Shadow Storage Step | movement | Planned |
| Expert | Max Elephant | offense | Planned |
| Expert | Piercing Ox | offense | Planned |
| Expert | Summon Combination | utility | Planned |
| Master | Chimera Shadow Garden | control | Planned |
| Master | Adaptation Trial | offense | Planned |
| Transcendent | Shadow Dominion | passive | Planned |

**Counters and resource limits.** Summon slots, control range, suppression and lost shadow channels matter; temporary creatures give no XP/loot, do not own powers/fragments, and do not replace SLR's native shadow army.

**Autonomous NPC plan.** Use dogs to pressure, Nue for ranged cover, deer for real recovery and rabbit escape for retreat; choose a combination for the situation rather than summon every creature. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Shadow Menagerie Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** Umbral Judgment.

**Authority classification.** Preserve `ten_shadows_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Weapon Morphing

**Identity and unique Transcendence — Living Armament.** Change an authored power construct's collision role between edge, reach, shield and binding shapes. A committed change has a short transition and cannot cancel a paid native weapon attack or overwrite an equipped item's identity.

**Existing registered techniques (preserved):** Hunter Morphing Edge (`weapon_morphing_1`, MEDIUM, 100 ticks); Hunter Elastic Slash (`weapon_morphing_2`, MEDIUM, 100 ticks); Hunter Weapon Morphing Authority (`weapon_morphing_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Shape Memory | passive | Planned |
| Intermediate | Utility Form | utility | Planned |
| Advanced | Shield Form | defense | Planned |
| Advanced | Whip Form | offense | Planned |
| Advanced | Binding Form | control | Planned |
| Expert | Reactive Morph | counter | Planned |
| Master | Flowing Armament | offense | Planned |
| Transcendent | Living Armament | passive | Planned |

**Counters and resource limits.** Transition windows, limited reach, suppression and native attack ownership remain counters; no duplicating weapons or injecting arbitrary WoM movesets.

**Autonomous NPC plan.** Select a role-fitting shape, preserve native combo timing, and switch to shield only when there is an actual incoming threat. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Morphing Focus — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `weapon_morphing_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the existing licensed CC0 Quaternius weapon meshes with source-specific portal, trail and impact effects. Native Epic Fight/WoM remains responsible for equipped weapon animation; large projections use shared controllers.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Weapon Projection

**Identity and unique Transcendence — Perfect Armament Memory.** Retain authored weapon patterns with distinct collision and combat roles. A projection can be sacrificed into a bounded effect; tracing an appearance does not copy a mod's code, equipment ownership or all of its power.

**Existing registered techniques (preserved):** Hunter Traced Blade (`weapon_projection_1`, MEDIUM, 100 ticks); Hunter Traced Guard (`weapon_projection_2`, MEDIUM, 100 ticks); Hunter Weapon Projection Authority (`weapon_projection_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Structural Trace | utility | Planned |
| Intermediate | Armament Memory | passive | Planned |
| Advanced | Paired Projection | offense | Planned |
| Advanced | Traced Interposition | defense | Planned |
| Advanced | Borrowed Shape | support | Planned |
| Expert | Broken Phantasm | counter | Planned |
| Master | Projected Arsenal | offense | Planned |
| Transcendent | Perfect Armament Memory | passive | Planned |

**Counters and resource limits.** Patterns require observation, have explicit exclusions and expire without loot; breaking a projection removes its associated function.

**Autonomous NPC plan.** Pick the pattern its squad needs, protect an exposed ally, and sacrifice a projection only for a meaningful opening. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Tracing Lens — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `weapon_projection_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the existing licensed CC0 Quaternius weapon meshes with source-specific portal, trail and impact effects. Native Epic Fight/WoM remains responsible for equipped weapon animation; large projections use shared controllers.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Angel

**Identity and unique Transcendence — Seraphic Concord.** Allocate manifested wings between movement, ally protection and a focused judgment channel. Giving full coverage to an ally reduces the actor's mobility channel; the choice is visible and reversible at a paid cadence.

**Existing registered techniques (preserved):** Hunter Seraphic Mantle (`angel_1`, MEDIUM, 160 ticks); Hunter Judgment Lance (`angel_2`, MEDIUM, 100 ticks); Hunter Angel Authority (`angel_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Seraphic Poise | passive | Planned |
| Intermediate | Guiding Light | support | Planned |
| Advanced | Wing Aegis | defense | Planned |
| Advanced | Graceful Ascent | movement | Planned |
| Advanced | Radiant Restraint | control | Planned |
| Expert | Protective Judgment | counter | Planned |
| Master | Seraphic Sanctuary | support | Planned |
| Transcendent | Seraphic Concord | passive | Planned |

**Counters and resource limits.** Limited wing allocation, native reserves, suppression and gaps in coverage prevent simultaneous perfect mobility/defense.

**Autonomous NPC plan.** Cover a threatened teammate, preserve a landing route, and use judgment only when support obligations are satisfied. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Seraphic Pin — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `angel_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Retain the licensed Wings textures/rig and native actor skeleton. Assess a high-quality authored/permission-verified species model where a full creature form is intended; existing wing/aura starter evidence does not verify that future model.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Beast Transformation

**Identity and unique Transcendence — Primal Integration.** Blend a small authored set of senses, hide and movement traits into the normal actor rather than stacking every beast stat. A committed trait occupies a slot and preserves the actor's original identity and player agency.

**Existing registered techniques (preserved):** Hunter Primal Form (`beast_transformation_1`, MEDIUM, 160 ticks); Hunter Rending Pounce (`beast_transformation_2`, MEDIUM, 100 ticks); Hunter Beast Transformation Authority (`beast_transformation_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Primal Senses | passive | Planned |
| Intermediate | Chosen Beast Aspect | utility | Planned |
| Advanced | Hide Guard | defense | Planned |
| Advanced | Territorial Roar | control | Planned |
| Advanced | Predatory Climb | movement | Planned |
| Expert | Rending Reprisal | counter | Planned |
| Master | Alpha Charge | offense | Planned |
| Transcendent | Primal Integration | passive | Planned |

**Counters and resource limits.** Trait slots, terrain, sensory counters, native resources and suppression prevent universal adaptation or permanent uncontrolled transformation.

**Autonomous NPC plan.** Pick a useful aspect for terrain and role, protect its pack, and use native retreat before an unsafe charge. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Primal Totem — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `beast_transformation_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Devil

**Identity and unique Transcendence — Sovereign Devil.** Select an authored infernal stance with a real risk/recovery rule. Build a temporary reserve through legitimate combat commitments and spend it on a controlled burst; stance changes end incompatible benefits.

**Existing registered techniques (preserved):** Hunter Devil Trigger (`devil_1`, MEDIUM, 160 ticks); Hunter Infernal Rend (`devil_2`, MEDIUM, 100 ticks); Hunter Devil Authority (`devil_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Infernal Focus | passive | Planned |
| Intermediate | Devil Guard | defense | Planned |
| Advanced | Infernal Lance | offense | Planned |
| Advanced | Devil Rush | movement | Planned |
| Advanced | Dread Ring | control | Planned |
| Expert | Reprisal Trigger | counter | Planned |
| Master | Sin Burst | offense | Planned |
| Transcendent | Sovereign Devil | passive | Planned |

**Counters and resource limits.** Recovery exposure, suppression, finite reserves and native resource costs remain counters; no farming self-damage for permanent power.

**Autonomous NPC plan.** Use a sustainable stance, counter a committed hostile attack, and stop escalating when the squad needs defense. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Infernal Sigil — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `devil_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Retain the licensed Wings textures/rig and native actor skeleton. Assess a high-quality authored/permission-verified species model where a full creature form is intended; existing wing/aura starter evidence does not verify that future model.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Dragon

**Identity and unique Transcendence — Ancient Dragon.** Choose an authored draconic aspect changing breath geometry, scales and movement limitations. A powerful breath commits the chosen aspect and exposes a matching weakness; native walking and weapon combat remain available where the form permits.

**Existing registered techniques (preserved):** Hunter Draconic Ascension (`dragon_1`, MEDIUM, 160 ticks); Hunter Dragon Breath (`dragon_2`, MEDIUM, 100 ticks); Hunter Dragon Authority (`dragon_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Draconic Senses | passive | Planned |
| Intermediate | Scale Guard | defense | Planned |
| Advanced | Breath Sweep | offense | Planned |
| Advanced | Wing Burst | movement | Planned |
| Advanced | Dragon Pressure | control | Planned |
| Expert | Tail Reprisal | counter | Planned |
| Expert | Elemental Breath Choice | utility | Planned |
| Master | Elder Breath | offense | Planned |
| Master | Ancient Scales | defense | Planned |
| Transcendent | Ancient Dragon | passive | Planned |

**Counters and resource limits.** Aspect weaknesses, breath warm-up, tight terrain, native energy and suppression matter; no destructive boss grief or permanent size escalation.

**Autonomous NPC plan.** Pick an aspect for the threat, sweep away from allies, and avoid giant-form casting in cramped native navigation lanes. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Dragonheart Scale — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `dragon_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Retain the licensed Wings textures/rig and native actor skeleton. Assess a high-quality authored/permission-verified species model where a full creature form is intended; existing wing/aura starter evidence does not verify that future model.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Elemental Body

**Identity and unique Transcendence — Perfect Elemental Continuity.** Redistribute a finite manifested body between cohesive and dispersed regions. The selected element changes traversal/defense rules and weaknesses; dispersal ends incompatible offense and cannot make the whole actor permanently untouchable.

**Existing registered techniques (preserved):** Hunter Elemental Body (`elemental_body_1`, MEDIUM, 160 ticks); Hunter Elemental Discharge (`elemental_body_2`, MEDIUM, 100 ticks); Hunter Elemental Body Authority (`elemental_body_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Elemental Cohesion | passive | Planned |
| Intermediate | Chosen Element | utility | Planned |
| Advanced | Selective Dispersal | defense | Planned |
| Advanced | Elemental Flow | movement | Planned |
| Advanced | Aspect Burst | offense | Planned |
| Expert | Reconstituting Counter | counter | Planned |
| Master | Elemental Envelope | control | Planned |
| Transcendent | Perfect Elemental Continuity | passive | Planned |

**Counters and resource limits.** Elemental counters, cohesion cost, suppression and safe reconstitution positions matter; no global phasing, item loss or duplicate bodies.

**Autonomous NPC plan.** Choose the appropriate aspect, disperse only against an eligible threat, and reconstitute on a loaded collision-safe route. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Elemental Heart — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `elemental_body_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Phoenix

**Identity and unique Transcendence — Undying Covenant.** Reserve finite embers earned through a legitimate active manifestation for recovery or one eligible rebirth covenant. Rebirth consumes the reserve and ends the protective manifestation; it cannot repeatedly cancel every death.

**Existing registered techniques (preserved):** Hunter Phoenix Mantle (`phoenix_1`, MEDIUM, 160 ticks); Hunter Rebirth Covenant (`phoenix_2`, MEDIUM, 160 ticks); Hunter Phoenix Authority (`phoenix_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Ember Memory | passive | Planned |
| Intermediate | Healing Plume | support | Planned |
| Advanced | Phoenix Dive | offense | Planned |
| Advanced | Ash Screen | defense | Planned |
| Advanced | Flame Ascent | movement | Planned |
| Expert | Rekindled Counter | counter | Planned |
| Master | Renewal Field | support | Planned |
| Transcendent | Undying Covenant | passive | Planned |

**Counters and resource limits.** Suppression, depleted embers, interrupted recovery and native cooldowns counter renewal; no infinite invulnerability, XP from summoned flames or permanent flight.

**Autonomous NPC plan.** Protect a wounded ally, keep one emergency ember only when affordable, and retreat after using the rebirth covenant. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Phoenix Ember — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `phoenix_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Retain the licensed Wings textures/rig and native actor skeleton. Assess a high-quality authored/permission-verified species model where a full creature form is intended; existing wing/aura starter evidence does not verify that future model.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Saiyan

**Identity and unique Transcendence — Limit-Breaking Ascension.** Manage distinct authored transformation states with control, exhaustion and energy upkeep. A perfected state trades peak bursts for stable simultaneous movement/combat; temporary limits never raise native rank or remove human NPC potential ceilings.

**Existing registered techniques (preserved):** Hunter Super Saiyan (`saiyan_1`, MEDIUM, 160 ticks); Hunter Meteor Rush (`saiyan_2`, MEDIUM, 100 ticks); Hunter Saiyan Authority (`saiyan_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Battle Control | passive | Planned |
| Intermediate | Ki Reading | utility | Planned |
| Advanced | Focused Ki Wave | offense | Planned |
| Advanced | Controlled Burst | movement | Planned |
| Advanced | Ki Guard | defense | Planned |
| Expert | Ascended Form | offense | Planned |
| Expert | Momentum Counter | counter | Planned |
| Master | Perfected Form | passive | Planned |
| Master | Limit Wave | offense | Planned |
| Transcendent | Limit-Breaking Ascension | passive | Planned |

**Counters and resource limits.** Exhaustion, interrupted charge, suppression and finite native mana keep forms distinct; no permanent damage-farming stat growth or automatic access to every named transformation.

**Autonomous NPC plan.** Use a controlled form for sustained fights, reserve a burst for a real opening, and power down before fatigue endangers the squad. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Ascension Band — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `saiyan_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Titan

**Identity and unique Transcendence — Worldbearing Titan.** Brace a bounded giant frame to distribute a real impact across a protected sector. Moving releases the brace; a focused heavy action creates a recovery window instead of scaling every stat without limit.

**Existing registered techniques (preserved):** Hunter Titan Form (`titan_1`, MEDIUM, 160 ticks); Hunter Titan Stomp (`titan_2`, MEDIUM, 100 ticks); Hunter Titan Authority (`titan_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Stable Giant Frame | passive | Planned |
| Intermediate | Titan Brace | defense | Planned |
| Advanced | Sweeping Blow | offense | Planned |
| Advanced | Heavy Lift | utility | Planned |
| Advanced | Ground Shock | control | Planned |
| Expert | Anchored Reprisal | counter | Planned |
| Master | Worldbearing Guard | defense | Planned |
| Transcendent | Worldbearing Titan | passive | Planned |

**Counters and resource limits.** Size has an explicit ceiling, cramped terrain matters, movement/brace compete, and suppression ends the form safely without terrain destruction.

**Autonomous NPC plan.** Take a frontline position with room to turn, shield a useful sector, and leave narrow roads clear for its squad. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Titan's Brace — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `titan_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Barriers

**Identity and unique Transcendence — Living Aegis.** Distribute a finite protection budget across independently damaged panels. Reconfigure a cracked panel into a safe passage or interposition; moving protection exposes another sector rather than duplicating its full capacity.

**Existing registered techniques (preserved):** Hunter Aegis Dome (`barriers_1`, MEDIUM, 100 ticks); Hunter Bulwark Pulse (`barriers_2`, MEDIUM, 100 ticks); Hunter Barriers Authority (`barriers_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Stress Reading | passive | Planned |
| Intermediate | Selective Passage | utility | Planned |
| Advanced | Directional Panel | defense | Planned |
| Advanced | Ally Interposition | support | Planned |
| Advanced | Segmented Wall | control | Planned |
| Expert | Stress Release | counter | Planned |
| Master | Layered Citadel | defense | Planned |
| Master | Evacuation Dome | support | Planned |
| Transcendent | Living Aegis | passive | Planned |

**Counters and resource limits.** Visible stress, panel gaps, native energy, suppression and sustained multi-angle attacks counter defense; no permanent invulnerability or world-block grief.

**Autonomous NPC plan.** Cover the real incoming lane, leave ally escape paths, and retire unnecessary panels before extending the dome. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Aegis Keystone — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `barriers_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Healing

**Identity and unique Transcendence — Merciful Restoration.** Maintain a bounded triage queue of real hostile wounds and route finite recovery pulses to the most urgent eligible patient. Stabilize rather than endlessly refill; one intervention can buy a brief rescue window without creating immortality.

**Existing registered techniques (preserved):** Hunter Restoring Touch (`healing_1`, MEDIUM, 100 ticks); Hunter Sanctuary (`healing_2`, MEDIUM, 100 ticks); Hunter Healing Authority (`healing_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Triage Reading | utility | Planned |
| Intermediate | Wound Provenance | passive | Planned |
| Advanced | Focused Restoration | support | Planned |
| Advanced | Stabilizing Ward | defense | Planned |
| Advanced | Cleanse Wound | utility | Planned |
| Expert | Shared Triage | support | Planned |
| Expert | Emergency Intervention | counter | Planned |
| Master | Grand Recovery Field | support | Planned |
| Transcendent | Merciful Restoration | passive | Planned |

**Counters and resource limits.** Native energy, recent meaningful wounds, suppression and line of protection constrain it; no farming friendly damage, overheal-to-mana loops or automatic God rank.

**Autonomous NPC plan.** Follow native healer spacing, prioritize threatened allies, and preserve a reserve rather than casting at full-health teammates. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Triage Lantern — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `healing_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Intangibility

**Identity and unique Transcendence — Selective Tangibility.** Choose limited body/interaction phases while retaining a validated solid return frame. Phasing suspends incompatible offense and saves no permanent collision state; reconstitution validates the full native body volume.

**Existing registered techniques (preserved):** Hunter Phase Walk (`intangibility_1`, MEDIUM, 160 ticks); Hunter Spectral Passage (`intangibility_2`, MEDIUM, 100 ticks); Hunter Intangibility Authority (`intangibility_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Phase Awareness | passive | Planned |
| Intermediate | Solid Anchor | utility | Planned |
| Advanced | Selective Phase | defense | Planned |
| Advanced | Spectral Step | movement | Planned |
| Advanced | Rescue Passage | support | Planned |
| Expert | Reentry Counter | counter | Planned |
| Master | Controlled Reconstitution | utility | Planned |
| Transcendent | Selective Tangibility | passive | Planned |

**Counters and resource limits.** Duration, safe anchors, suppression and energy drain constrain it; no spectator mode, permanent noclip, unloaded travel or attacking through walls while immune.

**Autonomous NPC plan.** Use phase to escape a real threat, keep native retreat intent, and return to supported air before defending the squad. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Phase Anchor — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `intangibility_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Nullification

**Identity and unique Transcendence — Selective Silence.** Choose one supported hostile expression category to suppress within a visible finite field. Exempt eligible allies explicitly; suppressing a different category ends the old choice and cannot delete permanent learned abilities.

**Existing registered techniques (preserved):** Hunter Disrupt (`nullification_1`, MEDIUM, 100 ticks); Hunter Null Field (`nullification_2`, MEDIUM, 160 ticks); Hunter Nullification Authority (`nullification_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Expression Reading | passive | Planned |
| Intermediate | Selective Exception | utility | Planned |
| Advanced | Focused Silence | control | Planned |
| Advanced | Null Screen | defense | Planned |
| Advanced | Ally Exemption | support | Planned |
| Expert | Counter-Expression | counter | Planned |
| Master | Selective Null Domain | control | Planned |
| Transcendent | Selective Silence | passive | Planned |

**Counters and resource limits.** Preparation, category choice, resistance, boundary breaks and native reserves prevent universal shutdown; inventory, native progression and System ownership remain untouched.

**Autonomous NPC plan.** Interrupt the most dangerous expression, keep friendly support working, and fall back when the target changes tactics. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Silence Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `nullification_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Purification

**Identity and unique Transcendence — Immutable Sanctity.** Maintain a bounded clean refuge that removes eligible hostile effects while preserving beneficial and externally owned statuses. Cleansing a dangerous effect spends refuge allocation and opens a short vulnerability window.

**Existing registered techniques (preserved):** Hunter Purifying Light (`purification_1`, MEDIUM, 100 ticks); Hunter Consecration (`purification_2`, MEDIUM, 160 ticks); Hunter Purification Authority (`purification_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Corruption Reading | utility | Planned |
| Intermediate | Clean Boundaries | passive | Planned |
| Advanced | Focused Cleanse | support | Planned |
| Advanced | Purity Ward | defense | Planned |
| Advanced | Consecrated Path | control | Planned |
| Expert | Rebuking Light | counter | Planned |
| Master | Sanctified Refuge | support | Planned |
| Transcendent | Immutable Sanctity | passive | Planned |

**Counters and resource limits.** Native energy, effect eligibility, suppressed wards and renewed pressure counter cleansing; it does not erase unrelated mod progression, forms or player choices.

**Autonomous NPC plan.** Cleanse a genuine harmful effect, protect the recovery lane, and avoid stripping useful teammate effects. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Sanctity Bell — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `purification_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Reflection

**Identity and unique Transcendence — Perfect Reciprocity.** Match a bounded set of incoming trajectories with explicit reflection planes. A returned effect keeps safe native attribution and cannot be reflected by the same chain again; an absorbed unmatched hit still hurts.

**Existing registered techniques (preserved):** Hunter Mirror Ward (`reflection_1`, MEDIUM, 100 ticks); Hunter Reversal Field (`reflection_2`, MEDIUM, 100 ticks); Hunter Reflection Authority (`reflection_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Angle Reading | passive | Planned |
| Intermediate | Mirror Tuning | utility | Planned |
| Advanced | Directional Mirror | defense | Planned |
| Advanced | Ally Reflection | support | Planned |
| Advanced | Focused Return | offense | Planned |
| Expert | Reciprocal Counter | counter | Planned |
| Master | Mirror Constellation | defense | Planned |
| Transcendent | Perfect Reciprocity | passive | Planned |

**Counters and resource limits.** Angles, threat type, simultaneous limit, suppression and non-projectile attacks provide counters; no infinite reflection recursion or ownership theft.

**Autonomous NPC plan.** Face the real threat, protect an ally's lane, and choose to block rather than return a shot through friendly space. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Reciprocity Mirror — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `reflection_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Reinforcement

**Identity and unique Transcendence — Unified Reinforcement.** Route finite reinforcement between an attacking limb, a guarded sector and an eligible ally. A transfer removes its prior allocation and respects native attack commitments; precision changes how force travels instead of simply adding permanent stats.

**Existing registered techniques (preserved):** Hunter Body Reinforcement (`reinforcement_1`, MEDIUM, 100 ticks); Hunter Impact Fortification (`reinforcement_2`, MEDIUM, 100 ticks); Hunter Reinforcement Authority (`reinforcement_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Force Alignment | passive | Planned |
| Intermediate | Focused Limb | utility | Planned |
| Advanced | Layered Brace | defense | Planned |
| Advanced | Shared Reinforcement | support | Planned |
| Advanced | Transmitted Strike | offense | Planned |
| Expert | Impact Return | counter | Planned |
| Master | Perfect Transmission | passive | Planned |
| Transcendent | Unified Reinforcement | passive | Planned |

**Counters and resource limits.** Finite allocation, recovery windows, suppression and mixed angles matter; no permanent native stat/rank changes or unlimited armor stacking.

**Autonomous NPC plan.** Reinforce the current role, share protection with a vulnerable ally, and avoid reallocating during an unsafe native attack commitment. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Conductor Band — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `reinforcement_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Sealing

**Identity and unique Transcendence — Living Seal Script.** Build a bounded dependency graph of authored seals with visible anchors and release conditions. Breaking a prerequisite releases its dependents; a strong suppression seal consumes the network's attention and cannot lock all powers indefinitely.

**Existing registered techniques (preserved):** Hunter Binding Sigil (`sealing_1`, MEDIUM, 100 ticks); Hunter Hex Lock (`sealing_2`, MEDIUM, 100 ticks); Hunter Sealing Authority (`sealing_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role | Implementation |
| --- | --- | --- | --- |
| Intermediate | Seal Reading | utility | Planned |
| Intermediate | Prepared Script | passive | Planned |
| Advanced | Layered Binding | control | Planned |
| Advanced | Ward Seal | defense | Planned |
| Advanced | Protective Script | support | Planned |
| Expert | Counter-Sigil | counter | Planned |
| Master | Interlocking Seal Array | control | Planned |
| Transcendent | Living Seal Script | passive | Planned |

**Counters and resource limits.** Preparation, visible break points, resistance, range and suppression permit escape; no permanent player imprisonment or editing ownership/progression records.

**Autonomous NPC plan.** Seal an exposed dangerous expression, protect one ally, and release a redundant binding to preserve resources. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Script Keystone — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `sealing_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Authored initial hybrids

### Umbral Judgment (`shadow_judgment`)

Shadow-linked skull/bone positions and a limited shadow route; separate manual formations from shikigami allocation.

Both families must be legitimately acquired. Illumination or severing the route removes the shadow property; no free summon inheritance.

Fusion Transcendence: A bounded judgment network can trade an offensive shadow route for one defensive interposition.

True Authority candidate: No automatic route.

### Storm Plasma (`storm_plasma`)

Ignite an ionized path with Fire and route Lightning through it to create a contained plasma channel.

Conserves heat/conduction allocation, respects walls and friendly lanes, and grants no free standalone Plasma acquisition.

Fusion Transcendence: Reshape one stable channel between cutting beam and protective vent without duplicating its energy.

True Authority candidate: No automatic route.

### Singularity Weave (`singularity`)

Bind finite gravitational anchors to authored spatial boundaries for controlled trajectory capture and safe release.

Cannot consume world blocks, create inaccessible prisons or bypass dimension/acquisition rules.

Fusion Transcendence: Choose a bounded reference-frame fold that requires maintaining both anchor and exit.

True Authority candidate: Yes, with separately authored fragment/trial requirements and both original acquisition rules.

### Eternal Stasis (`eternal_stasis`)

Hold a limited frozen cell in a local temporal lease and choose when its stored motion is released.

Finite duration/resistance, conserved costs and protected exits; never freezes the server or rewinds rewards.

Fusion Transcendence: A stasis cell can preserve one eligible rescue interval while releasing the rest of the field.

True Authority candidate: No automatic route.

### Adaptive Regeneration (`adaptive_regeneration`)

Use a bounded learned wound profile to target legitimate recovery rather than equipping all resistances.

Recent meaningful wounds, native energy, switching delay and finite adaptation slots remain mandatory.

Fusion Transcendence: Exchange one defensive adaptation for accelerated repair of its matching wound category, then accept its exposure window.

True Authority candidate: No automatic route.

## Inspiration and provenance

See [POWER_INSPIRATION_RESEARCH.md](POWER_INSPIRATION_RESEARCH.md) for primary inspiration references and [ASSET_RESEARCH.md](ASSET_RESEARCH.md) plus `asset-library/manifest.json` for actual licensed imports. A recognizable inspiration does not grant permission to redistribute assets from it. Research candidates are not packaged assets.
