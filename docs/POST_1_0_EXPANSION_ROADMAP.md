# Hunters & Gates — Post-1.0 expansion roadmap

Initial planning draft — December 13, 2026.

**STATUS: LOCKED — reference-only backlog; do not execute.**

## 0. Mandatory expansion lock — owner instruction

The project owner explicitly requires Codex to finish the main roadmap before using this expansion roadmap for development.

- The [master release roadmap](MASTER_RELEASE_ROADMAP_20261212.md) is the sole release-scope authority through Alpha 1, Alpha 2 (including Alpha 2.1), Alpha 3, Alpha 4, Beta and 1.0. Its Judgment-first scope, native compatibility and acceptance gates remain binding.
- Until the entire applicable main roadmap is completed, integrated, verified and explicitly accepted by the owner as ready for 1.0, and the owner separately authorizes expansion development, this file is an inactive ideas archive. Both conditions are required. A passing component, earlier alpha, draft release, green CI alone, elapsed date, available worker or spare compute does not unlock it.
- Codex, its integration lead, all parallel workers, subagents, local sessions and CI workflows must NOT treat this document as an active instruction set. Do not use it to plan executable tasks, allocate workers, create implementation branches/issues, design expansion APIs, acquire assets/dependencies, generate code, run expansion tests, merge deferred systems, activate optional expansion profiles, or add pre-1.0 acceptance gates.
- Parallel preparation of already-approved Alpha 3/4 work may continue under the master roadmap; no parallel post-1.0 worker lane is authorized. Existing deferred code stays preserved, not deleted or reactivated. Main-roadmap safety, compatibility and required functionality work must continue on its own merits.
- Do not alter current 1.0 requirements to make an expansion easier. If a concept overlaps a main-roadmap feature, implement only its independently approved main-roadmap scope now. Discussions or documentation review at the owner's explicit request do not unlock development.
- After both unlock conditions are met, choose ONE expansion with the owner, audit the accepted baseline, confirm scope and dependencies, write its actual implementation/acceptance plan and work only within that approval. Subsequent expansion approvals remain separate. Never interpret this planning document as approval to merge, publish, activate or convert user worlds.

The ideas and order below are proposals for the owner's future review, not committed features, verified progress, delivery dates or acceptance requirements. Names and illustrative version labels may change.

## 1. Expansion principles

Prioritize new ways to play over raw numerical escalation. Add exploration, intelligent rivals, social choices, artifacts, environmental diversity and deeper interactions between the existing abilities. Preserve uncapped player development with finite engine/resource/workload limits. Do not force a new supernatural identity, universal player-level scaling, infinite mana or automatic victory by title.

Use an original evolving universe on real Earth geography and names. Original generated Hunters, civilians, political leaders, guilds, supernatural holders and events have independent identities, not assigned canonical character roles or a predetermined manhwa plot. An independently generated coincidental ordinary name match is acceptable. Preserve stable internal compatibility IDs and saved identities. Reuse the existing Society founding, history and era-aware owners. Exact original-mode defaults and changes to canonical-name exclusions need review; this backlog does not authorize a pre-1.0 change.

Preserve Judgment's player-exclusive awakening, fully ranged independent paid attack identity, mastery, natural development and manual/automatic output control. Ordinary Hunters, Ascended Hunters, Apostles, other Monarchs, Rulers, Gods and monsters remain independent participants. Shadow retains native compatibility. No mandatory personal trial replay.

Reuse exact existing branches, verified native systems, legal free assets, stable IDs, resource owners, data-driven content and interfaces. Do not create a competing XP, combat, mana, raid, population, wallet, property, calendar or history owner. New content should be optional and versioned where feasible. Existing saves must not silently reroll their people, history, world settings or earned powers. Confirm supported backup/upgrade/rollback before distribution. Preserve failures and qualify actual gameplay and performance, not only generated screenshots or component fixtures.

## 2. Proposed release sequence

Version numbers are illustrative labels. Each expansion can be split into smaller independently useful releases. The order is a recommendation, not a launch commitment.

