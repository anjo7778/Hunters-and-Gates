# Complete power design catalogue

This is the authored target for the 74-family expansion. **A design entry is not an implemented or verified power.** Actual status and proof are tracked in [EXPANSION_STATUS.md](EXPANSION_STATUS.md). Existing IDs, earned unlocks, native resources, SLR controls, Epic Fight/WoM combat and both shared development lanes remain authoritative.

B/I/A/E/M/T denote the six independent mastery stages. Each stage must change available tactics; neither Hunter rank nor awakening rarity grants it. Existing native costs and cooldowns are retained for registered skills. New fundamentals provisionally use LOW, control/support MEDIUM, sustained fields HIGH, and signatures APEX native cost bands; exact per-skill durations, costs, cooldowns and outcome tests must be recorded with implementation. These provisional bands are not balance acceptance.

Every family keeps ordinary native movement and weapon combat. A family with no dedicated movement technique grants no unrelated dash. Utility/support/control can be its primary offensive contribution instead of an invented damage spell. Artifacts are optional, cannot grant a family or bypass mastery/availability/Authority, and must use the shared item/inventory/economy owners.

Large attacks use bounded shared controllers, loaded terrain, native friendly-fire/visibility and a shared per-victim exposure budget. No arbitrary world-block replacement, permanent unowned entities, rewards from temporary summons, infinite reflection or free resource loops are permitted.

Every family has authored mastery milestones in `mastery_challenges.json`. New moves must receive individual unlock prerequisites and family-specific native outcome proofs; full six-stage playthrough remains an acceptance requirement. Native System/archive/training adapters expose the existing owner records, not a second progression economy.

True Authority is initially limited to the 16 routes below. All existing `_authority` skill IDs remain; noneligible ones become signatures/ultimates. Legacy earned techniques do not silently create new Partial/Complete Authority ownership. Fragments, attunement and trials are separate from mastery and rank.

## Sans

**Identity and unique Transcendence — Absolute Judgment.** Coordinate independent offensive and defensive skulls, bone hazards and eligible evasions while the actor moves or attacks. Allocate a small threat-appropriate persistent squad, track targets independently, intercept real threats, obey reserve/priority controls, and leave massive wall attacks manual by default.

**Existing registered techniques (preserved):** Bone Barrage (`bone_barrage`, LOW, 60 ticks); Hunter Shortcut (`shortcut`, LOW, 100 ticks); Gaster Blaster (`gaster_blaster`, HIGH, 240 ticks); Hunter Sans Authority (`sans_authority`, APEX, 600 ticks); Blaster Wall (`sans_blaster_wall`, APEX, 280 ticks).

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Twin Blasters | offense |
| Intermediate | Quad Blasters | offense |
| Intermediate | Bone Spikes | control |
| Intermediate | Bone Armor | defense |
| Advanced | Crossfire | offense |
| Advanced | Blaster Barrage | offense |
| Advanced | Tracking Blasters | offense |
| Advanced | Blaster Shield | defense |
| Advanced | Counter Blaster | counter |
| Advanced | Bone Wall | control |
| Advanced | Bone Prison | control |
| Advanced | Bone Wave | offense |
| Advanced | Blue Bones | control |
| Advanced | Blue Soul | control |
| Advanced | Soul Slam | control |
| Expert | Orbital Blasters | offense |
| Expert | Blaster Formation | offense |
| Expert | Concentrated Judgment | offense |
| Expert | Gravity Reversal | control |
| Expert | Soul Immobilization | control |
| Expert | Chain Shortcut | movement |
| Expert | Emergency Shortcut | movement |
| Expert | Instinctive Dodge | defense |
| Expert | Karmic Retribution | passive |
| Master | Blaster Wall | offense |
| Master | Blaster Dome | defense |
| Master | Blaster Tunnel | control |
| Master | Bone Storm | offense |
| Master | Autonomous Bone Manipulation | utility |
| Master | Judgment Domain | control |
| Transcendent | Judgment Rain | offense |
| Transcendent | Absolute Judgment | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Conductive Mark | passive |
| Intermediate | Flash Step | movement |
| Advanced | Grounding Rod | defense |
| Advanced | Thunder Spear | offense |
| Advanced | Arc Network | control |
| Expert | Return Stroke | counter |
| Expert | Storm Sense | utility |
| Master | Coordinated Thunderstorm | offense |
| Master | Faraday Shelter | defense |
| Transcendent | Living Lightning | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Blade Guard | defense |
| Intermediate | Arsenal Recall | utility |
| Advanced | Guided Volley | offense |
| Advanced | Pinning Lances | control |
| Advanced | Blade Step | movement |
| Expert | Parrying Constellation | counter |
| Expert | Escort Blades | support |
| Master | Thousandfold Phalanx | offense |
| Master | Arsenal Citadel | defense |
| Transcendent | Infinite Blade Dominion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Impact Screen | defense |
| Intermediate | Impulse Step | movement |
| Advanced | Momentum Anchor | utility |
| Advanced | Redirected Blow | counter |
| Advanced | Shared Brace | support |
| Expert | Focused Impulse | offense |
| Expert | Residual Recovery | passive |
| Master | Momentum Field | control |
| Transcendent | Closed Momentum Cycle | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Prism Anchor | utility |
| Intermediate | Resonant Facet | passive |
| Advanced | Crystal Cage | control |
| Advanced | Refracted Lance | offense |
| Advanced | Clear Resonance | support |
| Expert | Facet Return | counter |
| Master | Prismatic Citadel | defense |
| Master | Sevenfold Refraction | offense |
| Transcendent | Perfect Lattice | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Stone Rampart | defense |
| Intermediate | Grounded Stance | passive |
| Advanced | Fault Line | control |
| Advanced | Stone Step | movement |
| Advanced | Seismic Survey | utility |
| Expert | Rising Bastion | counter |
| Expert | Stone Fist | offense |
| Master | Terraced Battlefield | control |
| Master | Mountain Keep | defense |
| Transcendent | Worldbearing Foundation | passive |

