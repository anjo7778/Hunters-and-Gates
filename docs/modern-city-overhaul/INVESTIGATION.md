# Modern city overhaul: verified investigation and acceptance scope

Work is on `feature/modern-city-overhaul`, based on `99ecb067c0a97b97a584f575ce05d7f7e49fd158`. Main is not authorized for merge. Other family workers remain paused. The original requirements are preserved in USER_REQUIREMENTS.md.

## Selected generator inputs

The two user-supplied JARs were independently compared byte for byte with their original distributor downloads on 2026-12-04. Experimental hashes, sizes, download URLs, source repositories and examined source revisions are in `addon/modern-city-dependencies.lock.json`. Neither published `pack.lock.json` nor the live Test Studio instance has been changed.

* CityWorld ReForged 7.3.1, Minecraft 1.21.1 / NeoForge `[21.1,21.2)`: https://www.curseforge.com/minecraft/mc-mods/cityworld-reforged/files/9787798 . GPL-3.0-only; original source https://github.com/Sablednah/CityWorld-ReForged/tree/96353dc12247ed15cefcc4385f59e9b03e29149c . The source branch declares version 7.3.1. An unmodified separately distributed JAR is used for this first audition; no donor implementation/assets are copied into the first-party addon.
* Tellus 0.8.4, Minecraft 1.21.1 / NeoForge >=21.1.238: https://modrinth.com/mod/tellus/version/RW0TPkvS . LGPL-3.0-only; source https://github.com/Yucareux/Tellus/tree/c38a4d2f4d732056cdde79578920c8c66e4e189b . The selected NeoForge 21.1.259 meets both loader ranges. This metadata compatibility is not an in-game compatibility result.

The licenses permit redistribution/modification subject to their conditions. Keep original notices and corresponding source available if distributing a modified generator. No modified generator is distributed by this checkpoint. Any additional schematic/furniture artwork must receive its own provenance review; the generator license alone is not permission for unrelated downloads.

## Concrete API findings

CityWorld has typed planned-lot/interior/district/shop metadata (`CityWorldAPI`, `LotInfo`), an explicitly nonblocking `lotAtIfPlanned` query, async planning, bounded find calls and persistent reserved sites. Cold planning can be expensive; server tick consumers must use a previously planned snapshot rather than synchronous broad searches. Its Sponge schematic library includes datapack/catalog fit-out and configurable external schematics. That is a useful integration seam, not proof that any particular imported schematic is permitted or navigable.

CityWorld's finite-cities-on-terrain mode currently stores a `NoiseBasedChunkGenerator` and constructs it internally. Tellus uses `EarthChunkGenerator`, so merely placing both mods in a folder does not produce the requested combined world. A typed terrain adapter must cover noise fill, biome creation, surface, carvers, decorations, structure queries and height/column queries consistently. CityWorld's native city height/taper needs the actual Tellus height sampler, not the vanilla sampler. This boundary is still under implementation; the first visible audition is explicitly CityWorld on vanilla terrain.

Tellus downloads geographic data on demand. Its own README warns of incomplete survival features, potential world incompatibility on updates, and limited official dedicated-server support: https://github.com/Yucareux/Tellus . Real-time clock/weather and experimental world height are not part of the requested integration. The combined terrain-only policy must disable Tellus OSM roads/buildings to avoid two infrastructure owners, preserve the game's native clock, retain standard height initially, and keep all task caches on E:.

CityWorld's shops and automatic villagers are disabled in this audition: HG's existing population/economy remain the intended owners. No second economy is being introduced.

## Existing Phase 4 audit

`lost-cities-dependency-audit.json` inventories tracked direct and indirect references, separating archived evidence from active code. At the audited base there are 21 native-adapter files, 16 other production/resource files, 24 test files and 9 tooling/CI files containing references. Historical results are preserved; they must not be rewritten to claim a new provider passed.

Current capitals are radius 96 and regionals radius 64 even when country size increases. Infrastructure facilities are explicitly kept outside native city cores with gaps. Many generic facility templates have sparse furniture spread across large open floors. These explain the user's actual preview and require architecture changes. Transport's current elevated metro geometry also requires a real underground route revision, not a cosmetic station label.

## Safety, migration and pending work

This experimental preview uses its own source set, test mod, output directory and newly created world. It refuses to replace an existing preview save. Published locks and the user's free-roam world remain intact. Existing Lost Cities worlds will remain on their saved generator and geometry; no automatic conversion is supported. A fresh world is required to audition the replacement. A final migration policy must preserve saved IDs and property ownership rather than rerolling existing ledgers.

