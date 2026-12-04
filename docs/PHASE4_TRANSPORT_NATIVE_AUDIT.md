# Phase 4 transport native audit

## Exact supported platform and artifacts

The integration targets Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**. Neither a mod name nor a file listing counts as a native compatibility result. The dependency lock, deterministic download/patch pipeline, compilation, GameTests and rendered modern-world checks are separate gates.

| Role | Selected upstream artifact | Exact source identity | SHA-256 |
|---|---|---|---|
| Road vehicle engine | `automobility-0.5.0.b+1.21.1-neoforge.jar`, 1,238,335 bytes | Official FoundationGames release `0.5.0.b+1.21.1`; source commit `3dc9e8cd01a8838811f9825c3b1d68e38cb0bec2` | `06f66575d4451cf003ff44ab52cf0f825d0ced7f0b250bcb037f143115a0a1a5` |
| Reviewed compatibility distribution | `automobility-0.5.0.b+1.21.1-neoforge-hg1.jar`, 1,238,327 bytes | Produced only from the exact previous artifact by `tools/patch_automobility.py` | `ae7a75534e968067307d3dd8398a0c102777ae967b8c8be5b2b9d418a631404e` |
| Rail, water and aircraft simulation | `MTR-neoforge-4.1.0-beta.2+1.21.1.jar`, 110,673,298 bytes | CurseForge project 266707, file 8371973; declared native version `4.1.0-beta.2` | `ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa` |
| Player-piloted private aircraft and helicopters | `simpleplanes-1.21.1-5.3.9.jar`, 904,148 bytes | Official Modrinth project `74piZbBF`, version `tGW6Zlf9`; declared native version `5.3.9` | `7ca65668773f3d3f0a2954691f1ed859cb346c3e1ecad7cd85c6c9244500a8b1` |

Official sources and exact downloads:

- Automobility project and MIT license: <https://github.com/FoundationGames/Automobility>
- Official release: <https://github.com/FoundationGames/Automobility/releases/tag/0.5.0.b%2B1.21.1>
- Source jar: <https://github.com/FoundationGames/Automobility/releases/download/0.5.0.b%2B1.21.1/automobility-0.5.0.b%2B1.21.1-neoforge.jar>
- MTR exact file: <https://www.curseforge.com/minecraft/mc-mods/minecraft-transit-railway/files/8371973>
- MTR download: <https://mediafilez.forgecdn.net/files/8371/973/MTR-neoforge-4.1.0-beta.2%2B1.21.1.jar>
- MTR project and MIT license: <https://github.com/Minecraft-Transit-Railway/Minecraft-Transit-Railway>

Automobility's CurseForge project is 658286, but the selected official 1.21.1 release was distributed through GitHub. The lock does **not** invent a CurseForge file ID. MTR's core and library dependencies are shaded into its reviewed jar. There is no unverified external vehicle content pack in the selected runtime.

## Real defects found during native validation

The unmodified Automobility jar fails dedicated-server bootstrap: its common `EntityMixin` references `net.minecraft.client.player.LocalPlayer`. That mixin only performs client dismount synchronization. The hg1 distribution moves precisely its registration from the common mixin list to the client list. All class files and all assets remain byte-for-byte upstream. The MIT license permits this modification; the upstream license remains in the archive. The patch validates its exact source hash and the downloader separately validates the output hash. A different source jar is rejected.

The upstream autopilot then failed real vehicle trials. After 579 native entity ticks, both selected frames remained grounded and stationary with acceleration and braking simultaneously true. Its heading codec also uses the wrong accessors for several serialized vectors. The city integration therefore implements `CityAutopilotAttachment`, an original, bounded driver attached through Automobility's public component API. It supplies expiring local steering/throttle/brake inputs, never commands acceleration and braking together, and checks native traffic hitboxes. Automobility continues to own vehicle movement, suspension, collisions, installed components, passengers and rendering. No substitute teleport movement is used.