**Counters and resource limits.** Needs loaded ground and preparation; airborne enemies bypass low faults; breaking a support severs that network section; structures expire without drops or terrain replacement.

**Autonomous NPC plan.** Establish cover before advancing, preserve lanes for allies, and use the native navigation intent rather than trapping its own squad in a circular wall. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Foundation Seal — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `earth_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Use the reviewed Kenney CC0 particle textures and shared authored geometry/animation for the family palette, charge, trajectories, impacts and fields. Reference native Minecraft/SLR sounds instead of redistributing their files; add external audio/models only with verified provenance and actual Minecraft quality checks.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Fire

**Identity and unique Transcendence — Primordial Flame.** Separate marked hostile combustion from allied warmth. Recycle extinguished owned flame zones into short-lived firebreaks and redirect a storm's safe corridors without creating terrain fire or free mana.

**Existing registered techniques (preserved):** Hunter Cinder Lance (`fire_1`, MEDIUM, 100 ticks); Hunter Flame Front (`fire_2`, MEDIUM, 160 ticks); Hunter Fire Authority (`fire_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Firebreak | defense |
| Intermediate | Flame Jet | movement |
| Advanced | Flame Pillar | offense |
| Advanced | Ash Veil | control |
| Advanced | Kindled Mark | passive |
| Expert | Backdraft Counter | counter |
| Expert | Warmth Transfer | support |
| Master | Crown of Embers | offense |
| Master | Controlled Firestorm | control |
| Transcendent | Primordial Flame | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Ice Screen | defense |
| Intermediate | Brittle Mark | passive |
| Advanced | Ice Prison | control |
| Advanced | Frost Bridge | movement |
| Advanced | Thermal Reading | utility |
| Expert | Shatter Counter | counter |
| Expert | Layered Frost | defense |
| Master | Glacial Battlefield | control |
| Master | Glacial Spearfall | offense |
| Transcendent | Absolute Winter | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Cooling Crust | defense |
| Intermediate | Heat Pressure | passive |
| Advanced | Magma Channels | control |
| Advanced | Volcanic Vent | offense |
| Advanced | Molten Tempering | utility |
| Expert | Crust Rupture | counter |
| Master | Caldera Field | control |
| Master | Basalt Carapace | defense |
| Transcendent | Living Mantle | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Root Snare | control |
| Intermediate | Living Ground | passive |
| Advanced | Briar Screen | defense |
| Advanced | Vine Traverse | movement |
| Advanced | Seed Scout | utility |
| Expert | Thorn Reprisal | counter |
| Expert | Shared Sap | support |
| Master | Worldroot Grove | control |
| Master | Season of Renewal | support |
| Transcendent | Worldroot Concord | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Water Screen | defense |
| Intermediate | Pressure Thread | utility |
| Advanced | Current Ride | movement |
| Advanced | Water Prison | control |
| Advanced | Cooling Wash | support |
| Expert | Returning Current | counter |
| Expert | Pressure Lance | offense |
| Master | Great Wave | control |
| Master | Flowing Citadel | defense |
| Transcendent | Endless Current | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Pressure Reading | utility |
| Intermediate | Windbreak | defense |
| Advanced | Rain Curtain | control |
| Advanced | Hail Front | offense |
| Advanced | Storm Draft | movement |
| Expert | Pressure Rebound | counter |
| Master | Four Fronts | control |
| Master | Clear Sky Refuge | support |
| Transcendent | Atmospheric Balance | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Air Step | movement |
| Intermediate | Crosswind Screen | defense |
| Advanced | Pressure Funnel | control |
| Advanced | Gale Lance | offense |
| Advanced | Tailwind Lane | support |
| Expert | Shear Reversal | counter |
| Expert | Pressure Sense | passive |
| Master | Eye of the Tempest | control |
| Transcendent | Still Air Sovereign | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Damage Reading | utility |
| Intermediate | Resistance Memory | passive |
| Advanced | Adaptive Layer | defense |
| Advanced | Targeted Recovery | support |
| Expert | Predicted Response | counter |
| Expert | Trait Selection | passive |
| Master | Reset Adaptation | utility |
| Transcendent | Perfect Evolution | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Coagulated Edge | passive |
| Intermediate | Blood Screen | defense |
| Advanced | Sanguine Threads | control |
| Advanced | Blood Sense | utility |
| Advanced | Crimson Pull | movement |
| Expert | Coagulation Counter | counter |
| Master | Crimson Network | control |
| Master | Life Circuit | support |
| Transcendent | Living Blood Dominion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Venom Profile | passive |
| Intermediate | Antidote | utility |
| Advanced | Adhesive Venom | control |
| Advanced | Corrosive Spit | offense |
| Advanced | Repellent Screen | defense |
| Expert | Reactive Toxin | counter |
| Master | Selective Miasma | control |
| Transcendent | Adaptive Venom Library | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Trail Sense | utility |
| Intermediate | Prey Study | passive |
| Advanced | Harrier Mark | control |
| Advanced | Predatory Feint | defense |
| Advanced | Cutoff Pounce | movement |
| Expert | Exposed-Opening Strike | counter |
| Master | Hunting Ground | control |
| Transcendent | Apex Pursuit | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Wound Memory | passive |
| Intermediate | Toxin Recovery | utility |
| Advanced | Emergency Stabilization | defense |
| Advanced | Shared Recovery | support |
| Expert | Scar Adaptation | passive |
| Master | Full Reconstitution | support |
| Transcendent | Eternal Body | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Momentum Reading | passive |
| Intermediate | Brake Step | defense |
| Advanced | Slipstream Trip | control |
| Advanced | Rapid Rescue | utility |
| Advanced | Passing Strikes | offense |
| Expert | Afterimage Counter | counter |
| Master | Seven-Step Circuit | movement |
| Transcendent | Stillness at Velocity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Braced Leverage | passive |
| Intermediate | Controlled Lift | utility |
| Advanced | Ground Grapple | control |
| Advanced | Crushing Guard | defense |
| Advanced | Power Leap | movement |
| Expert | Returned Impact | counter |
| Master | Atlas Break | offense |
| Transcendent | Perfect Leverage | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Threat Reading | passive |
| Intermediate | Instinctive Guard | defense |
| Advanced | Reflex Step | movement |
| Advanced | Opening Counter | counter |
| Advanced | Quiet Mind | utility |
| Expert | Multi-Angle Evasion | defense |
| Master | Independent Reflex | passive |
| Transcendent | Effortless Awareness | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Vector Read | utility |
| Intermediate | Directed Step | movement |
| Advanced | Directional Ward | defense |
| Advanced | Vector Pin | control |
| Advanced | Vector Cut | offense |
| Expert | Momentum Reversal | counter |
| Expert | Ally Deflection | support |
| Master | Vector Frame | control |
| Transcendent | Absolute Vector Calculus | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Energy Profile | passive |
| Intermediate | Selective Absorption | defense |
| Advanced | Discharge Filter | utility |
| Advanced | Stored Discharge | offense |
| Advanced | Reserve Transfer | support |
| Expert | Overload Rejection | counter |
| Master | Absorption Field | control |
| Transcendent | Selective Conversion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Chakra Control | passive |
| Intermediate | Chakra Sense | utility |
| Intermediate | Surface Step | movement |
| Advanced | Chakra Guard | defense |
| Advanced | Thread Net | control |
| Advanced | Targeted Chakra Care | support |
| Advanced | Spiral Palm | offense |
| Expert | Chakra Clone | utility |
| Expert | Thread Reversal | counter |
| Master | Chakra Lattice | control |
| Transcendent | Inner Path Harmony | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Tool Construct | utility |
| Intermediate | Fabricated Cover | defense |
| Advanced | Support Drone | support |
| Advanced | Binding Frame | control |
| Advanced | Construct Step | movement |
| Advanced | Pattern Memory | passive |
| Expert | Functional Blueprint | utility |
| Expert | Replacement Shell | counter |
| Master | Workshop Field | control |
| Master | Repair Array | support |
| Transcendent | Living Blueprint | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Shadow Affinity | passive |
| Intermediate | Umbral Screen | defense |
| Intermediate | Shadow Step | movement |
| Advanced | Dark Scout | utility |
| Advanced | Shadow Tendrils | control |
| Advanced | Umbral Lance | offense |
| Expert | Shadow Double | counter |
| Master | Night Kingdom | control |
| Transcendent | Living Umbra | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Unmaking Sight | utility |
| Intermediate | Disintegration Screen | defense |
| Advanced | Weak-Point Sever | control |
| Advanced | Focused Erasure | offense |
| Expert | Interrupted Construct | counter |
| Master | Quiet Annihilation | control |
| Transcendent | Selective Unmaking | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Sanctified Presence | passive |
| Intermediate | Divine Ward | defense |
| Advanced | Benediction | support |
| Advanced | Consecrated Ground | control |
| Advanced | Grace Step | movement |
| Expert | Judicious Reprisal | counter |
| Master | Sanctuary of Dawn | support |
| Transcendent | Providence Covenant | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Ki Sense | utility |
| Intermediate | Ki Screen | defense |
| Intermediate | Ki Dash | movement |
| Advanced | Focused Lance | offense |
| Advanced | Pressure Ring | control |
| Advanced | Energy Circulation | passive |
| Expert | Wave Clash | counter |
| Master | Spiral Wave | offense |
| Master | Ki Bastion | defense |
| Transcendent | Perfect Circulation | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Revelation | utility |
| Intermediate | Light Screen | defense |
| Intermediate | Prism Step | movement |
| Advanced | Blind Angle | control |
| Advanced | Refraction Beam | offense |
| Advanced | Guiding Ray | support |
| Expert | Prismatic Return | counter |
| Master | Radiant Lattice | control |
| Transcendent | Prismatic Continuity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Ten | passive |
| Intermediate | Zetsu | utility |
| Intermediate | Gyo Strike | offense |
| Advanced | Ken | defense |
| Advanced | Ryu Step | movement |
| Advanced | In | utility |
| Advanced | Shu Binding | control |
| Expert | Ko Counter | counter |
| Expert | Authored Vow | passive |
| Master | En Territory | control |
| Transcendent | Perfect Personal Hatsu | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Ion Trace | passive |
| Intermediate | Containment Shell | defense |
| Intermediate | Ion Step | movement |
| Advanced | Magnetic Channel | control |
| Advanced | Plasma Cutter | offense |
| Expert | Overload Vent | counter |
| Expert | Controlled Tempering | support |
| Master | Stellar Array | offense |
| Transcendent | Stable Starfire | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Spatial Survey | utility |
| Intermediate | Fold Screen | defense |
| Advanced | Rift Anchor | control |
| Advanced | Folded Step | movement |
| Advanced | Planar Cut | offense |
| Expert | Pocket Refuge | utility |
| Expert | Angle Inversion | counter |
| Master | Folded Battlefield | control |
| Master | Refuge Corridor | support |
| Transcendent | Absolute Space | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Mass Reading | passive |
| Intermediate | Gravity Screen | defense |
| Advanced | Lift Field | control |
| Advanced | Gravitic Step | movement |
| Advanced | Falling Star | offense |
| Expert | Orbit Capture | counter |
| Expert | Weight Relief | support |
| Master | Three-Field Conjunction | control |
| Master | Controlled Singularity | offense |
| Transcendent | Sovereign Gravity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Spatial Reading | passive |
| Intermediate | Selective Admission | utility |
| Advanced | Reversal Red | offense |
| Advanced | Spatial Step | movement |
| Advanced | Blue Anchor | control |
| Expert | Convergence Counter | counter |
| Expert | Infinity Priority | defense |
| Master | Hollow Convergence | offense |
| Master | Bounded Void | control |
| Transcendent | Discriminating Infinity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Metal Sense | passive |
| Intermediate | Polar Screen | defense |
| Advanced | Polarity Mark | control |
| Advanced | Magnetic Traverse | movement |
| Advanced | Rail Burst | offense |
| Expert | Polarity Reversal | counter |
| Expert | Disarm Eligible Metal | utility |
| Master | Polar Lattice | control |
| Transcendent | Magnetic Dominion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Linked Pair | utility |
| Intermediate | Portal Shutter | defense |
| Advanced | Crossfire Gates | control |
| Advanced | Evacuation Pair | support |
| Advanced | Portal Chain | movement |
| Expert | Returned Trajectory | counter |
| Master | Gate Network | control |
| Master | Folded Bulwark | defense |
| Transcendent | Interlinked Thresholds | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Risk Reading | passive |
| Intermediate | Declared Outcome | utility |
| Advanced | Weighted Ward | defense |
| Advanced | Unlucky Opening | control |
| Advanced | Shared Fortune | support |
| Expert | Consequence Transfer | counter |
| Master | Field of Possibilities | control |
| Transcendent | Causal Ledger | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Clause Reading | utility |
| Intermediate | Consistent Ward | defense |
| Advanced | Declared Constraint | control |
| Advanced | Local Restoration | support |
| Advanced | Contradiction Strike | offense |
| Expert | Rejected Clause | counter |
| Master | Rule-Bound Theatre | control |
| Transcendent | Consistent Reality | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Force Grip | passive |
| Intermediate | Psychic Screen | defense |
| Advanced | Multi-Object Hold | utility |
| Advanced | Force Step | movement |
| Advanced | Orbiting Debris | control |
| Advanced | Rescue Grip | support |
| Expert | Redirected Missile | counter |
| Master | Commanded Matter Field | control |
| Master | Coordinated Throw | offense |
| Transcendent | Dominion of Matter | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Safe Anchor | utility |
| Intermediate | Blink Guard | defense |
| Advanced | Linked Blink | movement |
| Advanced | Rescue Step | support |
| Advanced | Displaced Strike | offense |
| Expert | Return Counter | counter |
| Master | Instant Circuit | movement |
| Transcendent | Perfect Arrival | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Temporal Reading | passive |
| Intermediate | Brief Reprieve | defense |
| Advanced | Time Snare | control |
| Advanced | Actor Snapshot | utility |
| Advanced | Borrowed Step | movement |
| Expert | Delayed Strike | counter |
| Expert | Rescue Moment | support |
| Master | Localized Chronosphere | control |
| Master | Rewind Position | utility |
| Transcendent | Temporal Sovereignty | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Seizure Analysis | utility |
| Intermediate | Captured Slot | passive |
| Advanced | Contested Seizure | control |
| Advanced | Refined Stolen Echo | offense |
| Expert | Acquisition Counter | counter |
| Master | Bounded Repertoire | utility |
| Transcendent | Law of Acquisition | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Technique Analysis | utility |
| Intermediate | Pattern Retention | passive |
| Advanced | Counterstudy | defense |
| Advanced | Refined Replay | offense |
| Expert | Authored Combination | utility |
| Master | Perfect Observation | passive |
| Transcendent | Faithful Replication | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Cursed Flow | passive |
| Intermediate | Residual Sense | utility |
| Advanced | Divergent Strike | offense |
| Advanced | Focused Reinforcement | defense |
| Advanced | Binding Residue | control |
| Expert | Precision Black Flash | counter |
| Expert | Reverse Recovery | support |
| Master | Personal Domain | control |
| Transcendent | Refined Cursed Expression | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Perception Reading | passive |
| Intermediate | Illusory Marker | utility |
| Advanced | False Cover | defense |
| Advanced | Mirage Corridor | control |
| Advanced | Displaced Silhouette | movement |
| Expert | Mirror Counter | counter |
| Master | Theatre of Mirrors | control |
| Transcendent | Manifested Illusion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Mental Reading | passive |
| Intermediate | Psychic Boundary | defense |
| Advanced | Conflicting Command | control |
| Advanced | Memory Echo | utility |
| Advanced | Calming Signal | support |
| Expert | Command Reversal | counter |
| Master | Mental Theatre | control |
| Transcendent | Bounded Cognition | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Grave Sense | passive |
| Intermediate | Bone Sentinel | defense |
| Advanced | Deathly Scout | utility |
| Advanced | Grave Circle | control |
| Advanced | Retainer Mending | support |
| Expert | Grave Archer | offense |
| Expert | Sacrificial Guard | counter |
| Master | Ordered Legion | control |
| Master | Command Hierarchy | utility |
| Transcendent | Deathless Host | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Cut Reading | passive |
| Intermediate | Cleave | offense |
| Advanced | Crosscut Lanes | control |
| Advanced | Severing Screen | defense |
| Expert | Measured Reprisal | counter |
| Master | World-Cutting Line | offense |
| Transcendent | Surgical Shrine | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Soul Reading | passive |
| Intermediate | Soul Boundary | defense |
| Advanced | Soul Pin | control |
| Advanced | Spirit Stabilization | support |
| Advanced | Echo Trace | utility |
| Expert | Soul Reversal | counter |
| Master | Soul Constellation | control |
| Master | Shared Soul Ward | support |
| Transcendent | Sovereign Soul Boundary | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Intent Reading | passive |
| Intermediate | Shared Warning | support |
| Advanced | Linked Awareness | utility |
| Advanced | Focused Interruption | control |
| Advanced | Psychic Quiet | defense |
| Expert | Thought Reprisal | counter |
| Master | Squad Mindlink | support |
| Transcendent | Shared Awareness | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Pack Signals | passive |
| Intermediate | Beast Scout | utility |
| Advanced | Guardian Beast | defense |
| Advanced | Harrier Pack | control |
| Advanced | Pack Rescue | support |
| Expert | Alpha Pounce | offense |
| Master | Coordinated Hunt | control |
| Master | Pack Sanctuary | support |
| Transcendent | Wild Concord | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Treasury Catalogue | utility |
| Intermediate | Golden Shutter | defense |
| Advanced | Crossfire Treasury | offense |
| Advanced | Weapon Gate Net | control |
| Advanced | Royal Cover | support |
| Expert | Returned Armament | counter |
| Master | King's Procession | offense |
| Master | Vault Rampart | defense |
| Transcendent | Royal Treasury Dominion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Thread Capacity | passive |
| Intermediate | Scout Marionette | utility |
| Advanced | Interposing Puppet | defense |
| Advanced | Armed Marionette | offense |
| Advanced | String Field | control |
| Expert | Puppet Exchange | counter |
| Expert | Control Transfer | utility |
| Master | Marionette Theatre | control |
| Transcendent | Distributed Puppetry | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Spirit Counsel | utility |
| Intermediate | Pact Terms | passive |
| Advanced | Oath Guardian | defense |
| Advanced | Binding Covenant | control |
| Advanced | Shared Benediction | support |
| Expert | Protective Intercession | counter |
| Master | Spirit Council | support |
| Transcendent | Concordant Pact | passive |

