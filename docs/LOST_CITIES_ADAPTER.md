# Phase 4.1: country city generation adapter

This adapter makes the existing saved country city sites eligible for native Lost Cities generation in a newly created world that explicitly opts in. It does not activate itself for an existing world. The country identities and approved footprints remain authoritative; Lost Cities supplies the block generation inside eligible chunks.

## Reviewed dependency

| Property | Pinned value |
| --- | --- |
| Minecraft / loader | 1.21.1 / NeoForge |
| Lost Cities version | `1.21-8.4.8` |
| CurseForge project / file | `269024` / `9730707` |
| Filename | `lostcities-1.21-8.4.8.jar` |
| Size | 1,433,676 bytes |
| SHA-256 | `b7de5c873f1b78612c862a711a3ce19c44d057bf9da4b81b5506c84fbe627b5b` |
| License | MIT |
| Required mod dependencies in its JAR | NeoForge `[21.0,)`; no McJtyLib dependency |
| Source branch / reviewed commit | `1.21_neo` / `f51134688e33157c59ac5e8bf534c85c73ffb80d` |

Primary distribution records: [author's file page](https://www.curseforge.com/minecraft/mc-mods/the-lost-cities/files/9730707), [published JAR](https://mediafilez.forgecdn.net/files/9730/707/lostcities-1.21-8.4.8.jar), and [reviewed source](https://github.com/McJtyMods/LostCities/tree/f51134688e33157c59ac5e8bf534c85c73ffb80d).

The Mixin plugin and runtime facade both check the exact reviewed version. The injection uses the published JAR's exact static method descriptor and requires one matching target. This is deliberately a narrow compatibility boundary, not a promise of compatibility with another Lost Cities version.

## Profile and world selection

`LostCitiesIntegration.init(IEventBus)` registers a private profile, `huntersgates_modern_v1`, during common setup. Its starting defaults come from the pinned native constructor rather than the user's editable `nodamage.json`. The profile applies the native no-damage settings explicitly and remains hidden from native public profile cycling, so the supported creation path goes through the country setup handoff.

The pinned implementation initializes standard profiles in its constructor. Its advertised PRE IMC callbacks are processed afterward, so this adapter does not depend on that callback ordering. Registration occurs in `FMLCommonSetupEvent.enqueueWork`, after native construction, and inserts only the adapter's own profile. Normal `getLostCities` IMC confirms the native API is ready.

The creation screen's `selectForNewWorld()` is a readiness check and creates no global native selection. `WorldCityServer` consumes the exact-world path and owner handoff, then calls `bindNewWorldProfile(ServerLevel)` only for an opted-in, uninitialized overworld. This writes the native `LostData` profile with an empty custom JSON value. An initialized world's profile cannot be changed through this helper.

This ordering matters because native `Config.getProfileForDimension` gives a nonempty temporary `profileFromClient` priority over already saved `LostData`. The binding helper clears native temporary profile/JSON and invalidates its generation/profile caches only inside the authorized new world, before native resolution. The adapter never creates such a temporary selection. Canceling its draft therefore has no native selection to restore, and an abandoned creation cannot send our profile into an unrelated save. No global default profile config is changed.

The first-party handoff also saves whether physical cities were enabled and the immutable geometry fingerprint. A native profile name alone does not authorize generation. Missing, incompatible, quarantined, or changed geometry has no published plan and therefore yields a zero city factor.

New opt-in worlds additionally use the [bounded initial terrain survey](CITY_TERRAIN_POLICY.md).
Only sites admitted by their saved terrain decisions can generate physical city
chunks. New worlds save schema 3 and the [coordinated generation policy](CITY_GENERATION_POLICY.md).
Unsuitable sites remain in the country ledger without physical admission.
Schema-1 and schema-2 worlds retain their saved behavior and are never surveyed
again or automatically upgraded.

## Generation hook and lifecycle

The city-eligibility Mixin changes this method only for the owned profile:

```text
City.getCityFactor(ChunkCoord, IDimensionInfo, LostCityProfile): float
profile name == huntersgates_modern_v1
```

At method entry it reads `WorldCityServer.cityFactor(ServerLevel, chunkX, chunkZ)`. The lookup uses an immutable `CitySitePlan` published on the owning server thread. Every approved chunk must fit completely within its saved city footprint and country bounds. The worldgen thread performs no country mutations, SavedData reads, registry writes, or chunk loading through this adapter.

Hooking city factor keeps native raw city decisions, multi-building decisions, and later building characteristics aligned. The native `CharacteristicsEvent` runs after several of those decisions; changing only that event's `isCity` would be too late.

NeoForge 21.1.259 posts the overworld `LevelEvent.Load` before `setInitialSpawn` and its `CreateSpawnPosition` event. `CountryServer` loads at `HIGHEST`; `WorldCityServer` publishes at `NORMAL`. The reviewed Lost Cities source has no `LevelEvent.Load` listener. Its `CreateSpawnPosition` listener initializes native worldgen afterward. `selectedProfile(ServerLevel)` calls only native `Config.getProfileForDimension`; it does not initialize dimension features or request chunks.

Additional exact-version mixins correct the native SINGLE footprint offset and,
only in schema-3 worlds, supply complete structure decisions, coordinate the
original FEATURES operations, and protect construction from later natural writes.
[CITY_GENERATION_POLICY.md](CITY_GENERATION_POLICY.md) describes their bounds and
lifecycle. Normal shutdown drains active batches; unload clears transient state.
The adapter never queues a retrofit or repeats decoration of existing chunks.

## Explicit profile choices

| Feature | Phase 4.1 setting |
| --- | --- |
| Native world style | `standard` |
| Explosions, mini explosions, ruins, rubble | Disabled |
| Vines, random leaf dressing | Disabled |
| Native lighting | Enabled |
| Native loot and spawners | Disabled |
| Random city centers | Disabled; saved plan controls city factor |
| Scattered Lost Cities structures | Disabled |
| Native local street algorithm | `HIERARCHICAL_GRID_V1` |
| Native highways | `LEGACY` with distance mask `0`, which disables occupancy |
| Railways and stations | Disabled |
| Native bridges and underground corridors | Disabled |
| Nether generation | Disabled |

Highway mode must be explicitly `LEGACY` as well as using mask `0`: the pinned native intercity planner follows a different path and does not use that mask as its enable switch. This phase does not provide connections between cities.

## Limits to preserve in validation and release notes

The adapter fixes where city chunks are eligible. It does not redesign native assets, provide furniture mod interiors, create civilian roles, connect gates or roads, or guarantee a particular skyline. Native structure avoidance can leave gaps inside an approved site. Building count and street layout still depend on native generation and seed.

The city-factor hook intentionally substitutes authoritative country geometry for native random city placement, including native height and biome factor filters. Elevations, foundations, slopes, ocean edges, adjacent terrain smoothing, and native structure conflicts therefore need native generation and rendered inspection. The site footprint bounds city eligibility; it is not a claim that native terrain smoothing never touches adjacent newly generated terrain.

Validation must include a fixture with the optional JAR and one without it, a new opt-in world, an old or opt-out world, save/reload, changed or quarantined geometry, and representative generated city blocks. Source review or a passing pure geometry test alone does not establish visually satisfactory cities. Proof status belongs with the actual build and client evidence, rather than being inferred from these settings.

## Relevant upstream implementation

- [Profile construction and initialization](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/config/ProfileSetup.java)
- [Profile fields and defaults](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/config/LostCityProfile.java)
- [City factor and style fallback](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/worldgen/lost/City.java)
- [Native profile persistence](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/setup/Config.java)
- [Spawn lifecycle](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/setup/ForgeEventHandlers.java)
- [Native highway dispatch and disable switch](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/worldgen/lost/Highway.java)