MTR's public `Simulator.tick()` catches up wall time even with threaded simulation disabled. This would advance fleets after a closed-world gap. The exact-version `MtrServerClockMixin` instead invokes the existing native `tick(long)` quantum once with 50 milliseconds for each Minecraft server tick. The same native simulator, pathfinder, timetable and save remain authoritative. Threaded simulation and the web listener are disabled before MTR's server-start event. The clock behavior has its own native test.

The rendered return-ferry gate later exposed client wall-time prediction continuing through a long server stall. The modern native owner now supplies read-only completed-clock samples, and the original client renderer consumes only that time plus one native quantum of interpolation. Native vehicle snapshots carry their exact time so blocked client frames cannot simulate a newly received position twice. Connection/session ownership, unmodified worlds, snapshot ordering, focused regressions and actual-render proof are documented in [PHASE4_NATIVE_CLIENT_CLOCK.md](PHASE4_NATIVE_CLIENT_CLOCK.md).

## Alternatives evaluated

| Alternative exact jar | Verified metadata | Decision |
|---|---|---|
| `Immersive Vehicles-1.21.1-24.0.0.jar` (project 286703, file 7926606) | 6,131,756 bytes; SHA-256 `1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251`; NeoForge 21.1+; all rights reserved | Actual 1.21.1 engine exists, but useful fleets require separately audited content packs. No IV code or art is copied. Selecting it would duplicate the chosen road engine. |
| `ptm2-1.21.1-neoforge-0.6.6.1.jar` (project 562157, file 8667328) | 83,432,769 bytes; SHA-256 `266e9041848b8b732d0fb2576be3c3dab2e794fd7125f0ba658c8bda971a831e`; NeoForge 21.1.235+; MIT | Actual buses, traffic and public transport exist, but adding its independent movement engine would duplicate Automobility/MTR ownership and traffic. Not activated. |
| Unofficial Automobility 0.5.0.h fork | Project 1702208, file 8917683; licensing descriptions vary across listings | The official project already supplies the needed 1.21.1 build. An unreviewed fork is unnecessary. |

Alternative primary distribution pages:

- <https://www.curseforge.com/minecraft/mc-mods/immersive-vehicles-minecraft-transport-simulator/files/7926606>
- <https://www.curseforge.com/minecraft/mc-mods/public-transport-mod/files/8667328>

## Supported geometry and ownership contracts

The physical road plan is the source for vehicle navigation. Graded surfaces use half-block increments with maximum slope 1:8; city streets are seven blocks wide and main roads thirteen. The native compact frame and long C_ARR frame have both driven the actual eight-step approach, crossed a four-block roof clearance and stopped in a parking slot in native GameTests. Those results establish the tested baseline. Original bus/emergency/truck frames and corners have separate handling gates; passing the compact baseline is not evidence for every model.

The trip, ownership, rental, key, fare escrow and refund registry lives inside the existing native society SavedData extension. It never creates a fake Hunter progression profile for a civilian. Gold transfers use native player wallets or the shared civilian/public accounts. A materialized road trip cannot also advance offscreen. Native trains have one fleet identity shared by their passenger tickets. MTR owns the actual native fleet persistence, while the society extension owns ticket identity and economy. Neither registry spawns an alternate train to stand in for a native train.

Road services distinguish a **provisioned** immutable construction corridor from a fully generated **ready** corridor. Boarding requires a real completed origin and safe loaded local road. Unseen portions generate through ordinary player chunk loading; no offscreen trip forces chunks. Rail reservations include the native curves, stations, elevated decks, stairs and support volumes before city features run.

A vehicle's complete native NBT is stored before the garage removes its physical view. The registration identity and materialization generation reject stale chunk copies. Destruction does not retain a second copy of dropped cargo for later repair. Rental returns refuse nonempty native storage. Freight cargo is held by the city escrow service with its exact native item components; a textual trip label alone is not a cargo inventory.

## Validation reporting