| Milestone | Expansion | Primary gameplay benefit | Proposed priority |
| --- | --- | --- | --- |
| 1.0.x | Stability and maintenance | Defect fixes, compatible upgrades and reliable existing gameplay | Stabilize accepted 1.0 first |
| 1.1 | Gates Unbound | Larger, more varied Gates, secrets, expeditions and combat depth | Very high |
| 1.2 | Age of Legends | Intelligent nemeses, legendary NPCs, companions, artifacts, tournaments and deeper existing Monarchs | Very high |
| 1.3 | Realms Beyond | Multi-session dimensional exploration, discoveries and personal realm | Very high |
| 1.4 | The Other Side | Intelligent monster civilizations, diplomacy, settlements and world-changing decisions | High |
| 1.5 | Beyond the Sovereigns | Divine politics, rare Outer Gods and conflicts beyond Earth | High, dependency-gated |
| 1.6 | Living Earth | Deeper cities, transportation, economies, guild business and relationships | Lower |
| 1.7 | Stories and Creation | Original optional stories, dungeon/content authoring and sharing | Later, optional |
| Unscheduled | Shared Worlds | Multiplayer and cooperative guild/raid gameplay | Separate major feasibility project |
| Much later / uncommitted | Power Creation and new power families | Optional authoring/API and new supernatural identities | Lowest; no near-term commitment |

## 3. Gates Unbound — larger adventures and combat depth

Keep quick Gates useful to ordinary Hunters and high-level short boss encounters. Extend the native dungeon provider rather than replace it. Inventory the actually installed SLR and Dungeon Expansion definitions, structure formats, encounter pools and compatible mobs first. Existing small custom gates and verified layouts are reusable; never infer the full catalogue from advertising or filename counts.

Separate physical size, estimated duration, threat rank, objectives, topology and stability. A large wilderness can contain weak monsters; a single arena can contain a God. Proposed duration and breadth examples (appropriately prepared actor/team, not timers or fixed minimums):

| Gate category | Approximate footprint | Exploration | Target duration |
| --- | --- | --- | --- |
| Small encounter | 20–60 blocks wide | 1–3 areas | 2–5 minutes |
| Standard dungeon | 60–150 blocks wide | 4–10 areas | 5–15 minutes |
| Large dungeon | 150–300 blocks wide | 10–25 areas | 15–30 minutes |
| Raid dungeon | 300–600 blocks wide | 20–50 areas | 30–60 minutes |
| Expedition | 600–2,000 blocks wide | Multiple zones | 1–3 hours |
| Dungeon world | Larger multi-region terrain | Persistent exploration | Multiple sessions; primarily Realms Beyond |

These are illustrative generation targets, not native provider guarantees. Prefer a small collection of genuinely varied, substantial locations over hundreds of repetitive rooms. Branching routes, hidden rooms/bosses, mini-bosses, resource deposits, rescue and defense objectives, original patrols, enemy commanders, extraction teams and optional camps. Support forests, ruins, fortresses, cities, caverns, islands and other appropriate environments.

Association reports reveal uncertain size, known monster population, threat, resources, intelligence and exploration through actual scouting. Respect solitary clears, guild-led autonomous operations and the existing legal/ownership rules. Maintain clear/exit/return custody and verified finite loot, resource and history receipts. Save partially cleared areas, surviving enemies, discovered routes and extracted resources; no reset farming or duplicate bosses. Activate only bounded loaded combat regions, use dormant persistent state/offscreen resolution, and verify generation, restart, performance and actual NPC participation.

### Universal Combat Interaction System (UCIS) — expansion-depth proposal

Extend the existing native combat and intelligence owners; no independent damage engine. This records the prior clash-design discussion. The binding master roadmap determines any currently required foundation; no clash-related implementation or additional prerequisite follows from this file before unlock.

Every compatible attack exposes funded source identity, real geometry, duration, actual output, penetration, integrity, energy properties, targetability, movement/channel restrictions and supported interactions. Resolve real simultaneous spatial intersections: beam contests, projectile interception, compatible melee clashes, barriers/constructs, shockwaves, elemental/gravity/spatial interference, domains, Authority resistance and later ultimate clashes. Outcomes may cancel, absorb, deflect, penetrate with residual output, sustain a contest, or disengage. Output, compatibility, timing, position, resistance and paid sustain matter rather than identity, raw level or button-mashing. Unsupported effects retain native behavior. Ordinary Hunters, monsters, Ascended Hunters, Apostles, Monarchs, Rulers and Gods use the same compatible rules.