**Counters and resource limits.** Pact terms, manifestation slots, native reserves and suppression prevent every boon at once; no forced contracts or unlimited resurrection.

**Autonomous NPC plan.** Choose terms matching its role, protect the most threatened ally, and honor a term's drawback when deciding to retreat. All actions use existing native decision/resource ownership, effective per-family mastery and availability.

**Optional artifact.** Pact Tablet — changes one relevant authored interaction; it is not a required focus or an acquisition shortcut.

**Fusion compatibility.** No authored hybrid in the initial wave. Additional combinations require an explicit reviewed design and their own mastery, costs, limits and tests..

**Authority classification.** Preserve `spirit_contract_authority` as a high-mastery signature/ultimate. Transcendence remains available without a true Authority or a fragment.

**Models, animation, sound and effects.** Current native summon models are baseline evidence. Select and inspect suitable licensed animated models for authored summons/constructs; candidate Quaternius CC0 sources are research only until files, licenses, conversion quality and in-game rendering are verified.

**Acceptance.** Complete intended moveset, every mastery transition, the unique changed Transcendent rule, NPC policy/tactics, native resource use, save/reload, cleanup, actual models/animation, native combat compatibility, balance and crowded performance must pass. Catalogue entries and starter tests alone do not complete this family.

## Ten Shadows

