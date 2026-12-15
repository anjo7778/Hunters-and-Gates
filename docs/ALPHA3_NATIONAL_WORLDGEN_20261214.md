# Alpha 3 — Metropolitan Archipelago and testing — 2026-12-15

**Owner decision, 2026-12-15.** Build one connected world of six cities. This replaces the country rollout throughout Alpha 1–4. Countries remain an optional idea for the owner to reconsider after Alpha, with no scheduled return. Preserve existing code, old save identities, test evidence, release approvals and the post-1.0 expansion lock. The filename is retained for existing links.

New Alpha worlds need no country selection, country or province generation, political borders, national capitals, governments, national licensing rules or diplomacy between states. Keep legacy country support isolated from the new gameplay path. Preserve the original controls for comparison. Retire the nine-site and twenty-settlement growth targets and the two-, four- and eight-country scaling trials from Alpha acceptance. Measure actual city coverage and playable performance instead.

<a id="alpha-31--national-civilization"></a>

## Alpha 3.1 — Metropolitan Foundations

Follow [Living cities, world time and adding cities](ALPHA3_LIVING_CITIES.md) throughout 3.1. Establish the versioned city import and safe expansion workflow in 3.1.1, including a fifth-site trial on a disposable save. Qualify accessible interiors in 3.1.2. Use the shared 180-minute day, individual routines and playable neighborhood test in 3.1.3. Preserve existing clocks and property changes. The Lakeline road regression remains open.

### Main city roster

The private reference contains the first four maps. Weston City and Future City still need approval for their intended use, import and gameplay verification. Count a city as playable only after checking its routes, services and persistence. Six is the planned Alpha roster. Keep the [import workflow](ALPHA3_LIVING_CITIES.md) reusable for additional cities without Java changes or recompilation.

Give every city a local Hunter Association branch, hospital, shops, guild access and apartments. Specialties affect prices, stock, work and opportunities. A Hunter can live in any city and travel for a better offer.

| City | Planned identity and reasons to visit | Rollout |
| --- | --- | --- |
| Mattupolis | Main starting city, balanced economy, local Hunter headquarters and accessible first contracts | Private reference, first Survival district |
| Midtown Manhattan | Finance, major corporations, luxury apartments and elite guild recruitment | Private reference |
| Lakeline | Affordable housing, residential neighborhoods and local businesses | Private reference, divided-road regression first |
| Greenfield | Industry, manufacturing, logistics and equipment supply | Private reference |
| Weston City | Coastal luxury, entertainment, tourism and waterfront homes | Fifth city, qualify in 3.1 |
| Future City | Sole world capital, advanced technology, mana research and elite Hunters | Sixth city, qualify in 3.2 |