The requested final provider must persist provider/version/terrain policy, seed, stable city/district/facility identities and generated metadata, and integrate with existing service/property/population/transport records. Provider changes may not silently fall back or alter existing saved chunks. Final acceptance includes multiple seeds, actual furnished districts, entrances/navigation, working services, autonomous NPC journeys, national/international transport, Gates/break/evacuation/reconstruction, real save/reopen, bounded performance and prior-phase regressions.

Neither a completed preview nor its screenshots certify this final acceptance. The existing Phase 4 full-travel jump failure and paid-charter boarding-window issue remain separate required regressions. No finished-city or whole-Phase-4 claim is made here.

## First observed results

Local source 314fd146 passed 957 JVM tests and the 854-test repository Python suite (six skips). Its first actual preview created/joined the world but failed because the fixture passed 4 BLOCKS, not the intended search distance, to `nearestCity`. This failure and its native world/log are preserved. Source 5894c7d corrects the bounded search to 4096 blocks and uses a separate non-destructive run directory. Seed 9 then completed with three source-matched native captures and actual apartment furniture (beds, barrels, chests, bookshelves); the independent verifier passes. Manual review finds the dark interiors/vanilla palettes insufficient for the final architectural target. This is a working audition, not final visual acceptance.

The first CI replacement-runtime absence run exposed `NativeTransportRoadPlanGameTests` directly instantiating Lost Cities' street planner despite the legacy mod being absent. The original rail fixture remains mandatory in the original city-runtime profile. Replacement runs now have their own output profile and exclude this legacy-specific fixture, as they already exclude other Lost Cities-only holders. No rail-connectivity assertion is weakened and no replacement transport acceptance is inferred. A real replacement-generator transport acceptance remains required. The failing original CI evidence is preserved, not relabelled green.

Dev free-roam checkpoint 001 is a copied seed-9 audition at E:/MinecraftTestStudio/ModernCity-Dev-001-CityWorld. Mutable runtime inputs are snapshotted; the automatic test class is absent. An inert marker retains the saved settings registry resources. It is Creative, has no test timer/controller, and may not be stopped or cleaned for test convenience. Existing user worlds are untouched.

## Provider implementation checkpoint (native rejoin verification pending)

The first-party provider SPI now supports a nonblocking planned-lot snapshot and bounded asynchronous native planning without owning property, economy, population or transport. An isolated optional CityWorld interoperability module uses its public API; no generator code is copied. Lot IDs are explicitly lot IDs, not whole-building/property grants. District coordinates follow the native ten-chunk platmap, including negative coordinates.

Fresh explicitly selected CityWorld worlds receive an exact saved provider/version/seed/dimension/resolved-configuration binding. Missing, unreadable or mismatched bindings fail closed; existing third-party worlds are not silently adopted. Existing first-party modern checkpoints cannot be rebound. Main runtime remains free of CityWorld class references when the optional adapter is absent. The adapter is development-profile only until the full integration and packaging gates pass.

The extended schema-2 preview now requires actual save/disconnect/new-server/reopen, the exact same disk-backed binding, a native planned lot and unchanged actual apartment furniture. Its independent verifier decodes PNG pixels using the existing bounded framebuffer parser. The earlier schema-1 audition remains valid only under its own original verifier and makes no provider-persistence claim. Native schema-2 results are still pending at this source checkpoint.

## Full-pack startup and local headless coverage

Full-pack preview logging identified the exact startup blocker as the pinned MTR `BetaWarningScreen`. The fixture now uses its existing native Escape handler after the original required 20-second display, matching the established modern-world harness. It does not disable the warning, change native timers or raise fixture deadlines. Known Society/System tutorial handling also reuses the existing session-only Later action. No desktop computer-control tools are involved in CI or local headless runs.

A first three-case GameTest attempt correctly refused to invent a city dimension: GameTestServer creates only its test level, so two dimension-dependent assertions failed. Source/log/XML are retained as failed evidence. The same ownership, metadata/no-chunk-generation and actual FULL pavement/clearance assertions now run in an ordinary dedicated Minecraft server with a real test-only CityWorld dimension. This is native component coverage, not complete transport or NPC acceptance. Runtime resources are isolated per profile so a CityWorld-only test dimension cannot leak into a legacy/absent-provider launch. The final native outcome is still pending.


## Verified provider component and geographic-origin work

