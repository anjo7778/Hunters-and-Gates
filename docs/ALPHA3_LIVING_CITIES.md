# Alpha 3 — Living cities, world time and adding cities

Owner-approved design for the Metropolitan Archipelago. Implementation and acceptance remain open. Follow the [master roadmap](MASTER_RELEASE_ROADMAP_20261212.md) and [Metropolitan Archipelago handoff](ALPHA3_NATIONAL_WORLDGEN_20261214.md). Keep the Lakeline divided-road regression and prioritize remaining gameplay blockers. Preserve the Alpha 1 and 2 acceptance requirements, existing gameplay owners, the five-city and six-city milestones, and post-1.0 lock. Examples, prices, population limits and timing budgets below are starting points for measurement.

**Mod-first delivery (2026-12-19).** Apply the [master roadmap provider evaluation and qualification policy](MASTER_RELEASE_ROADMAP_20261212.md#21-mod-first-delivery-policy--approved-2026-12-19) to current Alpha 3 work. Reuse finished code and current exact pack contents first. Lead audits the dependencies and approves a single logical isolated pilot only when it replaces a genuine unfinished task. Imports/buildings may use WorldEdit as a developer tool, free authorized map assets and selected existing architectural/furniture/access components; reuse the current vehicle/Waystones/road pilot rather than new engines. RPG integrations may use qualified config/recipe/loot, accessories and existing dungeon/monster content providers, preserving Hunter-specific owners. Use Easy NPC/FTB Quests only for presentation where it helps, not autonomous Society, rewards or history. Do not delay a playable district to adopt optional mods. The divided-road, fresh-world, service, beginner-job, five-/six-city and earned Survival-week gates remain binding. No active-pack change, new city, separate mod worker, new dimension or optional immersive feature is required by this revision.

## Hunter gameplay in Alpha 3

**Owner decision, 2026-12-15.** Build the world around the Hunter's choices. Players can stay independent, work with friends or run a guild. They can find a Gate, assess risk, prepare, raid, rescue civilians, sell materials, improve equipment and see their reputation change. Housing, transport and city services should support that experience.

Keep the six distinct cities, the shared three-hour day, visual improvements and hybrid simulation. Simulate nearby action directly, track important people and events while away and aggregate ordinary background activity. The first five cities qualify in 3.1. Future City joins as the sole world capital in 3.2. The import tool remains reusable.

| Responsibility | What must work before advancing |
| --- | --- |
| Roads and integration | Safe, readable routes to services and Gates, working cars, walking, Waystones, parking, recovery, basic traffic and emergency alerts. Move on when a route is safe, functional and visually acceptable. Record cosmetic imperfections separately. |
| Imports | Rights, conversion, stable identities, route and service connections, rollback, upgrades and preservation of prior cities and player edits. |
| Buildings | Enter, use and leave Hunter facilities and selected homes. Verify transactions, access rights, protected possessions, simple construction and repair. |
| Society | Hunters pursue goals, compete, raid and recover independently. Civilians follow simple routines, use public spaces, recognize Hunters and react to danger. Services and finite markets remain usable. |

These requirements replace conflicting realism targets, including older test plans. The [Living Earth backlog](POST_1_0_EXPANSION_ROADMAP.md#civilian-life-and-city-simulation) is locked until after 1.0 and separate owner approval. Retain previous work, saved data and failure records. Record deferred tests as deferred. Check any functionality that remains enabled and preserve current safety, compatibility and performance tests.

### Four-city playtest and worker assignments

Start in Mattupolis. Use a disposable copy of the original four-city world for exploration and service diagnostics. Use fresh Survival generation for earned progression. The internal four-city checkpoint can proceed before Los Perrito is ready and preserves five-city 3.1 and six-city 3.2 acceptance.

- [ ] **Integration lead — in-game playtest.** Connect reviewed worker changes in an isolated build. Walk from a paid Waystone arrival to the Association, accept a contract, clear a Gate, collect rewards and reputation, sell loot, buy equipment and use the services below. Check solo and guild play. Restart at transaction boundaries, retry interrupted actions and compare actual balances, items, access, progression and raid state. Record failures against the owning worker. Keep staged tests separate from the earned seven-day Survival run.
- [ ] **Worker 2 and integration lead — Los Perrito (3.1.1).** Follow [Los Perrito qualification](#los-perrito-qualification). Worker 2 owns source review, offline conversion and placement checks. The lead owns shared integration, rollback verification and native qualification.
- [ ] **Worker 2 — buildings and services (3.1.2).** Connect verified entrances and counters to the correct service and property records. Prove a food purchase, effective hospital treatment and a paid hotel stay with protected storage. Verify expiry, safe exit, door closure, denied re-entry, damage closures and reopening after repair. Give the lead repeatable in-game steps. Successful transactions charge once, denied actions change nothing and rights and belongings survive restart.
- [ ] **Worker 3 — shared RPG rules (4.2–4.7).** Coordinate with Worker 2 on city-specific behavior and the five-city economy in 3.1.3–3.1.4. Apply the [Gate raid requirements](#gate-raid-requirements) to recruitment and selection. Verify independent NPC and guild raids, deputy authority, progression, reputation and auction settlement. Exercise expired, repriced and relisted lots, interrupted transfers and retries. Reconcile gold and items exactly once. Cover permanent deaths below in both physical and distant simulation. Hand the lead reproducible in-game checks.
- [ ] **Worker 3 and integration lead — population recovery.** Test an established city with zero living NPC Hunters, then a separate case with no surviving NPC Hunters anywhere and no eligible grown dependents. Trace the existing population and recruitment systems over simulated days, including while the city is unloaded. Record time to first recruit, local coverage and whether guilds and raids can resume. A global population count alone cannot prove local recovery. Confirm that vacancies can be filled without surviving Hunter parents, that the deceased stay dead and that recruits have independent identities and progression. Check caps, duplicate registration and save/restart. Preserve existing family records. Detailed family simulation remains deferred.
- [ ] **Worker 1 and integration lead — Future City (3.2).** Prepare permission, compatibility and route reviews separately. Once the five-city 3.1 tests pass, trial the sixth city as sole world capital on a copy. Verify six-city travel, services, identity continuity, save safety, performance and rollback.

### Playable Alpha 3 priorities

**Owner decision, 2026-12-16.** These tasks are open until the team records the required evidence. Work on the first four cities and Los Perrito can proceed in parallel.

- [ ] **Main — fresh Survival world.** Extract permitted architecture and terrain from Mattupolis, Midtown Manhattan, Lakeline and Greenfield into the hybrid generator. Preserve city identities, streets, entrances and connections. Start a new Survival save with the approved three-hour day and normal spawning. Exclude old player data, progression, inventories, time, claims and Creative settings. Check boundaries, interrupted generation and reopening before admitting players. Keep the original exploration world intact.
- [ ] **Worker 2 and Main — fifth city.** Continue [Los Perrito qualification](#los-perrito-qualification) separately. Verify Los Perrito alongside the original four once source, buffer and conversion checks pass.
- [ ] **Worker 2 and Main — usable services.** Match each public entrance, counter, property, business and employee to the same installed district and save. Walk there and complete a real purchase, treatment or stay. Check a closed counter, staff replacement, expired access and restart. Keep public directions available where permitted.
- [ ] **Workers 2 and 3 with Main — first earnings.** Implement [beginner Association jobs](#beginner-association-jobs) before the first Gate. Verify an empty-handed start through a paid meal, lodging and basic equipment.
- [ ] **Worker 1 — sixth city.** Continue isolated Future City development now. Integrate it as the sole capital only after five-city 3.1 acceptance and map permissions. Verify all six cities and return trips.
- [ ] **Main — consolidated native qualification.** Combine reviewed fixes, including the startup crash correction, into a traceable code-only candidate. Preserve the original failure and isolated correction. Show the exact public commit and changes for owner review. Run heavy tests one at a time through the private Windows workflow only after explicit approval of that SHA. Check startup, rendering, world generation, compatibility, gameplay, interrupted transactions, restart, memory and performance. Retain reports and all existing acceptance tests.
- [ ] **Main — earned Survival week.** Run the [seven-day playtest](#seven-day-survival-playtest) on a fresh disposable save with real receipts and progression. Capture failures against the exact build and retest the affected paths. Keep the four-city checkpoint separate from five-city qualification and the six-city repeat.

### Hunter deaths and player recovery

**Confirmed rule — NPC Hunters.** Death is permanent. Injury can heal, but a dead Hunter can never respawn. Worker 3 must persist the outcome against the same Hunter ID across travel, chunk unloading, distant simulation, time skips and server restarts. Unloading, disconnects and missing records alone are never death. Reconcile rosters, leadership succession, contracts and pending transfers once. Preserve history. Any new recruit has a new identity. Preserve old save fields for compatibility and ensure the legacy optional death setting cannot revive NPC Hunters. The lead must verify this in-game, including a guild leader dying offscreen and a repeated death event.

**Player respawn order (owner decision, 2026-12-15).** Use the first available destination in this order.

1. **Hospital.** Respawn at the nearest safe, operating hospital to the death site. For deaths inside a dungeon, measure from the originating Gate entrance. Skip closed or unsafe hospitals.
2. **Home.** If no hospital qualifies, use the player's home only if it is safe and the player still has access.
3. **Protected public spawn.** If neither qualifies, use a safe public spawn. Players must be able to respawn even without money or housing.

Worker 2 verifies hospital availability, home access and safe arrival points. The integration lead implements the order and tests all three outcomes in-game, including a dungeon death, a closed hospital, expired home access and a restart. Keep existing inventory, XP and other death penalties unchanged.

## 3.1.1 — Make adding a city routine

A supported city should require one local folder and a versioned manifest. Provide a guided import command or screen, a sample manifest and a short operator guide. The owner supplies the map, display name and desired role, previews the proposed location and connections, resolves only ambiguous items and confirms installation. Derive technical fields automatically where safe. No per-city Java edits, recompilation, global renumbering or full reimport. Never assume a fixed roster, capital name or city order.

- Keep a permanent namespaced ID independent of display name, coordinates and list order. Use stable city, district and service identities in new worlds. Retain any country and province references in existing saves for compatibility. Preserve legacy numeric IDs and provider bindings. Detect capacity limits before writing. Extend capped registries compatibly before crossing their supported limits.
- Record schema and pack versions, source and converted hashes, game version, dependencies, credits and use rights, bounds including underground structures, sea level, offsets, protected areas, spawn, road and bridge endpoints, Waystones and service anchors. Support local overrides for missed entrances, plots, lane directions and building types. Keep third-party archives and derivatives private unless authorized for distribution.
- Scan offline. Preview an overhead placement map, suggested free ocean slots and future expansion space, coast blending, build limits, access routes, disk cost and affected chunks. Check existing player builds, claims, routes, terrain changes and planned infrastructure. Refuse overlaps, unsafe content, incompatible versions and duplicate identities. Never assume explored water is empty. Preserve current road directions and emergency access.
- Install while the save is closed using a verified backup and staged copy. Limit writes to the approved footprint, shore and connector corridors plus required registry records. Validate before activation. Recover from interruption and roll back failed installs. Repeat imports of the same version must be harmless. Handle upgrades separately with a preview of differences. Never overwrite renovations or silently remove a city when its source folder is missing.
- Connect the new region through the existing road graph, pedestrian routes, Waystones and discovery rules. Register applicable map labels, properties, economy, NPC schedules, Gate zones, guilds, public information and Director events through existing systems. Permit scenery-only islands without invented businesses. Only count a city as playable after actual service, travel and persistence tests. Load a compact index on startup and keep distant chunks unloaded.

### Los Perrito qualification

**Owner selection, December 16, 2026 · Alpha 3.1.1 · Open.** Los Perrito replaces Weston as city five. Stop Weston repair work and retain the untouched archive, evidence, save identifiers and [earlier reconstruction decision](https://github.com/anjo7778/Hunters-and-Gates/blob/862b70b96ac56b446918fe33727f1b4594475b46/docs/ALPHA3_LIVING_CITIES.md#reviewed-weston-reconstruction). Its 307 unresolved buffer positions stay recorded against Weston. Its repair exception does not apply to Los Perrito. Use a distinct permanent ID for Los Perrito. Never relabel an existing world, property or destination.

1. **Worker 2 verifies the source.** Pin Uospag’s [Los Perrito 1.2.2](https://www.curseforge.com/minecraft/worlds/los-perrito/files/5786962), Java 1.19.2, SHA-256 `39a1e77e565fcd76f7899b4d6a9e2e3a1c7d0046d9b2c12565a1367110e95f9b`. Record [CC BY 4.0](https://www.curseforge.com/minecraft/worlds/los-perrito/license), credits, modifications and separate checks for third-party contributions, including trees and aircraft. Keep source and derivatives private pending clearance.
2. **Worker 2 verifies placement.** The preliminary offline survey found no gaps in 37,383 positions around 15,158 possible construction chunks. Repeat the audit with actual placed blocks, underground structures, display supports, entities, access roads and coastlines. Require a full four-chunk buffer in every direction including diagonals. Hold gaps for review. Never trim buildings or silently fill terrain. Check water and height alignment, including chunk (−48, 21) where a sample reached Y 319.
3. **Worker 2 prepares a reversible conversion.** Inspect the 617 command-block records flagged in 107 chunks without executing map commands. Exclude active map logic, unreviewed packs and player history. Verify 1.21.1 block states, legacy grass, entities and dependencies. Keep a private manifest of inputs, bounds, changes, conversion rules, hashes and unresolved issues. Reuse the general importer. Document how to undo each change.
4. **The lead reviews and qualifies the import.** Start with a bounded private trial. Require complete coverage and rights checks before full integration. Verify pedestrian and vehicle travel from the waterfront to downtown, a lease, a shop purchase, a staffed hotel, Waystones and airport connections where present. Check seams, water, restart, performance and rollback in the exercise below. Use only the private Windows workflow for native checks on an explicitly reviewed and owner-approved public commit. Selection grants no live installation, distribution or test approval.

**Acceptance exercise.** On a disposable copy of the private four-city save, use Los Perrito for the fifth-site trial once eligible. Repeat the workflow for Future City after the five-city network passes 3.1. See the [Main city roster](ALPHA3_NATIONAL_WORLDGEN_20261214.md#main-city-roster) for versions, adaptation and route tests. Compare existing city IDs, buildings, renovations, player inventory and progression, ownership, balances, NPC histories, schedules, roads and discovered destinations before and after. Drive or walk the connecting route, discover a Waystone and return, use a service, leave, unload and restart. Verify unchanged regions outside approved edits. Test duplicate import, conflicting placement, interrupted write, backup restoration and an upgrade preserving player edits. Demonstrate reuse with a second small fixture without code changes. Record hands-on steps, preprocessing time, world size, startup, tick and frame times and memory. This test grants no permission to change the owner's live save.

## Street infrastructure and driving

**Approved plan for Alpha 3.1.1.** Correct the divided roads first. Then test one district on a disposable copy before extending upgrades to Mattupolis, Midtown Manhattan, Lakeline and Greenfield. Keep walking and Waystones available. Use the same driving conventions across the archipelago while preserving local architecture and landmarks. All mod choices below remain candidates until tested together.

### Select reusable components

For Minecraft Java 1.21.1 NeoForge, check existing dependencies first. Record exact builds, dependencies, hashes, configuration, client and server requirements, zero-cost availability, credits and permissions for private testing and distribution separately. Test each addition alone and then in the combined pack. Pick one provider per overlapping function. Preserve blocks required by existing saves. Keep a vanilla or bundled static fallback for optional presentation features.

| Candidate | Trial and decision |
|---|---|
| [TrafficCraft](https://modrinth.com/mod/trafficcraft/versions) | Test working signal cycles, custom signs, stop, speed, one-way and construction signs. Compare stable and beta features where necessary. Check DragonLib requirements for the chosen version. |
| [Roads](https://www.curseforge.com/minecraft/mc-mods/roads) | Compare layered surfaces with TrafficCraft on curves, ramps, parking, bridge transitions and high-speed driving. Select by collision, handling, appearance and cost. |
| [CityWorks](https://modrinth.com/mod/cityworks) | Try adjustable streetlights, grouped lighting, overhead destination signs and street furniture. Verify the NeoForge minimum. Benchmark optional live camera monitors separately in Association, municipal, police and highway offices. |
| [WATERFrAMES](https://modrinth.com/mod/waterframes/versions) | Optional only if a basic emergency display requires it. Prefer the existing local display and an offline fallback. |
| [JINZAI Street Props](https://www.curseforge.com/minecraft/search?class=mc-mods&search=JINZAI%20Street%20props) and the [City Decorations Pack](ALPHA3_NATIONAL_WORLDGEN_20261214.md) | Inspect the 126-schematic pack first among supplemental assets. Compare scale, style, clearance and rendering cost with CityWorks and JINZAI. Keep useful pieces without duplicate clutter. |
| Automobility, JourneyMap and Waystones | Verify the existing vehicle configuration, route labels, destination discovery and fast travel together. Provide a usable car in the free-roam test profile. |

### Kuruma conversion pilot

**Alpha 3.1.1 • Codex implementation task • 2026-12-15.** After the Lakeline divided-road correction, evaluate Kuruma as the driving engine for two HYPER Motors cars on NeoForge 1.21.1. Keep Automobility as the comparison and fallback. Installing two engines side by side does not transfer physics.

1. Codex owns sourcing and verification. Check existing project inputs, [HYPER Motors 1.0.2](https://www.curseforge.com/minecraft/mc-mods/hyper-motors/files/10051045), [Kuruma](https://modrinth.com/mod/kuruma) and its [car pack guide](https://kuruma.jdm-mc.com/guide-car.html). Record exact versions, checksums and permitted uses. Distinguish modpack inclusion, adaptation and redistribution. Keep third-party assets out of the public repository. If source art or permission is missing, document the gap and continue independent tests with original fixtures.
2. Target Dasko (everyday) and Raijo (sport) first. For creator-provided or user-supplied assets cleared for adaptation, implement a repeatable local conversion to Kuruma packs. Align scale, axes, wheel centres, body, seating and collision bounds. Verify paints, lights, doors and individual handling. Report any unsupported features explicitly.
3. Test both cars on the same disposable district route as Automobility. Check spawning, camera and key conflicts, steering, braking, slopes, bridge clearance, parking, passenger synchronization, save/rejoin and frame and tick costs. Preserve walking and Waystones. Record the exact builds and native results.
4. Keep both conversions open until the actual cars pass. Sample bodies and archive checks alone do not qualify. Report a recommendation before expanding to the remaining 28 cars or changing the active vehicle provider.

### Upgrade imported streets once

1. Extend the guided city import with a versioned infrastructure profile. Define driving side, signal style, marking colors, surface, streetlight design and spacing, bridge and highway sign standards, parking rules, essential lighting, emergency signs and protected areas. New cities inherit shared defaults with data overrides.
2. Survey offline using the existing street and service registries. Pair divided carriageways, determine lane directions and junctions, identify sidewalks, crossings, driveways, parking, service access and building entrances. Flag uncertain geometry for inspection. Skip unresolved placements.
3. Preview a deterministic change map with affected chunks and conflicts. Preserve original maps, player edits, landmarks, doors, sightlines and accessible paths. Apply to a backed-up copy with rollback. Repeat the import and verify no duplicate signs, lights or parking spaces. Save prepared data and rebuild only changed areas.
4. Place markings, lights, signs, parking and props from the approved layout. Validate drivable and walking routes before opening the district. Generate exit numbers, distances and directions from real connections. Keep road signs, JourneyMap labels and Waystone destinations consistent.

### Street details by location

Use this catalogue selectively for safety, navigation and access. Preserve existing details where safe. Extensive decoration is optional Living Earth work.

| Location | Details |
|---|---|
| Intersections | Stop lines, arrows, turn lanes, crosswalks, curb ramps, working vehicle signals, pedestrian walk signals and countdowns, street names, speed limits and one-way signs. Coordinate neighboring lights where supported. |
| Residential streets | Clear entrances, sidewalks, safe parking, lighting and crossings. |
| Downtown | Signs to services, accessible parking and safe pedestrian routes. |
| Highways and bridges | Reusable bridge spans and smooth approaches, merges, exits, overhead signs, shoulders, guardrails, reflective markings, lighting, expansion joints, distance markers, service stations, maintenance access, breakdown areas and electronic traffic boards. |
| Industrial areas | Clear access to workshops, shops and Gate material collection. |
| Hunter facilities | Hunter and guild parking, Association directions, guild branding, mana monitoring sites, Gate warnings, temporary barriers, containment perimeters, evacuation routes, shelters and material collection truck bays. |

### Advertisements, alerts and traffic behavior

- Reuse local static signs or the existing notice display. Show essential navigation and alerts even when optional artwork is unavailable.
- Retain existing safe artwork and ambient signs. No advertising campaign, rotation or video player is required.
- Connect selected boards to district events in 3.1.3. A nearby Gate or closure should override ordinary notices with the affected district, rank when known, evacuation guidance, detours and Hunter reporting location. Restore the previous notice after clearance. Test overlapping alerts, restart, unavailable media and unaffected districts.
- Use a shared controller per junction. Keep signal and pedestrian timing playable independently of accelerated calendar time. Check conflicting movements, safe crossing time, chunk reloads and synchronization. Store parking as lightweight space records with access, occupancy and reservations.
- Limit nearby traffic to a manageable number of vehicles following usable roads, signals, crossings, parking rules and closures. Represent distant journeys by destination and elapsed time. Keep arrivals consistent without requiring a physical commute.

### Driving trial and rollout

- [ ] Pass the Lakeline paired-carriageway regression first. Capture an unmodified district baseline with fixed settings, route and time of day. Use a copy containing an intersection, parking and a bridge approach or a connected test segment.
- [ ] Drive an Automobility car both ways, turn, cross the bridge, park, exit and rejoin traffic. Check bumps, clipping, clearance, lane arrows, sightlines, crosswalks and pedestrian access. Verify correct signals and legible signs by day and at night.
- [ ] Test an ordinary notice, emergency override and restoration with a controlled event. Verify the live event integration in 3.1.3. Check persistence after leaving the area and a full restart.
- [ ] Compare preparation and startup time, FPS, frame times, memory, server tick time and chunk loading against baseline. Record builds, coordinates, screenshots, failures and provider decisions. Disable or simplify expensive features and retest. Confirm no full street rescan at launch.
- [ ] After automated checks, prepare a separate local free-roam copy for owner review at the test district with a usable car, controls, parking location and suggested route. Keep the original save intact. Report manual driving impressions separately from automated evidence.
- [ ] After the pilot passes, roll out one city at a time. Repeat lane, parking, bridge, route, performance and restart checks in each city. Verify each new city inherits the profile without city-specific code. Document any skipped areas and remaining manual checks.

## Shared Living Time

Use the existing authoritative world calendar. Default new worlds to **180 real minutes per 24 in-game hours**, a constant 8× rate. One simulated hour takes 7m30s. This supersedes the prior 105-minute default for new worlds. Preserve existing saves' clock, date, appointments and accrued obligations until an explicit compatible change. Keep sun, moon, lighting, HUD, phone, schedules and every region synchronized.

| Local time | Phase | Real minutes at default |
| --- | --- | ---: |
| 05–07 | Sunrise | 15 |
| 07–12 | Morning | 37.5 |
| 12–18 | Afternoon | 45 |
| 18–20 | Sunset | 15 |
| 20–24 | Evening | 30 |
| 00–05 | Late night | 37.5 |

- Offer 1, 1.5, 2, 3, 4, 6, 12 and 24 real-hour presets and validated custom duration. Provide 12/24-hour display, reminders and appointment countdowns. Keep phase lengths consistent with one clock rate. Default to no offline advancement and respect genuine singleplayer pause. Any optional speed controls must respect combat and active encounters.
- Calendar time drives shifts, travel estimates, rent, wages, auction deadlines, restocks, construction, social events and outbreak deadlines. Measure playable travel times and calibrate work, rewards, repairs and event frequency. At 8× a 30-day month takes 90 real hours without skips. Avoid months of mandatory idle waiting. The Director considers accomplishments and world conditions alongside elapsed time.
- Preserve normal gameplay timing for combat, ability costs and cooldowns, stamina, mana regeneration, animations, reaction windows, AI combat, vehicle physics and movement. Ordinary Gates share the calendar. Special time dilation is deferred. Changing day length must never rebalance combat or reset a deadline.
- At safe beds offer 1/2/4/6/8 hours, sunrise, selected time or legitimate recovery. Allow safe waiting for 15/30 minutes, an hour, an opening, raid or appointment. Preview consequences. Restrict skipping during combat and active encounters. Stop at critical danger, with optional reminders for guild requests and appointments. Never bypass trials or give free rewards.
- Advance scheduled events in chronological order with bounded processing and durable transaction IDs. Avoid replaying every skipped tick. Test midnight, shift changes, weekends, interrupted sleep, reload during catch-up, speed changes and simultaneous deadlines. Compare normal versus skipped outcomes for the same scheduled obligations. No double wages, expired-contract revival, duplicated rewards or missed emergencies.

## 3.1.2 — Building access and interiors

Survey imported buildings offline. Detect addresses, footprints, floors, doors, stairs, elevators, sidewalks, garages, rooms, existing furnishings and likely use. Store confidence and review ambiguous cases with editable overrides. Confirm paths from street to service desk or dwelling before advertising availability.

Retain existing architecture and furnishings. Focus working interiors on Hunter facilities, hospitals, equipment shops, selected homes, restaurants and dealerships. Ordinary buildings may stay decorative or use a simple lobby or modular interior. Keep advertised rooms accessible and safe. Protect possessions, player edits and saved layouts across revisits. Never sell an inaccessible shell.

## 3.1.3 — Living civilization

### A. Population and routines

Use physical nearby NPCs, persistent individuals simulated at a distance, and aggregated background civilians. Maintain one identity per person. Preserve important characters, active combat and essential staff under load. Materialize plausible positions without teleporting visible actors, duplicating jobs or loading remote cities. Start with these adjustable test budgets.

| Preset | Civilians | Hunters | Services and others | Total nearby |
| --- | ---: | ---: | ---: | ---: |
| Low | 20 | 5 | 10 | 35 |
| Balanced | 40 | 10 | 15 | 65 |
| High | 70 | 15 | 25 | 110 |
| Ultra | 110 | 25 | 35 | 170 |
| Experimental | 160 | 40 | 50 | 250 |

Start Balanced and measure frame and tick headroom. Stagger nearby noncombat decisions roughly every 1–3 real seconds, idle decisions every 5–10 seconds and distant individual reviews every 30–120 seconds or on events. Sleeping actors need a wake event. Keep combat responsive. Batch background updates and wake urgent events promptly.

- **Hunters and important characters.** Preserve individual personalities, goals, training, ranks, progression, rivalries, relationships, injury, recovery and death. Keep independent raids, guild recruitment and leadership, delegated operations, NPC Monarch competition, Ascension, Apostles, rogue Hunters and black markets. Simulate real risks, resources and outcomes when the player is away.
- **Ordinary civilians.** Use assigned occupations, simple day and night schedules and active or resting states. A resident can go to work, visit a restaurant, go home, recognize a famous Hunter or flee an outbreak. Keep meaningful contacts persistent. Background groups can use aggregate demand and broad economic status.
- **Services.** Keep essential treatment and rescue available through basic service capacity and response rules. Use a clear fallback when a specific responder is unavailable. Preserve real costs, avoid double booking and keep access controls. Alpha acceptance does not depend on proving a full week of individual staff coverage.
- **Acceptance.** Check civilian reactions at different times and during a Gate break. Leave the district and return after a restart. Verify a Hunter’s independent raid outcome, injury or recovery, guild funds, earned rewards and public recognition. Check that shelter and treatment remain reachable without simulating each civilian's workweek.

### B. Property, services and guilds

Allow eligible residences, offices and commercial premises to be bought or rented subject to lawful ownership, availability, zoning, funds and actual access. Support apartments, mansions, penthouses, simple leases, purchases, resale, home destinations, authorized renovation, invitations, storage, parking and the Properties app. Calibrate prices against earned income and real play time. Reuse the existing wallet, property and transaction records. Verify denial, interrupted purchase, restart, tenant access and resale.

Players and NPC guilds may establish headquarters in suitable controlled properties, from a small office to a tower or complex. Register rooms for reception, recruitment, training, raid planning, storage, medical care, administration, garages and leadership. Tie capacity to usable facilities. Preserve Guild Empire, deputy delegation, branch expansion, existing economy and staff requirements. Keep physical driving optional for ordinary careers and distant trips. Maintain journey identity and arrival time through unload and return.

### C. Gates, emergencies and rebuilding

Permit suitable outdoor, urban, industrial, interior, rooftop, underground, highway, wilderness and offshore Gate sites. Check footprint, access, hazard, population, alternate routes and active Gate density. Default Balanced protects player interiors from direct placement while nearby emergencies remain possible. Offer Protected, Immersive and Unrestricted options within technical safety limits.

Use detection, Association assessment, cordons, contracts, raids, evacuation, emergency response, cleanup and reopening. Maintain real raid and reward ownership across distant resolution. Track compressed original blueprint references, renovations, occupants, damage, closures and repairs. Restore authorized edits and protect containers. Prioritize access, hospitals, infrastructure, housing and services. Test basic repairs in Alpha 3 and retain large-scale disaster recovery for Alpha 4.

#### Gate raid requirements

**Owner decision, 2026-12-15.** These are the mod's Alpha 3 rules for ordinary authorized parties. Implementation and in-game verification are open. Apply the same requirements to players, independent NPC Hunters, guild teams and mixed parties, whether nearby or simulated at a distance.

| Gate rank | Minimum party size | Required Hunter ranks and authorization |
| --- | ---: | --- |
| E | 3 | All three must be E-rank or higher. |
| D | 5 | At least 2 D-rank or higher. |
| C | 8 | At least 4 C-rank or higher. |
| B | 10 | At least 3 A-rank Hunters or an Association-approved equivalent. |
| A | 15 | At least 10 A-rank Hunters or 1 S-rank Hunter. |
| S | Special authorization | Multiple S-rank Hunters, guild coordination and explicit Association approval. |

**Association clearance.** Check the Gate's assessed rank, actual roster, current licenses and existing Gate rights. Count each eligible Hunter once. The rank quota is included in the total. An S-rank Hunter satisfies the A-Gate rank condition, but the ordinary party still needs 15 members. For B Gates, use only explicit Association equivalencies. Until a substitution is defined, use the three A-rank requirement. Preserve the independent Hunter path and any required owner or restricted-site permits.

**Combat readiness.** Assess actual power, equipment, condition, healing capacity, abilities and team composition against the encounter. Report roster shortfalls separately from combat risk. A high power total cannot buy clearance. Avoid universal class quotas. Audit existing power checks and party limits before changing them. Retain native safeguards and report unsupported party sizes until the integration can handle them.

**Exceptional solo raids.** Allow an exceptionally capable Hunter to request explicit solo clearance based on demonstrated ability. Apply [S-rank solo clearance](#s-rank-solo-clearance) for one-time and standing exceptions. A solo permit waives the ordinary roster minimum for the Gate it covers. Keep the relevant access rights, special approvals and native solo readiness checks. Rank or power alone never grants this exception.

**Illegal entry.** Keep unauthorized entry distinct from an approved raid. An explicit illegal route must record the violation and apply consequences through the existing Association enforcement and reputation systems. Reject invalid ordinary requests without treating a failed application as an offense. Preserve safe exit and rescue.

**NPC recruitment.** Recruit for missing ranks, headcount and combat needs. Recheck availability, party compatibility, reservations and permissions before dispatch. If the team cannot qualify, recruit more Hunters, wait or seek a suitable Gate. Never invent members, reuse dead Hunters or lower difficulty to pass a test.

- [ ] **Worker 3** implements the shared roster checks, shortage reasons, recruitment and NPC selection. Test every row at the threshold, below headcount and below rank quota, including duplicate, unavailable and deceased members. Keep the existing rank-one examples as regression cases. The 602 + 289 pair needs its eligible 259 third member. The resulting 1,150 exceeds the 1,100 test target. The 338 + 327 pair remains short when the other candidates are ineligible. The 1,100 value belongs to that encounter only.
- [ ] **Integration lead** connects the same rules to the Association, player and NPC entry, native party capacity, permits, illegal-entry consequences and final dispatch. Show unmet requirements to the player. Verify authorized solo, denied, illegal and ordinary raids through travel, offscreen resolution and restart. Check that a changed roster cannot reuse old clearance and that fees, consequences and rewards settle once. Keep earlier failure evidence and verify the larger parties in the approved private CI build before acceptance.

#### S-rank solo clearance

**Owner decision, 2026-12-15.** Players and exceptionally capable NPC Hunters can earn the same clearance. The Association can approve a first solo attempt **without a previous solo S-rank clear**. A Hunter can choose an official reevaluation, present verified achievements such as solo A-rank clears or defeating an S-rank monster, or rely on credible reports from officials or Hunters who witnessed combat during a raid or dungeon break. These are alternative ways to demonstrate readiness. Show which evidence the Association considered and why it approved or denied the request.

| Evidence available to the Association | Solo authorization |
| --- | --- |
| Sufficient demonstrated ability, zero solo S-rank clears | Issue a one-time permit for one identified S-rank Gate. |
| 1 or 2 verified solo S-rank Gate clears | Grant provisional clearance for further eligible S-rank Gates, including the attempts needed to reach three clears. |
| 3 verified solo S-rank Gate clears in total | Grant permanent clearance. No repeat application for the solo exception at each eligible S-rank Gate. |

**Limits.** An approved solo exception replaces the ordinary S-rank team and guild coordination requirements. It does not confer ownership or waive licensing, restricted-site approvals, other Gate rights or current combat readiness checks. Keep the ordinary party rules for group attempts. Count each verified successful solo S-rank raid once per Hunter, including the first permitted clear. Group clears, failed attempts and duplicate reports do not advance the count. A failed first attempt leaves the Hunter able to apply again with evidence.

**Concealment.** Reevaluation is optional. Base decisions on what the Association can verify. A Hunter may keep their strength hidden. A witness can establish an observed feat without revealing the Hunter's private stats, System or God identity. Hidden power, God qualification, registered rank or payment alone cannot grant clearance.

- [ ] **Worker 3** models evidence, eligibility and clearance progression for players and NPCs, including distant NPC raids. Test each first-permit route independently, insufficient evidence, concealment and the 0, 1, 2 and 3 clear boundaries.
- [ ] **Integration lead** connects the shared decision to Association applications, permit use, entry and verified raid completion. Test the full path from zero through permanent clearance, including a failed attempt and reapplication, wrong-Gate reuse, access restrictions, duplicate completion and save/reload. Preserve safe return travel.

#### Simple construction in Alpha 3

Keep Hunter progression, Gates and guilds playable without managing a building project. Retain functional imported buildings, accessible interiors, property sales and rentals, ordinary NPC schedules and existing roads. Use the same lightweight rules across the five Alpha 3.1 cities and Future City in 3.2.

- **Sites.** Use reviewed vacant plots and existing building templates. An empty roadside in Manhattan may be an unfinished district, park, reserved route or space above a subway. Leave it untouched unless approved for development. Check fit, entrances, underground clearance, ownership, player changes and infrastructure before starting and again before placement.
- **Orders.** When local demand warrants a building, the city can select an affordable, district-appropriate template. Players can also commission a complete catalogue building, such as a mansion, on a suitable plot they control. Show a fixed price and completion time. Use existing funds, property and transaction records. Leave unused plots vacant when there is no demand.
- **Progress.** Use a scheduled start, a temporary fenced site with a sign and decorative equipment, then the completed template. Advance by the shared clock while unloaded. Apply changes safely when the area loads, preserving the project ID across restarts. If the lot becomes unsafe, pause placement and allow cancellation with settlement of any outstanding payment. Never overwrite player work or charge twice.
- **Recovery.** After Gate damage, restore approved building states and reopen affected services using the existing repair flow. Preserve renovations, contents and ownership. Keep large-scale disaster recovery in Alpha 4. Construction crews, equipment operation and supply chains are outside the pre-1.0 construction requirements.

**Acceptance.** On a disposable district copy, let demand fill one approved lot and commission one catalogue home. Leave a protected roadside plot unchanged. Unload and restart mid-project, then check one payment per order, one accessible building per site and persistent ownership. Verify a conflicting player edit stops placement. Repair a damaged service and confirm it reopens with its records intact.

### D. Distant cities and public information

Continue basic routines, occasional simulated moves, finite regional trade, guild and Hunter decisions, Gate outcomes, recovery, property and regional history through existing simulation owners. Preserve consequences on return. Expose appropriate estimated city statistics, public rankings, news, notices and event history via phone and available public displays. Respect discovery and private information. Preserve intelligent raids, Ascension, Covenants, Apostles, human conflict and all remaining master-roadmap requirements.

## Everyday life and the seven-day playtest

Approved 2026-12-15. Codex owns implementation and verification. These are Alpha 3 requirements. Reuse the Lakeline, district and vehicle trial results. Address remaining gameplay blockers before cosmetic work. Reuse current services, the shared calendar, persistent identities and one transaction history. Track each milestone separately from the original free-roam and Survival checks.

### 3.1.1 — Vehicles, streets and performance

- Complete the two-car Kuruma evaluation above. Keep vehicle ownership independent of the driving mod. Track a stable vehicle ID, registration, licence plate, owner, keys, parking location, condition and cargo across unloads, restarts and provider changes.
- Define performance presets for population, visible traffic, vehicle simulation distance, active interiors and ambience. Measure frame times, server tick latency, heap and save growth on the same route with each preset. Reduce active detail without removing residents, property or scheduled events.
- Maintain an asset register for city maps, vehicle packs, textures and dependencies. Record versions, hashes, licences, compatibility results, known conflicts and fallback choices. Test a city upgrade on a backup with player edits and rollback. Preserve homes, roads, destinations, NPCs and balances across upgrades.

### 3.1.2 — Housing, shops and transport facilities

- Provide affordable temporary accommodation, secure belongings and a route to Association work before the player can afford a lease. A hotel needs only basic access, payment and checkout. Keep hospital treatment, restaurants and dealerships straightforward.
- Allow players to buy a car at a dealership, transfer ownership, park and recover it. Keep owner, keys, condition, cargo and location consistent in one vehicle record.
- Test buying, parking and retrieving a vehicle after a restart. Recover a stranded vehicle through the phone or a staffed service. Preserve cargo, prevent duplicate recovery and show the destination and charge before confirmation. Keep walking and Waystones viable for progression.

<a id="313--household-finances-and-social-life"></a>

### 3.1.3 — Hunter income, property and reputation

- Show the price, rent, due dates and access conditions before purchase or lease. Support basic payment reminders and safe retrieval of possessions. Keep ordinary housing affordable from real contracts and preserve aspirational luxury homes.
- Use one wallet and transaction history for Hunter rewards, equipment, repairs, rent and property purchases. Verify failed and interrupted transactions do not duplicate items or charges. Give guilds separate treasuries and spending permissions.
- Persist NPC friendships, neighbour relationships and contact histories. Let witnessed deeds, reliable reports and public records influence recognition. Track local reputation in each city separately from worldwide fame. Test concealed identities, unknown Hunters and mistaken or unverified reports. Keep hidden abilities and private System information out of public reactions.
- Connect recognition to civilian reactions, guild recruitment, rivals, contract offers and invitations. Keep solo play viable and preserve private identities.

### Beginner Association jobs

Give a new Hunter a way to earn food, a bed and basic equipment before clearing a Gate. Offer optional work at a staffed Association desk reachable on foot from the starting district. A player with zero funds, no gear, no phone, no vehicle and no prior clear must be able to take a funded job without a purchase, deposit or paid trip.

| Job | Evidence of completion |
|---|---|
| Deliver supplies | The issuing counter releases a specific parcel and the named Hunter facility records its receipt. |
| Sort dungeon materials | A staffed facility records the assigned batch sorted from its existing stock. |
| Run an Association errand | The named recipient acknowledges the assigned request. |
| Help after a raid | A cleared, safe site records completion of an assigned cleanup task. No active Gate entry is required. |

Worker 2 owns reachable offers, local demand, counter interactions and completion evidence. Worker 3 owns reusable eligibility, assignment and payment rules. Main integrates the existing contract, wallet, save and interface code. Start with one complete delivery, then verify the other jobs. Use the same work identity across the offer, player, issuer, destination, completion and payment receipt.

Show the task, destination, pay, conditions and deadline before acceptance. Reserve pay from a funded issuer. Give the player only the materials the task requires. Prevent resale or duplicate handouts of entrusted goods. Settle verified work once in the existing wallet. Preserve amounts due if collection fails. Resolve cancellation, expiry and undelivered goods without duplicating funds or items. These jobs grant no Gate clear, rank, raid eligibility or solo clearance.

Test an unavailable issuer, wrong recipient, simultaneous applicants, expired work, interrupted handoff, payment failure, retry and restart. Verify an alternative funded assignment when one route is unavailable. Measure how many jobs and how much active play cover actual local food, lodging and equipment prices. Record any shortfall and adjust pay or availability against the finite budget. No grants, staged buyers or assumed Gate income count toward this check.

### Smartphone services

Use eleven public apps backed by the existing service records. Show the result of each action or explain why it is unavailable. Put emergency actions in Gates, deadlines beside the relevant contract or listing and public reputation in Rankings. Keep private System data separate.

| App | Player actions |
| --- | --- |
| Hunter Association | Check ranks, licences, evaluations and contracts |
| Gates | Locate and assess Gates, join raids, receive alerts, report threats and request assistance |
| Guild | Recruit, communicate, delegate, inspect funds and review raids |
| Marketplace | Trade equipment and materials, bid at auctions and collect purchases |
| Banking | Check income, balances, transfers and receipts |
| Properties | Find, buy, rent and access homes and guild premises |
| Garage | Locate, park and recover owned vehicles |
| Maps | Navigate to entrances, Waystones, closures and detours |
| News | Follow Gate outbreaks and city and worldwide events |
| Contacts | Message NPCs and follow relationships |
| Rankings | Check local and global Hunter and guild standings and public recognition |

### Street life and disaster recovery

- Keep district ambience, lighting, nearby pedestrians and emergency sirens. Use simple day and night variations. Protect performance and the existing visual direction.
- Use bounded crowds, alerts, cordons, safe routes, shelter, rescues and basic medical response. Keep emergency consequences visible without managing a workforce.
- Close damaged services, complete basic repairs and reopen them. Verify phone listings, ownership, access and inventories agree after restart. Keep large-scale disaster recovery in Alpha 4.

<a id="314--national-scaling-and-recovery"></a>

### 3.1.4 — Intercity simulation, economy and optimization

Qualify Mattupolis, Midtown Manhattan, Lakeline, Greenfield and Los Perrito together. Use regional demand and finite stock to vary equipment and material prices. Check an affordable restock, a shortage and a cross-city trade with matching inventory and payment records after unload and restart. Represent occasional relocation with a persistent destination and identity. Preserve existing housing rights.

- Check basic traffic near the player, working signals, crossings, parking, detours and access to emergency routes. Abstract distant travel and verify arrival times.
- Recover a stranded car without duplicate charges or cargo. Keep parked vehicles safe while unloaded or while owners are offline. Activate interiors only as needed.
- Run multi-week simulation tests across presets. Track disk growth, duplicate entities, parked vehicles, stalled raids, housing access, essential stock, guild funds, wages and transaction counts. Test recovery from an economic deadlock through accessible work, shelter and essential supplies. Preserve legitimate losses and prevent free-money loops.
- Use server-controlled multiplayer time. A single player must not advance other players through commitments or danger. Test a declined skip, agreed skip, disconnect, active raid, simultaneous rent and wage deadlines, and restart during catch-up. Compare with normal elapsed time.

<a id="32--international-travel-and-the-world-capital"></a>

### 3.2 — Metropolitan Expansion

Add Future City as the sole world capital after 3.1 acceptance. Apply the [Metropolitan Expansion requirements](ALPHA3_NATIONAL_WORLDGEN_20261214.md#alpha-32--metropolitan-expansion) to all six cities. Record a result for each city and each return journey.

1. Reach each city from the connected road network, use a local Association branch and a working service, inspect housing and complete a transaction. Verify walking and discovered Waystones support travel without owning a car. Repeat representative journeys by car and check parking and retrieval.
2. Compare real prices and opportunities. Follow a local deed into city rankings and credible worldwide coverage. Check an unknown Hunter remains unknown elsewhere without a report. Verify branch records, guild rivalry, occasional simulated moves and changes in unloaded cities.
3. Visit Future City early, take transit to a tower and return safely. Check eligibility separately for premium property, elite events and auction purchases. Confirm local and central Association records agree after reopening the save.
4. Return home after travel, unload and restart. Verify tenancy, belongings, vehicles, balances, contacts, fame, deadlines and guild accounts. Test simultaneous Gate alerts and recovery separately from ordinary play.
5. Repeat the seven-day Survival route on the integrated six-city world. Keep the original district run, the six-city travel checks and staged recovery evidence separate. The week does not require visiting all six cities.

### Seven-day Survival playtest

Start in the Mattupolis pilot district with one new Survival character, limited recorded funds, no property and no car. Use ordinary controls, legitimate income and the approved calendar. No administrative grants, command travel or free-roam inventory. Record opening and closing balances, receipts, in-game time and active play time. The sequence below is a test route. Players may choose another order.

| Day | Evidence to capture |
| --- | --- |
| 1 | Walk to the Association, complete a beginner job, collect the pay and use earned funds for food and temporary lodging. Record any additional jobs needed. |
| 2 | Clear a suitable Gate, return, sell materials and cover recovery or repair costs |
| 3 | Rent an affordable apartment, store belongings and check access after leaving |
| 4 | Prepare for another raid, interact with a guild or independent Hunter and check earnings and recognition |
| 5 | Buy an affordable used car with earned funds, register it and park near home |
| 6 | Respond to a Gate notice, use a detour or Waystone, resupply and pay a due expense |
| 7 | Return home, restart the client and verify tenancy, belongings, car, contacts, earnings and deadlines |

Use a short lease or a real expense due that week, such as an equipment repair. Test lease expiry, denied access, protected belongings, disaster displacement and stranded recovery in separate branches of the save. If honest earnings cannot cover the route, report the shortfall and review affordability. Do not force events into the main run or count a staged scenario as natural play. Retain the existing home purchase, guild founding, death and restart checks below.

## Playable district acceptance

Begin with one Mattupolis neighborhood. Pilot targets are three apartment buildings, 20 purchasable units, ten houses, eight shops, three restaurants, a hospital, an Association, three guilds, two eligible player headquarters, functional parking, local Waystones and suitable Gate locations. Start with the Balanced nearby budget if performance permits. Use aggregated background activity and persistent Hunter records. Tune density after measurement.

Demonstrate the same Survival character leaving home, traveling to the Association, taking and clearing a legitimate Gate, selling materials, repairing equipment, buying property, founding a guild, recruiting and returning home. Verify death, recovery, full restart, distant-city changes, interrupted transactions and preserved renovations. Record performance and provide an isolated interactive free-roam copy for owner review with working cars and actual control references. Preserve the clean baseline. Keep manual exploration separate from earned Survival evidence.