Judgment's automatic planner should allocate authorized Gaster volleys adaptively: reinforce a contested beam only when useful; otherwise flank, attack another threat, intercept a compatible attack, or protect the mana reserve. Already committed beams keep their actual legal geometry; no free retarget, unpaid cast, extra lifetime or duplicate damage. Temporary Gasters remain normally non-targetable at the source, can have their attacks contested, and expire on the original paid cycle. Persistent Gasters may have attackable integrity, bounded repeated paid firing, safe reassessment between volleys and paid replacement. Preserve movement, bone pattern planning, gravity coordination, actual perception, evasion/Shortcut and existing controls. Optional clash preferences through the wheel: Adaptive, Dominance, Flanking, Defensive and Independent. No identity-based immunity to all counters.

An optional genuine continuous-exposure beam improvement may replace discrete hit snapshots with bounded paid exposure intervals after a separate design/balance review; the master-roadmap Gaster damage correction alone does not authorize a cadence change. Retain total funded output, native defenses and selected-output scaling. No unlimited energy while a beam is visibly drawn, no arbitrary extension from clashing, no recursive deflection or repeated hit exploitation.

Qualify geometry, cancellation, partial penetration, mixed groups, ordinary Hunter cooperation, NPC perception/disengagement, simultaneous interactions, native resource conservation, persistent source destruction, property protection, load/save/death/disconnect, rendering and bounded CPU/network work. Start with a few compatible attack pairs and extend based on evidence. Defer large environmental destruction and cinematic ultimate combinations until appropriate future slices.

## 4. Age of Legends — people, rivalries and existing powers

Build persistent rival/nemesis histories from real encounters, observed outcomes, retreat and survival, individual development and remembered tactics. Enemies can learn, change strategy, recruit allies, challenge the player, negotiate or become allies. No manufactured resurrection after a permanent death or secret stat boost to force relevance. Original legendary NPCs earn titles, public reputations, followers, distinct behavior and records through actual accomplishments. Ordinary Hunters can become exceptional without acquiring a Monarch identity.

Companions and mentors retain consent, personality, professions, loyalty, ambitions, autonomy, bounded potential, independent finances and personal progression. Allow optional relationships and party coordination without making every ally a summon or granting free equipment/XP. International championships, actual tournament brackets, duels and team competitions give meaningful optional challenges, with clear rules, rewards and safety.

Expand existing artifacts through earned discoveries, owner resonance, rare materials, history and meaningful mastery. Preserve inventory identity and real crafting, costs and transfer. Offer Judgment-compatible accessories and soul-related items without forcing weapons.

Complete deeper versions of the seven simplified Monarchs in independently qualified slices: existing distinct core identity, advanced movesets, manifestations, summons, optional personal journeys, and earned individual divine development. Recover previously deferred implementation and assets before writing replacements. Preserve native Shadow, exclusive Judgment, common mastery/Authority and shared controls. Do not introduce a large wave of entirely new power families here. Reintroduce historical Judgment trials only if explicitly chosen as optional challenges or supported progression profiles, never retroactively force them on the established default route.

Acceptance: persistent independently developed rival histories, fair rematches and genuine permanent death, player/nonplayer development, real companion consent and departure, verified tournament combat, artifact provenance and existing-power compatibility. Each newly enabled advanced Monarch kit receives its own positive/negative, native/rendered and save tests. Do not require all seven expansions to ship in one release.

## 5. Realms Beyond — exploration, mysteries and personal territory

Turn some exceptional Gates into persistent explorable dimensions rather than resetting dungeons. Include multiple biomes, regional threats, discoveries, ruins, original inhabitants, settlements and long expeditions with checkpoints and lawful return. Distinguish finite raid instances from persistent territories; preserve instance/world IDs, native entry and custody. No infinite duplicated extraction, forced map reset or universal hostile populations.

Mysteries can originate both within Gates and on Earth: missing expeditions, unusual mana phenomena, sealed ruins, forgotten artifacts, unexplained disappearances and unknown origins of supernatural systems. Use investigation, actual evidence, rumors, exploration and optional guild-deputy intelligence assignments. Avoid predetermined chosen-one plot, fabricated history and mandatory canonical events.

Develop optional personal realms such as Judgment's Sanctuary: throne room/palace, training, storage, trophies, portals, visitors, Apostles and realm improvements, all subject to earned unlocks, real item ownership and actual costs. If the master release already implements a limited sanctuary, extend it rather than duplicate it. Guild outposts and expeditions use existing authority, delegation, finite supply and realm-access rules.

