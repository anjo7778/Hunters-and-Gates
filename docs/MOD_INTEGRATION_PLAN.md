# Additional mod integration plan

Research snapshot: 2026-11-30. Target: Minecraft 1.21.1, NeoForge 21.1.259, Java 21.
This is a candidate register and integration order, not an installation manifest.
The current eight-mod pack in `pack.lock.json` selects seven third-party mods
plus the published Hunters & Gates `0.5.0-alpha.3` civic UI release, retaining
the completed society implementation. Expanded
Phase 3.1–3.15 is complete within its alpha acceptance boundaries; see
[PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md) for the release, exact-source
evidence and active-pack checks. The candidate research below retains its
November 30 snapshot. None of these additions is activated by this document;
version availability does not prove pack compatibility. Lost Cities now has the
optional Phase 4.1 development adapter under renewed shutdown validation; it remains outside
the active pack.

## Workstream boundaries

- **Phase 2 — combat, appearance and movement:** Epic Fight/WoM integration,
  movement, weapon mappings and renderer compatibility. Power visuals can proceed
  in the separate resource-pack workstream with stable effect identifiers.
- **Phase 3 — hunter society:** stable hunter identities, coherent power profiles,
  hidden potential, training/reawakening, persistence, actual ability AI, native
  squad coordination, public registered ranks and abstract countries. Existing
  Hunter Society guilds, careers, contracts, raids, native equipment/economy and
  emergency operations are retained and tested here. The completed 0.5 expansion
  adds functional life, academy, relationship, civic and commerce services around
  those native owners. See [PHASE3_ACCEPTANCE.md](PHASE3_ACCEPTANCE.md) and
  [PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md).
- **Phase 4 — living world and gates:** cities, civilians, commerce, transport,
  physical Association/guild facilities, expanded contracts and new gate
  encounters. This adds city/content integration around the retained native
  operations. Installing content does not automatically connect NPC schedules,
  rewards, economy conversion or gate lifecycles.

SLR remains the owner of player progression and native skills. Human NPC growth
ends at X; rarity, power family and hidden potential remain different concepts.
See [ROADMAP.md](ROADMAP.md) and [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md).

## Country-linked city foundation — shutdown validation reopened

Lost Cities `1.21-8.4.8` is now hash-pinned for the optional city runtime, used with
the full-pack development fixture. The adapter connects its native city generator
to the existing country, capital and regional footprints. **Physical cities** is
default-off and applies only during creation of an explicitly opted-in new world.
The exact world path and owner authorize activation before generation; existing
worlds receive no retrofit. Native buildings and local streets are the first
scope. Intercity highways, connected road graphs, vehicle operation, railways,
interiors and civilian services retain their separate acceptance requirements.

The [adapter record](LOST_CITIES_ADAPTER.md) documents the precise JAR, license,
profile, optional-class loading boundary and native generation lifecycle. The
[Phase 4.1 acceptance record](PHASE4_CITY_ACCEPTANCE.md) records the historical
source/native/absence/compatibility gates, baseline rendered client, seed-9 real
save/rejoin and strict seed-3/23 independent-world comparisons. Repeated final
checks reopened shutdown acceptance; the cleanup/drain corrections must pass the
complete original gates before closure. Complete selected
city footprints and their one-chunk rims passed original-terrain support scans,
with actual water, native grades and structure exclusions recorded. The conservative
terrain survey can reject unsuitable logical sites; this is not a guarantee of
a physical city at every planned location. Historical first-generation evidence
remains in [PHASE4_CITY_VERIFICATION.md](PHASE4_CITY_VERIFICATION.md).

The existing Hunter Society and expanded Phase 3 contracts remain regression
requirements. No release manifest, lock pin or active `0.5.0-alpha.3` pack is
changed by this development integration.

## Requested mods

