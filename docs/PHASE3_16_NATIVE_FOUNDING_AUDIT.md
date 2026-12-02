# Phase 3.16 native founding audit — first inventory

The exact-source [inventory run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46919530802)
completed successfully for `d832e0fadc9f7ecf9592a559798cf6d017b5e35b`.
The pins are SLHS 1.0.11 and SLR 1.3.3 in pack.lock.json. The inventory selected
17 SLHS and 28 SLR classes. It establishes signatures and symbolic references,
not full control flow, runtime behavior or complete coverage.

| Native path | Observed contract and integration implication |
| --- | --- |
| NpcGuildBootstrap.initialize | captures initial world day, enumerates guilds, ensures definitions and invokes CanonicalHunterRegistry.ensureCanonicalHunters |
| NpcGuildBootstrap.processGuildBatch / ensureDefinition | processes pending definitions and creates guilds via GuildSavedData; native profile identity/affiliation must remain authoritative |
| NpcGuildBootstrap.repairCoreGuilds | periodically calls ensureDefinition; founding names and definition IDs need a persistent repair-compatible mapping |
| NpcGuildBootstrap.finalizeIfReady | ensures native Hunter profiles, invokes canonical registry again and runs population migrations; skipping only initial canon registration is insufficient |
| IndependentHunterPopulation.ensureBatch / createProfile | native independent creation; existing LifeFamilyFactoryMixin adopts eligible adults before native profile construction; preserve UUID/name on adopted-family path |
| HunterProfileBootstrap.ensureHunterProfile / reconcileAffiliations | native guild-member profile adoption and affiliation repair; no replacement roster owner |
| CanonicalHunterRegistry.ensureCanonicalHunters | sets canonical identity, national status, named guild, world rank, level, potential and power; generic role alternatives must precede any suppression |
| CanonicalContactManager / CanonicalRulerVesselAI | candidates for role, quest/contact and vessel behavior review |
| HunterSocietySavedData | exposes allProfiles, allHunterProfiles, allPlayerProfiles, getSimulationCycle, isWorldAgeInitialized, load/save |
| GuildSavedData | native guild owner and roster; empty guild set required for founding configuration |

The existing PowerSettingsClient.stageCreation and CountryClient.stageCreation
use an exact-world, exact-owner local draft, with a fresh-level check. The new
society handoff uses the same pattern and the existing native saved-data mixin.
No client screen currently stages a society draft. Do not enable original mode
until actual original roster and all repair/migration paths have been tested.

Remaining audit: definition registry and nested definitions, complete callers
of canonical methods, native name selection, seed/UUID assignment, world-age
history generation and vessel/contact consumers. Inspect detailed call flows
before changing behavior. Confirm actual ordering of LevelEvent.Load and native
bootstrap during client creation, not just source signatures. Existing worlds,
including empty loaded native saves, must never be initialized from a new draft.

## Follow-up inventory

The next inventory includes nested definitions and classes whose classfile symbols
refer to known founding paths, even if their class names do not match bootstrap
keywords. These are candidate references, not proof of runtime invocation. The
bounded disassembly and candidate caps are reported explicitly. No canonical
registry suppression or replacement is activated on this branch.

## Expanded inventory results

[Run 46921693459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46921693459) passed against affe20b. It selected 56 SLHS and 35 SLR classes, with 28 SLHS reference candidates and no reported class-cap omissions. Candidate substring matches do not establish invocation; symbolic references confirm the operator command's restoreRevivedAffiliation also calls ensureCanonicalHunters. The native registry exposes definitionsFor(long), officialDefinitions(), core definition predicates/floors and a 16-field immutable NpcGuildDefinition record. HunterNameGenerator exposes generateUnique overloads and country normalization. The native guild definition projection uses these verified fields without hooking or replacing the registry. The complete canonical name set, additional role/vessel paths and historical effects still require verification; do not enable original worlds on this basis alone.
