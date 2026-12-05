# Hunters & Gates — Infinite Evolution, Sovereigns and Living Time

**Status: accepted expansion design; isolated gameplay implementation in progress.**

**Branch:** `planning/infinite-evolution-living-time`

**Recorded:** 2026-12-03

**Source base:** `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` (`main` when this branch was created)

The user approved adding **everything discussed in this conversation** on its
own branch. This package records the complete scope, the selected 105-minute
world clock, intended defaults, integration contracts, and implementation gates.
Implementation and verification are tracked in the [current status](expansions/infinite-evolution/IMPLEMENTATION_STATUS.md).
This branch does not install the expansion or activate settings in existing worlds.

The expansion combines the discussion names **Supernatural Evolution**,
**Rise of the Sovereigns**, **Infinite Evolution**, **System Users**,
**Monster/Dimensional Evolution**, **Living Time**, and **Historical Simulation**.
They are workstreams of one expansion, not competing progression engines.

The earlier [Solo Leveling world-expansion plan](https://github.com/anjo7778/Hunters-and-Gates/blob/09acf6eef307b906e6fffeac67e7378f82dfd5c9/docs/SOLO_LEVELING_WORLD_EXPANSIONS.md)
remains related work. Its public-recognition development is separate. This
branch adds the entire new conversation's scope and explicitly changes the
earlier design restrictions described below.

## Read this package

| Document | What it decides |
| --- | --- |
| [NPC and monster progression](expansions/infinite-evolution/NPC_AND_MONSTER_PROGRESSION.md) | Earned uncapped growth, builds, talents, breakthroughs, rare NPC Systems, monster ecology and high-value migration |
| [Supernatural gameplay and factions](expansions/infinite-evolution/SUPERNATURAL_AND_FACTIONS.md) | Combat, encounters, dimensions, equipment, dungeon variants, lifestyle, presentation, evil people/guilds and rivalries |
| [Living Time and history](expansions/infinite-evolution/LIVING_TIME_AND_HISTORY.md) | Exact clock, clock ownership, schedules, offline modes, time skipping, campaign protection and historical progression |
| [Intended defaults](expansions/infinite-evolution/defaults.json) | Machine-readable future preset; **not a runtime config** |
| [Defaults schema](expansions/infinite-evolution/defaults.schema.json) | Types and constraints for that planning preset |
| [Implementation status](expansions/infinite-evolution/IMPLEMENTATION_STATUS.md) | Current evidence and the gates still required before gameplay claims |

## 1. Decisions accepted in this conversation

- NPCs can earn progression beyond X, including Omega/God qualification and
  later growth. There is no designed permanent NPC level cap. They can surpass
  the player through their own opportunities and accomplishments.
- Talent governs learning efficiency and specialization. The old permanent
  hidden potential ceiling is replaced in the new progression design; an
  ordinary Hunter can exceed expectations without being rerolled into a new
  person.
- Ordinary Hunters gain internal progression without receiving the private
  System interface, inventory, instant allocation or System-only rewards.
  **Rare actual NPC System users are a separate optional feature.**
- Monsters and dimensional threats can progress independently. Low-rank Gates
  and weaker populations remain part of the world. Personal player level does
  not automatically raise every monster, rival or world threat.
- Evil Hunters can deliberately kill, betray, steal, corrupt institutions and
  build dangerous guilds. Heroes and villains use the same earned progression
  principles. Evil is not a free growth multiplier.
- World history can change through actual autonomous events. The player's
  campaign and earned trials require participation; a skipped date is not a
  completed chapter, victory, awakening or Ascension.
- The selected clock is **60 minutes daylight, 35 minutes night, 5 minutes
  sunrise and 5 minutes sunset: 105 minutes per full day**. These are intended
  real durations at nominal 20 TPS; pauses and reduced TPS follow completed
  simulation time. Each duration remains independently configurable.
- **Offline progression defaults to disabled.** Unloaded regions may progress
  while the world is running. These are different behaviors.
- Manual sleep/wait/training/travel/seclusion skips are accepted features.
  Long skips need explicit simulation support, interruptible processing,
  finite resource accounting and protected campaign dependencies.
- Existing worlds must be able to adopt supported settings without a new world,
  through a versioned migration that preserves saved choices and earned state.

## 2. Explicit changes to older design policy

These changes govern this future expansion. The current implementation and
historical acceptance reports retain their actual earlier behavior.

| Earlier rule | Accepted expansion rule | Integration requirement |
| --- | --- | --- |
| Human NPC progression stops at X | No permanent designed level cap; earned higher classification and qualification are possible | Replace/migrate the bounded growth model and all consumers, not just a label in a menu |
| Potential is an absolute hidden rank ceiling | Talent influences efficiency, disciplines and opportunities | Preserve the old record as migration evidence; do not grant retrospective levels or reroll identities |
| Beyond-X/God progression is reserved to the player | Eligible NPCs can earn it too | Keep rank, level, mastery, Transcendence, Authority, qualification and Ascension separate |
| Only the player can ever possess a System | Ordinary NPCs stay ordinary; rare NPC System owners can be enabled separately | Isolate ownership, inventory, quests and rewards per eligible actor; preserve the player's private data |
| Complete NPC Authority defaults off in the earlier power contract | The future expansion preset permits earned Complete Authority for eligible NPC families | Keep family eligibility, saved world restrictions, actual trials and acquisition rules authoritative |
| Closed singleplayer worlds always freeze | They still freeze by default; explicit offline modes are an optional expansion | A new opt-in policy must not retroactively reward time spent with the option disabled |

Restricted/Balanced/Unrestricted mastery controls and per-family overrides
remain separate settings. Unlimited levels do not bypass them. Sans and any
other player-exclusive family remain player-exclusive under the saved policy.
The expansion does not turn all 74 families into true-Authority families.

The old potential percentages, million-level examples, illustrated rank ranges,
growth charts, threat examples and talent multipliers from the discussion are
**illustrations, not calibrated balance constants or new native identifiers**.
Their purpose is to establish possibilities. Their numeric mapping requires
native progression and performance measurements.

## 3. Complete feature inventory

Every row is accepted scope. A row's presence is not implementation evidence.
The detailed documents define costs, ownership, restrictions and acceptance.

| ID | Workstream | Included features |
| --- | --- | --- |
| IE-01 | Individual progression | Level, public rank, actual strength, learning talent, family mastery, experience, physical conditioning, mana capacity/control, technique and equipment proficiency, jobs, Transcendence, Authority and Ascension |
| IE-02 | Earned growth | Training, classes, sparring, actual raids, support contributions, challenging combat, exploration/discovery, bosses and trials; diminishing trivial-fight rewards |
| IE-03 | Individual development | Discipline talents, builds, mentors, personal routines, resources, ambitions, breakthroughs, signature techniques, information-based combat learning and valid counters |
| IE-04 | Persistent lives | Recovery, relationships, rivalries, careers, retirement, aging, earned longevity/immortality, public rankings, guild standings, wanted lists and historical legends |
| SU-01 | NPC System users | Optional rare System owners, separate progression services, private inventory, quests and eligible rewards; no automatic System for ordinary Hunters |
| ME-01 | Monster progression | Combat experience, survival, mana absorption, natural evolution, mastery, learned adaptation, champions, ancient beings and eligible divine/Authority growth |
| ME-02 | Living threats | Resource-supported ecosystems, monster societies/kingdoms, territorial conflicts, dimensional civilizations and causal Gate/era development |
| ME-03 | Difficulty policies | Static, Natural, Dynamic, a combined Natural/Dynamic preset, explicit Adaptive trials and Cataclysmic tuning; no default player-relative scaling |
| RS-01 | Evil individuals | Heroic/honourable/opportunistic/greedy/corrupt/ruthless/sadistic/power-obsessed/tyrannical/fanatical tendencies; changing motives and relationships |
| RS-02 | Criminal guilds | Syndicates, supremacists, assassins, forbidden researchers, cults and legitimate-looking criminal fronts; leadership changes and defections |
| RS-03 | Hunter conflict | Betrayals, deliberate killings, guild wars, assassination contracts, rogue incidents, artifact theft, prison breaks, attempted coups, international manhunts and divine conflicts |
| RS-04 | Consequences and rivals | Evidence, investigations, independent crime-threat classes, bounties, emergency coalitions, defeat/sparing/revenge histories, NPC-to-NPC rivalries, succession and reconstruction |
| SE-01 | Advanced combat | Power clashes/shockwaves, existence pressure, family-specific domains and costly limit breaking |
| SE-02 | Hunter techniques | Mana perception/concealment, killing intent, reinforcement, family-dependent flight, technique variations, combined attacks, counters, passive development and deceptive rank readings |
| LE-01 | Legendary encounters | Wandering calamities, secret bosses discovered through clues, higher-being contracts, trials and interventions |
| PD-01 | Personal dimensions | Territories, training environments, summon storage/recovery, armories/vaults, registered travel links and possible invasions, with family-specific access |
| EQ-01 | Exceptional artifacts | Sentient, cursed, evolving, Authority-bearing, sealed, soul-bound and unique world artifacts; original ownership through discovery, theft, transfer and auction |
| DG-01 | Dungeon rules | Time distortion, selective suppression, shifting labyrinths, false exits, infiltration, survival/escape objectives, conquerable dimensions and escalating towers |
| LS-01 | Hunter lifestyle | Luxury properties, staff, private training, collections/trophies, sponsorships, celebrity activities, guards, apprentices and NPC retirement careers |
| AV-01 | Presentation | Aura signatures, particles/eye effects, impact frames, optional camera shake, dynamic sound/cinematic effects and supernatural sky/lighting/weather changes |
| BG-01 | Beyond-God play | Continued earned Authority development, new power applications, family evolution and higher-dimensional challenges without a new final designed cap |
| LT-01 | Living Time | Independently configurable day/night/dawn/dusk, presets, an in-game clock, calendar, daily schedules, seasons/events, national holidays, annual Hunter tournaments and optional country time zones |
| LT-02 | Skips and offline time | Sleep, wait, recovery, travel, training and seclusion; Disabled/Passive/Limited/Full offline policies; bounded, resumable processing |
| HS-01 | Historical progression | Event-based eras, generations, historical records, long-lived characters and protected player campaign dependencies |
| WS-01 | Simulation | Shared persistent identity across entity/regional/distant representations; budgets, fair scheduling, committed outcomes, replay prevention and save recovery |

## 4. Selected clock and conversion

The full-day duration is derived from four settings; it is not a fifth
independently editable value.

| Phase | Selected minutes | Completed server ticks at 20 TPS |
| --- | ---: | ---: |
| Sunrise | 5 | 6,000 |
| Daylight | 60 | 72,000 |
| Sunset | 5 | 6,000 |
| Night | 35 | 42,000 |
| **Full cycle** | **105** | **126,000** |

A week takes 12h15m; 30 days take 52h30m; 365 days take 638h45m at the nominal
rate without skips. One displayed hour averages 4m22.5s over a complete day,
but phase-specific rates differ. The detailed time contract defines the mapping
and midnight boundary. These arithmetic examples do not choose a final calendar
schema or require the player to wait those durations for narrative progress.

World dates coordinate schedules. Combat, movement, native attack animations,
mana regeneration, cooldowns and physical vehicle motion use their elapsed
simulation authorities. Long daylight must not slow a train or a blaster.

## 5. Existing implementation owners to extend

This audit is against the source base above. It establishes integration targets,
not acceptance of the new expansion. Other active branches may advance; inspect
their current source and evidence before integration.

| Owner/reference | Observed boundary | Expansion work |
| --- | --- | --- |
| [NpcGrowthProfile](../addon/src/main/java/com/huntersandgates/society/NpcGrowthProfile.java), [NativeGrowthState](../addon/src/main/java/com/huntersandgates/society/NativeGrowthState.java), [growth guide](NPC_GROWTH_FOUNDATION.md) | E..X ranks, permanent potential ceiling, native outcome checkpoints, bounded arithmetic | Versioned earned progression and projections, no duplicate XP economy |
| [Native growth codec](../addon/src/main/java/com/huntersandgates/society/NativeGrowthCodec.java) and [bridge](../addon/src/main/java/com/huntersandgates/society/NativeSocietyGrowthBridge.java) | Inline persisted native-identity extension | Save migration, original identity, counter/replay protection and optional-provider behavior |
| [Native unlimited player default](PHASE6_NATIVE_LEVEL_DEFAULT.md) | A player-level rule change does not remove the NPC cap | Independently audit NPC/native numeric limits and curve compatibility |
| [Power policy](POWER_POLICY.md), [expansion contracts](POWER_EXPANSION_CONTRACTS.md) | Saved availability/ownership/mastery and selective Authority | Preserve eligibility and earned family identity while extending higher progression |
| [Monster Society](MONSTER_SOCIETY_ENGINE.md), [world threats](PHASE6_WORLD_CLASS_THREATS.md) | Existing persistent populations, factions and exceptional encounters | Extend existing ecological/encounter owners and distinguish growth from spawning policy |
| [Native transport clock](../addon/src/main/java/com/huntersandgates/transport/service/NativeTransportClock.java), [TransportService](../addon/src/main/java/com/huntersandgates/transport/service/TransportService.java) | Elapsed simulation time drives native travel | Calendar scheduling adapter; original physical movement and paid journey custody |
| [WorkshopScheduler](../addon/src/main/java/com/huntersandgates/society/commerce/WorkshopScheduler.java) | Work cadence and native transaction cycles are distinct | Schedule shifts without fabricating labor, stock, payments or completion |
| [History development](PHASE3_17_HISTORY.md), [WorldChronicle](../addon/src/main/java/com/huntersandgates/history/WorldChronicle.java) | Historical source clocks, event records, player objectives and event-based era recognition | New calendar mapping, explicit simulated-event provenance and campaign dependency protection |
| [Earlier world-expansion branch](https://github.com/anjo7778/Hunters-and-Gates/tree/planning/solo-leveling-world-expansions) | Separate accepted scope and recognition implementation | Reuse shared society/lifestyle/crime work; do not duplicate it |
| [Phase 8 simulation branch](https://github.com/anjo7778/Hunters-and-Gates/tree/feature/phase8-simulation-baseline) | Existing simulation development lane | Shared budgets, regional realization and long-time processing |
| [Story/era/voice branch](https://github.com/anjo7778/Hunters-and-Gates/tree/feature/story-era-voice) | Separate campaign development lane | Audit actual quest dependencies and native acceptance before time-skip integration |

Historical story/voice counts quoted in the conversation are not used as
implementation evidence here. A story specification, an audio file and a native
playable encounter have separate acceptance requirements.

## 6. Cross-cutting contracts

1. **One owner per authority.** Preserve native identities, XP/mastery,
   resources, wallets, inventory, family grants, raid results and history owners.
   Introduce adapters or versioned replacements at those boundaries.
2. **Progression independence.** NPC/monster growth takes its own actions,
   circumstances and costs as input. Changing the player's level alone must not
   change the outcome. Being the strongest remains possible.
3. **Real or declared simulated provenance.** An aggregate off-screen activity
   is labelled as such. It cannot manufacture proof of a native kill, original
   unique-item drop, physical repair or raid clear that did not execute.
4. **Stable identity and exactly-once effects.** Loading an entity, traveling,
   reopening a save or resuming a catch-up batch cannot duplicate growth, death,
   wages, inventory or trial rewards.
5. **Native combat.** Preserve Epic Fight/WoM and the approved native staff
   provider. Reuse compatible animations and resources. New mechanics need
   actual native targeting, costs, interruption and client evidence.
6. **Scarce items and equipment rules.** NPC crafting remains available through
   X; Omega/God equipment remains discovery-only. Strength, a crime or a time
   skip does not mint an exceptional artifact or bypass custody.
7. **Player campaign protection.** Player objectives never auto-complete.
   Required people, items and sites need protected availability or an authored
   replacement/recovery route during autonomous changes.
8. **Finite execution.** Designed uncapped growth is not unlimited Java
   integers, entities, visual effects, memory or history. Specify supported
   numeric ranges, bounded work, resumable operations and explicit capacity
   behavior. Never silently wrap, erase or invent state at a limit.
9. **Readable configuration.** Explain new-world defaults, current saved-world
   policy, consequences of changing it and any pending migration. Experimental
   feature registration is not successful adoption of a world save.

## 7. Implementation sequence

Each stage needs its own concrete code change and applicable validation. Several
provider audits can run in parallel; shared-owner mutations must be reconciled.

| Stage | Deliverable | Acceptance needed before promotion |
| --- | --- | --- |
| E0 | This complete design package and selected defaults | Scope review, schema/arithmetic/link checks, preserved source baseline |
| E1 | Progression/clock/provider audit and versioned migration contracts | Exact native fields, ranges, units, legacy invariants, save behavior and protected campaign dependencies mapped |
| E2 | Living Time owner, per-world settings and schedule adapters | Exact 105-minute cycle, pause/lag/reload, midnight, live setting changes, unchanged combat/vehicles and correct shops/transport/economy |
| E3 | Earned NPC/monster progression and persistent simulation | Native activity ownership, support credit, learning/builds, high values, migration, low-rank ecology and no player-relative catch-up |
| E4 | Advanced milestones and optional NPC Systems | Eligible God/Authority/Ascension trials; ownership/privacy; player-exclusive powers; native constraints and resource costs |
| E5 | Evil guilds, rivals and world conflicts | Actual decisions/incidents, evidence, succession, response/recovery, legal consequences and persistence |
| E6 | Supernatural combat, encounters, dimensions, artifacts, dungeons, lifestyle and presentation | Complete per-feature playable demonstrations, native combat/custody, visual accessibility and performance |
| E7 | Bounded time skipping and optional offline simulation | Disabled-by-default control, saved-policy limits, resource/campaign protection, interrupted replay, long-history capacity and no fabricated native outcomes |
| E8 | Integrated world progression and delivery | Exact combined-source native/server/client/save/reopen acceptance, migration, transport/economy/story integration and an explicitly reviewed release |

Acceptance cannot be reduced to a configuration check or a server startup.
Use the detailed scenario matrices to establish actual behavior. Keep failed
observations distinct from later passing attempts. Existing phase qualification
does not automatically qualify the new adapters.

## 8. Completion boundary for this branch checkpoint

The accepted scope, detailed contracts, settings snapshot and acceptance criteria
remain the complete expansion target. Runtime implementation and qualification
are tracked in [the current implementation status](expansions/infinite-evolution/IMPLEMENTATION_STATUS.md).
Several native components now pass their own checks; those results do not complete
all 25 groups or authorize a release. Main, installed pack pins and user worlds
remain outside this isolated implementation branch.
