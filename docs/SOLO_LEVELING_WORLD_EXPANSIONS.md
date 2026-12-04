# Hunters & Gates — Solo Leveling–inspired world expansions

**Status:** Approved future scope; public Hunter recognition is the first
completed development slice. Its focused automated checks, rendered client
controls and greeting, saved-world reopening in a separate JVM, and scoped
live-crowd dispatch measurements passed at `8899a9f4`. See
[implementation status and verification](WORLD_EXPANSIONS_IMPLEMENTATION.md).
The remaining expansion scope is not implemented by that first slice.

**Planning branch:** `planning/solo-leveling-world-expansions`

**Recorded:** 2026-12-03

**Branch base:** `main` at `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee`

The goal is an original modern Hunter world whose people, institutions, Gates,
economy, and supernatural conflicts develop through actual events. The player can
participate, remain independent, or eventually become powerful enough to change
its direction. Solo Leveling is the setting inspiration; the inventions and
mechanics below are proposals for this mod, not claims about the original story.

This document preserves all twelve agreed expansion groups and the detailed
ideas discussed before them. Some requirements already appear in the
[existing roadmap](ROADMAP.md), and some may have implementations in other
development branches. An unchecked item means its **expansion-level acceptance
has not been established here**, not that every underlying mechanic is absent.
Audit and extend existing work before creating a new implementation.

## Development boundaries

- Keep this expansion work on its dedicated branch. Its initial commit recorded
  the plan; subsequent development adds separately verified features. Managed
  pack activation and integration with other development lanes remain separate.
- Use the existing native SLR/SLHS identity, progression, world configuration,
  economy, ownership, raid, and persistence authorities. Extend their contracts
  instead of creating competing systems.
- Preserve native Epic Fight and Weapons of Miracles movement, combos, innate
  skills, and weapon mechanics. Reuse compatible animations; coordinated attacks
  should work around those actions. The established native Sans weapon providers
  and approved staff moveset retain their own mechanics.
- Keep ordinary society payments in the selected shared economy. Private System
  currency and shop services remain distinct. This plan makes no currency
  conversion, payment migration, or change to ongoing transport/economy tests.
- Only the player has the unique private System and the planned uncapped path
  beyond the ordinary human rank ceiling toward God. NPC training, potential,
  reawakening, and mastery follow the established policy. Restricted, Balanced,
  and Unrestricted power modes do not automatically confer the player's System
  or God rank. Special families, including Sans, retain their access, exclusivity,
  and explicit NPC eligibility settings.
- Keep Hunter rank, public registered rank, actual strength, family mastery,
  national-level recognition, and Authority eligibility separate. National-level
  recognition is a distinction, not a replacement rank or automatic power grant.
- World-facing activity should function without the player initiating every
  event. Private System quests and player-specific trials still belong to their
  eligible owner. Participation in wider stories remains optional.
- Dungeons and trials favor combat, exploration, survival, and meaningful
  objectives. No mandatory puzzle-room progression.
- Use original generated Hunters, guilds, countries, and supernatural factions
  by default. Do not require canon characters or a scripted replay of the story.
- Keep the singleplayer world paused while closed. Long histories, large
  populations, and dimensional time differences are design goals requiring
  measured acceptance, not promises of unlimited simulation.

## Expansion map and existing work

These references identify the existing design owners, not their current release
status. The base roadmap contains historical status statements; inspect the
current branch, acceptance records, and native behavior before implementing.

| ID | Expansion | Existing work to extend |
|---|---|---|
| LW | Living World | Phase 3 careers, relationships, and growth; 3.16 society; 3.17 history |
| HS | Hunter Society 2.0 | Phase 3 organizations/media/economy; 3.16 raids; Phase 4 facilities; Phase 5 competitions; Phase 7 services |
| WC | World Consequences | Phase 4 emergencies, infrastructure, and reconstruction; ongoing destruction work; Phase 3.17 consequences |
| AD | Advanced Dungeons | Phase 6 Gates/endgame; advanced raids; monster intelligence; Monster Society Engine |
| IA | International Affairs | Phase 3 countries and diplomacy; 3.16 governance; Phase 4 travel; Phase 5 international events |
| CU | Criminal Underworld | Phase 3 crime/investigations; police and military work; Phase 4 containment; Phase 7 communications |
| MR | Mana Revolution | Phase 4 labs/training facilities; Phase 6 equipment, research, crafting; existing economy and workshops |
| CH | World Chronicles | Phase 3.17 history, eras, legends, and causal stories |
| AW | Awakening Evolution | Phase 2.5 power policy; Phase 3 growth and assessments; Phase 4 evaluation/medical facilities; visuals track |
| SE | System Evolution | Phase 6 private System services; Phase 2.5 family progression; current Sans qualification/trial work |
| AG | Age of Gods | Phase 2.5 selective Authorities; Phase 6 exceptional entities and endgame; Phase 3.17 history |
| WS | World Simulation | **Phase 8's existing simulation and integration work** and the shared regional scheduler |

