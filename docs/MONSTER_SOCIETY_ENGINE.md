# Monster Society Engine — experimental ecology foundation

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