All linked candidates have an official Minecraft 1.21.1 NeoForge listing.
The identifiers link to the exact discovered release where available; they are
candidate references rather than claims of completed gameplay testing. The Lost
Cities row additionally links its separate reviewed development pin; the other
rows remain the original research register.

| Mod | Verified candidate | Intended stage and integration decision |
| --- | --- | --- |
| The Lost Cities | [8.4.8, CurseForge file 9730707](https://www.curseforge.com/minecraft/mc-mods/the-lost-cities/files/9730707) | Optional Phase 4.1 country-city foundation; shutdown acceptance reopened; [exact pin/profile](LOST_CITIES_ADAPTER.md) and [native, terrain, order and rejoin acceptance](PHASE4_CITY_ACCEPTANCE.md). Default-off, new-world-only. Active pack unchanged. |
| Refurbished Furniture | [1.0.22, file 7473565](https://www.curseforge.com/minecraft/mc-mods/refurbished-furniture/files/7473565) | Phase 4 interiors. Requires Framework. Furniture blocks need to be placed in our city templates; the mod does not furnish Lost Cities automatically. |
| Automobility | [0.5.0.c alpha, Modrinth LFSvs1OB](https://modrinth.com/mod/automobility/version/LFSvs1OB) | Phase 4 transport trial after roads exist. Upstream NeoForge build provides vehicles and path-following autopilot; city traffic routes, collision behavior and population limits still need design/testing. |
| Without Honor: NPCs | [1.0.2, file 9621002](https://www.curseforge.com/minecraft/mc-mods/without-honor-npcs/files/9621002) | Phase 4 civilians, authored dialogue, shops and routines. Keep its roles separate from SLR hunters; verify any chosen Epic Fight integration rather than assuming common NPC behavior. |
| Lightman's Currency | [2.3.0.6, file 9048585](https://www.curseforge.com/minecraft/mc-mods/lightmans-currency/files/9048585) | Phase 4 commerce. Define one money/reward conversion policy and test trades against SLR rewards before enabling shops. |
| Photon 2 | [2.2.11.a, file 9684468](https://www.curseforge.com/minecraft/mc-mods/photon/files/9684468) | Power visual workstream, with Phase 2 renderer testing. Add when selected effects use its runtime; installation alone does not author or attach effects to powers. |
| L_Ender's Cataclysm | [1.21.1-3.33, file 8931182](https://www.curseforge.com/minecraft/mc-mods/lendercataclysm/files/8931182) | Phase 4 gate bosses. Verify boss mechanics, damage, loot, structure spawning and Epic Fight weapon behavior. |
| Legendary Monsters | [2.2.4, file 9301784](https://www.curseforge.com/minecraft/mc-mods/legendary-monsters/files/9301784) | Phase 4 encounters. Select and tune useful creatures/bosses against the rank ladder, then test their native mechanics. |
| SLR More Dungeons | [1.0.1, file 9876909](https://www.curseforge.com/minecraft/mc-mods/slr-more-dungeons/files/9876909) | Phase 4 gate integration candidate. This is a separate project from the installed SLR Dungeon Expansion; test them together before accepting its world-progression changes. |
| JourneyMap | [6.0.10, Modrinth 8eitHTkG](https://modrinth.com/mod/journeymap/version/8eitHTkG) | Navigation trial, then Phase 4 city/gate markers. The release lists Java 21 and NeoForge 21.1.228; our loader is newer. No CurseForge file ID is asserted here. |
| Simply Swords | [1.70.2, Modrinth nS0Yahr5](https://modrinth.com/mod/simply-swords/version/nS0Yahr5) | Conditional Phase 2 weapon expansion. Its Epic Fight crash fix is not evidence that every weapon has the intended moveset; verify mappings, abilities and loot. |
| In Control! | [10.3.1 beta, file 9321501](https://www.curseforge.com/minecraft/mc-mods/in-control/files/9321501) | Phase 4 spawn policy. Author dimension/area rules and test natural, structure and gate spawns independently; preserve the intended encounter producer. |
| Iris | [1.8.12 for NeoForge 1.21.1](https://modrinth.com/mod/iris/version/1.8.12%2B1.21.1-neoforge) | Optional client visual profile with its matched Sodium version. Verify the chosen shader, NPC renderers and power effects together. Newer 1.8.14 Beta 1 exists, but is not selected here. |

## Dependencies and overlap to resolve before pinning

- **Furniture:** [Framework is required](https://www.curseforge.com/minecraft/mc-mods/refurbished-furniture/relations/dependencies).
  Select a matching NeoForge build and inspect its exact version range.
- **WH: NPCs:** the audited 1.0.2 build requires NeoForge 21.1.219 or later;
  Epic Fight is optional. Its dialogue, shop and routine features need authored
  profiles. They do not replace the Phase 3 hunter-growth authority.
- **Currency:** [Curios and Patchouli are optional integrations](https://www.curseforge.com/minecraft/mc-mods/lightmans-currency/relations/dependencies).
  Do not promote them to hard requirements solely for this mod.
- **Photon:** [official Java/runtime documentation](https://low-drag-mc.github.io/LowDragMC-Doc/en/photon2/java-api/)
  says LDLib2 is installed separately and KilaGraph is nested in Photon's `all` JAR.
  Inspection of the [selected 2.2.11.a JAR](https://mediafilez.forgecdn.net/files/9684/468/photon-neoforge-1.21.1-2.2.11.a-all.jar)
  confirms required LDLib2 `[2.2.43,)` and KilaGraph `[21.1.0.15,)`;
  its Jar-in-Jar metadata bundles KilaGraph 21.1.0.15. Resolve LDLib2 separately.
  These declared requirements do not establish renderer compatibility with our pack.
- **Cataclysm:** [Curios API and Lionfish API are required](https://www.curseforge.com/minecraft/mc-mods/lendercataclysm/relations/dependencies).
  If Curios is needed here, share a compatible version with any optional consumers.
- **Legendary Monsters:** its [current relations page](https://www.curseforge.com/minecraft/mc-mods/legendary-monsters/relations/dependencies)
  lists no dependencies; confirm loader metadata before treating that as complete.
- **Simply Swords:** [Architectury API, Fzzy Config and Simply Tooltips are required](https://www.curseforge.com/minecraft/mc-mods/simply-swords/relations/dependencies).
  Better Combat is optional and is not part of our chosen Epic Fight baseline.
  [EpicFied 2](https://www.curseforge.com/minecraft/mc-mods/simply-swords-epicfied) is
  listed for Forge 1.20.1. The separate [Reforged project](https://www.curseforge.com/minecraft/mc-mods/simply-swords-epicfied-reforged)
  targets 1.21.1 but brings a larger tested addon stack; compare it with a small
  native weapon-mapping patch before choosing a bridge.
- **Iris:** the linked 1.8.12 release explicitly requires
  [Sodium 0.6.13 for NeoForge 1.21.1](https://modrinth.com/mod/sodium/version/mc1.21.1-0.6.13-neoforge).
  The [Iris version API](https://api.modrinth.com/v2/version/t3ruzodq) resolves its
  required dependency to [Sodium version Pb3OXVqC](https://api.modrinth.com/v2/version/Pb3OXVqC).
  Pin a tested pair; the newest Sodium for the same Minecraft version need not
  match an older Iris release.

### SLR More Dungeons is a separate content integration

[Its dependency list](https://www.curseforge.com/minecraft/mc-mods/slr-more-dungeons/relations/dependencies)
requires SLR, GeckoLib, Cataclysm, Legendary Monsters, Box of Structures: Legendary
Monsters, Mutant Monsters, YUNG's API, YUNG's Better End Island and YUNG's Better
Nether Fortresses. Hunter Society is optional and already present in this pack.
The [selected JAR metadata](https://mediafilez.forgecdn.net/files/9876/909/SLR-More-Dungeons-1.0.1.jar)
also directly requires Curios >=9.2.2+1.21.1, Lionfish API >=3.1 and
Puzzles Lib >=21.1.10. Its filename says 1.0.1, but its internal identity is
`slrgateadventures` version `0.11.3-alpha`; retain that distinction when pinning.
Its NeoForge >=21.1.244, exact SLR 1.3.3 and GeckoLib `[4.9.2,5)` requirements
are satisfied by our current pins; runtime compatibility remains untested.
These are conditional additions if we accept More Dungeons, not independent requests
to add all those mods to Phase 3. Their own transitive dependencies also need checking.

[The author describes](https://www.curseforge.com/minecraft/mc-mods/slr-more-dungeons)
integrated structures being reserved for gate expeditions, changes to the usual
End finale, and existing generated structures being retained. Test the combination
with our installed Dungeon Expansion 0.34.1-beta, ranked rewards and city generation.
Check encounter activation requirements against our avoidance of puzzle-dependent
dungeons before adopting an encounter. The candidate was released November 28, 2026.

## Small additions with a defined purpose

[Weapons of Miracles 2.0.178](https://www.curseforge.com/minecraft/mc-mods/weapons-of-miracles-epicfight/files/8829395)
targets our Epic Fight 21.17.3.1 and is now hash-pinned in the full-pack development
test profile. It remains outside the active eight-mod pack; that fixture does not
establish complete weapon/guard/movement compatibility or activate it for players.

The Phase 2 movement plan still needs its separate trials.
[ParCool](https://www.curseforge.com/minecraft/mc-mods/parcool)
and the [official Epic ParCool bridge](https://www.curseforge.com/minecraft/mc-mods/official-epic-fight-x-parcool)
have 1.21.1 NeoForge builds, but their exact compatible combination still needs
inspection and movement/camera testing. Those movement integrations remain planned.

Evaluate [FerriteCore 7.0.3](https://www.curseforge.com/minecraft/mc-mods/ferritecore/files/all?page=1&pageSize=20&version=1.21.1)
for memory use and [spark 1.10.124](https://www.curseforge.com/minecraft/mc-mods/spark/files/6225208)
for profiling. Both have 1.21.1 NeoForge builds. Sodium is the rendering candidate
already identified above. [Lithium 0.15.4](https://www.curseforge.com/minecraft/mc-mods/lithium/files/all?page=1&version=1.21.1)
is a separate simulation-optimization candidate, to compare against the same NPC workload.
No frame-rate, memory-saving or supported-population figure is promised for this pack.

## Integration order and acceptance evidence

1. Preserve the completed 0.5 Phase 3 native and expanded-society contracts, and
   rerun their regression gates when integrating new mods. Record what changes
   loaded NPC behavior versus saved data only.
2. Use the existing measured client/server workloads; trial the small performance and
   navigation additions. Keep shader-enabled results separate from the baseline.
3. Complete the Phase 2 combat/renderer combination before expanding weapon packs
   or adopting Photon-dependent effects. Coordinate identifiers with the visual branch.
4. Complete and preserve the Phase 4.1 native, terrain, support, independent-order and
   rendered save/rejoin gates when changing city implementation or dependencies.
   Add interiors, civilians and commerce around verified generation; trial vehicles
   after the required road graph and actual surfaces can be evaluated.
5. Test gate content and spawn rules as a separate batch, including More Dungeons'
   dependencies and overlap with existing gates. Verify rewards and repeat expeditions.

For each accepted batch, inspect the selected JAR metadata, resolve required and
bundled dependencies, pin hashes/sizes and licenses, then run pack startup and the
relevant native/client behavior checks. Use disposable worlds for generation tests;
verify save/reload and existing-world upgrades before changing the active pack.
Report research, compilation, startup, rendered evidence and actual gameplay checks
separately. A successful boot is not evidence that NPC society or combat is complete.
