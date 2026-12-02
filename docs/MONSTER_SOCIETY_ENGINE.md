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