Use the final acceptance report and committed test artifacts for current pass/fail results. This selection document records engineering decisions and observed upstream defects; it does not certify unfinished modes or replace rendered end-to-end journey evidence. The optional development runtime is enabled with `-PtransportRuntime=true`; ordinary and legacy compatibility runs must also pass with both transport engines absent.


## Optional navigation and currency decisions

JourneyMap's official 1.21.1 API branch documents `journeymap-api-neoforge:2.0.0-1.21.1`, `IClientPlugin`, and `IServerPlugin`. It explicitly describes a soft API dependency and forbids packaging the API classes in the addon. The API license retains all rights apart from its stated use and unmodified distribution permissions. These are source/API review findings; no JourneyMap runtime jar or renderer compatibility is certified by this integration. The selected navigation implementation is the original city GPS and directory, using the same frozen physical road graph and closure set as trips. A future optional overlay can consume those identities without becoming a second route planner.

- Official API instructions: <https://github.com/TeamJM/journeymap-api/blob/1.21.1_2.0.0/docs/howto.md>
- Official API license: <https://github.com/TeamJM/journeymap-api/blob/1.21.1_2.0.0/docs/license.md>
- Official supported-client installation documentation: <https://teamjm.github.io/journeymap-docs/latest/client/installing/>

Lightman's Currency lists `lightmanscurrency-1.21-2.3.0.6.jar`, CurseForge project472521/file9048585, for Minecraft1.21.1 and NeoForge. Its Apache2.0 license permits the relevant redistribution conditions. Its documented coin, mint, bank, ticket, and trader systems do not establish a native SLR gold conversion. No currency conversion API or exact downloaded jar is asserted here. This phase keeps the existing native player/Hunter gold and the civilian/public service extension in those same gold units, with checked escrow, refunds, and conserved transfers. Adding an unverified second money supply would contradict that ownership contract.

- Exact listed currency release: <https://www.curseforge.com/minecraft/mc-mods/lightmans-currency/files/9048585>
- Official currency source: <https://github.com/Lightman314/LightmansCurrency>
- Official currency documentation: <https://github.com/Lightman314/LightmansCurrency/wiki>
- Published license: <https://www.curseforge.com/minecraft/mc-mods/lightmans-currency/license>

## Verified native Java integration

| Responsibility | Exact native boundary used |
|---|---|
| Road motion | Automobility `AutomobileEntity`, native hitboxes and component registries; original expiring `CityAutopilotAttachment` inputs |
| Native fleet construction | Automobility native frame/engine/wheel components, complete entity NBT, original six frame assets |
| Native transit registration | `MTR.sendMessageC2S`, `OperationProcessor.UPDATE_DATA`, `UpdateDataRequest`, native `Rail`, `Platform`, `Siding`, `Station`, `Route`, and `Depot` |
| Timetable/path generation | Native `GENERATE_BY_DEPOT_IDS`, native `SidingPathFinder`, and first-start `INSTANT_DEPLOY_BY_DEPOT_IDS` |
| Actual fleet models | `light_rail_3r_rht`, `oak_boat_medium_two_level`, and `a320` from the pinned native jar |
| Player boarding validation | The actual native `PacketUpdateVehicleRidingEntities` request is intercepted before its server queue and no-physics riding state; paid current tickets and exact connection identity are required for managed fleets |
| Actual passenger movement | Native MTR `VehicleRidingMovement` and native simulator riding identity; Automobility passenger seats for road journeys |
| Simulation clock | Exact-version accessor invokes the existing simulator's `tick(50)` once per game tick; no independent scheduler or web listener |

The native `Siding.generateRoute` clears its vehicle map, and instant deployment replays simulated time to populate a timetable. Both operations are therefore first-start provisioning only. An operational checkpoint on reopening validates saved native rails, routes, platforms, depot paths, and fleet records without regenerating or redeploying them. Missing or changed native state suspends service instead of replacing it. The native simulator constructor's saved clock and vehicle restoration are covered by the disk-reopen test, separately from the full rendered world reopen.