**Weston City by TheBuildingDuck.** Prefer [V0.4](https://www.curseforge.com/minecraft/worlds/weston-city/files/10278688) for the international airport, expanded waterfront, two additional marinas, downtown towers and southern business district. Its advertised Java versions are newer than 1.21.1. Inspect a copy offline, inventory unsupported blocks, entities and resource pack changes, and verify replacements on 1.21.1 before import. If conversion loses essential details, use [V0.3](https://www.curseforge.com/minecraft/worlds/weston-city/files/8512943), listed for 1.21.1. Keep one Weston identity across versions. Record which features are present and never assume the airport exists on V0.3. Test the marina-to-downtown route, apartment lease and shop access. Check airport connections when present.

**[Future City 5.5](https://www.minecraftmaps.com/13204-future-city) by Zeemo.** Use the 1.21 map as the basis of a luxury, mana-powered world capital. Preserve its skyline, elevated highways, SkyTrain, subways, bridges and promenade. Exclude Axion Heights. Measure the developed footprint, height range and performance before setting boundaries. Assign the capital role through the city manifest. Preserve old save IDs.

- Pilot the promenade and one tower as a luxury shopping district with accessible penthouses, guild offices and rooftop gardens. Base rents and purchase prices on earned income and travel time under the shared property system.
- Proposed conversions include the Citadel for the Central Hunter Association headquarters, the pyramid for legendary equipment auctions and the space docks for mana research. Review each for usable interiors and access. Replace out-of-setting spacecraft and battle props while retaining the city silhouette.
- Verify a continuous route from an intercity arrival point to transit, street, lobby and upper floors. Test NPC navigation across stacked roads, elevators and pedestrian bridges, including a return journey after unload and restart. Check that nearby decks at different heights never become false intersections.

**Acceptance for both additions.** Follow the [city import workflow](ALPHA3_LIVING_CITIES.md) on disposable copies. Record source version, checksum, attribution, permission for edits and redistribution, dependencies, bounds and rollback data separately for each map. Keep unlicensed assets out of public builds. Check 1.21.1 load, roads, services, property persistence, performance and save integrity before counting either site. Preserve existing saves and the Lakeline fix priority.

### 3.1.1 — Imported-city correctness and performance first

**Alpha 3 everyday life (2026-12-15).** [Everyday life and the seven-day playtest](ALPHA3_LIVING_CITIES.md#everyday-life-and-the-seven-day-playtest) covers housing, configurable expenses, vehicle services, phone apps, social life, fame, city atmosphere and disaster recovery. Codex should implement by milestone, beginning with the existing Lakeline priority. Record the seven-day run separately from free roam and staged recovery cases. Verify nearby rush-hour traffic, long-term save growth and safe upgrades before connecting the sixth city.

**Alpha 3.1.1 vehicle task.** Codex owns the [Kuruma conversion pilot](ALPHA3_LIVING_CITIES.md#kuruma-conversion-pilot) for HYPER Motors Dasko and Raijo, including source review, implementation and in-game comparison with Automobility. Keep the existing road fix first.

After the Lakeline fix, follow [Street infrastructure and driving](ALPHA3_LIVING_CITIES.md#street-infrastructure-and-driving). Compare existing providers on a disposable district, validate signals, signs, parking, billboards and bridge approaches, then leave a car ready for local free roam. Qualify the pilot before scaling to all four cities. Carry the emergency display integration into 3.1.3.

**Owner decision, 2026-12-14.** For new worlds, adopt the Metropolitan Archipelago method. Import authored city maps into a shared Overworld, preserve existing buildings and districts, and connect the cities through a common road network. CityWorld moves to legacy-save support and comparison testing. The previous CityWorld-first sequencing is superseded. Preserve compatible Tellus terrain and the infrastructure and service authorities. Keep existing saves on their original providers.

The private reference combines Mattupolis, Midtown Manhattan, Lakeline and Greenfield on an ocean base. The approved choice is the import method. Each map and its derivatives still require separate rights and technical review under 3.1.2. Qualify Weston City as the fifth site before claiming five-city coverage. Preserve the existing 1:30 Tellus control and legacy compatibility.

- Preprocess versioned, licensed sources offline. Record source and conversion hashes, bounds, offsets, height range and stable city IDs. Check overlap, shoreline joins, spawn safety, block entities and chunk boundaries. Keep a verified pristine backup and a separate playable copy. Load a prepared starting area without parsing entire maps at startup.
- Map actual entrances, sidewalks, roads, bridges, districts and service sites to the existing registries. Verify each starting service in gameplay. Establish an authoritative direction and width for each street before painting lanes, reserving parking or routing vehicles. Resolve shared junctions once across both axes. Preserve pedestrian paths and access for emergency services.
- **Lane review.** A local screen of 7,757 straight sections in the private four-city backup flagged 692 with a nominal lane width of 2.5 blocks. All eight conflicting arrow readings and all 45 cross-sections with apparent parking encroachment occurred where the two street axes overlapped. Inspect these junctions before changing paint. Check abrupt grades, interrupted markings, tight turns and clearance with actual vehicles. Validate curves, tunnels, bridges and garage entries separately. These are screening results, not a route acceptance test.
- **Open defect — divided boulevards.** The section check missed a Lakeline boulevard because it evaluated each half as an independent two-way street. Pair the carriageways across the median before assigning lanes. On a four-lane divided road with right-hand traffic, both lanes on each side run together, opposite the other side (`↓ ↓ | median | ↑ ↑`). Use dashed white lane dividers, solid yellow median edges and arrows consistent with the permitted movements. At controlled approaches, extend the stop line across both incoming lanes before the crosswalk. Keep outgoing lanes clear. Preserve genuine undivided two-way streets.
- **Regression test.** Use the Lakeline pair at X 4014–4018 and 4022–4026, Z 5005–5049. The test must reject opposing through arrows on the same side even when each section passes in isolation. Check both travel directions through the intersection, including lane continuity, stop lines and crosswalks. Audit divided roads in all four cities, flag uncertain pairs for review and verify representative junctions from above and by driving after a save and reopen.
- Compare fresh, warm and reopened worlds against the preserved control. Measure import preparation separately from time to player control. Check safe travel between every admitted city, chunk unload and return, save/restart, memory, tick times and rendered frame times. Keep historical failures and original tests.

**Historical Tellus/CityWorld control.** Windows run 49367512749 in anjo7778/Hunters-and-Gates-Testing on project source f15ede0061a672205d768b631e796af0a00b14b9. Eight countries, 32 planned sites, server startup 1390.565 s (23m10s), native construction failed the existing 20-minute limit. Approximate log intervals: 10m01s before geographic city admission, 12m30s between admission and spawn selection, 39s remaining startup. These are timestamp intervals, not function-level CPU profiles. Approximately 97% is before spawn preparation. Keep both intervals visible in comparative profiling and investigate corresponding delays in the import path. Hosted native shaping also failed with before-height -65; establish actual physical column versus heightmap cause from native captures. No claimed fix.

Apply the following tests and optimizations to the imported-city path and retain the original baseline for comparison.
1. Measure phase timings and CPU/I/O, dataset reads/downloads, cache hits/misses, terrain samples, admission, infrastructure planning, spawn selection, heap and tick latency. Retain the original eight-country measurements as historical evidence. Compare cold creation, dataset-warm creation and reopening the same save at four, five and six cities as each becomes available.
2. Fix native terrain handoff, grade transitions and physical generation correctness. Preserve original assertions, land/water and ownership guards.
3. Eliminate duplicate sampling and use bounded batching, spatial indexing and existing native query preparation where safe. Reuse verified persistent geographic dataset caches, separate from save data and physical chunks; include dataset versions, projection, scale and all applicable terrain/seed settings in identities; bound storage and memory, reject incompatible/corrupt inputs.
4. Create lightweight city records first and fully qualify the starting district before player entry. Lazily finalize distant regions before physical generation or travel, with predictive preparation and Waystone destination readiness. Bound asynchronous pure-data work and publish immutable plans through original thread/ownership rules. Avoid synchronous global planning, duplicate jobs, partial publication, seams, retroactive overwrites, or unlimited background chunk generation. Distant society/economy remains abstract with finite resources. Never generate the entire Earth.
5. Evaluate a proposed pilot of 5–10 precomputed compatible geography plans after measurement; choose deterministically by seed, freeze the plan identity in saves, retain independent civilization variation and an explicit compatible fallback for missing plans. Never silently switch a saved world to a different provider. Do not assume terrain/seed independence or make plan-library breadth a release gate.
6. Optimize based on measurements, not just increased RAM/timeouts. Proposed engineering goals: fresh startup initially <=180 s, stretch <=90 s, cached reopen <=30 s where feasible; define timing boundaries, report cold/warm/reopen separately. These are targets, not measured results or permission to weaken existing gates. If infeasible, report evidence and seek revised targets.

Qualify actual starting services, original terrain and construction, safe destination admission, save/reopen, absence/presence profiles, native and rendered regressions and performance before expanding. Keep full original evidence and test inventory; no fixture-only or partial acceptance claims.

### 3.1.2 — Architecture, realistic street decoration and reusable asset qualification

Within the supplemental asset library, retain the owner-approved priorities of City Decorations Pack first, the previously selected individual buildings next, and automated Mattupolis screening/extraction for the broader architecture library. Prepare assets in parallel with 3.1.1 where independent; actual placement and integration follow a stable import contract. World-generation correctness and optimization remain the first overall Alpha 3 implementation priority. Do not block them on asset discovery.

**Zero-cost and rights gate:** all named assets below are candidates, not licensed/qualified imports or completed work. Reopen each creator's original project page; verify free acquisition, modification and redistribution of extracted/converted assets for the intended distribution. Credit alone and a free download are not blanket permission. Preserve creator, source URL, exact license/permission evidence, version, downloaded and derivative hashes, attribution and conversion provenance. Exclude unclear, incompatible or third-party material; use original or permissively licensed alternatives for missing categories. Do not bypass paywalls or bundle full maps unnecessarily.

**Priority A — realistic streets and public spaces.** Inspect the [City Decorations Pack (advertised 126 schematics)](https://www.planetminecraft.com/project/1-16-5-city-decorations-pack-100-schematics/) first. Confirm creator, exact contents, rights and format; qualify all useful compatible props through the shared pipeline. Prefer streetlights, traffic lights, road signs, bins/dumpsters, benches, bus stops, planters, utility boxes, barriers/fences, parking props, fountains, plazas, containers and kiosks where actually supplied and suitable. Do not assume every listed type exists in the pack.

- Use surveyed streets and the existing road, sidewalk, district and service authorities. Place props deterministically from contextual street geometry, district, road class, intersections, traffic direction and building entrances. Align to curb, sidewalk and grade, with realistic rotation, spacing, density and regional style. Do not randomly spam decorations.
- Downtown/commercial: appropriate signage, lighting, pedestrian furniture and transit stops. Residential: quieter spacing, bins, greenery and occasional benches. Industrial: utility fixtures, containers and service-yard props. Civic/government: clear approaches, plazas and restrained decoration. Hospitals, malls and stations: purposeful signage, drop-off and pedestrian routes. Adapt rules to local geometry rather than impose identical clutter everywhere.
- Preserve pedestrian/vehicle clearance, crosswalks, accessible doors, parking, service access, road visibility, reserved lots, terrain ownership and existing player builds. Test collisions, pathfinding, lighting, rotations, chunk borders, slopes, repeatable placement, persistence and native rendering. Decorative traffic signals are not functional traffic-control claims; integrate existing authority if available. Avoid unnecessary block entities, entities, ticking logic and repeated per-chunk asset parsing. Profile density and cost.

**Priority B — individual building candidates.** Screen the entire following list. Pilot 10–15 representative compatible and legally reusable templates, selecting alternatives when necessary; no arbitrary minimum asset count overrides qualification. Candidate names and authors are discovery identifiers, not verified license statements or guarantees of availability.

| Candidate | Creator / search identifier | Intended use |
| --- | --- | --- |
| NLC Kommunalwerke — Luxury Apartments | ArcturusPhoenix | Capital apartments |
| Modern Apartments | Kingslav_Games | Ordinary residential |
| Modern Apartments 1.20.1 | TCzeze | Residential variety |
| Cubus House #3 | ArcturusPhoenix | Suburban housing |
| Cubus House #14 | ArcturusPhoenix / Tranukii | Suburban housing |
| SITARIA Imperial Towers | ArcturusPhoenix | Hunter Association office candidate |
| Sapphire Tower / Sapphire Hotel | ArcturusPhoenix | Major guild HQ adaptation |
| Modern Office Building | Kingslav_Games | Offices, agencies, guild branches |
| OMEGA Observatory | ArcturusPhoenix | Research / Gate analysis |
| Roentgen General Hospital | TranukiiYT | Hospital; hold out of distributable assets unless noncommercial restriction and intended use are explicitly cleared |
| New Haven Police Department | LastGhost | Police services |
| Modern Shopping Mall | elaineandsparky | Retail, restaurants and services |
| Modern High School | TheXotix | Hunter academy adaptation |
| Industrial Warehouse | Rovinion | Storage and logistics |
| QUARTZ Hotel & Wellness | ArcturusPhoenix | Lodging |

**Priority C — general architecture import and qualification pipeline.** Build or reuse a single versioned pipeline from the start, shared by decorations, individual schematics and city-map extractions. Start with the existing archipelago importer and audit prior asset tools, including reusable CityWorld schematic support. Ingest supported formats with bounded, validated conversion; reject incompatible/untrusted data. Detect/classify footprints, height, entrances, district/size suitability, orientation, foundations, materials, chunk palettes, interior/service markers and provenance; flag ambiguous segmentation or entrances for review. Automatically screen all suitable candidates, validate all admitted templates structurally and in placement tests, run representative full native/rendered fixtures plus targeted tests for complex or exceptional assets. Test 1.21.1 NeoForge block compatibility, slopes, chunk boundaries, protected reservations, save/reopen, accessible interiors, actual service registration and transactions where applicable, and generation/memory/tick impact. Use an immutable qualified registry; do not promote failures or equate structural validity with functional services. Record reject reasons, screenshots and metrics. Keep runtime lightweight with preprocessed templates, deterministic weighted variety, bounded selection and no whole-map parsing at startup.

**Priority D — Mattupolis expansion.** [Mattupolis — Large Modern City Project](https://www.planetminecraft.com/project/mattupolis-large-modern-city-project/) by mattuFIN is a preferred realistic architecture source for automated screening after the shared import/decoration and pilot workflow is established. Verify original map and extraction/redistribution permissions, including any separate assets. Scan all suitable buildings, segment individual structures rather than import the entire fixed city, classify and qualify them through the same pipeline, retain approved examples for residential/commercial/industrial/civic/landmark variety. Automatically screen all candidates and run appropriate qualification for each admitted template; avoid hundreds of redundant full-world native runs. Human review for ambiguous geometry, aesthetics and rights. Expand towards 50–100 or more qualified buildings only if useful, legal and performant; library breadth is not a mandatory release gate. Combine coherent Mattupolis-style architecture with CityWorld procedural ordinary buildings and selected other sources for regional diversity.

**Acceptance:** actual generated streets look coherent and useful, not random clutter; preserve all required building categories, accessible services, ownership and performance. Test the pilot with Linux/Windows appropriate suites, same-world reopen and real renders, without weakening 3.1.1 performance gates. Report which source assets were discovered, cleared, converted, rejected, integrated and verified separately.

### 3.1.3 — Living civilization

Follow [Simple construction in Alpha 3](ALPHA3_LIVING_CITIES.md#simple-construction-in-alpha-3) for approved lots, catalogue orders, decorative work sites and basic repairs. Keep the same limits through 3.2. No detailed construction simulation is required for city qualification.

Integrate all existing mandatory Alpha 3 systems across the shared world, including Society, Gates, intelligent Hunters/monsters, Guild Empire and autonomous deputy/raids, finite economy and services, Ascension, Covenants/Apostles, human conflict, era-aware World Progression Director, equipment and public UI. Reuse existing authorities and implemented work.

<a id="314--national-expansion"></a>

### 3.1.4 — Intercity simulation, economy and optimization

Qualify the five-city network before adding the capital. Compare prices, rents, wages, stock and contracts across cities. Trace a Greenfield delivery through inventory, travel time, payment and sale in another city. Check that a shortage changes availability and that replenishment consumes real supply. Follow an NPC changing cities for work and verify housing, schedule, contacts and a single persistent identity after reload.

Run the [multi-week checks](ALPHA3_LIVING_CITIES.md#314--intercity-simulation-economy-and-optimization) with cities unloaded and revisit them. Compare startup, chunk latency, tick times, memory, disk growth and rendered performance with the four-city baseline. Keep the original performance and correctness checks.

Roads, walking and Waystones remain required. Reuse Automobility driving/ownership/parking; investigate free realistic civilian, emergency, delivery, bus, taxi and guild vehicle models. Extra physical transport breadth remains optional under streamlined scope; preserve MTR and Simple Planes.

<a id="alpha-32--international-civilization"></a>

## Alpha 3.2 — Metropolitan Expansion

Once 3.1 passes, connect Future City to the other five cities and verify the entire archipelago as one living world. Allow early visits when a route is ready. Use achievements, fame, funds or professional eligibility for specific opportunities. Never lock the whole city behind a level threshold.

- **World capital.** Link the Central Hunter Association to local branches. Provide global Hunter rankings, special Gate monitoring, world Hunter conferences, high-rank tournaments, legendary equipment auctions, mana labs and elite guild offices. Check the promenade, luxury shopping, penthouses, rooftop gardens and the stacked transit routes above.
- **Recognition.** Track city reputation separately from worldwide fame. Maintain city and global Hunter rankings. Show how a witnessed deed reaches another branch through credible news, with no disclosure of hidden powers. Keep “National-Level Hunter” as an earned prestige title independent of geography.
- **Guilds and residents.** Open an intercity branch with a real budget, staff and premises. Verify recruitment, migration, rivalry over contracts, autonomous operations and consistent accounts while the player is away. Keep the option to play independently.
- **Gate emergencies.** Exercise a citywide alert and simultaneous outbreaks in different cities. Verify worldwide warnings, finite responders, travel time, coordinated aid and recovery. Prevent double assignment of Hunters or resources. Check the effect on services and trade after returning.
- **Acceptance.** Complete the [six-city travel and persistence checks](ALPHA3_LIVING_CITIES.md#32--metropolitan-expansion). Repeat the five-city economy, offscreen simulation and performance measurements with the sixth city. Record each route, failure and measured difference. Keep map rights, native and rendered checks, save safety and the full RPG requirements in force.

Both stages are internal Alpha 3 milestones. Alpha 4 retains advanced guild alliances, patron factions, story, major crises and supernatural conflicts across the same world.

## Development and testing
ChatGPT primarily handles design discussion, roadmap updates and independent review. Codex owns implementation/integration and chooses tests based on changes and required acceptance; owner need not enumerate each test. Public anjo7778/Hunters-and-Gates uses hosted Linux CI; private anjo7778/Hunters-and-Gates-Testing is the exclusive gateway to the Windows self-hosted runner (HuntersGates-PC, label hunters-gates). Run independent Linux/Windows jobs in parallel on approved immutable commits; one heavy local job at a time, including Codex local testing. Use B: caches and isolated directories, no admin elevation, no public untrusted PR execution, no secrets or unrelated files in artifacts. Do not assume all profiles work because runner qualification passed. Windows has launched native Minecraft and uploaded reports, but city startup failed; rendered/GPU qualification and general dispatcher/scheduling are pending. Implement a shared test selector and queue around existing suites, reviewed pins, resource guards, original evidence and failure uploads. Prefer native Windows for gameplay, persistence, startup and rendered tests when qualified, Linux for broad regressions and independent native checks. If remote dispatch is unavailable, provide exact manual invocation. Preserve original release gates and separate deployment approval.