Acceptance: persistent multi-session world, discovery and return, lawful outposts, real item and actor custody, backup/reopen/rollback, finite operations, stable dimensions, travel and representative loaded/offscreen performance. No forced expansion of the player's territory or advancement.

## 6. The Other Side — intelligent monster civilizations

Develop a small set of distinct monster societies from existing monster intelligence, society, territory and history foundations. Original rulers, settlements, factions, diplomacy, trading, cultural variation, conflicts and internal succession; independent economies and bounded populations. Monsters are not all automatically hostile, but their goals and risks remain real. Player choices can yield peace, trade, alliances, war, rescued populations, territory changes or estrangement. No guaranteed storyline or mandatory annexation.

Use existing Guild Empire, World Progression Director, raid, disaster and ownership policies for faction actions. Extend international diplomacy and territorial disputes where meaningful, not a second strategy-game engine. Preserve ordinary Hunters' role, independent NPC choices and native encounter compatibility.

Acceptance: actual mutually consistent diplomatic outcomes, finite resource transfer, legitimate conflict/withdrawal/peace, territory provenance, independent development and persistent faction history. Test both active and abstracted population modes, player abstention and existing Earth-world isolation.

## 7. Beyond the Sovereigns — divine conflicts and Outer Gods

Only after dimension, history, high-tier counterplay and performance foundations are qualified. Extend the small accepted core divine roster with rare original ancient beings, divine factions, territories, political obligations, artifacts and unusual supernatural encounters. Outer Gods and cosmic threats remain exceptional, principally in appropriate realms. Avoid a mandatory universal rank ladder or constant threats that make ordinary Earth gameplay obsolete.

Develop meaningful differences in Authority, knowledge, perception, resistances, coordination, environment and voluntary objectives instead of simply increasing HP or damage. Powerful Monarchs, Ascended Hunters, Apostles, Gods and other eligible actors must retain earned counterplay appropriate to matchups. Becoming a God opens optional experiences and duties, not automatic immunity or mandatory escalation. Preserve safe starting eras, regional readiness, warning and containment, independent NPC growth and freedom to ignore high-tier affairs.

Acceptance: fair paid high-tier combat including legitimate non-God counterplay where supported, actual discovery/entry/exit, meaningful diplomacy or conflict, persistence, bounded load and no premature forced invasions. Do not assume a huge divine roster, new universal power ceiling, or mandatory Outer God ascension.

## 8. Living Earth — deeper optional civilian and guild systems

Lower priority than combat, exploration and supernatural interactions. Audit deferred city, functional buildings, regional economy, utilities, transport, construction and reconstruction work. Expand only chosen, meaningful systems: more detailed interiors, global architecture, roads, physical rail/metro/bus/air/ferry, municipal utilities, finite industrial supply, freight, construction logistics, corporate guild subsidiaries, properties, careers, relationships and optional family/generational histories.

Keep Waystones, independent solo play and delegated guild operations convenient. No routine corporate micromanagement required for a Hunter. Use bounded abstraction for offscreen operations and actual physical custody for loaded actors. Preserve compatible old worlds, real economy and ownership, safe reconstruction, lawful assets and performance. Separate these into useful optional slices rather than a single mandatory civilization simulation.

### Civilian life and city simulation