Source `6805ab3bcd92882e530442b01e070757296af7e6` passed all four jobs in [run 47362215852](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47362215852): native present/absent configurations and rendered seeds 9/24. Both rendered archives were independently downloaded, checked against GitHub SHA-256 metadata and reverified locally, including actual compressed disk save, new-server reopen, stable binding/lot identity, unchanged furniture and three decoded framebuffer images. The ordinary dedicated-server component also passed locally: metadata planning did not load its cold chunk; a real FULL native road chunk had 220 paved columns and 160 clear walking columns. This remains CityWorld on vanilla terrain, not combined Tellus terrain or complete transport acceptance.

The current geography change gives newly created provider worlds an optional native projected origin. Existing zero-origin country saves retain their exact geometry; incomplete/malformed origins fail instead of silently becoming zero. Names, country/city identities and seeded policies retain their original generation order. The country wire protocol is versioned for the two additional signed coordinates. Origin translation alone does not align CityWorld's independently selected cities with HG cities or enlarge their radii.

The isolated GPL terrain prototype now compiles against the existing chunk pipeline with an explicit `cityworld:hg_terrain` codec; the unmodified dependency remains the default. No prototype JAR has been installed or distributed. Tellus's ordinary `createBiomes` and `fillFromNoise` calls disable its initial fast-spawn mode, so no private flag mutation is required. Its geographic initial-spawn hook and other exact-generator checks still need integration review before an actual combined-world trial. Neither successful compilation nor this source audit proves geographic data availability or terrain/city quality.

Local origin verification passes all four affected source sets, 965 JVM tests and 10 distinct native country/save/wire cases across two focused runs. The compressed native NBT case retains the large population, unfinished work and replay-denial assertions with a translated origin. These component results do not substitute for a fresh combined-terrain world and native geographic spawn. Raw logs/XML and canonical source hashes are retained separately under `work/evidence/country-origin-native-first/`.

## First actual combined-terrain component

The exact GPL patch is now reviewable in `vendor/cityworld/`, with its original license, pinned upstream, source manifest and rebuild instructions. A clean replay from the original Git revision verifies every patched source file and builds the isolated JAR. Initial development-source copies omitted upstream generated block-tag resources; the trial uses the complete source replay, not that incomplete draft JAR. Strict extraction correctly rejected an unrelated upstream symlink; the builder now archives the complete declared build inputs and still rejects links/traversal/case aliases. The initial symlink and line-ending replay failures remain preserved separately.

The first local actual combined-world trial passes four native component checks. Its actual Tellus delegate and initial spawn are at `[471170,67,-150613]`, with the first-party country origin at the same projected coordinates and a distinct saved fork version. Nine native terrain samples vary from height 66 to 75. A real FULL CityWorld road chunk has 220 paved columns and 152 clear walking columns; a separate real rural chunk retains native geographic ground in all 16 sampled columns. The independent verifier passes, and its negative tests reject stale/failed/missing checks, flat placeholders, an ocean origin and impossible physical measurements.

This is not yet combined-world save/reopen, a rendered combined-world preview, architectural-quality acceptance, a finished road network or functional air/maritime/transport acceptance. The unmodified pinned CityWorld remains the default, all user free-roam worlds retain their snapshots, and the fork can run only through the explicit source/hash-checked development candidate. The new CI job rebuilds the original+patch independently before running the same physical native component.

## Supplied worldwide-design reference

The user supplied the ChatGPT city-design note on 2026-12-04 (original attachment SHA-256 `8f0e0710df91335d0750e2d16f9b820ffda6f0f060cb2224bbe3238cfc0934f2`; unchanged working copy retained under `work/evidence/worldwide-city-design-reference.txt`). It is a candidate/design reference, not evidence of installed mods or combined compatibility. Its worldwide architectural diversity and coherent manhwa-inspired visual identity fit the existing global city requirements; Seoul is only the initial geographic test location.

Primary-page checks identify UrbanForma: Neo as a promising architecture library advertised for Minecraft 1.21.1, NeoForge >=21.1.234, Java 21 and MIT licensing: https://modrinth.com/mod/urbanforma-neo . Exact source/artifact/provenance and runtime acceptance remain pending before selection. Yuushya Townscape advertises a compatible NeoForge release but includes CC-BY-NC-SA assets and resource-pack/rendering requirements: https://modrinth.com/mod/yuushya-townscape . CityMod has non-commercial art/JAR terms and separately LGPL code according to its own page: https://modrinth.com/mod/citymod . These are not imported assets or installed dependencies. The note's claim that Refurbished Furniture is already installed is incorrect for the current locked pack. Roads remains the approved road-surface library; other traffic mods must not create a competing route, signal or NPC transport owner.

Building palettes and properly authored schematics must place new blocks into accessible, furnished and functional buildings. A large creative inventory or a high-resolution texture pack alone does not satisfy regional architecture, interiors, municipal services or physical transport requirements.
