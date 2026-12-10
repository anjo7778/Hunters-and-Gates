# Monster Society Engine

## Current implementation — Revision 9

The engine connects native gate escapes, persistent ecology, physical colony
representatives, faction strategy and native Hunter Society response. Native
Hunter Society continues to own Hunters, team selection, combat injuries,
operation records and rewards. The implementation uses the existing pinned
Minecraft 1.21.1 / NeoForge pack and independently authored code and geometry.

### Runtime flow

1. The pinned native gate-break manager tags an actually spawned escaped mob.
   The engine records that exact incident and creature UUID. Chunk unload and
   an entity disappearing from the local scan are not deaths.
2. A healthy, idle, loaded survivor may enter the colony census after two world
   days, with no nearby player, mount, leash or combat target. The transfer
   adds exactly one existing creature. Its original UUID becomes a persistent
   tombstone before the native body is retired; stale transferred or confirmed
   dead originals are rejected during entity admission. Damaged originals remain
   native bodies.
3. Population growth spends finite resources. Species have different maturation,
   reproduction costs and cadence. Lone biological survivors can forage but
   cannot invent breeding partners. Undead and demons recruit only from actual
   opposing casualties and paid supplies. A loaded 3×3 terrain survey can replace
   the initial seed-derived habitat estimate.
4. Earned development creates a living colony core. Nearby players can encounter
   that core and conserved sentries, with separate models for all eight species,
   local patrol, melee, species abilities, visible threat sharing and low-health
   retreat. Native combat samples from the actual transferred creatures determine
   automatic bodies' base attributes; no extra gate-rank power curve is invented.
   Sources that implement attacks in custom procedures and expose a zero attack
   attribute use the existing species/role damage profile instead of becoming
   harmless. Positive native damage samples retain their measured scaling.
5. A mature colony can promote an existing guard into a rare exceptional
   individual. That identity can be physically encountered, wounded, released,
   killed and succeeded. Projection never leaves a second copy in the home roster.
6. Factions scout, reinforce, negotiate, share compatible resources, raid and
   occupy territory. A conquering expedition's surviving guards become its
   garrison; supplies and tribute are debited and credited in the same simulation.
   Founder identity remains immutable while territorial control can change.
7. Actual sightings and native response activity reveal reports to the
   Association. Its public cards use witnessed territory, confirmed casualties
   and actual deployed Hunter identities. Hidden colony population is diagnostic
   data, not public intelligence.
8. The original native response manager remains responsible for fighting and
   settling its incident. Its target set includes loaded descendants beyond the
   original local scan. Lawful additional guild members can reinforce SS+
   responses. Original and expanded destinations both respect country policy.
9. Crisis phases follow recorded events and current managed threats: breach,
   infestation, evacuation advisory, regional disaster, containment, reclamation,
   recovery and resolution. Population loss can produce containment; renewed
   pressure can break it. Clearance requires the tracked native sources and all
   linked colonies, travelers and physical leases to be clear. A native response
   acknowledgement and a three-day recovery watch precede final resolution.

### Physical and strategic ownership

A living core is the colony's existing leader. Accepted native damage is saved
as integrity, including fractional damage when a native source has much greater
health than the strategic scale. Repairs spend real colony supplies. Destroying
that core kills exactly the leader. Surviving residents are recorded as diaspora,
with faction, species, carried supplies and any exceptional survivor preserved.
Active sentries and expedition members remain accounted for until settlement.
Departure is not reported as a monster kill.

Ordinary sentry wounds and identity persist across release and actual world
rejoin. Exceptional sentries keep a separate injury profile keyed to the real
exceptional identity. A new lease UUID rejects stale callbacks. Paid offscreen
healing applies only when the survivor is at home. Active combat prevents routine
observer/age retirement from making a fighting representative disappear.

The local model is intentionally bounded: one sentry and one living core per
represented colony, at most 16 sentries and 16 cores worldwide. Occupying armies,
workers and young remain simulated cohorts. Diaspora is a preserved departure
ledger: those survivors leave the managed territory census; this revision does
not physically migrate or resettle them. Nests and settlements are living entity
models with collisions and damage, rather than arbitrary block stamping over
player builds.

