# Phase 4 transport engine selection and adapter boundary

## Exact supported platform and artifacts

The integration targets Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**. Neither a mod name nor a file listing counts as a native compatibility result. The dependency lock, deterministic download/patch pipeline, compilation, GameTests and rendered modern-world checks are separate gates.

| Role | Selected upstream artifact | Exact source identity | SHA-256 |
|---|---|---|---|
| Road vehicle engine | `automobility-0.5.0.b+1.21.1-neoforge.jar`, 1,238,335 bytes | Official FoundationGames release `0.5.0.b+1.21.1`; source commit `3dc9e8cd01a8838811f9825c3b1d68e38cb0bec2` | `06f66575d4451cf003ff44ab52cf0f825d0ced7f0b250bcb037f143115a0a1a5` |
| Reviewed compatibility distribution | `automobility-0.5.0.b+1.21.1-neoforge-hg1.jar`, 1,238,327 bytes | Produced only from the exact previous artifact by `tools/patch_automobility.py` | `ae7a75534e968067307d3dd8398a0c102777ae967b8c8be5b2b9d418a631404e` |
| Rail, water and aircraft simulation | `MTR-neoforge-4.1.0-beta.2+1.21.1.jar`, 110,673,298 bytes | CurseForge project 266707, file 8371973; declared native version `4.1.0-beta.2` | `ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa` |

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