Use [power policy](POWER_POLICY.md),
[complete-family scope](COMPLETE_FAMILY_EXPANSION.md),
[power integration contracts](POWER_EXPANSION_CONTRACTS.md),
[Sans design](SANS_FINAL_DESIGN.md),
[Monster Society Engine](MONSTER_SOCIETY_ENGINE.md), and
[smartphone services](PHASE7_SMARTPHONE.md) as related specifications. Their
presence does not prove the future extensions below are complete.

## 1. Living World

**Experience:** Hunters have lives, goals, careers, and recognizable histories
that continue while the player pursues unrelated activities.

- [ ] Autonomous careers: training, eligible awakening/reawakening, team formation,
  raids, employment, professional specialization, retirement, and instruction.
- [ ] Legendary Hunter archetypes: prodigy, rising star, battle enthusiast, fallen
  hero, hidden powerhouse, recurring rival, genius researcher, criminal Hunter,
  legendary instructor, and eligible supernatural vessel.
- [ ] Exceptional NPCs earn accomplishments through their own capabilities and
  circumstances. They may become famous before the player awakens, fail,
  retire, or be surpassed; they do not automatically scale to the player.
- [ ] Personal lives: families, friendships, romance, marriage, children and
  bounded generational succession, loyalty, jealousy, trust, and rivalries.
- [ ] Daily preferences: hobbies, favorite places, routines, fears, ambitions,
  financial pressures, and meaningful time away from Hunter work.
- [ ] Injuries, failed raids, losses, and recovery influence later decisions,
  relationships, risk tolerance, profession changes, and retirement.
- [ ] Persistent individual identities, memories, equipment, relationships, and
  unfinished goals across travel, unloading, save/reopen, and career changes.
- [ ] Player mentorship and Hunter schools: teach positioning, conditioning,
  defensive timing, energy control, protection, precision, and teamwork.
- [ ] Family-specific lessons require compatible existing powers and earned
  mastery. A student's own potential and access rules remain authoritative.
- [ ] Teaching can create a continuing legacy through later students and
  instructors, recorded by the same history and relationship systems.

**First playable milestone:** A known Hunter completes an independent career
activity, retains its outcome after save/reopen, and changes a later decision
because of that experience. Mentoring demonstrates compatible earned training.

## 2. Hunter Society 2.0

**Experience:** Hunters become recognizable public figures and professional
organizations with tangible workplaces, teammates, and personal lives.

- [ ] Celebrity recognition: civilians, fans, reporters, public appearances,
  interviews, documentaries, and reports about legendary raids.
- [ ] Public national/global rankings and reputation based on disclosed records,
  with registered rank kept separate from estimated or hidden strength.
- [ ] Recruitment competition, sponsorship contracts, managers, negotiations,
  and reputational consequences linked to real organizations and budgets.
- [ ] Evidence-based secret identities: official identity, aliases, witnesses,
  recordings, distinctive abilities, rumors, investigations, and disclosures.
- [ ] Information spreads through identified sources. An NPC needs evidence to
  connect an alias or ability to a person; public interfaces do not reveal the
  player's private System or read undisclosed potential.
- [ ] Living guild headquarters: recruitment and briefing rooms, training rooms,
  vaults, laboratories, medical departments, residences, garages, helipads, and
  trophy galleries attached to actual organization and property records.
- [ ] Player guild ownership, appointed executives, employees, headquarters
  improvements, and autonomous operations under delegated budgets and rules.
- [ ] Hunter lifestyle: apartments, penthouses, mansions, estates, luxury cars,
  yachts, helicopters, private aircraft, and supported property ownership.