Native Hunter operation rewards, injuries and reputation remain owned by Hunter
Society. First-party colony sentries and cores add no item or XP drops. Native
survivor transfer preserves census and combat attributes, not the original
concrete entity class's loot table or equipment. Untransferred original monsters
continue to use their native combat and drop hooks.

### City and history integration

Detected incidents and witnessed expansion areas are sent to the existing
`CityLifeService.observedGateBreak` / `resolvedGateBreak` interface when the city
lane is installed. That owner handles civilians, emergency workers, shelters,
road closures and recovery. The optional adapter does not invent civilian
counts, teleport residents or claim that buildings were reconstructed. Without
that lane, the Association still issues actual threat reports and evacuation
advisories; physical civilian evacuation is a dependency, not a second simulated
city system in this branch.

The adapter verifies the city's saved acknowledgement and retries a silent
callback when city infrastructure is not ready. A real clearance followed by
new escapes gets a persisted evacuation episode, with prior episodes closed
before the new one opens; containment setbacks retain the current episode.

Each incident retains a bounded factual event history and stable event IDs for
history/news integration. Sequence records ingestion order; a delayed ecological
fact retains its original world day. External observations have a saved clock
watermark so catch-up work cannot retrospectively reinterpret a newer native
response. Debug-founded colonies never acquire fabricated native provenance.

### Commands and normal play

Normal ecological origins come from native gate escapes. Integrated-world-owner
commands remain available for controlled diagnostics:

- `/hgmobs status` — census, local factions, missions, exceptional history,
  gate-backed crisis state and displaced survivors.
- `/hgmobs found <species>` — explicit nine-member diagnostic colony. Species:
  `insectoid`, `goblin`, `orc`, `undead`, `dragon`, `fungal`, `demon`, `beast`.
- `/hgmobs project` — physically reserve an existing local guard.
- `/hgmobs core` — show the existing developed local living core.

Debug colonies do not become public gate incidents. There are no new natural
spawn placements or automatic fantasy overworld spawns without a verified gate
origin. Physical projection is disabled on Peaceful. Runtime terrain reads use
loaded chunks and bounded collision checks; production does not purchase chunk
tickets for colonies or responses.

### Persistence and capacity

Inner checkpoint schema 9 reads schemas 1–8. The outer SavedData envelope remains
schema 1. Unknown, invalid or foreign-seed state is preserved read-only. The file
stores the partial daily cursor, census, diplomacy, expeditions, occupations,
exceptional history, injuries, core damage, terrain surveys, diaspora, native
source identities, observed areas and crisis history together.

| Limit | Value |
|---|---:|
| Colony regions | 1,024 |
| Region width | 256 blocks |
| Daily scheduler visits per server tick | 16 |
| Physical sentries / living cores | 16 / 16 |
| New physical admissions per sweep | 2 every 40 ticks |
| Faction relations | 2,048 |
| Exceptional historical generations per colony | 4 |
| Native breach incidents | 128 |
| Retained original native creature identities | 2,048 total; 128 per incident |
| Confirmed casualty identities | 2,048 |
| Retained crisis events | 24 per incident |
| Saved response identities | 32 per incident |
| Native coalition roster cap | 24 |
| Checkpoint byte ceiling | 4,000,000 |

A saturated simultaneous-history fixture demonstrated that the former 1 MB
ceiling was insufficient. The new ceiling covers that case without silently
truncating creature identities or event tombstones. Full ledgers decline new
admissions rather than overwrite historical ownership. This is ordinary Minecraft
SavedData durability, not cross-file crash atomicity.

### Verification record

Revision 8 passed its build, native GameTests, optional-Hunter-Society-absent
run, rendered client smoke and compatibility workflow. Revision 9 adds focused
coverage for conserved conquest and withdrawal, exact native survivor transfer,
physical exceptional death, core collapse and survivor accounting, strict
malformed-field rejection, maximum simultaneous histories, delayed factual
history, stale source rejection, actual retreat movement, native coalition and
clearance ownership, all species renderers, public Association cards and a real
save/disconnect/rejoin of an injured production sentry.

