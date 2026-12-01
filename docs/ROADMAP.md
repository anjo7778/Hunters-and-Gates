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

### Countries and regional simulation — planned

Generate persistent fictional countries with configurable numbers, territorial
extent, names, capitals and regional cities. Countries maintain independent
governments, national Hunter Associations, guilds, rankings, laws, emergency
response and diplomatic relationships. Nationality, migration, international
cooperation and optional border controls must not require guild membership or
make the player the center of the simulation. Keep political borders separate
from guild-controlled gate rights and local settlement ownership.

Evaluate selective reuse/adaptation of MIT-licensed Folkhold Core algorithms
(seed-based faction generation, coordinate ownership and time-budgeted abstract
simulation), retaining license notices and provenance. Do not install the full
medieval Folkhold World module or introduce duplicate settlement/NPC progression
owners. Adapt territory logic to real city footprints, terrain and bounded
national geography; do not inherit default player-hostile faction attitudes.
Persist simulation checkpoints and reconcile loaded NPCs with offscreen records
without duplicate progress or lost outcomes after interruption. Treat the prior
standalone algorithm investigation as preliminary only: real Minecraft, SLR and
Lost Cities integration and performance remain unverified. Phase 4 consumes
the authoritative country and city records for physical infrastructure.

## 4. Living world and gates — planned

Modern cities, hunter registration, guilds, contracts, raids, rescue/extraction,
gate breaks, emergency response and reconstruction. Use existing structures and
mods where verified; avoid puzzle-dependent dungeons. Persist offscreen outcomes
and NPC identity. Singleplayer world time stops while the game is closed.

Keep native dungeon content and identify overlapping campaign/skill/guild systems
before integration. Death/injury, replacement hunters, recruitment and recovery
must let society continue without making individual lives meaningless.

### Modern countries, cities and transportation — planned

| Subphase | Accepted scope |
|---|---|
| 4.1 | Country territories, capital and regional city placement; Lost Cities profile/style integration |
| 4.2 | Gate ownership, raid rights, Association permits and independent solo access |
| 4.3 | Connected city street, regional, national and international road graph |
| 4.4 | Vehicle-friendly road construction, bridges, tunnels, intersections and border crossings |
| 4.5 | Vehicle engine evaluation (Automobility baseline; Immersive Vehicles alternative), ownership, dealerships, garages and parking |
| 4.6 | Road navigation, route planning and optional JourneyMap integration |
| 4.7 | Autonomous civilian/Hunter traffic, emergency transport and offscreen travel |
| 4.8 | Shared transportation acceptance gates: world generation, connectivity, operation, persistence and performance (applies to all following subphases too) |
| 4.9 | Licensed infrastructure asset library and automatic station, airport, port and terminal placement |
| 4.10 | Connected regional, intercity, international and urban railway infrastructure |
| 4.11 | Automated railway operations: native rail registration, stations, depots, fleets, routes and timetables |
| 4.12 | Buses, taxis, metro, ferries, passenger flights and emergency/private transport |
| 4.13 | Passenger demand, ticketing, transfers, travel UI and public transport economy |

Use The Lost Cities as the primary modern physical city generator, subject to
verified Minecraft 1.21.1 / NeoForge 21.1.259 integration. Discover its actual
city and road placement capabilities for the pinned version before relying on
them; do not assume that existing highways form a connected network. Reuse its
roads, styles and templates wherever feasible, and add a bounded custom planner
and missing-link generator where needed. Keep cities and national borders
consistent with Phase 3's country records. Avoid medieval structures, damaged
or obstructed roads by default, and unintended duplicate structures.

### Connected road network and vehicle integration

**Every generated mainland city must have a continuous driveable road route to
its capital and to other mainland cities through the national/international
network.** This is network reachability, not a direct highway between every
pair. Connect separate landmasses where appropriate using driveable bridges,
tunnels or vehicle-compatible ferry transport; clearly distinguish any
intentional isolated locations or restricted/temporarily closed routes.

- Plan an authoritative, seed-stable road graph before affected chunks generate:
  international highways between countries/capitals, national highways,
  regional connectors, local city streets, and access routes to major gates,
  Hunter Association offices, guild headquarters, hospitals and emergency
  facilities. Add junctions, exits and sensible alternate routes; place
  checkpoints where roads cross national boundaries.