- [ ] Personal employees: assistants, drivers, bodyguards, household staff;
  ownership of companies, research facilities, and equipment businesses.
- [ ] Functional combat specialties: fighter, tank, assassin, mage, ranger,
  healer, summoner, controller, barrier specialist, sensor, enhancer, spatial
  specialist, commander, and hybrid. Roles describe capabilities and do not
  require a fixed composition for every raid.
- [ ] Coordinated attacks: Hunters recognize openings, restrain or reposition
  enemies, protect charging allies, and follow through with their existing
  compatible attacks. Shared experience improves timing and communication.
- [ ] Keep viable solo play and native movesets. Each participant spends its own
  authoritative resources and uses only eligible abilities.
- [ ] Competing expeditions and first-clear opportunities: race, split routes,
  exchange information, cooperate, rescue competitors, and settle earned credit
  and reward disputes under existing Gate rights.
- [ ] Player-created commissions: define an objective, budget, requirements, and
  desired outcome; hire teams for scouting, item recovery, eligible specimen
  capture, protection, rescue, and material collection.
- [ ] Hired teams can decline, negotiate, request assistance, return partial
  results, or fail. Payments and rewards follow actual authorized outcomes.

**First playable milestone:** An actual raid affects a Hunter's disclosed public
record, creates an eligible recruitment or sponsorship opportunity, and supports
one coordinated combat interaction without replacing native attacks.

## 3. World Consequences

**Experience:** A dungeon break or major battle leaves a physical and social
aftermath that the world responds to and can recover from.

- [ ] Monster attacks and appropriate abilities can damage terrain, buildings,
  roads, bridges, utilities, and other supported infrastructure.
- [ ] Damage scope, structural behavior, persistence, and destructive intensity
  are configurable and integrated with the existing destruction work.
- [ ] Civilian evacuation to shelters or safer districts, rescue operations,
  emergency sirens, television/phone broadcasts, and containment barriers.
- [ ] Displacement and refugee migration between districts and cities, using
  persistent people, housing capacity, and existing transport rules.
- [ ] Staffed reconstruction companies perform repairs with materials, workers,
  funding, priorities, and time; damaged transport links require real repair.
- [ ] Insurance claims refer to actual eligible losses and funded policies.
- [ ] Abandoned districts and persistent battlefield scars where recovery has
  not happened; reconstruction can change a settlement's future layout.
- [ ] Damage affects employment, production, supply, transport, and prices
  through the shared economy and infrastructure state.
- [ ] Memorials and records commemorate actual losses under history/property
  rules, with coherent outcomes when permanent death is disabled.
- [ ] Repeatedly threatened cities may invest in fortifications, shelters,
  barriers, and better emergency response instead of resetting after each raid.

**First playable milestone:** One bounded incident damages an eligible site,
interrupts a real service, evacuates affected people, and produces funded repairs
whose progress persists. Existing player builds respect configured protections.

## 4. Advanced Dungeons

**Experience:** Gates can contain dangerous expeditions, living territories, and
intelligent civilizations with goals beyond waiting for Hunters.

- [ ] Red Gates with supported entry/exit restrictions, isolation, extreme
  environments, limited supplies, and survival or conquest objectives.
- [ ] Double Dungeons: concealed exceptional encounters within apparently
  ordinary Gates, with combat/exploration trials and unusual rewards.
- [ ] Calamity Gates and exceptional threats that can require national or
  international responses without forcing the player to participate.
- [ ] Persistent or permanent Gate worlds and long dimensional expeditions.
- [ ] Scoped differences in dimensional time where supported. Define how world
  clocks, travel, supplies, cooldowns, and saving interact before implementation;
  never add an uncontrolled second simulation clock.
- [ ] Failed raids and dungeon breaks can create occupied territories that
  remain dangerous until reclaimed or otherwise resolved.
- [ ] Ecosystems with feeding, rest, reproduction, resources, migration,
  predation, variants, and eligible evolution through the Monster Society owner.
- [ ] Monster factions, boss command structures, territory competition,
  settlements, equipment production, weapons, and conquest.
- [ ] Monsters remember incursions and adjust tactics within species-appropriate
  senses, intelligence, anatomy, equipment, and supported combat mechanics.
- [ ] Adaptation does not grant omniscience, universal blocking, or automatic
  immunity to the player's powers. Hunters face the same world rules.