The historical saturated schema-9 fixture round-trips 1,425,470 bytes. Schema 12
also preserves bounded group knowledge and every retained elite objective
history; the combined capacity fixture exceeds the former 4 MB ceiling. Its
finite checkpoint ceiling is 8,000,000 bytes, with strict oversize rejection and
exact round-trip checks for both ledgers. Schema 12 additionally separates native
elapsed observation/delivery/departure ticks from Living Time ecology dates;
its combined capacity fixture round-trips 6,342,452 bytes. The conservative
current serialized upper bound is 6,574,581 bytes, including maximum modified-UTF
incident names. Historical schema-10/11 data retains its original timestamps and
strict legacy checks during migration.
The 360-day / 1,024-region simulation fixture retained 30,182 managed members in
a 349,556-byte checkpoint before adding the fixed-size civil episode field.
These are bounded Java simulation measurements, not Minecraft FPS or a human
acceptance playtest.

[PR #39](https://github.com/anjo7778/Hunters-and-Gates/pull/39) records candidate
commits, exact run totals, completed CI results and rendered evidence. Its required
workflows build the full pinned pack, run native GameTests with and without the
optional Hunter Society dependency, and verify actual rendered client frames and
world save/disconnect/rejoin.

## Historical implementation notes

The following sections record earlier iterations and their limitations at the
time. The current behavior and limits are described above.

# Revision 1 — experimental ecology foundation

Status: first-party Phase 6.8 prototype; not a release or a physical invasion.
This branch does not require any of the six reference mods, copy their source
or assets, modify the pack lock, or create competing Hunter Society identities,
items, rewards, gates or combat loops.

## Implemented slice

The Java 21 domain model has eight provisional species profiles: insectoid,
goblin, orc, undead, dragon, fungal, demon and beast. Values are prototype
balance parameters rather than claims about real monster biology or the
reference mods. Each colony has a stable identity, a 256-block abstract
region, one leader, workers, guards, juveniles, resource stock, renewable
habitat stock and earned development stage. Juveniles mature into workers or
guards. Reproduction spends supplies and respects population/carrying capacity.
Undead and demon reproduction is intentionally disabled until compatible
species-specific mechanics exist. Not all species expand.

Each elapsed overworld game-time day advances bounded work in sorted region
order. A founding command seeds nine abstract creatures and a finite initial
stock, not a gate event. Colonizing species can transfer existing adults and
stock to an unoccupied cardinal region if mature and sufficiently resourced.
Habitat capacity of a new region is modeled, not sampled from Minecraft
terrain. No structures, real entities, drops or block changes are created.
Starvation can reduce populations; extinct records reserve their region.
Development stages are resource/time-based milestones, not physical mutations
or exceptional combat abilities. No separate player RPG System exists here.

The prototype uses at most 1,024 colony records and 16 scheduler work units per
server tick (including day boundaries; codec ceiling 256,000 bytes). The model
does not load chunks or use wall-clock time. Only abstract colony records are
advanced. It persists the completed day, unfinished cursor, population, supplies
and region IDs together with a schema version. Corrupt/unknown checkpoints
are preserved read-only; the server refuses a mismatched world seed. This is
normal SavedData persistence, not a multi-file crash-atomic guarantee.

## Owner-only test commands (unverified Minecraft integration)

After this candidate is built and verified in a disposable singleplayer world:

- /hgmobs status — display aggregate ecology and the local region if present.
- /hgmobs found insectoid — seed a test colony in the current overworld region.
- Other species: goblin, orc, undead, dragon, fungal, demon, beast.

A new or existing world is dormant until the integrated world owner explicitly
founds a colony. No automatic outbreaks, physical spawning or destructive
behavior are enabled. No command gives XP, items or money. The clock is
overworld game time divided by 24,000, independent of time-of-day commands
and the native Hunter Society daily pass. For integration, coordinate the
shared clock/committed-cycle policy with the existing society scheduler.

## Local verification

The exact domain source and standalone assertion harness compiled with
OpenJDK 21 and passed locally:
- growth, development, territorial expansion, population/resource bounds;
- byte-identical 120-day outcomes across different work budgets and a
  checkpoint decode after every single-work-unit step;
- negative coordinates, noncolonizing species, disabled undead births,
  dragon capacity, malformed/future/truncated/oversized checkpoint rejection,
  replay/rewound clock and future founder handling;
- 1,024-region cap and checkpoint bounds.

The JUnit adapter invokes those same three scenario groups. The Minecraft
SavedData/event/command bridge still needs exact-pack compilation, real-world
save/rejoin, owner and optional-dependency tests. Do not publish or change
the active pin based only on the local Java assertions.

## Reference policy and follow-up

The uploaded JAR metadata identifies Sculk Horde as Apache 2.0, Folkhold
Core/World as MIT, SmartBrainLib as MPL 2.0, and Hivemind Below and Spore as
All Rights Reserved. This slice is independently authored: only high-level
ecology and simulation concepts were used. No reference binaries, decompiled
classes, copied code, models, or textures are committed. If adapting upstream
code later, verify the exact version and individual file/asset permissions,
retain applicable attribution and license obligations, and avoid copying
restricted implementations.

The next milestones are species-specific resources/terrain suitability and
ecological competition; persistent cohorts and exceptional individuals;
actual local creature AI and safe entity materialization; strategic faction
intelligence, memory, diplomacy and warfare; authorized native gate origins;
Hunter Association detection/coalitions, containment and reclamation; UI,
conserved loot/injury outcomes, and long-run performance/native verification.
A prototype abstract colony is not a real monster civilization, hive, outbreak,
physical city disaster or completed Phase 6.8. Coordinate with the Phase 4
city/transport lane, Phase 3.16.10 raid simulation and Phase 6 content lane.

## Revision 2 — resource suitability, faction lineage and border memory

The original six-JAR reference study remains conceptual; no new dependency
or third-party source/assets are included. This revision adds five abstract
seeded habitat categories (verdant, open, rocky, arid, blighted), per-species
suitability (80–125%), and resource descriptions (food, biomass, essence).
Suitability affects renewable stock and reproduction capacity. Expansion
avoids the least suitable habitats. These are modeled values, not sampled
Minecraft biomes, real item harvesting or implemented infection.

Every new founder has a stable faction ID. Its new colonies inherit that ID
and transfer existing adults and supplies. Different species in neighboring
regions may encounter one another every seventh day if inherently hostile
(fungal/undead against other species) or short on resources. This is a
provisional bounded border-skirmish rule, not the advanced raid combat
engine or full diplomacy. One ordered visit resolves each eligible unordered
adjacent pair once. An armed clash requires both sides to have guards and
two supplies, consumes two supplies per side, and causes one guard loss.
Otherwise contact only raises alert. Alert decays daily, changes juvenile
guard assignment at higher levels, and can postpone new territorial expansion.
Each colony records its faction, current alert, cumulative contacts, guard
losses and latest rival faction/day. Same-species colonies do not clash in
this revision. Independent species are not forced into a single global hive.

The inner checkpoint moves to schema 2, while the existing SavedData envelope
remains schema 1. Existing inner-schema-1 colony records, IDs, resources,
development and cursor survive migration; because the old format did not
record ancestry, each existing colony is conservatively treated as a separate
founder, without invented kinship or historical contacts. Future/invalid data
remains read-only. Validate faction roots, species and founding date, rival
references, contact chronology and bounds on decode. No real-world clock,
chunk loads, spawning, rewards or terrain changes are added. Fixed coordinate
ordering is deterministic but can bias contested expansion; a later strategic
planning/intent phase should address that. The status command includes local
habitat, resource, faction and memory information.

Local Java 21 regression groups passed on the exact domain and assertion
source blobs: the original three groups plus neighboring-faction conflict,
alert decay, faction inheritance, distant-colony isolation, deterministic
interrupted border encounters, schema-1 migration and invalid-memory
rejection. Two native GameTests are added for the Minecraft NBT adapter:
pending-work save/load and corrupted-state quarantine; their execution and
the changed status command still require exact-pack CI. This is not a full
world restart/rendered client result. The active pack remains unchanged.

## Revision 3 — specialized guard assignments and exceptional individuals

The previous revision's branch push and draft-PR full verification and
compatibility workflows passed (commit 9622da0). This revision builds on that
abstract ecology without adding creature entities, spawning, or a second
combat engine.

Existing guards are partitioned into scout, defender, striker and exceptional
assignments. Species preferences and alert determine the current ordinary
assignment counts; the counts sum to the actual guards and are derived rather
than stored as a second population. The assignments contribute differently to
the existing bounded border-skirmish rating. This is not individual movement,
targeting, scouting missions or physical combat AI.

A mature stage-3 colony at least 28 days old, with four guards and a reserve
of twice its population plus 24 resource units, has a deterministic rare
opportunity on every seventh day. The seeded draw is one in twelve eligible
opportunities, not a promised rate across all colonies. Promotion consumes
24 abstract resources and marks one already-existing guard as exceptional:
it neither creates another creature nor automatically promotes the whole
species. A stable derived UUID and species-specific trait label identify it.
The initial traits are brood sentinel, tribe champion, war captain, death
warden, ancient guardian, adaptive mutant, abyssal vanguard and apex predator.
They affect the abstract combat rating only, not actual powers, models, loot,
or Hunter ranks. The exceptional guard remains with its colony during
expansion and is included in its guard count. Border casualties may kill it;
starvation that eliminates all guards kills it as well. Its historical
identity and death day remain. This revision allows only one lifetime
exceptional record per colony, without succession or resurrection.

The inner checkpoint moves to schema 3; the native SavedData envelope stays
schema 1. Schemas 1 and 2 remain readable; missing elite records migrate
without fabricated histories. Validate exceptional identity, species trait,
emergence age, chronology, development stage and living guard ownership.
The owner-only status command shows current role counts and exceptional
identity, emergence and death. Future schemas remain rejected.

The Java 21 standalone assertions passed for the exact domain and test
source blobs (including the prior four groups). The fifth group tests
naturally emerging exceptional guards, different work budgets and repeated
codec reload, resource and population conservation during promotion from
a schema-2 fixture, specialization partitioning, unique species identities,
starvation death, no respawn and malformed death chronology. One additional
native GameTest covers the schema-3 NBT adapter with a real evolved abstract
colony; it and the modified command await exact-pack CI. The 28-day minimum
and trait ratings are provisional balance values, not evidence of physical
monster abilities or a completed M3. The next work should address true
individual AI, multiple generations and elite succession, persistent
faction decisions/operations, and physical/offscreen integration. Do not
publish or change the pack pin before the required native and rendered tests.

## Revision 4 — exceptional succession and intra-faction logistics

Revision 3's branch and PR native/rendered verification and compatibility
passed on e38bd771. The new domain model retains a dead exceptional individual's
identity and can promote a different existing guard after at least 21 days.
It still requires the ordinary stage, age, guards, supplies, weekly rare draw
and actual promotion cost. A living elite cannot be replaced; a fallen one
cannot be resurrected. The provisional storage policy retains at most four
lifetime exceptional generations per colony (one active at most); at this cap
new promotions stop, rather than discard history or reroll an identity. This
is a bounded prototype restriction, not the final long-lived civilization
policy. Exceptional traits remain abstract combat values.

On the existing weekly contact pass, living adjacent colonies of the same
faction can share compatible resources. A donor retains a reserve of three
units per member; the recipient must have less than two units per member.
The transfer is limited by the donor's surplus, recipient need/storage and
12 units per pair. Debit and credit occur in the same deterministic work step.
Independent same-species colonies do not receive these transfers. This adds
real intra-faction cooperation to the abstract model, not physical cargo,
long-distance logistics, diplomatic alliances or individual AI.

The inner format is now schema 4, the outer Minecraft envelope remains 1.
Schemas 1–3 remain readable, with any schema-3 elite becoming the first
preserved generation. The codec validates count, identities, species, age,
death order, succession delay, and at most one living final guard. The byte
limit rises to 768,000 to accommodate bounded multi-generation records.
The owner status command lists the local history. No terrain modification,
entity materialization, new dependency, loot or external world event is added.

Local OpenJDK 21 compiled the exact domain source and standalone assertions;
all six scenario groups passed. New cases cover delayed succession from
schema 3, distinct identities, conserved guard populations, retained history,
invalid chronology, generation cap, bounded donor/recipient conservation,
unrelated colony exclusion and deterministic resume. The native GameTest
suite includes a schema-4 two-generation NBT fixture and updated natural
emergence round-trip. New native/command integration awaits exact-source
CI. No release or installed pack change. Continue with individual behavior,
long-range persistent faction operations and verified physical integration;
do not describe M3–M10 as complete.

## Revision 5 — autonomous scouting and reinforcement expeditions

Add a first-party MonsterExpeditions ledger to the existing bounded ecology
scheduler. Mature colonies at least 28 days old can dispatch a two-guard
group on eligible days (day modulo 14 equals 3), with sufficient supplies,
at least six ordinary guards, and no high-alert departure. Prioritize an
eligible needy member of the same faction within two straight cardinal
regions; otherwise scout an adjacent region if an ordinary scout assignment
exists. This is a small abstract tactical objective model, not a full
military planner or actual pathfinding. Each origin has at most one mission
and retains only its latest mission/outcome; a subsequent departure replaces
that report. The next revision should add deeper intent and historical
operation records. Neighboring colonies are evaluated using their committed
state in deterministic coordinate order, not simultaneous snapshots.

Dispatch removes two existing ordinary guards from the home defense roster
and pays four abstract resource units per region of travel upfront, enough
for the round trip; no refunds for unused travel. Home births reserve
returning guard capacity; reinforcements also respect the destination's
capacity and outstanding travelers. Aggregate population counts travelers
exactly once. No champion is dispatched. Each outbound and return leg takes
one world day per abstract region. On arrival, scouts record an observation
(empty, extinct, ally, rival); completed recent empty observations can
prioritize future expansion, still subject to live eligibility. No actual
scout entity, biome sampling, combat, or movement is claimed. A reinforcement
delivers existing guards only if the target is still eligible, otherwise
returns to its origin. A group returning to an extinct origin is recorded
as dispersed and leaves the managed population, not falsely recorded as
confirmed kills or used to resurrect the origin. This iteration does not
simulate intercepting travelers or attacks on rival territory.

The inner checkpoint advances to schema 5 (outer NBT schema stays 1).
Schemas 1–4 migrate without invented expeditions. The new ledger persists
mission identity, target, kind, phase, departure/transition day and observed
status/day; validates route, chronological consistency, ownership, active
population capacity, faction eligibility, bounded count and duplicate
origins. One mission per existing colony bounds ledger size. All changes
commit in the same deterministic daily work step and normal SavedData.
Owner status displays active travel totals and local latest mission details.

OpenJDK 21 compiled the exact domain, expedition ledger and standalone
assertion sources; all seven scenario groups passed. New tests exercise
schema-4 migration, departure cost, two-day delivery to a distant allied
colony, conservation and home defense removal, extinct-destination return,
independent-faction exclusion, arrival-only scouting, bounded replay,
invalid chronology and byte-identical interrupted resume. A separate
natural insectoid seed-0 probe found two traveling guards by day 31.
A native GameTest checks NBT persistence/resume of that natural active
mission, pending exact-source CI. No new mods, gate events, entities,
world generation, actual attacks or installed-pack changes. Continue with
organized hostile operations, ecology/terrain integration and individual
physical AI; this increment does not complete M4–M9.

## Revision 6 — organized abstract raids and defensive responses

Revision 5's exact branch build/native/rendered verification passed on
d941d36 (run 46794382163), and compatibility passed (46794387482).
This revision extends the existing expedition authority. After allied aid
selection, a mature stage-3 colony with at least 12 ordinary guards may
dispatch four existing guards against an adjacent hostile rival reported
by its latest completed scout expedition within 28 days. Departure still
requires age, a low-alert home, the existing eligible day, adequate supplies
and home defense reserve. It consumes eight abstract supply units for the
round trip. No champion or free army is dispatched. Non-hostile same-species
colonies remain outside this raid policy.

On arrival, recheck the actual target and hostility. Stale intelligence,
extinction or an unavailable origin cancels the attack and returns the
group. Both regions must have committed their daily ecological state before
combat. A later-coordinate target resolves an ENGAGING mission on its own
bounded visit; an already updated target resolves on the attacker's visit.
The ordered daily cursor and saved phase prevent replay. This remains an
ordered simulation, not simultaneous world-wide planning.

Combat uses at most three abstract exchanges, with guard numbers, defender
specialization, exceptional defenders, development, alert and abstract
habitat suitability. A group withdraws after two attacker casualties or
a limited defensive disruption. A successful raid can remove up to six
existing target supply units; it does not mint or transfer loot. Each
defender casualty debits the target roster and can kill a real tracked
exceptional defender. Surviving attackers are the only returning guards.
Both colonies become more alert. Workers, leaders and territory ownership
are not directly attacked or transferred in this slice. A group returning
to an extinct origin is still recorded as dispersed, not confirmed killed.
The result is a bounded preliminary model, not full individual or loaded
combat parity. It is distinct from the future Hunter Society tactical engine.

The inner checkpoint moves to schema 6, with schemas 1–5 still readable.
Persist scouting age, engagement phase, actual attacker/defender casualties,
outcome and resource disruption. One latest completed raid per origin is
retained separately from the latest expedition and validated on load,
without a second roster or reward owner. This is bounded recent history,
not an unlimited archive. The owner-only status command exposes these
diagnostics. No block writes, live entities, physical territories, gates,
third-party dependencies or pack changes.

OpenJDK 21 compiled the exact domain/expedition/assertion sources locally;
all eight scenario groups passed. The new tests cover real scout-to-raid
selection in mature legacy ecology fixtures, four-member conservation,
both coordinate directions, pending engagement reload, successful
disruption and repelled attacks, exact resource and casualty debits, stale
intelligence cancellation, exceptional death, last raid persistence and
invalid checkpoint rejection. The prior seven groups remain passing.
A new native GameTest covers the real NBT adapter with a pending battle
and completed report; its execution awaits exact-source CI. Additional
work is needed for large-scale campaigns, actual territorial takeover,
individual AI, physical materialization and gate/Association integration.
Do not promote this abstract warfare slice as a physical monster invasion
or a completed release.

## Revision 7 — autonomous monster faction diplomacy

This increment adds a bounded first-party MonsterDiplomacy ledger, initially
for goblin and orc factions, including independent factions of the same
eligible species. Other species retain the previous interaction policy.
The first real eligible border meeting creates a bilateral relation with
a stable pair of founder IDs. An eligible pair meets at most once per
seventh world day, even when it has multiple shared borders. The record
preserves first/latest meeting days, count, bounded trust and cumulative
supplies shared. Three consistently peaceful meetings earn cooperation;
persistent unmet scarcity can build wariness and hostility. Trust is
bounded to -6..6; these are provisional abstract decision values, not
player-facing RPG levels or a claim of actual negotiations/animation.

Cooperating factions can share compatible food resources through the same
conserved supply-transfer helper: preserve the donor reserve, debit and
credit the actual stocks, cap transfer at 12 units and never merge faction
identities. A successful transfer may build trust; scarcity without aid
can lower it. No separate trade currency, automatic global alliances,
distant telepathy or invented deliveries. Different-species negotiable
factions do not engage in border combat unless hostile and experiencing
scarcity; an organized raid requires a hostile relationship at departure
and resolution. Same-species armed conflict remains disabled. Meetings
are based on committed daily colony records and remain coordinate ordered;
this is not full simultaneous strategic planning, explicit treaty
negotiation, diplomacy with humans, territorial conquest or live NPC AI.

The inner checkpoint is schema 7 (outer NBT envelope remains 1). Schemas
1–6 remain readable without inventing past diplomacy. The ledger caps
records at 2,048 and total checkpoint bytes at 1,000,000; validates root
ownership, eligible species, symmetric key uniqueness, contact dates,
bounded trust, counts and resource totals. A full relation ledger does
not fabricate further relations; existing ones remain. Owner debug status
shows the global relation count and up to six local faction relations.

OpenJDK 21 compiled the exact domain/expedition/diplomacy sources and all
nine standalone regression groups passed, including every prior case.
New cases exercise naturally earned cooperation and aid, sustained scarcity,
hostile border encounters, separation of independent factions, distant
exclusion, once-per-pair meetings, exact compatible resource transfer,
schema-6 migration, malformed records and byte-identical interrupted
save/reload. A new native GameTest exercises the actual NBT adapter with
a cooperative relation and partial work; full Minecraft verification of
this increment remains pending. No new dependencies, assets, physical
entities, gate integration, block changes or pack changes are introduced.

## Revision 8 — first physical guard integration and observed regional reports

Revision 7's branch build/native/rendered and PR workflows passed
(46797426983, 46797435163); compatibility passed (46797434996).
The new inner schema 8 stores a bounded physical-presence ledger alongside
the existing population. Each projection reserves one ordinary guard from
its colony, never a champion. A lease derives a unique UUID from the colony
and a monotonic serial. At most one projection per region and sixteen
worldwide are admitted. Traveling and physical guards reserve capacity
against births and reinforcement arrivals, and both count exactly once in
the total population. Old schemas migrate without invented guards or
reports. Settlement accepts only the matching active lease; stale or
replayed death/release callbacks cannot alter a replacement.

The native candidate registers an explicitly noSave/noSummon colony guard
entity, with provisional species/role health, attack, speed and armor,
ordinary melee targeting of players and native Hunters, and low-health
retreat conditions. A placeholder vanilla humanoid model and zombie
texture are used only for the prototype; this is not the final monster
art or abilities. The integrated world owner may use /hgmobs project in
an existing local overworld colony on a non-Peaceful world. It attempts a
safe nearby loaded spawn, returns the reserved guard on failed admission,
and does not create natural spawn placements, chunk tickets, loot tables
or XP awards. Ordinary native combat and navigation still need actual
gameplay validation. The runtime returns surviving guards to the abstract
pool when they are removed without death, leave the region, lose their
nearby observer or reach 6,000 ticks. An observed death removes the guard
and raises alert. On a fresh server session surviving noSave leases are
recovered exactly once. A surviving guard whose colony is extinct leaves
the managed population; no resurrection. Ordinary aggregate guards are
not persistent individual health/appearance records after release.
This remains ordinary world-save persistence, not cross-file crash
atomicity.

The server records a sighting only from a live admitted guard with a
nearby owner's actual loaded-terrain line of sight. Save the coordinates,
ecology day, lease identity, count of witnessed projections and confirmed
defeats. Repeated observations of the same lease do not create another
record. The owner's Association page exposes up to twenty actual test
reports and their country mapping. No hidden colony strengths or public
gate disaster claims are fabricated. Releasing or defeating one guard
does not declare a territory reclaimed. Real gate breach origins,
automatic Association response and coalition dispatch, native gate
settlement, evacuation and Jeju-style world crises are still open work;
the test sighting is only a first integration step.

OpenJDK 21 compiled the exact domain, expedition, diplomacy, presence and
assertion files. All eleven standalone regression groups passed. The new
cases cover reserve/return/death, stale and duplicate lease rejection,
restart recovery, observed counts, active-lease capacity across ecology
updates, schema/byte bounds and species/role profiles. A 360-day stress
test with 1,024 regions and sixteen reserved guard records finished with
30,415 abstract monsters and 215,842 checkpoint bytes, byte-identical
between 17- and 32-unit scheduler partitions with periodic reload.
These measurements are Java simulation evidence, not Minecraft FPS or
native physical capacity evidence. Two new GameTests exercise the actual
registered entity/damage settlement and the native NBT observation
adapter; exact-pack compilation, native execution, rendered tests, actual
pathfinding/retreat, owner command and full save/rejoin verification remain
pending. The candidate is dormant until explicitly seeded and projected
by the world owner. Do not release or claim M1–M10 complete. No dependency,
third-party asset or active pack pin changes.
