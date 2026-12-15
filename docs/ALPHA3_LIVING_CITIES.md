# Alpha 3 — Living cities, world time and adding cities

Owner-approved design for the Metropolitan Archipelago. Implementation and acceptance remain open. Follow the [master roadmap](MASTER_RELEASE_ROADMAP_20261212.md) and [national handoff](ALPHA3_NATIONAL_WORLDGEN_20261214.md). Keep the current divided-road and Lakeline checks first. Preserve the Alpha 1 and 2 acceptance requirements, existing gameplay owners, national and international milestones, and post-1.0 lock. Examples, prices, population limits and timing budgets below are starting points for measurement.

## 3.1.1 — Make adding a city routine

A supported city, village or wilderness island should require one local folder and a versioned manifest. Provide a guided import command or screen, a sample manifest and a short operator guide. The owner supplies the map, display name and desired role, previews the proposed location and connections, resolves only ambiguous items and confirms installation. Derive technical fields automatically where safe. No per-city Java edits, recompilation, global renumbering or full reimport. Never assume a fixed roster, capital name or city order.

- Keep a permanent namespaced ID independent of display name, coordinates and list order. Map to the existing country, province, city, district and service identities. Preserve legacy numeric IDs and provider bindings. Detect capacity limits before writing. Extend capped registries compatibly before crossing their supported limits.
- Record schema and pack versions, source and converted hashes, game version, dependencies, credits and use rights, bounds including underground structures, sea level, offsets, protected areas, spawn, road and bridge endpoints, Waystones and service anchors. Support local overrides for missed entrances, plots, lane directions and building types. Keep third-party archives and derivatives private unless authorized for distribution.
- Scan offline. Preview an overhead placement map, suggested free ocean slots and future expansion space, coast blending, build limits, access routes, disk cost and affected chunks. Check existing player builds, claims, routes, terrain changes and planned infrastructure. Refuse overlaps, unsafe content, incompatible versions and duplicate identities. Never assume explored water is empty. Preserve current road directions and emergency access.
- Install while the save is closed using a verified backup and staged copy. Limit writes to the approved footprint, shore and connector corridors plus required registry records. Validate before activation. Recover from interruption and roll back failed installs. Repeat imports of the same version must be harmless. Handle upgrades separately with a preview of differences. Never overwrite renovations or silently remove a city when its source folder is missing.
- Connect the new region through the existing road graph, pedestrian routes, Waystones and discovery rules. Register applicable map labels, properties, economy, NPC schedules, Gate zones, guilds, public information and Director events through existing systems. Permit scenery-only islands without invented businesses. Only count a city as playable after actual service, travel and persistence tests. Load a compact index on startup and keep distant chunks unloaded.

**Acceptance exercise.** On a disposable copy of the private four-city save, add a fifth eligible site through this workflow. Compare existing city IDs, buildings, renovations, player inventory and progression, ownership, balances, NPC histories, schedules, roads and discovered destinations before and after. Drive or walk the connecting route, discover a Waystone and return, use a service, leave, unload and restart. Verify unchanged regions outside approved edits. Test duplicate import, conflicting placement, interrupted write, backup restoration and an upgrade preserving player edits. Demonstrate reuse with a second small fixture without code changes. Record hands-on steps, preprocessing time, world size, startup, tick and frame times and memory. This test grants no permission to change the owner's live save.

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

### D. Distant cities and public information

Continue employment, migration, finite trade, guild and Hunter decisions, Gate outcomes, recovery, property and regional history through existing simulation owners. Preserve consequences on return. Expose appropriate estimated city statistics, public rankings, news, notices and event history via phone and available public displays. Respect discovery and private information. Preserve intelligent raids, Ascension, Covenants, Apostles, human conflict and all remaining master-roadmap requirements.

## Playable district acceptance

Begin with one Mattupolis neighborhood. Pilot targets are three apartment buildings, 20 purchasable units, ten houses, eight shops, three restaurants, a hospital, an Association, three guilds, two eligible player headquarters, functional parking, local Waystones and suitable Gate locations. Start with 65 nearby actors and 300–500 individually simulated residents if performance permits. Tune density after measurement.

Demonstrate the same Survival character leaving home, traveling to the Association, taking and clearing a legitimate Gate, selling materials, repairing equipment, buying property, founding a guild, recruiting and returning home. Verify death, recovery, full restart, distant-city changes, interrupted transactions and preserved renovations. Record performance and provide an isolated interactive free-roam copy for owner review with working cars and actual control references. Preserve the clean baseline. Keep manual exploration separate from earned Survival evidence.