- [ ] Dimensional kingdoms and civilizations with settlements, culture, history,
  resources, intelligent inhabitants, and their own conflicts.
- [ ] Communication, diplomacy, trade where supported, and possible alliances
  with eligible intelligent inhabitants.
- [ ] Gate convergence, relocation, connected interiors, dimensional collisions,
  and changing territory, with explicit safe ownership and travel transitions.

**First playable milestone:** A supported Gate population retains the effects of
an expedition and responds on a later visit. One rare Gate type demonstrates its
actual access, objective, return, resource, and persistence behavior.

## 5. International Affairs

**Experience:** Countries have different capabilities and react to losses,
discoveries, exceptional Hunters, and threats according to their own interests.

- [ ] Distinct national Associations, major guilds, leading Hunters, military
  capabilities, Gate activity, and emergency response capacity.
- [ ] National-level recognition and international influence based on recorded
  accomplishments and policy, kept separate from combat rank and private power.
- [ ] Assistance agreements, joint raids, rescue cooperation, conferences,
  strategic negotiations, competition, and diplomatic consequences.
- [ ] International recruitment offers, talent competition, migration, and guild
  relocation using real travel, ownership, employment, and citizenship records.
- [ ] Loss or retirement of a key Hunter changes relevant defense capacity and
  recruitment priorities; replacement strength is not generated automatically.
- [ ] Countries respond differently to calamities, occupied regions, ancient
  discoveries, missing Hunters, and exceptional supernatural entities.
- [ ] International operations must assemble eligible participants, supplies,
  access, funding, and travel; assistance is not guaranteed to arrive instantly.
- [ ] The player's exceptional power may change negotiations and strategic
  decisions while preserving independent careers and voluntary participation.

**First playable milestone:** A committed loss changes one country's available
response, leads to an eligible foreign assistance or recruitment decision, and
retains its actual costs and diplomatic consequences after save/reopen.

## 6. Criminal Underworld

**Experience:** Awakened crime, investigation, and containment operate through
evidence and consequences inside the same society.

- [ ] Rogue guilds, awakened syndicates, unregistered Hunters, corrupt officials,
  illicit researchers, and information brokers.
- [ ] Unauthorized Gate raids, artifact smuggling, prohibited equipment, stolen
  dungeon materials, black markets, and illegal trading networks.
- [ ] Underground arenas and illegal Hunter tournaments with participants,
  locations, finances, and discoverable organizations.
- [ ] Specialist investigators and supernatural detectives use witnesses,
  tracking, evidence, information exchange, warrants, and bounty contracts.
- [ ] Specialized prisons, mana suppression, anti-Hunter equipment, and
  appropriate containment or response teams within actual power limitations.
- [ ] Legal standing, wanted status, public reputation, and relationships respond
  to attributed actions and evidence rather than automatic player hostility.
- [ ] Crime and corruption intensity remain configurable, with peaceful settings
  preserved and player participation optional.

**First playable milestone:** A real illegal activity produces discoverable
evidence, an eligible investigation, and an enforceable outcome without exposing
private information that investigators could not know.

## 7. Mana Revolution

**Experience:** Discoveries from expeditions become useful tools and technologies
through research, production, and testing.

- [ ] Staffed laboratories study mana, Gates, awakenings, artifacts, environments,
  and creatures; researchers have expertise, resources, and actual projects.
- [ ] Field research loop: observe an anomaly, take measurements, collect samples,
  choose a project, construct a prototype, test it, and refine it.
- [ ] Prototype choices include range, energy consumption, durability, portability,
  and other supported tradeoffs; inventions solve identifiable gameplay needs.
- [ ] Research credit, publication, licensing, distribution, and manufacturing
  use existing records, ownership, contracts, and payments.
- [ ] Mana reactors and batteries, magical prosthetics, barrier generators, mana
  scanners, Gate surveillance satellites, and dimensional storage as staged
  technology candidates with explicit production and operation requirements.
- [ ] Late research into artificial Gates and controlled dimensional travel,
  subject to the existing dimension, access, and return contracts.
- [ ] Practical inventions: mana tracking devices, containment anchors, rescue
  beacons, environmental protection, reconnaissance devices, and stabilizers
  for eligible unstable artifacts.