- Validate road-to-road joins at chunk boundaries, city entrances and
  intersections. Use physically traversable road surfaces, gradients, turning
  radii, clearances, bridge/tunnel entrances and parking access suited to
  the selected vehicle engine's collision and handling. Choose dimensions from actual
  representative vehicle tests, not arbitrary assumptions about the mod.
  Avoid sudden cliffs, missing segments, blocked lanes, excessive slopes,
  impassable water crossings and roads ending in buildings. Use terrain-aware
  routing and bounded generation; never destroy existing player builds to
  repair a route. Persist generated routes and safe migration policy.
- Automobility remains the planned baseline until an exact-version comparison
  with Immersive Vehicles is completed (see vehicle selection below). Pin and
  test the selected engine on the exact loader/pack before activating it.
  Reuse compatible slope/road blocks if appropriate; support ordinary player
  driving throughout the network. Plan dealerships, garages, parking lots,
  roadside service areas/rest stops and other vehicle infrastructure; integrate
  actual fuel/maintenance mechanics only if supported or intentionally added.
- Use the same graph for optional JourneyMap road/navigation integration
  (verify the API before selecting the implementation), travel distances,
  gate dispatch, route planning, border rules and emergency detours.
  Border controls must be configurable; countries' political access policies
  do not invalidate physical connectivity.
- NPC driving and civilian traffic require separate verified AI/vehicle
  integration; neither a vehicle engine nor its content packs alone establish
  autonomous drivers.
  Hunters and guilds travel to gates, civilians commute, and police,
  ambulances and evacuation vehicles respond to incidents. Simulate distant
  trips as lightweight records on the shared Phase 3 scheduler and materialize
  vehicles only near loaded areas. Prevent duplicate travelers, stuck traffic
  and unbounded entity/chunk-loading costs. Close the game to pause simulation.

### Vehicle selection, variety and ownership

Automobility is the baseline; evaluate Immersive Vehicles (Minecraft Transport
Simulator) as a potentially broader alternative for cars, commercial and
emergency vehicles, aircraft and customizable vehicle content. Candidate packs
include the Immersive Vehicles Official Content Pack, UNU Civilian Vehicles,
its required parts pack, and the Official Automobile Pack. Verify the exact
1.21.1 NeoForge artifacts, required dependencies, content coverage, native
APIs, licensing, renderer/SLR/Epic Fight compatibility and performance.
Do not assume all candidate versions or vehicle types are supported. Prefer
one primary vehicle engine rather than duplicate ownership/physics systems;
switch the baseline only after a documented comparison and successful testing.
Minecraft Transit Railway (MTR) and Public Transport Mod are separately
evaluated public-transport candidates, not automatic additions to the live pack.

Aim for compact cars, sedans, luxury cars, SUVs, sports cars, motorcycles and
scooters, pickups, vans, trucks, buses, taxis, police/medical/fire vehicles,
guild equipment and raid transport, helicopters, private/passenger aircraft,
boats, ferries and rail vehicles where supported. Reuse suitable existing
models and content packs before commissioning new assets. Integrate vehicle
registration/ownership, keys and locks, dealerships (including used vehicles),
rental, garages, repairs, supported customization, NPC purchases and guild
fleets with the shared economy. Evaluate configurable fuel consumption,
damage, maintenance, insurance, theft, driving-license requirements and traffic
violations; avoid mandatory excessive maintenance or duplicate native mechanics.
Traffic density must be configurable, including disabled. NPC transport choices
depend on income, profession, location and travel needs rather than player rank.

### Infrastructure asset library and placement

**Zero player construction or manual transportation configuration is required
for the normal generated world.** Reuse finished, suitably licensed Minecraft
builds and schematics rather than requiring the player to design or place
stations, terminals, airports or tracks. Build a reusable infrastructure asset
library with reviewed provenance, redistribution/adaptation permissions,
attribution, version/block-palette compatibility, validated interiors and
metadata. Download availability alone is not permission to redistribute.