The selected jar contains an actual A320 aircraft and boats. It does not contain a reviewed helicopter model or a demonstrated VTOL control contract. A `HELICOPTER` enum is not an implementation. Private aircraft, helicopters, used-vehicle trading, guild fleet acquisition, and towing remain acceptance items until their concrete adapter and native journey are demonstrated; this audit does not relabel them as complete.

## Recorded development evidence and remaining gates

The attempt6 native run compiled production and all game tests and passed18 selected pure tests. It executed466 native tests,458 passing. The actual A320 native fleet completed takeoff, destination doors, and return doors. The actual original city bus and long C_ARR completed two thirteen-block-road turns, the graded approach, four-block clearance, and full-footprint parking under the production stopping policy. Train and boat return tests in this diagnostic run were contaminated by the reused disposable native world: previous depot IDs owned the reused sidings, producing `NO_SIDINGS`. Their earlier actual motion proofs remain recorded, but final proof requires a fresh disposable world plus the explicit internal save/reopen tests.

The full four-city planning case exposed real station approach conflicts. The first native-curve fitter reduced eight missing links to five; subsequent clearance work must pass the complete generated plan before railway connectivity is accepted. Core simulator fixtures do not prove that a generated city has reachable platforms, valid ticket UI, or a complete passenger journey. Those are separate combined-writer collision and rendered-world gates.

The development artifact remains optional and outside active-pack promotion. Final acceptance must identify the exact tested source, clean-world results, generated road/rail/ferry/flight journeys, ordinary-runtime compatibility, persistence and bounded performance. No paragraph in this audit substitutes for that final evidence.

## Private aircraft dependency and source notice

Simple Planes 5.3.9 is the selected optional native engine for player-piloted
private aircraft and helicopters. It remains an unmodified external runtime
dependency, downloaded independently and verified against the committed size
and SHA-256. No Simple Planes classes, models or textures are copied into the
Hunters and Gates jar. Automobility remains the road engine; MTR remains the
scheduled public-transit engine. All adapters use the same ownership and
economy records.

The exact official version API also publishes SHA-512
`5b76f6a571efb051f02a9e7a738a1530e17222fd511e8961273bd815f07ee671d0303aa20587fdc3183df3b8e059cb6b8c127c8ce167d2b6917cbef8e0b4524c`.
The jar metadata declares Minecraft `[1.21.1,1.21.2)`, NeoForge `[21.1.80,)`,
JavaFML `[4,)`, author SappyInsane, and LGPLv3. The upstream source snapshot
`3b1617cbdd6a88c645f9af6fb1ebad6714fbc798` declares version 5.3.9 and contains
the reviewed native plane, helicopter, engine, cargo, fuel and pilot APIs.
This is a source inspection identity, not a claim of a bit-reproducible rebuild
of the published jar.

- Exact official release: <https://modrinth.com/mod/simple-planes/version/tGW6Zlf9>
- Release metadata and original hashes: <https://api.modrinth.com/v2/version/tGW6Zlf9>
- Original artifact: <https://cdn.modrinth.com/data/74piZbBF/versions/tGW6Zlf9/simpleplanes-1.21.1-5.3.9.jar>
- Reviewed source: <https://github.com/przemykomo/simple-planes/tree/3b1617cbdd6a88c645f9af6fb1ebad6714fbc798>
- Source archive: <https://codeload.github.com/przemykomo/simple-planes/zip/3b1617cbdd6a88c645f9af6fb1ebad6714fbc798>
- Upstream LGPLv3 license: <https://github.com/przemykomo/simple-planes/blob/3b1617cbdd6a88c645f9af6fb1ebad6714fbc798/LICENSE>
- Preserved license text: [SIMPLE_PLANES-LGPL-3.0.txt](licenses/SIMPLE_PLANES-LGPL-3.0.txt)

Native flight, ownership enforcement, cargo, save/reopen, recovery and exact
full-pack compatibility still require their concrete acceptance results.
The presence of this dependency alone does not satisfy those gates.