- [ ] Rescue or travel technology respects supported Red Gate restrictions,
  communications limits, ownership, and eligible extraction paths.
- [ ] Combat recordings and training reconstructions reproduce observed enemy
  behavior; later encounters can improve an incomplete recording.
- [ ] Player-controlled drills for parries, dodges, civilian protection,
  coordinated attacks, limited collateral damage, and native weapon mechanics.
- [ ] Training records distinguish practice from real clears and discoveries;
  simulations cannot repeatedly mint rare drops, money, or progression rewards.
- [ ] Scientific advances change available equipment and infrastructure through
  the established workshop, materials, crafting, and economic systems.

**First playable milestone:** One unusual field sample supports a chosen
prototype with a measurable practical use, real production costs, a field test,
and persistent ownership. One training reconstruction uses recorded behavior.

## 8. World Chronicles

**Experience:** The world remembers outcomes and connects them into histories and
optional story opportunities without requiring a fixed campaign.

- [ ] Causal story arcs connect discoveries, raids, deaths, rescues, conflicts,
  research, recruitment, disasters, recovery, and institutional changes.
- [ ] Historical records include legendary Hunters, deceased heroes, notable
  battles, discoveries, regional histories, monuments, books, and documentaries.
- [ ] Candidate development eras: Awakening, Hunters, Expansion, Calamities,
  Transcendence, and Gods. Map these to the existing starting-era/milestone model;
  do not replace the First Awakening/Developing/Established/Veteran presets.
- [ ] Era transitions depend on meaningful recorded conditions and may differ
  between regions. A timer alone does not advance every country or grant power.
- [ ] First Awakening retains ordinary modern society and infrastructure while
  Hunter-specific institutions develop. Starting history grants no invented
  player victories, spendable rewards, or unsupported achievements.
- [ ] Rare global events: mass awakening, mana storms, Gate convergence, Gate
  migration, monster evolution waves, mana recession, ancient artifact
  discovery, Hunter disappearance, dimensional collision, God-class emergence,
  and great calamities.
- [ ] Each event has eligible causes, affected places/people, bounded frequency,
  observable outcomes, and appropriate responses; crises are not perpetual.
- [ ] NPCs and organizations investigate, cooperate, compete, or recover without
  waiting for the player. The player can join, decline, or ignore opportunities.
- [ ] Legacy, succession, generations, and institutional change retain causal
  continuity. Pre-world backstory, rumors, private events, and verified public
  records remain distinguishable.
- [ ] Example optional arc: a discovery leads to a lawful expedition, failure
  produces a rescue or containment crisis, countries respond, and the actual
  outcome changes reputation, institutions, or territory. No step is guaranteed.

**First playable milestone:** Several genuine events produce a connected story
and public archive with correct knowledge boundaries, optional player hooks, and
no repeated consequences when saves are reopened.

## 9. Awakening Evolution

**Experience:** Awakening changes an ordinary person's opportunities, while mana
can be sensed, concealed, studied, and experienced in the world.

- [ ] Natural awakening among eligible civilians; awakening does not force a
  person to abandon civilian life or become a professional Hunter.
- [ ] Rare second awakenings and authorized capacity unlocks under the existing
  potential/growth policy. Exact exceptions require a defined progression
  contract; reawakening does not grant free strength or limitless NPC growth.
- [ ] False rankers, concealed strength, mana suppression, hidden potential, and
  delayed official reassessment based on the shared secrecy/evaluation rules.
- [ ] Mana perception, measurement devices, detection range and uncertainty,
  equipment overload, and meaningful measurement limits.
- [ ] Mana-related illnesses and associated supernatural research, medical
  care, and recovery using existing personnel and facilities.
- [ ] Experimental artificial awakening research and its in-world consequences,
  with explicit eligibility and optional frequency.
- [ ] Visible auras, deliberate mana release, intimidation/killing intent,
  animal flight, and contextual reactions by nearby Hunters and civilians.
- [ ] Detectable signatures, scanners in important buildings, fear, caution,
  admiration, and imperfect interpretation of observed power.
- [ ] Exceptional abilities may disturb weather or their surroundings through
  explicit mechanics and the configured destruction/environment rules.
- [ ] Suppression allows low-profile everyday life; strong rank alone does not
  automatically damage every visited area or expose private statistics.