Candidate references for asset review, not preapproved bundled assets:
[Modern American Airport](https://www.planetminecraft.com/project/modern-american-airport-schematic-1-20-1/),
[mextremel airport](https://www.planetminecraft.com/project/minecraft-airport/),
[Gare de Minecraft](https://www.planetminecraft.com/project/gare-de-minecraft-minecraft-train-station-map-download-schematic/),
and [regional railway station](https://www.planetminecraft.com/project/train-station-5571490/).
Use WorldEdit or equivalent conversion tooling in development only; convert
reviewed schematic/world assets to reusable Lost Cities custom building assets
or Minecraft structure templates (split into bounded multi-chunk sections for
large complexes). No manual schematic pasting or mandatory editing tools for
the player. Use original or openly licensed alternatives when permission or
compatibility is insufficient.

Each asset defines its footprint, rotation, terrain/foundation needs,
clearance, entrances, road/rail/platform/terminal connection anchors and
functional integration points. Plan site reservation before affected chunks
generate, with deterministic placement and nonoverlapping footprints; use
Lost Cities styles/assets for compatible structures and a dedicated large-site
planner when necessary. Large airports require flat or appropriately graded
land, runway approach clearance and road access, not random placement inside
a downtown grid. Avoid cutting through occupied buildings or altering
existing player construction.

| Facility | Small town | Regional city | Capital/major metropolitan area |
|---|---|---|---|
| Bus stops | Yes | Yes | Yes |
| Bus terminal | Where demand warrants | Yes | Yes |
| Railway station | On the regional network | Yes | Central station and regional services |
| Metro/subway | Not required | Optional | Where city scale warrants |
| Regional airport | Not required | Where geography/demand warrants | As appropriate |
| International airport | Not required | Optional major hub | Planned national/international hub |
| Helipads | Where needed | Yes | Including hospitals and suitable rooftops |
| Parking/garages | Local | Yes | Multi-level where appropriate |
| Port/ferry terminal | Coastal demand | Coastal demand | Coastal demand |

Provide terminals, runways, taxiways, stands, hangars and control towers as
appropriate to airports; platforms, entrances, concourses and depots for
railway stations; bus bays, stops, shelters, ferry docks, helipads and parking.
Provide functional entrances, safe passenger access and road connections.
The same asset pipeline may supply other approved city facilities (Hunter
Association and guild headquarters, hospitals, police stations, dealerships,
hotels, shops, restaurants and emergency facilities).

### Connected railway network and automatic operation

Use a seed-stable multimodal transportation graph derived from the country,
city and facility registry. Reuse the Lost Cities railway corridors, surface
and underground station assets, tunnels and bridges where compatible; inspect
the pinned version rather than assume its rail generation is complete or
compatible with the operational train engine. Plan local metro loops/lines,
regional services connecting towns to cities, intercity express links between
major cities, international links between capitals and suitable freight
corridors. Provide transfers between services and cross-border connectivity
where geography permits; islands may use ferries or flights instead of
impossible rail routes.

- Reserve railway rights-of-way and station footprints before chunk
  generation; route around terrain/building conflicts with terrain-aware
  curves, grade, clearance, tunnels, bridges, junctions and passing or
  turnback tracks. Coordinate with the road graph at crossings and
  interchanges. Generate physical segments lazily and consistently at chunk
  boundaries regardless of exploration direction, without pregenerating a
  whole country. Preserve generated route identities across saves.
- Register operational rails, rail endpoints/nodes, platform track sections,
  stations, sidings and depots through the selected train engine's verified
  native integration. Vanilla rails or decorative railway meshes alone do
  not establish a functioning MTR route. Adapt station schematic anchors
  to the real rail geometry and platform lengths; validate rail directions,
  slopes, curves, clearance, junctions, depot access and return paths.
- Automatically provision train fleets, service routes, route directions,
  stopping patterns, depot assignments, departure boards and timetables
  once the relevant infrastructure is ready. Resolve partially generated
  routes safely, prevent duplicate registration on chunk reload, and
  handle service startup, closure, rerouting and recovery after save/load.
  Use an authoritative persistent route registry; do not require player
  use of creative dashboards, rail tools or manual timetable setup.
- MTR is a candidate for automated trains/metro and possibly other modes.
  Its exact 1.21.1 NeoForge version, native Java/server data contracts,
  route registration and synchronization need proof of concept. Do not
  rely on the removed older HTTP management API or assume a stable public
  API. If supported integration is unavailable, evaluate another maintained
  train engine or a bounded custom adapter, retaining the zero-manual-setup
  requirement. Public Transport Mod is a separate candidate for buses,
  traffic, pedestrians, trams and signals; verify rather than duplicate
  the selected engine's functionality.
- Illustrative service speeds (not tested vehicle guarantees): metro
  60–100 km/h, regional 100–160, intercity express 160–200, international
  high-speed 250–300, freight 60–100. Tune to actual track geometry, selected
  vehicle capabilities, world distances, stopping safety and performance.

### Other public transportation and passenger services

Provide public travel without private vehicle ownership: city buses and
scheduled bus routes, on-demand taxis, metro, intercity/international trains,
coastal ferries and scheduled flights between appropriate airport hubs.
Private aircraft, helicopters and emergency transport supplement ordinary
services. Allow physical travel as a passenger; optional safe travel skipping
for long journeys must preserve time, fares, destinations and NPC outcomes
without duplicating travelers. Use separate configurable options for
simulation complexity and traffic density.

Automatically construct compatible stop locations, terminals, depots, routes
and schedules from the city and country plan. Buses/taxis follow driveable
roads; boats/ferries connect navigable water routes and accessible docks;
airports use aircraft-appropriate runways, approach and departure paths or
helipads. A generated building is not proof that a transport mode works.
Verify the actual flight, ferry and ground transport support of MTR, Public
Transport Mod or the selected vehicle engine before committing to an adapter.
Where a candidate cannot operate a planned mode, retain the requirement and
record the missing integration rather than claiming it is implemented.

NPCs commute, shop, travel to work and gates, visit other regions and respond
to emergencies using the available modes, based on demand, travel cost,
schedules and availability. Keep vehicles and travelers physical near the
player; use lightweight trip records and the existing Phase 3 scheduler for
distant travel without keeping entire routes loaded. Preserve identities,
tickets, cargo/ownership, transfer state and trip progress on materialization,
unloading, save/reload, interruptions and gate-break detours. Avoid two
competing schedulers for the same vehicle; integrate with native transit
simulation where available. Trips stop progressing when the singleplayer
world closes.

Use the shared economy (evaluate the planned Lightman's Currency integration)
for fares, tickets, rental and travel expenses without duplicate currency.
Support station/airport information boards, departure/arrival times,
destinations, routes/transfers, ticket purchase/validation, cancellation or
service disruption, passenger boarding/alighting, configurable international
travel and border policies, and optional map/GPS navigation. A player should
be able to enter a naturally generated station or airport, purchase a ticket,
board a working service and reach another city or country without constructing
or configuring transport first.

### Gate access and independent Hunters

Guild membership is optional throughout progression. Public, Association,
unclaimed and other eligible gates may support independent parties or authorized
solo raids. Guild-owned and government-restricted gates use permits or owner
authorization rather than a blanket guild-membership requirement. Exceptional
solo clearance is based on demonstrated capability, not party size alone.
Preserve native SLR dungeon and access contracts where possible; test the
integration rather than introduce competing gate owners.

### Transportation acceptance gates

Before enabling the new pack features, verify exact mod versions and pinned
dependencies in disposable test worlds. Test multiple seeds and both chunk
generation orders; prove graph reachability for every planned mainland city,
verify real generated road segments and road joins, and drive representative
vehicles from the selected engine between cities and across a national border. Include
mountain slopes, bridges/tunnels, urban junctions, off/on ramps, parking and
water crossings where present. Verify save/reload, safe handling of existing
chunks, gate access, SLR/SLHS compatibility, rendered client gameplay and
bounded road generation/offscreen traffic costs. Report actual evidence
separately for topology, world generation, vehicle playtesting and performance.
Do not change the live pack or claim in-game compatibility solely from a source
review or standalone algorithm test.

Extend the same gates to the infrastructure and public-transport subphases:
verify asset permissions and block palettes; generate representative towns,
cities, capitals and coastal/airport sites in multiple seeds and exploration
orders; validate all reserved footprints and connection anchors. Verify
physical rail continuity and native operational graph reachability, platform
and depot connectivity, automatic route/fleet/timetable registration and
idempotent reload. Demonstrate a train journey from a generated station to a
different city (and across a border), including return/depot operation.
Test each additional service independently: bus/taxi boarding and arrival,
metro transfer, ferry/water connectivity and airport/flight boarding and
arrival where supported. Test ticket purchase, NPC trips, emergency detours,
save/reload, missing/partially generated segments, no duplicate vehicles and
bounded chunk/entity/tick costs. Record real rendered singleplayer evidence
that a new world provides usable facilities and services without manual
construction or configuration. Mod declarations, downloaded schematics,
algorithm tests and server boot alone do not pass these gates.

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
