# Alpha 3 — Living cities, world time and adding cities

Owner-approved design for the Metropolitan Archipelago. Implementation and acceptance remain open. Follow the [master roadmap](MASTER_RELEASE_ROADMAP_20261212.md) and [Metropolitan Archipelago handoff](ALPHA3_NATIONAL_WORLDGEN_20261214.md). Keep the current divided-road and Lakeline checks first. Preserve the Alpha 1 and 2 acceptance requirements, existing gameplay owners, the five-city and six-city milestones, and post-1.0 lock. Examples, prices, population limits and timing budgets below are starting points for measurement.

## 3.1.1 — Make adding a city routine

A supported city, village or wilderness island should require one local folder and a versioned manifest. Provide a guided import command or screen, a sample manifest and a short operator guide. The owner supplies the map, display name and desired role, previews the proposed location and connections, resolves only ambiguous items and confirms installation. Derive technical fields automatically where safe. No per-city Java edits, recompilation, global renumbering or full reimport. Never assume a fixed roster, capital name or city order.

- Keep a permanent namespaced ID independent of display name, coordinates and list order. Use stable city, district and service identities in new worlds. Retain any country and province references in existing saves for compatibility. Preserve legacy numeric IDs and provider bindings. Detect capacity limits before writing. Extend capped registries compatibly before crossing their supported limits.
- Record schema and pack versions, source and converted hashes, game version, dependencies, credits and use rights, bounds including underground structures, sea level, offsets, protected areas, spawn, road and bridge endpoints, Waystones and service anchors. Support local overrides for missed entrances, plots, lane directions and building types. Keep third-party archives and derivatives private unless authorized for distribution.
- Scan offline. Preview an overhead placement map, suggested free ocean slots and future expansion space, coast blending, build limits, access routes, disk cost and affected chunks. Check existing player builds, claims, routes, terrain changes and planned infrastructure. Refuse overlaps, unsafe content, incompatible versions and duplicate identities. Never assume explored water is empty. Preserve current road directions and emergency access.
- Install while the save is closed using a verified backup and staged copy. Limit writes to the approved footprint, shore and connector corridors plus required registry records. Validate before activation. Recover from interruption and roll back failed installs. Repeat imports of the same version must be harmless. Handle upgrades separately with a preview of differences. Never overwrite renovations or silently remove a city when its source folder is missing.
- Connect the new region through the existing road graph, pedestrian routes, Waystones and discovery rules. Register applicable map labels, properties, economy, NPC schedules, Gate zones, guilds, public information and Director events through existing systems. Permit scenery-only islands without invented businesses. Only count a city as playable after actual service, travel and persistence tests. Load a compact index on startup and keep distant chunks unloaded.