- [ ] Unique Authorities remain selective and governed by existing family
  eligibility, rarity, ownership, fragments, mastery, and trial requirements.

**First playable milestone:** An eligible awakening leads to an actual career
choice and public assessment; a controlled mana release produces justified
nearby reactions and measurement behavior without leaking hidden data.

## 10. System Evolution

**Experience:** The player's private System grows through compatible earned
progression and offers experiences suited to the selected power family.

- [ ] Personalized daily training quests, emergency objectives, hidden quests,
  family-specific story opportunities, achievements, titles, and rewards.
- [ ] Instant dungeons, private training dimensions, encounter archives, and
  exclusive services integrated with native SLR progression and quest ownership.
- [ ] Optional penalty zones and configurable consequences for the chosen
  mandatory-quest experience; no new penalty is silently enabled in old saves.
- [ ] Private System shop and separate System currency, preserving ordinary
  civilian/Hunter payments and the shared world economy.
- [ ] Expandable personal dimensions with residence, training, storage,
  displays/trophies, laboratory functions, and eligible family-specific facilities.
- [ ] Persistent ownership, eligible invitations where supported, safe return
  behavior, and recovery on death, disconnect, unload, and save/reopen.
- [ ] Authority trials and earned qualification linked to actual family
  prerequisites, including the separately approved Sans God-qualification work.
- [ ] Different family journeys: Sans and other families can have distinct
  objectives, encounters, rewards, and unlocks rather than identical templates.
- [ ] Preserve one authoritative player stat, XP, mana, cooldown, reward, and
  quest model. Ordinary NPCs do not receive this private System by default.

**First playable milestone:** One family-specific objective observes a genuine
world event, checks its actual prerequisites, and grants an eligible reward once
through the native owner, with persistence and private presentation verified.

## 11. Age of Gods

**Experience:** Exceptional progression opens meaningful interactions with
original supernatural factions and conflicts beyond ordinary human society.

- [ ] Ancient beings, dimensional rulers, divine entities, vessels, and original
  equivalents of opposing supernatural factions with independent objectives.
- [ ] Dimensional invasions, faction wars, authority inheritance, world-ending
  threats, and campaigns whose outcomes affect real regions and institutions.
- [ ] Player choices: defend humanity, cooperate with a faction, remain neutral,
  or establish an eligible supernatural faction.
- [ ] Domains, pocket dimensions, soul interaction/manipulation, and bounded
  contracts or blessings for families whose designs support them.
- [ ] Restricted ability copying, temporary nullification, conceptual abilities,
  avatar manifestations, regeneration/resurrection, Authority clashes, and
  exceptionally limited reality manipulation where explicitly designed.
- [ ] Each advanced mechanic needs family eligibility, earned progression,
  costs, range, targeting, limits, counters, cleanup, and save behavior.
- [ ] Copying, contracts, vessels, and inheritance cannot silently bypass unique
  ownership, special-family exclusions, NPC mastery policy, or qualification.
- [ ] God-class progression has world-facing objectives and consequences while
  ordinary monsters and human Hunters retain their own capabilities.
- [ ] Higher-dimensional antagonists use their own approved encounter designs;
  their existence does not grant every ordinary NPC God rank or a System.

**First playable milestone:** One exceptional faction pursues a bounded real
objective and offers meaningful optional interaction. One eligible advanced
mechanic demonstrates its costs, counterplay, world effects, and cleanup.

## 12. World Simulation

**Experience:** All these activities share a persistent world that can advance
outside loaded chunks while preserving the results of actual play.

- [ ] Extend Phase 8 and its existing scheduler, identities, persistence, and
  integration contracts; do not start another background simulation engine.
- [ ] Near the player: physical NPC AI, native movement/combat, vehicles,
  animations, interactions, and actual game events.
- [ ] Nearby loaded regions: reduced-frequency decisions where safe, preserving
  the integrity of active gameplay.
- [ ] Unloaded cities: bounded abstract careers, businesses, relationships,
  production, raids, construction, trips, and organization decisions.
- [ ] Distant countries: strategic population, economy, diplomacy, emergency,
  and Hunter activity; other dimensions use compatible bounded faction/ecology
  processing without loading their whole terrain.
- [ ] Preserve identities, health, condition, equipment, inventories, money,
  progression, cooldowns, relationships, ownership, and operation checkpoints
  when switching between physical and abstract representations.
