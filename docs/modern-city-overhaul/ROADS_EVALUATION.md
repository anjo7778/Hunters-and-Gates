# Roads 2.0.0 — isolated city-overhaul integration

User-supplied file: `A:/téléchargement/roads-neoforge-1.21.1-2.0.0.jar`.
Inspected 2026-12-04 without executing, copying into a live instance or changing pack locks.

- Size: 324,573 bytes. SHA-256: `5c3d888244103ce70bc40331d18560b30f36a61df9a4265320d525e4e3eba48b`.
- Native metadata: `roads` 2.0.0, Deexel; Minecraft exactly 1.21.1; NeoForge `[21.1.0,21.2)`. This includes the current pinned 21.1.259. These are metadata checks, not gameplay compatibility.
- Official file: https://www.curseforge.com/minecraft/mc-mods/roads/files/9238373 . Project 1722866, file 9238373.
- Official description: https://www.curseforge.com/minecraft/mc-mods/roads . Layered asphalt/terrain blocks with 16 collision heights, white/yellow markings, guardrails, manual construction tools and an optional bundled 32px texture pack. The road-building tool is Creative-only and operator-restricted by default. Road blocks currently have no survival recipes.
- License is All Rights Reserved. The creator explicitly welcomes modpacks through a CurseForge/Modrinth dependency rather than bundling the JAR. No implementation or texture bytes have been imported into first-party source; no source-reuse grant is inferred.

Recommended role: optional native surface/material dependency for existing HG-planned city roads and construction. HG retains route identity, reservations, transport schedules, population, permissions, property and economy. The Creative marker tool is not evidence of autonomous city construction or an NPC road network.

Required before adoption: hash-match the original distributor file, dedicated/client startup, real Automobility wheels over consecutive layer heights and joins, native NPC walking/boarding/traffic over slopes, road markings and guardrail clearance, protected-property construction checks, actual construction/save/reopen and existing Phase 4 transport regressions. CityWorld does not automatically place Roads blocks merely because both mods are loaded. An explicit provider-aware surface adapter is needed, with saved policy/version identity rather than changing already built roads silently.

Status after explicit user authorization: added to the experimental dependency lock and independently downloaded from the original distributor with identical size/hash. No live pack or existing free-roam runtime was changed. CityWorld's native modern street palette now selects `roads:asphalt`; resolved palette membership participates in saved provider identity. Existing HG road calls retain their original materials/geometry; a new explicit material strategy lets the same construction kernel produce native eight/sixteen-layer asphalt without relaxing foundation, damage or clearance checks.

Seven local native cases pass: all sixteen original collision heights and native block-state NBT; actual taxi and bus travel/braking across production-kernel grades; the same real NPC aboard the bus; actual taxi physics over all sixteen heights; ordinary villager AI/gravity navigation uphill/downhill; a real wall blocking navigation before exact restoration and resumed walking; and actual missing pavement/inventory obstacles denying drive clearance without repair. Physical travel is observed from the native bodies without relocation. Separate normal-world component proof confirms CityWorld actually generated original Roads asphalt (320 sampled blocks, 220 paved columns/130 clear columns).

The first integration checkpoint (`0b3fd549`) passes the whole local Society-absent suite of 648 native cases, including all seven Roads cases exactly once, with 965 JVM tests passing. Five schema/source-bound motion reports are independently verified; CI now requires the same XML cases, actual body UUIDs, course completion, uphill/downhill motion, braking, retained bus passenger and ordinary AI/gravity obstruction observations. Negative verifier tests reject missing/duplicate/failed cases, stationary/unbraked bodies, nonfinite values and bypassed navigation.

A separate normal combined Tellus+CityWorld+Roads server also passes four native checks and the independent verifier: real geographic spawn/country origin `[471170,67,-150613]`, actual varying terrain, a FULL road chunk with 296 native Roads asphalt blocks/220 paved columns/152 clear columns, and 16 supported rural columns. Its exact source-replayed GPL JAR is unchanged by the material integration. The raw suite and motion reports with canonical runtime-input hashes are retained under `work/evidence/roads-absent-seven-first-pass/`; earlier six-case proof remains a separate immutable receipt.

These are bounded component/handling tests, not full generated-city autonomous transport, render/performance, all road furniture or save/rejoin certification. The Society-present full suite and source-specific CI/rendered gates are pending. All user dev free-roam worlds and live pack locks remain unchanged.


### Bounded preparation follow-up

The first full Society-present audition completed 1,084 cases: 1,083 passed and one Roads taxi fixture failed before it could create its vehicle. The course's asynchronously loaded entity chunks had not all become ticking within the combined preparation/movement window (`position=null`, progress unchanged at 2). The failed complete XML/log and reports are retained separately under `work/evidence/roads-present-first-failed/`; this run is not an accepted full pass.

The fixture now separates bounded native chunk preparation (at most 6,000 native ticks and 30 seconds) from its existing active movement limits (1,750 vehicle / 1,950 walking ticks). An 8,000-tick outer cap bounds both phases. Missing preparation still fails explicitly with actual ready/required chunk counts; there is no entity relocation, forced speed, gravity/AI change or injected clock. Motion reports now include preparation ticks and the independent verifier requires that bound. Fresh native and CI verification is required for this test-only follow-up. The earlier 648-case proof remains bound to its original source, rather than being relabeled as a new-source full-suite result.

The follow-up passes all seven focused Society-absent native cases and the independent five-report verifier. Fresh full Society-present and CI results remain pending; the failed first full audition is retained.

## Generated combined-world handling trial (unaccepted candidate)

The opt-in `cityConstructionTrafficProof` test profile exercises the existing full Tellus/native construction world rather than a manually built handling course. It selects a finite segment through the original `RoadVehicleRoute` owner, requests normal FULL generation of at most 64 nearby chunks, and requires original FEATURES/road receipts plus actual Roads asphalt and body clearance before admitting a bus. No paving, route graph, transport registration, ticket, wallet or population owner is created by the fixture.

The actual native bus carries the same real villager through ordinary physics, driver inputs and collision. The unchanged existing handling bounds (6,000 preparation ticks/30 seconds and 1,750 movement ticks) apply within the original construction test limit. Completion requires actual travel, continuous native body/game ticks, braking, unchanged pavement and exact bus/passenger/collision-body/ticket cleanup. A fresh world and actual same-world new-server repeat must preserve its original course and saved owners. This is directed handling and boarding, not autonomous employment, paid transport, full route coverage or final integration acceptance. Compilation and native acceptance are pending; no pass is inferred from parser controls.