**Acceptance exercise.** On a disposable copy of the private four-city save, use Weston City for the fifth-site trial once eligible. Repeat the workflow for Future City after the five-city network passes 3.1. See the [Main city roster](ALPHA3_NATIONAL_WORLDGEN_20261214.md#main-city-roster) for versions, adaptation and route tests. Compare existing city IDs, buildings, renovations, player inventory and progression, ownership, balances, NPC histories, schedules, roads and discovered destinations before and after. Drive or walk the connecting route, discover a Waystone and return, use a service, leave, unload and restart. Verify unchanged regions outside approved edits. Test duplicate import, conflicting placement, interrupted write, backup restoration and an upgrade preserving player edits. Demonstrate reuse with a second small fixture without code changes. Record hands-on steps, preprocessing time, world size, startup, tick and frame times and memory. This test grants no permission to change the owner's live save.

## Street infrastructure and driving

**Approved plan for Alpha 3.1.1.** Correct the divided roads first. Then test one district on a disposable copy before extending upgrades to Mattupolis, Midtown Manhattan, Lakeline and Greenfield. Keep walking and Waystones available. Use the same driving conventions across the archipelago while preserving local architecture and landmarks. All mod choices below remain candidates until tested together.

### Select reusable components

For Minecraft Java 1.21.1 NeoForge, check existing dependencies first. Record exact builds, dependencies, hashes, configuration, client and server requirements, zero-cost availability, credits and permissions for private testing and distribution separately. Test each addition alone and then in the combined pack. Pick one provider per overlapping function. Preserve blocks required by existing saves. Keep a vanilla or bundled static fallback for optional presentation features.

| Candidate | Trial and decision |
|---|---|
| [TrafficCraft](https://modrinth.com/mod/trafficcraft/versions) | Test working signal cycles, custom signs, stop, speed, one-way and construction signs. Compare stable and beta features where necessary. Check DragonLib requirements for the chosen version. |
| [Roads](https://www.curseforge.com/minecraft/mc-mods/roads) | Compare layered surfaces with TrafficCraft on curves, ramps, parking, bridge transitions and high-speed driving. Select by collision, handling, appearance and cost. |
| [CityWorks](https://modrinth.com/mod/cityworks) | Try adjustable streetlights, grouped lighting, overhead destination signs and street furniture. Verify the NeoForge minimum. Benchmark optional live camera monitors separately in Association, municipal, police and highway offices. |
| [WATERFrAMES](https://modrinth.com/mod/waterframes/versions) | Test still images, rotation, emergency overrides and limited downtown video. Verify offline operation and local media support. Default to bundled textures if unavailable. Restrict external media to approved sources. |
| [JINZAI Street Props](https://www.curseforge.com/minecraft/search?class=mc-mods&search=JINZAI%20Street%20props) and the [City Decorations Pack](ALPHA3_NATIONAL_WORLDGEN_20261214.md) | Inspect the 126-schematic pack first among supplemental assets. Compare scale, style, clearance and rendering cost with CityWorks and JINZAI. Keep useful pieces without duplicate clutter. |
| Automobility, JourneyMap and Waystones | Verify the existing vehicle configuration, route labels, destination discovery and fast travel together. Provide a usable car in the free-roam test profile. |

### Kuruma conversion pilot

**Alpha 3.1.1 • Codex implementation task • 2026-12-15.** After the Lakeline divided-road correction, evaluate Kuruma as the driving engine for two HYPER Motors cars on NeoForge 1.21.1. Keep Automobility as the comparison and fallback. Installing two engines side by side does not transfer physics.

1. Codex owns sourcing and verification. Check existing project inputs, [HYPER Motors 1.0.2](https://www.curseforge.com/minecraft/mc-mods/hyper-motors/files/10051045), [Kuruma](https://modrinth.com/mod/kuruma) and its [car pack guide](https://kuruma.jdm-mc.com/guide-car.html). Record exact versions, checksums and permitted uses. Distinguish modpack inclusion, adaptation and redistribution. Keep third-party assets out of the public repository. If source art or permission is missing, document the gap and continue independent tests with original fixtures.
2. Target Dasko (everyday) and Raijo (sport) first. For creator-provided or user-supplied assets cleared for adaptation, implement a repeatable local conversion to Kuruma packs. Align scale, axes, wheel centres, body, seating and collision bounds. Verify paints, lights, doors and individual handling. Report any unsupported features explicitly.
3. Test both cars on the same disposable district route as Automobility. Check spawning, camera and key conflicts, steering, braking, slopes, bridge clearance, parking, passenger synchronization, save/rejoin and frame and tick costs. Preserve walking and Waystones. Record the exact builds and native results.
4. Keep both conversions open until the actual cars pass. Sample bodies and archive checks alone do not qualify. Report a recommendation before expanding to the remaining 28 cars or changing the active vehicle provider.

### Upgrade imported streets once

1. Extend the guided city import with a versioned infrastructure profile. Define driving side, signal style, marking colors, surface, streetlight design and spacing, bridge and highway sign standards, parking rules, district decoration and billboard density, emergency signs and protected areas. New cities inherit shared defaults with data overrides.
2. Survey offline using the existing street and service registries. Pair divided carriageways, determine lane directions and junctions, identify sidewalks, crossings, driveways, parking, service access and building entrances. Flag uncertain geometry for inspection. Skip unresolved placements.
3. Preview a deterministic change map with affected chunks and conflicts. Preserve original maps, player edits, landmarks, doors, sightlines and accessible paths. Apply to a backed-up copy with rollback. Repeat the import and verify no duplicate signs, lights or parking spaces. Save prepared data and rebuild only changed areas.
4. Place markings, lights, signs, parking and props from the approved layout. Validate drivable and walking routes before opening the district. Generate exit numbers, distances and directions from real connections. Keep road signs, JourneyMap labels and Waystone destinations consistent.

### Street details by location

Use these as a placement catalog. Match the district and available space. Keep intersections and entrances clear.

| Location | Details |
|---|---|
| Intersections | Stop lines, arrows, turn lanes, crosswalks, curb ramps, working vehicle signals, pedestrian walk signals and countdowns, street names, speed limits and one-way signs. Coordinate neighboring lights where supported. |
| Residential streets | Driveways, parked cars, resident restrictions, mailboxes, recycling and garbage bins, hydrants, school zones, speed bumps, trees, utility boxes and storm drains. |
| Downtown | Taxi stands, bus shelters, benches, bike racks, vending machines, newspaper stands, outdoor seating, playgrounds, chess tables, scaffolding, meters, accessible bays, loading zones and signed parking garage entrances. |
| Highways and bridges | Reusable bridge spans and smooth approaches, merges, exits, overhead signs, shoulders, guardrails, reflective markings, lighting, expansion joints, distance markers, service stations, maintenance access, breakdown areas and electronic traffic boards. |
| Industrial areas | Loading docks, containers, truck bays, warehouses, fences, forklift areas, freight terminals, staff parking and dungeon material processing sites. |
| Hunter facilities | Hunter and guild parking, Association directions, guild branding, mana monitoring sites, Gate warnings, temporary barriers, containment perimeters, evacuation routes, shelters and material collection truck bays. |

### Advertisements, alerts and traffic behavior

- Use static art for small ads, shelters and highway boards. Rotate mall displays occasionally. Reserve animation for major downtown screens and cap simultaneous video. Cache assets, simplify distant displays and activate live feeds only while viewed.
- Include original ads for clothing, restaurants, cars, apartments, insurance, malls, hotels, equipment, potions and auctions. Mix in guild recruitment, academy enrollment, tournaments, Hunter endorsements, rankings, material auctions and Association notices.
- Connect selected boards to district events in 3.1.3. A nearby Gate or closure should override ads with the affected district, rank when known, evacuation guidance, detours and Hunter reporting location. Restore the schedule after clearance. Test overlapping alerts, restart, unavailable media and unaffected districts.
- Use a shared controller per junction. Keep signal and pedestrian timing playable independently of accelerated calendar time. Check conflicting movements, safe crossing time, chunk reloads and synchronization. Store parking as lightweight space records with access, occupancy and reservations.
- Integrate nearby NPCs with legal routes, crossings, signals, parking, closures and rerouting as those systems become available. Demonstrate local rush-hour congestion from individual schedules in 3.1.4. Plan emergency vehicle priority, physical deliveries and expanded live monitoring for the later transport work. Keep full traffic simulation outside the Alpha 3 release requirements. Represent distant travel statistically without keeping cities loaded.

### Driving trial and rollout

- [ ] Pass the Lakeline paired-carriageway regression first. Capture an unmodified district baseline with fixed settings, route and time of day. Use a copy containing an intersection, parking and a bridge approach or a connected test segment.
- [ ] Drive an Automobility car both ways, turn, cross the bridge, park, exit and rejoin traffic. Check bumps, clipping, clearance, lane arrows, sightlines, crosswalks and pedestrian access. Verify correct signals and legible signs by day and at night.
- [ ] Test an ad, emergency override and restoration with a controlled event. Verify the live event integration in 3.1.3. Check persistence after leaving the area and a full restart.
- [ ] Compare preparation and startup time, FPS, frame times, memory, server tick time and chunk loading against baseline. Record builds, coordinates, screenshots, failures and provider decisions. Disable or simplify expensive features and retest. Confirm no full street rescan at launch.
- [ ] After automated checks, leave the local interactive free-roam client open at the test district with a usable car, controls, parking location and suggested route. Keep the original save intact. Report manual driving impressions separately from automated evidence.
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
- Calendar time drives shifts, travel estimates, rent, wages, auction deadlines, restocks, construction, social events and outbreak deadlines. Measure real commutes and calibrate work, rewards, repairs and event frequency. At 8× a 30-day month takes 90 real hours without skips. Avoid months of mandatory idle waiting. The Director considers accomplishments and world conditions alongside elapsed time.
- Preserve normal gameplay timing for combat, ability costs and cooldowns, stamina, mana regeneration, animations, reaction windows, AI combat, vehicle physics and movement. Ordinary Gates share the calendar. Special time dilation is deferred. Changing day length must never rebalance combat or reset a deadline.
- At safe beds offer 1/2/4/6/8 hours, sunrise, selected time or legitimate recovery. Allow safe waiting for 15/30 minutes, an hour, an opening, raid or appointment. Preview consequences. Restrict skipping during combat and active encounters. Stop at critical danger, with optional reminders for guild requests and appointments. Never bypass trials or give free rewards.
- Advance scheduled events in chronological order with bounded processing and durable transaction IDs. Avoid replaying every skipped tick. Test midnight, shift changes, weekends, interrupted sleep, reload during catch-up, speed changes and simultaneous deadlines. Compare normal versus skipped outcomes for the same scheduled obligations. No double wages, expired-contract revival, duplicated rewards or missed emergencies.

## 3.1.2 — Building access and interiors

Survey imported buildings offline. Detect addresses, footprints, floors, doors, stairs, elevators, sidewalks, garages, rooms, existing furnishings and likely use. Store confidence and review ambiguous cases with editable overrides. Confirm paths from street to service desk or dwelling before advertising availability.

Use five interior tiers from preserved exterior only, accessible lobby, modular functional floors, fully furnished building, through unique landmark. Retain authored furniture. Use compatible modular bedroom, kitchen, bathroom, living room, office, meeting, medical, shop, restaurant, gym, reception and guild layouts with budget through luxury variants. Prepare high-traffic interiors offline. Prepare other eligible rooms before entry under bounded workloads. Persist the layout once, protect player edits, and prevent visible rebuilding or duplicate inventory on revisit. Never sell an inaccessible shell.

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

- Persist chronotype, sleep need, schedule consistency, recovery, naps, preparation time, leisure interests and weighted personality traits. Initial mix for testing is 8% very early, 22% early, 35% regular, 20% late, 10% night owl and 5% irregular. Vary start times individually and by day. Support overnight sleep, late raid recovery, missed shifts, replacements and spontaneous plans.
- Track NPC fatigue independently of combat stamina. Use 0–100 as a tuning scale with increasing rest preference, declining willingness to take optional work, and safe recovery at exhaustion. Account for exertion, injury, commuting, rest and sleep. No mandatory player fatigue. Later supernatural exceptions depend on earned abilities.
- Use a seven-day calendar, individual workweeks, weekends, days off, flexible independent Hunters, on-call and overnight shifts. Account for measured travel, shift handoffs and coverage. Hospitals and emergency Association functions need continuous coverage or an explicit degraded-service state. Vary business hours, district rush periods, nightlife, weather responses and evacuation behavior.
- Choose among feasible activities using obligations, health, funds, equipment, risk, ambition, relationships, appointments and travel cost. Respect current commitments to avoid constant replanning. Permit interruptions, overtime, shopping, training, social visits and rest. Test a full simulated week across shifts and cities, including a raid ending at 02:30. Check staggered departures, viable commutes and absence of synchronized citywide wake-ups.

### B. Property, services and guilds

Allow eligible residences, offices and commercial premises to be bought or rented subject to lawful ownership, availability, zoning, funds and actual access. Support leases, resale, multiple properties, home destinations, authorized renovation, invitations, storage, parking and a phone real-estate browser. Calibrate prices against earned income and real play time. Reuse the existing wallet, property and transaction records. Verify denial, interrupted purchase, restart, tenant access and resale.

Players and NPC guilds may establish headquarters in suitable controlled properties, from a small office to a tower or complex. Register rooms for reception, recruitment, training, raid planning, storage, medical care, administration, garages and leadership. Tie capacity to usable facilities. Preserve Guild Empire, deputy delegation, branch expansion, existing economy and staff requirements. Keep physical driving optional for ordinary careers and distant trips. Maintain journey identity and arrival time through unload and return.

### C. Gates, emergencies and rebuilding

Permit suitable outdoor, urban, industrial, interior, rooftop, underground, highway, wilderness and offshore Gate sites. Check footprint, access, hazard, population, alternate routes and active Gate density. Default Balanced protects player interiors from direct placement while nearby emergencies remain possible. Offer Protected, Immersive and Unrestricted options within technical safety limits.

Use detection, Association assessment, cordons, contracts, raids, evacuation, emergency response, cleanup and reopening. Maintain real raid and reward ownership across distant resolution. Track compressed original blueprint references, renovations, occupants, damage, closures, repairs and insurance where available. Restore authorized edits and protect containers. Prioritize access, hospitals, infrastructure, housing and services. Test basic repairs in Alpha 3 and retain large-scale disaster recovery for Alpha 4.

#### Simple construction in Alpha 3

Keep Hunter progression, Gates and guilds playable without managing a building project. Retain functional imported buildings, accessible interiors, property sales and rentals, ordinary NPC schedules and existing roads. Use the same lightweight rules across the five Alpha 3.1 cities and Future City in 3.2.

- **Sites.** Use reviewed vacant plots and existing building templates. An empty roadside in Manhattan may be an unfinished district, park, reserved route or space above a subway. Leave it untouched unless approved for development. Check fit, entrances, underground clearance, ownership, player changes and infrastructure before starting and again before placement.
- **Orders.** When local demand warrants a building, the city can select an affordable, district-appropriate template. Players can also commission a complete catalogue building, such as a mansion, on a suitable plot they control. Show a fixed price and completion time. Use existing funds, property and transaction records. Leave unused plots vacant when there is no demand.
- **Progress.** Use a scheduled start, a temporary fenced site with a sign and decorative equipment, then the completed template. Advance by the shared clock while unloaded. Apply changes safely when the area loads, preserving the project ID across restarts. If the lot becomes unsafe, pause placement and allow cancellation with settlement of any outstanding payment. Never overwrite player work or charge twice.
- **Recovery.** After Gate damage, restore approved building states and reopen affected services using the existing repair flow. Preserve renovations, contents and ownership. Keep large-scale disaster recovery in Alpha 4. Construction crews, equipment operation and supply chains are outside the pre-1.0 construction requirements.

**Acceptance.** On a disposable district copy, let demand fill one approved lot and commission one catalogue home. Leave a protected roadside plot unchanged. Unload and restart mid-project, then check one payment per order, one accessible building per site and persistent ownership. Verify a conflicting player edit stops placement. Repair a damaged service and confirm it reopens with its records intact.

### D. Distant cities and public information

Continue employment, migration, finite trade, guild and Hunter decisions, Gate outcomes, recovery, property and regional history through existing simulation owners. Preserve consequences on return. Expose appropriate estimated city statistics, public rankings, news, notices and event history via phone and available public displays. Respect discovery and private information. Preserve intelligent raids, Ascension, Covenants, Apostles, human conflict and all remaining master-roadmap requirements.

## Everyday life and the seven-day playtest

Approved 2026-12-15. Codex owns implementation and verification. These are Alpha 3 requirements. Keep the Lakeline divided-road correction first, followed by the existing district and vehicle trials. Reuse current services, the shared calendar, persistent identities and one transaction history. Track each milestone separately from the original free-roam and Survival checks.

### 3.1.1 — Vehicles, streets and performance

- Complete the two-car Kuruma evaluation above. Keep vehicle ownership independent of the driving mod. Track a stable vehicle ID, registration, licence plate, owner, keys, parking location, condition and cargo across unloads, restarts and provider changes.
- Define performance presets for population, visible traffic, vehicle simulation distance, active interiors and ambience. Measure frame times, server tick latency, heap and save growth on the same route with each preset. Reduce active detail without removing residents, property or scheduled events.
- Maintain an asset register for city maps, vehicle packs, textures and dependencies. Record versions, hashes, licences, compatibility results, known conflicts and fallback choices. Test a city upgrade on a backup with player edits and rollback. Preserve homes, roads, destinations, NPCs and balances across upgrades.

### 3.1.2 — Housing, shops and transport facilities

- Provide temporary accommodation for new arrivals, hotels and short-term rentals with check-in, checkout and secure belongings. Verify an affordable route to shelter and Association work before the player can afford a lease.
- Give new and used vehicles physical dealerships, showrooms, ownership transfer, rental and return. Connect insurance, accident damage, repairs, fuel stations, electric charging, customization shops, private and public garages, reserved bays and parking to the same vehicle record.
- Test buying, parking and retrieving a vehicle after a restart. Recover a stranded vehicle through the phone or a staffed service. Preserve cargo, prevent duplicate recovery and show the destination and charge before confirmation. Keep walking and Waystones viable for progression.

### 3.1.3 — Household finances and social life

- Make recurring personal expenses configurable. Show rent, electricity, water, due dates and total recurring costs before signing. Support reminders, optional automatic payments, a grace period, arrears and eviction with a documented way to recover belongings. Test insufficient funds, cancelled leases, skipped deadlines and a restart during payment. Never charge twice or silently erase possessions.
- Support mortgages and bank loans with visible terms, repayment schedules and balances. Let owners manage multiple properties and collect rental income from actual tenants. Prevent double leasing, phantom income and payments after ownership changes. Balance against earned credits and real play time.
- Persist NPC friendships, neighbour relationships and contact histories. Let witnessed deeds, reliable reports and public records influence recognition. Track local reputation in each city separately from worldwide fame. Test concealed identities, unknown Hunters and mistaken or unverified reports. Keep hidden abilities and private System information out of public reactions.
- Connect recognition to fans, interview requests, sponsorship offers, guild recruitment and invitations to exclusive events. Let civilians react to destructive battles, file complaints and trigger investigations based on evidence. Test both justified emergency action and avoidable damage.

### Smartphone services

Use the existing public phone and underlying service records. Every action should show the current outcome or a reason it is unavailable. Keep private System data separate.

| App | Player actions |
| --- | --- |
| Maps | Navigate to entrances with GPS, traffic, closures and detours |
| Banking | Review income and expenses, transfer credits and manage automatic payments |
| Real estate | Find, buy, rent and manage properties |
| Garage | Locate vehicles, check insurance and request recovery |
| Hunter Association | Check ranks, licences and contracts |
| Guild | Recruit, manage members and communicate |
| Marketplace | Trade equipment and materials and participate in auctions |
| News | Follow city and worldwide developments |
| Contacts | Call and message NPCs and review relationships |
| Emergency | Report Gates and request assistance |
| Transport | Book taxis and check public transport, fares and arrival times |
| Calendar | Review appointments, raids and payment deadlines |
| Reputation | Review public recognition and media coverage by region |

### Street life and disaster recovery

- Vary ambient sound by district and time, including distant traffic and emergency sirens. Tie apartment lights to occupancy, restaurant crowds to meal times and nightlife to opening hours. Include nightclubs, shoppers with bags, construction sites, performers, vendors, holiday events and seasonal decorations. Let weather change pedestrian routes and outdoor activity. Link Hunter advertising to public sponsorships.
- Use bounded crowds around incidents, respecting cordons and evacuation paths. Deliver evacuation alerts on phones, close affected roads and reroute traffic. Provide emergency shelters, temporary accommodation for displaced residents, hospital overflow handling and missing-person reports with resolution updates.
- Track insurance claims and compensation, temporary business relocation, reopening, memorials after major disasters and district property values after repeated Gate damage and recovery. Verify that phone listings, prices, access and resident destinations reflect the same state after a restart.

<a id="314--national-scaling-and-recovery"></a>

### 3.1.4 — Intercity simulation, economy and optimization

Qualify Mattupolis, Midtown Manhattan, Lakeline, Greenfield and Weston City together. Compare local jobs, wages, housing costs, goods and services. Verify a resident can relocate for a job and that trade affects real stock at both ends of the journey. Follow the same people and goods through travel, unload and restart.

- Demonstrate nearby NPC traffic with morning and evening rush hours driven by actual shifts. Check signals, crossings, parking, queues, detours and gridlock recovery. Keep distant journeys statistical. Reserve full physical traffic across the entire world for later work.
- Reconcile abandoned vehicles through recorded storage or impound with owner notification and retrieval. Never treat an unloaded vehicle or an offline owner as abandonment. Activate interiors only as needed and preserve offscreen schedules and outcomes.
- Run multi-week simulation tests across presets. Track disk growth, duplicate entities, parked vehicles, stalled jobs, housing availability, essential stock, wages, debt and transaction counts. Test recovery from an economic deadlock through accessible work, shelter and essential supplies. Preserve legitimate losses and prevent free-money loops.
- Use server-controlled multiplayer time. A single player must not advance other players through commitments or danger. Test a declined skip, agreed skip, disconnect, active raid, simultaneous rent and wage deadlines, and restart during catch-up. Compare with normal elapsed time.

<a id="32--international-travel-and-the-world-capital"></a>

### 3.2 — Metropolitan Expansion

Add Future City as the sole world capital after 3.1 acceptance. Apply the [Metropolitan Expansion requirements](ALPHA3_NATIONAL_WORLDGEN_20261214.md#alpha-32--metropolitan-expansion) to all six cities. Record a result for each city and each return journey.

1. Reach each city from the connected road network, use a local Association branch and a working service, inspect housing and complete a transaction. Verify walking and discovered Waystones support travel without owning a car. Repeat representative journeys by car and check parking and retrieval.
2. Compare real prices and opportunities. Follow a local deed into city rankings and credible worldwide coverage. Check an unknown Hunter remains unknown elsewhere without a report. Verify branch records, guild rivalry, NPC moves and changes in unloaded cities.
3. Visit Future City early, take transit to a tower and return safely. Check eligibility separately for premium property, elite events and auction purchases. Confirm local and central Association records agree after reopening the save.
4. Return home after travel, unload and restart. Verify tenancy, belongings, vehicles, balances, contacts, fame, deadlines and guild accounts. Test simultaneous Gate alerts and recovery separately from ordinary play.
5. Repeat the seven-day Survival route on the integrated six-city world. Keep the original district run, the six-city travel checks and staged recovery evidence separate. The week does not require visiting all six cities.

### Seven-day Survival playtest

Start in the Mattupolis pilot district with one new Survival character, limited recorded funds, no property and no car. Use ordinary controls, legitimate income and the approved calendar. No administrative grants, command travel or free-roam inventory. Record opening and closing balances, receipts, in-game time and active play time. The sequence below is a test route. Players may choose another order.

| Day | Evidence to capture |
| --- | --- |
| 1 | Find temporary lodging, locate the Association and accept attainable work on foot |
| 2 | Clear a suitable Gate, return, sell materials and cover recovery or repair costs |
| 3 | Compare listings, rent an affordable apartment, store belongings and meet a neighbour |
| 4 | Complete more work, build a relationship and check income, expenses and public recognition |
| 5 | Buy an affordable used car with earned funds, register it and park near home |
| 6 | Commute through traffic, use a shop, pay a due expense and follow a local alert or detour |
| 7 | Return home, restart the client and verify tenancy, belongings, car, contacts, earnings and deadlines |

Use a short lease or expense genuinely due that week. Test longer billing cycles, missed rent, eviction, disaster displacement and stranded recovery in separate branches of the save. If honest earnings cannot cover the route, report the shortfall and review affordability. Do not force events into the main run or count a staged scenario as natural play. Retain the existing home purchase, guild founding, death and restart checks below.

## Playable district acceptance

Begin with one Mattupolis neighborhood. Pilot targets are three apartment buildings, 20 purchasable units, ten houses, eight shops, three restaurants, a hospital, an Association, three guilds, two eligible player headquarters, functional parking, local Waystones and suitable Gate locations. Start with 65 nearby actors and 300–500 individually simulated residents if performance permits. Tune density after measurement.

Demonstrate the same Survival character leaving home, traveling to the Association, taking and clearing a legitimate Gate, selling materials, repairing equipment, buying property, founding a guild, recruiting and returning home. Verify death, recovery, full restart, distant-city changes, interrupted transactions and preserved renovations. Record performance and provide an isolated interactive free-roam copy for owner review with working cars and actual control references. Preserve the clean baseline. Keep manual exploration separate from earned Survival evidence.
