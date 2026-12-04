# Supernatural Evolution and Rise of the Sovereigns

**Status: accepted expansion design; this document does not implement or activate
gameplay.** The [expansion overview](../../INFINITE_EVOLUTION_EXPANSION.md) records
the branch, scope, implementation order, and verification status. The companion
[progression contract](NPC_AND_MONSTER_PROGRESSION.md) defines how participants
earn strength; [Living Time](LIVING_TIME_AND_HISTORY.md) defines schedules,
history, and campaign protection. Intended settings belong to
[defaults.json](defaults.json), outside the runtime configuration directories.

These additions extend the existing
[world-expansion plan](https://github.com/anjo7778/Hunters-and-Gates/blob/planning/solo-leveling-world-expansions/docs/SOLO_LEVELING_WORLD_EXPANSIONS.md).
They reuse its society, crime, research, dimensions, and consequence work. A
feature appearing in either plan is not evidence that its complete gameplay is
already available.

## 1. Shared gameplay rules

- Keep native SLR/Hunter Society identities, progression, mana, stamina,
  cooldowns, equipment, ownership, payments, and raid results authoritative.
  New interactions extend those owners rather than awarding a second set of
  rewards or maintaining an independent inventory.
- Preserve native Epic Fight and Weapons of Miracles combos, innate skills,
  movement, and weapon behavior. Reuse supported animations, including the
  accepted Sans weapon providers; no replacement combat-animation pipeline.
- High level, mastery, God qualification, Transcendence, Authority, and family
  Ascension remain separate. True Authority stays family-eligible under the
  [power contracts](../../POWER_EXPANSION_CONTRACTS.md). Removing the NPC X
  ceiling does not grant every family an Authority or every NPC a System.
- Player-exclusive Sans and other saved family restrictions remain independent
  controls. Counterplay must use abilities an opponent can actually possess.
- NPCs may become stronger than the player through their own activities. The
  simulation does not guarantee a stronger enemy, resurrect a defeated rival,
  or secretly raise levels in response to player advancement.
- Persistent actors, unique artifacts, property, and campaign dependencies use
  the same identity across nearby entities, distant simulation, and time skips.

## 2. Advanced supernatural combat

| Feature | Intended interaction | Conditions and limits |
|---|---|---|
| Power clashes | Compatible attacks collide, producing a contested impact and possible shockwave | Resolve actual committed attacks and their direction, power, control, compatibility, and remaining energy. Pay each action once; no free repeat from a visual collision. |
| Existence pressure | An exceptional Hunter releases an aura that intimidates, disrupts concentration, or persuades weaker opponents to withdraw | Consider awareness, resolve, power gap, allies, and context. Pressure has a bounded area and meaningful control/resource conditions; it is not universal automatic incapacitation. |
| Domain manifestation | An eligible family temporarily changes combat conditions within a defined territory | Specify ownership, boundaries, entry/exit, counters, costs, duration, overlapping domains, and restoration. A domain cannot silently claim property or erase another owner's changes. |
| Limit breaking | An eligible character temporarily exceeds ordinary performance during an extreme encounter | Require an earned trigger and recorded consequences such as exhaustion, injury, or recovery. Self-inflicted damage and repeated staged encounters cannot create an unlimited growth loop. |

Domain effects are family-specific. A spatial domain, a flame territory, and a
summoner's field should impose different rules. Strength alone does not bypass
every defense: compatibility, preparation, positioning, and teamwork continue
to matter. Terrain damage follows the existing destruction policy and material
ownership, not the size of the visual effect.

**Playable milestone:** two eligible actors execute a real clash; the resolved
outcome, resource deductions, interruption, and damage agree on both clients.
One domain survives save/reload or closes safely according to its documented
lifecycle, with no abandoned effects or unintended permanent terrain changes.

## 3. Advanced Hunter techniques

The following techniques are available design work, subject to actual family,
mastery, training, equipment, and resource requirements:

| Technique | Gameplay purpose |
|---|---|
| Mana concealment | Reduce detectable presence while accepting costs or reduced output where appropriate |
| Mana perception | Detect supported signatures, disturbances, nearby Gates, and concealed opponents within actual sensing limits |
| Killing intent | Deliberately threaten or distract aware targets; reactions depend on personality, experience, and the situation |
| Mana reinforcement | Strengthen the body or eligible equipment using existing native resource consumption |
| Flight | Family- or equipment-supported aerial travel and combat, with compatible movement and collision behavior |
| Technique creation | Develop approved variants of known techniques through mastery and authored modifiers |
| Combined attacks | Coordinate timing, positioning, restraints, defenses, and follow-through between compatible teammates |
| Counter-techniques | Prepare defenses against observed or researched abilities without reading private player state |
| Passive evolution | Earn family-compatible passive changes through meaningful use and breakthroughs |
| Concealed evaluation | Present incomplete or misleading measurements when an actual concealment ability defeats the evaluator's instruments |

Concealment affects available information; it does not rewrite actual stats or
erase witnessed actions. Assessments can be uncertain or outdated. Technique
creation selects validated components with explicit targeting and costs rather
than generating arbitrary executable powers. Coordinated attacks charge each
participant's resources and stop or adapt when someone becomes unavailable.

## 4. Legendary encounters and continued progression

**Wandering calamities** are persistent exceptional beings that can migrate
across regions, attack settlements, retreat, recover, and draw coordinated
responses. They need conserved identities and actual routes or an admitted
distant-travel representation. Their existence does not force every country
into combat or teleport a complete coalition to the threat.

**Secret world bosses** are discovered through witnessed anomalies, credible
rumors, records, investigation, unusual mana, and related quests. Discovery
reveals evidence appropriate to the observer; hidden coordinates and exact
stats remain private until obtained. A unique boss cannot be independently
killed by both the loaded world and an off-screen raid.

**Higher-being interventions** include contracts, trials, patronage, demands,
and attempts to stop emerging rivals. Each intervention has an eligible actor,
motivation, access, and an observable consequence. Accepting a contract is a
player decision; an NPC can accept its own offer under its personal goals.

**Beyond-God progression** expands compatible Authorities, applications,
techniques, and dimensional challenges. It has no designed final level cap,
while numeric handling follows the progression contract. New threats emerge
through world conditions and their own histories. Becoming the world's
strongest is a valid outcome; an invisible director does not always replace a
defeated rival with someone stronger.

**Playable milestone:** a discovered exceptional being completes one persistent
regional journey, produces a legitimate response opportunity, and can be
defeated or repelled with recorded consequences and unique reward custody.

## 5. Personal dimensions

Eligible progression can unlock private territories, training environments,
summon storage and recovery chambers, armories, vaults, registered dimensional
shortcuts, and hostile invasions. Availability and behavior vary by power
family. Sans can develop its spatial abilities and Infinite Corridor without
giving identical facilities to every awakened Hunter.

Extend existing private-System sanctuary/vault services where they apply.
Family dimensions and System facilities require distinct eligibility checks
even when they share storage or travel infrastructure. Ordinary NPCs do not
gain System access merely because they acquire a dimensional technique.

Each territory needs an owner, permitted visitors, destination registry,
arrival validation, occupied-instance lifecycle, return route, and recovery
behavior after interruption. Summons keep their existing identities, injuries,
costs, and recovery rules. Stored equipment remains the same owned item.
Invasions require an actual attacker, a supported access method, and the
world's configured protection rules; they cannot strand a player or delete
protected campaign objects.

**Playable milestone:** an eligible owner travels in, stores an original item,
returns, and recovers that exact item after reconnecting. An unauthorized actor
is denied, and a supported invasion neither duplicates occupants nor breaks
the ordinary return path.

## 6. Artifacts with individual histories

| Artifact type | Intended development |
|---|---|
| Sentient | A personality, preferences, and a relationship with its bearer influence available interactions |
| Cursed | Exceptional capabilities have disclosed, discoverable drawbacks and supported containment or removal routes |
| Evolving | Earned use and compatible milestones develop the same persistent item |
| Authority relic | Contains an eligible fragment or manifestation without automatically granting its full Authority to an incompatible bearer |
| Sealed | Authored trials unlock capabilities of the original artifact |
| Soul-bound | Binding defines permitted transfer, recovery, death, and ownership behavior explicitly |
| Unique world artifact | A single legitimate instance has a world identity and consistent discovery, theft, auction, and inheritance history |

NPC crafting remains limited to **X-grade equipment**. **Omega and God equipment
remain discovery-only.** Evolution, research, sealing, or naming an item must
not become a disguised crafting route for those grades. Their enhancement and
restoration use the existing equipment policy and must not manufacture another
unique original.

Sentience does not require unrestricted generated dialogue. Authored behavior,
memories, and responses can establish personality. A curse must have concrete
gameplay consequences rather than unpredictably corrupting saves or ignoring
world policy. Item theft transfers actual custody; it does not copy an item and
leave an equally valid original behind.

## 7. Advanced dungeon rules

| Rule | Required behavior |
|---|---|
| Time distortion | A scoped dimension clock defines time relationships, travel, aging, and simulation ownership without changing global combat speed |
| Power suppression | Explicit rules restrict eligible abilities or equipment and restore their ordinary availability on exit |
| Changing labyrinths | Supported rooms and routes reorganize without duplicating containers, trapping saved occupants, or erasing protected objectives |
| False exits | A misleading route can lead deeper into the dungeon, with clues and a supported eventual escape objective |
| Infiltration | Scouting and retrieval reward actual information or item custody while accounting for detection and alarms |
| Survival or escape | Some dungeons are not intended to be cleared by defeating every inhabitant; success follows the declared objective |
| Dungeon ownership | Conquest can create a persistent territorial claim under actual control, access, supply, and succession rules |
| Escalating towers | Successive generated challenges preserve earned progress and increasing difficulty without requiring unlimited loaded floors |

The broader world plan's preference for combat, exploration, survival, and
meaningful objectives remains in place; mandatory puzzle-room progression is
not introduced here. Optional adaptive trials advertise their scaling rules.
Ordinary Gates retain their independent populations and beginner content.

**Playable milestone:** a suppression or survival Gate demonstrates admission,
the objective, failure/escape, restoration of abilities, real rewards, and
save/reopen. Time-distorted Gates wait for the Living Time dimension contract.

## 8. Hunter lifestyle and presentation

Lifestyle scope includes apartments, mansions and penthouses; assistants,
managers and security; private training facilities; original-item trophy
collections; sponsorships; interviews, fans and public appearances; personal
bodyguards; compatible apprentices; and retirement into teaching or business.
Use existing property deeds, staff employment, training, reputation, contracts,
wallets, and shop services. Salaries need funds, guards need assignments,
apprentices need eligible instruction, and trophies need actual ownership.

Presentation scope includes aura colors, particles, eye effects and mastery
signatures; impact frames, directional camera shake, dynamic sound, cinematic
timing; and sky, lighting, weather and ambience responding to major events.
Provide intensity and disable controls for intrusive camera or flash effects.
Effect counts and lifetimes remain bounded. A presentation-only slow-motion
effect must not alter server combat, transport, or the world calendar. Any
actual time-manipulation ability uses an explicit authoritative mechanic with
its own eligibility and limits.

## 9. Evil Hunters and guilds

NPC motivation includes heroic, honourable, opportunistic, greedy, corrupt,
ruthless, sadistic, power-obsessed, tyrannical, and fanatical tendencies. These
describe behavior and choices, not permanent faction tags or a single universal
morality score. Loyalty, ambition, empathy, aggression, ideology, risk tolerance,
and personal relationships can conflict. Power and talent do not determine
whether someone becomes evil.

An NPC can deliberately kill another character, betray a raid, abuse authority,
steal equipment, extort a business, or protect a criminal ally when motives,
opportunity, capability, and world policy support that action. Victims and
witnesses retain their own decisions and memories. Experiences can change a
Hunter's beliefs; one bad event does not deterministically turn every affected
person into a villain.

| Organization | Typical activities and conflicts |
|---|---|
| Criminal Hunter guild | Extortion, illicit artifact trading, kidnapping, smuggling, unauthorized Gate operations |
| Hunter supremacist movement | Attempts to replace civilian authority with awakened rule and seize territory |
| Assassin organization | Targeted contracts with actual clients, funds, knowledge, and consequences |
| Forbidden research group | Unethical awakening experiments, artificial-power research, and dangerous Gate manipulation |
| Dimensional cult | Patron contracts, recruitment, sabotage, and attempts to provoke supernatural disasters |
| Corrupt public guild | A legitimate business and public reputation conceal criminal leadership or secret operations |

Guild members need not share every objective. Evidence, internal disagreements,
succession, defections, exposure, and reform can change an organization's
direction. Secret operations remain secret only while other actors lack the
evidence to uncover them.

## 10. Conflicts, justice, and rivals

Conflict scope includes raid betrayal, guild wars, assassinations, rogue-Hunter
incidents, artifact theft, imprisonment and prison breaks, government coups,
international manhunts, and divine conflicts. NPCs can permanently die, guilds
can dissolve, and new organizations can form under configured world rules.
These outcomes require committed events; an interface headline is not proof
that a city fell or a character was killed.

A separate **criminal threat classification** can describe the scale of the
response: Class I local, Class II dangerous awakened, Class III regional,
Class IV national, Class V international, Calamity across several nations,
Extinction threatening civilization, and Existential threatening dimensional
stability. These are proposed classifications, not existing native rank IDs.
Evaluate demonstrated intent, capability, reach, and credible evidence. A
peaceful high-level Hunter is not automatically a criminal.

Investigations, warrants, bounties, police, Association response, and
international cooperation use attributable evidence and actual jurisdiction.
Public reputation, private suspicion, legal standing, and personal hostility
remain separate. Bounties require funding; containment must be adequate for
the captive's real capabilities. Witnesses can be mistaken, and a concealed
System or undiscovered technique is not automatically public intelligence.

The nemesis system remembers encounters between any eligible actors, including
NPC-to-NPC rivals. Defeat, mercy, humiliation, rescue, betrayal, competition,
and shared goals influence later behavior. A survivor can seek training,
recruit allies, research a known weakness, reconcile, or abandon the rivalry.
Knowledge requires observation or credible information exchange. A dead rival
does not silently return, and revenge does not grant free levels or immunity.

Escalation shares the world's finite people, money, supply, recovery, and
emergency capacity. Retreat, diplomacy, arrest, shelters, succession, rebuilding,
and new recruitment give conflicts outcomes beyond endless destruction. The
world can deteriorate when defenses fail, while the defaults must be balanced
against immediate depopulation and repeated unavoidable attacks on new players.

## 11. Configuration and implementation acceptance

Expose separate controls for evil Hunters, criminal guilds, NPC lethal conflict,
permanent death, autonomous wars, political collapse, major destruction,
interdimensional invasions, and frequency/intensity of exceptional threats.
Hunter-versus-Hunter NPC combat does not silently enable multiplayer PvP.
Use the existing world power availability and mastery controls for abilities;
rare NPC System users remain a separate option. These switches describe
supported design settings, not implemented menu entries.

Settings changed in an existing world preserve identities and earned records.
Disabling a feature stops new unsupported actions and defines how existing
incidents settle; it does not delete prisoners, debts, items, or history.
Offline simulation and long skips obey Living Time, including protected
campaign dependencies and bounded processing.

Required implementation checks include:

- [ ] Real casts, resources, native combos, interruption, targets, and effects
  agree for player and NPC participants; visuals cannot award duplicate damage.
- [ ] Domains and dimensions recover ownership, occupants, return routes, and
  temporary changes through logout, save/reopen, death, and interrupted travel.
- [ ] Two simultaneous discoveries, auctions, thefts, or simulation transitions
  cannot create two legitimate copies of a unique artifact.
- [ ] An observed crime produces evidence and a funded lawful response; an
  unwitnessed/private fact is not exposed through omniscient UI or AI.
- [ ] A rival's growth and available counterplay are unchanged when only the
  absent player's level or concealed build changes.
- [ ] A faction succession or collapse retains actual members, property,
  debts, victims, and unresolved investigations without generating replacements.
- [ ] A protected unfinished campaign remains completable after autonomous
  death, war, disaster, dimension loss, and an allowed time skip.
- [ ] A disabled conflict or destruction policy is honored by both physical
  actions and distant resolution, including actions already queued.
- [ ] Representative crowded combat, regional conflict, and recovery are
  measured in native gameplay with bounded workloads and readable presentation.

Unit and schema checks can support these cases. They cannot establish native
combat feel, physical travel, visual quality, or complete campaign compatibility
without the corresponding Minecraft execution and review.