**Identity and unique Transcendence — Shadow Dominion.** Assign different shikigami roles and coordinate authored combinations through one bounded shadow command system. A defeated summon leaves a documented inheritance choice; a major adaptation summon requires its own trial and cannot supply universal immunity.

**Existing registered techniques (preserved):** Hunter Divine Dogs (`ten_shadows_1`, MEDIUM, 160 ticks); Hunter Nue (`ten_shadows_2`, MEDIUM, 160 ticks); Hunter Ten Shadows Authority (`ten_shadows_authority`, APEX, 600 ticks).

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Shadow Channel | passive |
| Intermediate | Rabbit Escape | utility |
| Advanced | Toad Bind | control |
| Advanced | Great Serpent | offense |
| Advanced | Round Deer | support |
| Advanced | Shadow Storage Step | movement |
| Expert | Max Elephant | offense |
| Expert | Piercing Ox | offense |
| Expert | Summon Combination | utility |
| Master | Chimera Shadow Garden | control |
| Master | Adaptation Trial | offense |
| Transcendent | Shadow Dominion | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Shape Memory | passive |
| Intermediate | Utility Form | utility |
| Advanced | Shield Form | defense |
| Advanced | Whip Form | offense |
| Advanced | Binding Form | control |
| Expert | Reactive Morph | counter |
| Master | Flowing Armament | offense |
| Transcendent | Living Armament | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Structural Trace | utility |
| Intermediate | Armament Memory | passive |
| Advanced | Paired Projection | offense |
| Advanced | Traced Interposition | defense |
| Advanced | Borrowed Shape | support |
| Expert | Broken Phantasm | counter |
| Master | Projected Arsenal | offense |
| Transcendent | Perfect Armament Memory | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Seraphic Poise | passive |
| Intermediate | Guiding Light | support |
| Advanced | Wing Aegis | defense |
| Advanced | Graceful Ascent | movement |
| Advanced | Radiant Restraint | control |
| Expert | Protective Judgment | counter |
| Master | Seraphic Sanctuary | support |
| Transcendent | Seraphic Concord | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Primal Senses | passive |
| Intermediate | Chosen Beast Aspect | utility |
| Advanced | Hide Guard | defense |
| Advanced | Territorial Roar | control |
| Advanced | Predatory Climb | movement |
| Expert | Rending Reprisal | counter |
| Master | Alpha Charge | offense |
| Transcendent | Primal Integration | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Infernal Focus | passive |
| Intermediate | Devil Guard | defense |
| Advanced | Infernal Lance | offense |
| Advanced | Devil Rush | movement |
| Advanced | Dread Ring | control |
| Expert | Reprisal Trigger | counter |
| Master | Sin Burst | offense |
| Transcendent | Sovereign Devil | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Draconic Senses | passive |
| Intermediate | Scale Guard | defense |
| Advanced | Breath Sweep | offense |
| Advanced | Wing Burst | movement |
| Advanced | Dragon Pressure | control |
| Expert | Tail Reprisal | counter |
| Expert | Elemental Breath Choice | utility |
| Master | Elder Breath | offense |
| Master | Ancient Scales | defense |
| Transcendent | Ancient Dragon | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Elemental Cohesion | passive |
| Intermediate | Chosen Element | utility |
| Advanced | Selective Dispersal | defense |
| Advanced | Elemental Flow | movement |
| Advanced | Aspect Burst | offense |
| Expert | Reconstituting Counter | counter |
| Master | Elemental Envelope | control |
| Transcendent | Perfect Elemental Continuity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Ember Memory | passive |
| Intermediate | Healing Plume | support |
| Advanced | Phoenix Dive | offense |
| Advanced | Ash Screen | defense |
| Advanced | Flame Ascent | movement |
| Expert | Rekindled Counter | counter |
| Master | Renewal Field | support |
| Transcendent | Undying Covenant | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Battle Control | passive |
| Intermediate | Ki Reading | utility |
| Advanced | Focused Ki Wave | offense |
| Advanced | Controlled Burst | movement |
| Advanced | Ki Guard | defense |
| Expert | Ascended Form | offense |
| Expert | Momentum Counter | counter |
| Master | Perfected Form | passive |
| Master | Limit Wave | offense |
| Transcendent | Limit-Breaking Ascension | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Stable Giant Frame | passive |
| Intermediate | Titan Brace | defense |
| Advanced | Sweeping Blow | offense |
| Advanced | Heavy Lift | utility |
| Advanced | Ground Shock | control |
| Expert | Anchored Reprisal | counter |
| Master | Worldbearing Guard | defense |
| Transcendent | Worldbearing Titan | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Stress Reading | passive |
| Intermediate | Selective Passage | utility |
| Advanced | Directional Panel | defense |
| Advanced | Ally Interposition | support |
| Advanced | Segmented Wall | control |
| Expert | Stress Release | counter |
| Master | Layered Citadel | defense |
| Master | Evacuation Dome | support |
| Transcendent | Living Aegis | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Triage Reading | utility |
| Intermediate | Wound Provenance | passive |
| Advanced | Focused Restoration | support |
| Advanced | Stabilizing Ward | defense |
| Advanced | Cleanse Wound | utility |
| Expert | Shared Triage | support |
| Expert | Emergency Intervention | counter |
| Master | Grand Recovery Field | support |
| Transcendent | Merciful Restoration | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Phase Awareness | passive |
| Intermediate | Solid Anchor | utility |
| Advanced | Selective Phase | defense |
| Advanced | Spectral Step | movement |
| Advanced | Rescue Passage | support |
| Expert | Reentry Counter | counter |
| Master | Controlled Reconstitution | utility |
| Transcendent | Selective Tangibility | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Expression Reading | passive |
| Intermediate | Selective Exception | utility |
| Advanced | Focused Silence | control |
| Advanced | Null Screen | defense |
| Advanced | Ally Exemption | support |
| Expert | Counter-Expression | counter |
| Master | Selective Null Domain | control |
| Transcendent | Selective Silence | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Corruption Reading | utility |
| Intermediate | Clean Boundaries | passive |
| Advanced | Focused Cleanse | support |
| Advanced | Purity Ward | defense |
| Advanced | Consecrated Path | control |
| Expert | Rebuking Light | counter |
| Master | Sanctified Refuge | support |
| Transcendent | Immutable Sanctity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Angle Reading | passive |
| Intermediate | Mirror Tuning | utility |
| Advanced | Directional Mirror | defense |
| Advanced | Ally Reflection | support |
| Advanced | Focused Return | offense |
| Expert | Reciprocal Counter | counter |
| Master | Mirror Constellation | defense |
| Transcendent | Perfect Reciprocity | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Force Alignment | passive |
| Intermediate | Focused Limb | utility |
| Advanced | Layered Brace | defense |
| Advanced | Shared Reinforcement | support |
| Advanced | Transmitted Strike | offense |
| Expert | Impact Return | counter |
| Master | Perfect Transmission | passive |
| Transcendent | Unified Reinforcement | passive |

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

| Stage | Intended additional technique | Role |
| --- | --- | --- |
| Intermediate | Seal Reading | utility |
| Intermediate | Prepared Script | passive |
| Advanced | Layered Binding | control |
| Advanced | Ward Seal | defense |
| Advanced | Protective Script | support |
| Expert | Counter-Sigil | counter |
| Master | Interlocking Seal Array | control |
| Transcendent | Living Seal Script | passive |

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
