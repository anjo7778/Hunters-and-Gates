# Roads 2.0.0 evaluation — candidate only

User-supplied file: `A:/téléchargement/roads-neoforge-1.21.1-2.0.0.jar`.
Inspected 2026-12-04 without executing, copying into a live instance or changing pack locks.

- Size: 324,573 bytes. SHA-256: `5c3d888244103ce70bc40331d18560b30f36a61df9a4265320d525e4e3eba48b`.
- Native metadata: `roads` 2.0.0, Deexel; Minecraft exactly 1.21.1; NeoForge `[21.1.0,21.2)`. This includes the current pinned 21.1.259. These are metadata checks, not gameplay compatibility.
- Official file: https://www.curseforge.com/minecraft/mc-mods/roads/files/9238373 . Project 1722866, file 9238373.
- Official description: https://www.curseforge.com/minecraft/mc-mods/roads . Layered asphalt/terrain blocks with 16 collision heights, white/yellow markings, guardrails, manual construction tools and an optional bundled 32px texture pack. The road-building tool is Creative-only and operator-restricted by default. Road blocks currently have no survival recipes.
- License is All Rights Reserved. The creator explicitly welcomes modpacks through a CurseForge/Modrinth dependency rather than bundling the JAR. No implementation or texture bytes have been imported into first-party source; no source-reuse grant is inferred.

Recommended role: optional native surface/material dependency for existing HG-planned city roads and construction. HG retains route identity, reservations, transport schedules, population, permissions, property and economy. The Creative marker tool is not evidence of autonomous city construction or an NPC road network.

Required before adoption: hash-match the original distributor file, dedicated/client startup, real Automobility wheels over consecutive layer heights and joins, native NPC walking/boarding/traffic over slopes, road markings and guardrail clearance, protected-property construction checks, actual construction/save/reopen and existing Phase 4 transport regressions. CityWorld does not automatically place Roads blocks merely because both mods are loaded. An explicit provider-aware surface adapter is needed, with saved policy/version identity rather than changing already built roads silently.

Status: promising for visual surfaces and smooth grades; NOT installed, integrated or runtime verified. The current combined Tellus/CityWorld trial remains separate.