**Moved here by the owner on 2026-12-15.** These optional systems are locked under section 0. They are outside Alpha, Beta and 1.0 acceptance. Keep existing implementations, test results and saved records for later review. No development or additional workers are authorized by this entry. The [Alpha 3 scope](ALPHA3_LIVING_CITIES.md#hunter-gameplay-in-alpha-3) remains playable without enabling any of these features.

| Area | Optional Living Earth features |
| --- | --- |
| Streets and driving | Rush hours derived from individual commutes, detailed traffic control, queues, gridlock management, transport bookings and timetables, parking fines, abandoned vehicle processing and impound administration |
| Vehicles and streetscapes | Fuel, EV charging, vehicle insurance and claims, detailed rental administration, large street decoration catalogues and advanced advertising with scheduled campaigns, rotating media and video |
| World building | Cities beyond the six selected for Alpha, extensive suburbs, wilderness development, deeper procedural city generation, autonomous urban expansion and complex municipal infrastructure |
| Housing and finance | Mortgages, bank loans, utility bills, automated household payments, landlord portfolios, tenant income collection, detailed real estate markets, property depreciation, disaster claims and compensation |
| Ordinary premises | Fully furnishing ordinary buildings throughout the world, elaborate retail operations, detailed hotel administration and hospital management |
| Civilian routines | Individual workweeks, employment contracts, shift swaps, chronotypes, naps, fatigue models, private appointments, physical commutes, job transfers and full household relocation workflows |
| Civilian economy and services | Household budgets and financial histories, personal shopping decisions, full per-resident economic simulation, staff rosters, continuous coverage calculations and detailed emergency workforce dispatch |
| Phone administration | Separate transport booking, appointment and bill calendars, insurance and property administration, civilian media management, household reminders and detailed personal finance screens |

These deferrals concern ordinary civilian simulation. Hunter development, guild finances and autonomous raids, Gate alerts, rescues, basic medical care, reputation, city markets, simple property transactions and vehicle recovery remain part of the main game. Any future expansion must preserve those paths and avoid duplicate payments, identities or ownership.

### Advanced construction

Deferred by owner decision on 2026-12-15. This optional construction simulation remains subject to the expansion lock in section 0. The main roadmap retains simple catalogue construction and disaster recovery.

- Simulated developers and competing contractors, land speculation, project finance, investment returns, pre-sales, insolvency, detailed zoning applications, permits and inspections.
- Architectural firms, custom mansion design, modular wings, room layouts, selectable amenities and finishes, plot combinations and interactive three-dimensional previews.
- Specialized construction workers with individual assignments and shifts. Model excavation, foundations, structural floors, scaffolding, exterior work, interiors and final inspection as visible stages.
- Animated and operable excavators, cranes, concrete equipment and other site machinery. Connect physical deliveries, stock shortages, labour, weather and interruptions to project progress. Keep offscreen costs bounded.
- Detailed redevelopment after disasters, including contractor bidding, material logistics and district rebuilding. Preserve ordinary Hunter access to housing and services without requiring management of a construction company.

## 9. Stories and Creation — optional campaigns and Gate creator

Optional original authored quests, regional mysteries, branching story arcs, voiced scenes where lawful, historical encounters and independent NPC outcomes. Dynamic mode remains default; Guided offers optional original arcs; Sandbox reduces scripted events. Preserve choices and generated identities; do not force the manhwa plot. Use actual recorded events and distinguish rumor, seeded backstory and witnessed achievements.

Potential in-game Gate creator and data packs: structure/layout import, rooms, spawn markers, encounter objectives, legal installed creatures and bosses, rank/size, environment, hazards, rewards and optional mechanics. Validate dependencies, licenses, schemas, geometry, caps, spawn safety, costs, permissions, reward balance and export/import. Custom content enters the natural Gate pool only after explicit activation and compatible validation. Do not use arbitrary creator-authored rewards as earned Survival progression. No unsupported code execution or silent world migration.

The ability to author whole new supernatural powers is a distinct, much later and uncommitted proposal. No power creator, new power-family catalogue or custom-power API expansion work is required for this release. Retain stable existing IDs and supported native extension interfaces on their own merits.

## 10. Unscheduled — Shared Worlds and future powers

Multiplayer is a separate compatibility and authority project, not a simple switch. Review actual native provider behavior, synchronized world history, multiple players, player-exclusive Judgment policy, authenticated combat/claims, progression ownership, independent guilds, cross-dimension sessions, optional content and anti-replay. Define supported scope, compatibility profiles, security and server load before committing to cooperative play. Do not disturb singleplayer or assume that all third-party mods support the desired behavior.

New supernatural power families, user-authored ability builders, Java extension APIs, additional creative content and playable species are possible long-term topics. They are not current commitments. Prioritize deeper existing powers and meaningful encounters over adding dozens of unrelated abilities.

## 11. Post-unlock release acceptance

For a separately authorized expansion only, identify accepted base version, dependency and save contracts, exact scope and exclusions, source checkpoint, reused branches/assets, worker boundaries, measured performance budgets and named tests. Validate actual gameplay, native ownership, paid resources, death/rejoin, original data and history, optional absent-profile behavior, source-bound evidence, supported upgrades and rollback, rendering/controls, and ordinary human play. Keep old failures and distinguish unimplemented, deferred, failed and accepted features. No automatic promotion or publication.

**Until the explicit lock in section 0 is lifted, all proposed expansions are inactive. Finish the main roadmap instead.**