- [ ] One authority owns an activity at a time. Physical combat results take
  precedence; abstract simulation cannot duplicate participants or overwrite
  observed outcomes. Unsupported transitions defer safely.
- [ ] Committed work and settlements are resumable and deduplicated across
  save/reopen; no duplicated purchases, loot, wages, rescues, or quest rewards.
- [ ] Bound processing, population detail, queues, summons, active events,
  pathfinding, and chunk requests; show diagnostics and deferred work.
- [ ] Profile representative combined workloads, including long histories,
  generations, raids, emergencies, transport, economy, and new dimensions.
- [ ] Preserve existing saves, supported migration, interrupted-work recovery,
  and the singleplayer pause while the world is closed.
- [ ] Long-running civilization change and centuries of possible world history
  are aspirations to evaluate through measured work; no untested population,
  framerate, runtime duration, or unlimited-world-size guarantee.

**First playable milestone:** One operation crosses a supported loaded/unloaded
boundary and save/reopen while keeping the same participants, resources, and
outcome, with measured processing and entity budgets.

## Recommended development order

All twelve groups remain in scope. This order describes dependencies and does
not replace current phase priorities or require implementing them all together.

| Wave | Work | Purpose |
|---|---|---|
| A | Connect to current Phase 8 work; map existing implementations and shared contracts | Establish one world model and identify actual gaps before coding |
| B | Living World, Hunter Society 2.0, and the shared World Chronicles event foundation | Make existing people, organizations, and outcomes richer and visible |
| C | World Consequences, Criminal Underworld, and International Affairs | Connect incidents to physical response, investigation, recovery, and diplomacy |
| D | Advanced Dungeons, Mana Revolution, and Awakening Evolution | Add new expeditions, ecological depth, research, inventions, and mana interactions |
| E | System Evolution, deeper World Chronicles eras, and Age of Gods | Connect exceptional earned progression to long-term world changes |

Within each wave, deliver a small playable scenario first, then additional
content and combined-world verification. Cross-cutting performance and save
correctness apply to every wave. Do not wait until the end to profile them.

## Configuration and integration requirements

Each expansion needs a persisted enablement setting and appropriate controls for
difficulty, frequency, intensity, and population/work budgets. Specific options
include destruction impact and protected areas, crime/conflict intensity,
exceptional awakening frequency, NPC power access, permanent death and
generational behavior, news/notification frequency, penalty zones, and
supernatural invasion frequency. Exact names, defaults, and supported bounds
remain an implementation design task under the existing settings owner.

Disabling an expansion must leave existing identities, items, contracts,
ownership, and saved history coherent. New options must not silently reroll
people or redistribute powers. Define how in-progress work pauses or finishes;
perform no uncontrolled destructive retrofit of old worlds.

Use actual committed events as shared inputs: an expedition outcome can affect
knowledge, reputation, contracts, diplomacy, emergency response, and history.
Each consumer applies its consequence once and only within its authority.
Rumors and incomplete observations retain their provenance and uncertainty.

## Implementation handoff checklist

- [ ] Identify the exact existing branch, code owner, native hook, saved record,
  and acceptance evidence for every feature being selected for implementation.
- [ ] Mark each selected item as reuse, extend, or new work; preserve equivalent
  existing behavior and active Phase 2–8 work, including food, destruction,
  equipment, transport, UI, Sans, and monster-intelligence development.
- [ ] Specify the smallest playable scenario, expected outcomes, configuration,
  supported content, and meaningful failure/absence behavior.
- [ ] Implement through shared native authorities with coherent physical and
  abstract outcomes, privacy, finite resources, and stable identities.
- [ ] Verify the new behavior in actual Minecraft as appropriate: native rules,
  rendered interactions, user controls, persistence, and combined workloads.
- [ ] Record source identity and evidence. Distinguish designed, coded, tested,
  integrated, released, and activated status; none follows from a checkbox alone.
- [ ] Follow the existing [release procedure](RELEASING.md) for later runtime
  delivery, including compatible pack verification and supported rollback.

This branch preserves the complete agreed scope and now hosts incremental
implementation. Track each delivered slice and its actual evidence in the
[implementation status](WORLD_EXPANSIONS_IMPLEMENTATION.md); unchecked expansion
requirements remain open until their own acceptance criteria are met.
