# Hunters & Gates development scope

This records the accepted direction separately from implementation status.
The first implementation is the player-power alpha described in POWERS_ALPHA.md.

## Project boundaries

- Minecraft 1.21.1 / NeoForge; singleplayer first.
- Keep SLR's System/status window and one authoritative progression model.
- Use Epic Fight and native Weapons of Miracles combat; add compatible ParCool /
  Epic ParCool traversal after testing the exact versions together.
- Reuse existing animations. No custom player combat animation pipeline.
- This is independent from the SAO gameplay project. No SAO wheel, floor system,
  stance framework or separate mastery tree is part of this initial scope.
- The approved shared appearance work is the standalone 8K skin/custom-body
  renderer. Its extraction and Epic Fight validation are still pending here.

## 1. First playable power slice — completion candidate 0.2.0-alpha.2

- Native skill registration, mana/cooldown ownership and saved player family.
- Sans: bones, manual short teleport and one charged blaster.
- Lightning: reinforcement and a limited chain attack.
- Spirit Arsenal: a small coordinated floating-weapon formation.
- Kinetic: verified guard-energy storage and an aimed release.
- Native GameTests, reproducible build and a verified permanent prerelease.
- Managed Test Studio delivery code, hashed addon/dependency pins and journaled rollback.
- Studio 0.5.1 is published and the eight-mod alpha pack is active in the shared
  `MTS-Hunters-and-Gates` Prism instance.
- The completion candidate adds actionable awakening/help/status feedback and
  regression coverage for first-use commands and shared-instance delivery.
- A disposable, rendered Minecraft client check must pass alongside native
  GameTests before the next powers release is published. The verified release
  must then be pinned and pass the distributable-pack compatibility check.

Phase 1's visuals are the existing item-model effects: bones, swords and one
charged skeleton-skull blaster. A custom Gaster Blaster model and subjective
combat/camera polish are later work. Automated rendered-client evidence is kept
separate from physical-input playtesting and the user's Windows experience.

## 2. Combat, appearance and movement baseline — planned

Pin a tested Epic Fight/WoM/SLR bridge combination, then parkour. Verify normal
walking, running, turning, weapon transitions, spell use, narrow interiors and
camera behavior. Integrate the standalone 8K skin and custom torso/chest geometry
against the selected Epic Fight skeleton before adding unrelated graphics mods.

## 3. Hunter society — planned

NPCs receive stable coherent power profiles and develop toward an individual
hidden absolute ceiling. Starting strength, current demonstrated rank and
potential are different values. Ordinary training and rare reawakening can unlock
capacity within that original ceiling. Human NPCs cannot exceed X or gain a
limitless System. Only the player has the path beyond the human ceiling to God.

Proposed rank ladder: E, D, C, B, A, S, SS, SSS, EX, X, Omega/God. These expanded
labels require encounter, loot and integration mappings; they are not currently
implemented by the power alpha. No automatic world-wide scaling to the player's
rank. NPC ability use needs actual AI for targeting, resources and teamwork.

## 4. Living world and gates — planned

Modern cities, hunter registration, guilds, contracts, raids, rescue/extraction,
gate breaks, emergency response and reconstruction. Use existing structures and
mods where verified; avoid puzzle-dependent dungeons. Persist offscreen outcomes
and NPC identity. Singleplayer world time stops while the game is closed.

Keep native dungeon content and identify overlapping campaign/skill/guild systems
before integration. Death/injury, replacement hunters, recruitment and recovery
must let society continue without making individual lives meaningless.

## 5. Tournaments and suppression — planned

Official tournaments use knockout/surrender/ring-out rules and effect cleanup.
Separate genuine newcomer events from rank-limited open events. A powerful player
can enter the latter with enforced effective-power limits. Suppression must cover
damage, health, mana, speed, defenses, equipment, summons and lingering effects,
and cannot create healing/mana by toggling. Concealment is a separate information
effect. Releasing the limiter during an eligible event disqualifies the entrant.

## V. Resource packs and visual identity — parallel development track

This track runs alongside gameplay and power development, not after the entire
world is complete. The visuals branch is `development/visuals`. See
[Visuals workspace and integration contract](../visuals/README.md).

| Stage | Scope | Initial status |
| --- | --- | --- |
| V1 | Shared emissive/tintable material and effect profile contract | Data, cast snapshot API and reusable textured 3D renderer; ability hookup pending |
| V2 | Power Appearance Studio: presets, independent colors, per-player saved cosmetics | Standalone preview + native editor/save protocol verified in rendered client |
| V3 | Power-specific beams, particles, trails and impact effects | 3D beam/billboard gallery verified; animated trails, charge and impact candidates; ability hookup pending |
| V4 | Match ability effects to Codex's models, native animations and licensed sounds | Planned |
| V5 | Gate visuals by rank and type, readable threat telegraphs | Planned |
| V6 | Equipment materials, rarity effects and accessories | Planned |
| V7 | Modern-world roads, architecture, shops and interiors | Planned |
| V8 | Gate-world and dungeon environmental textures | Planned |
| V9 | Visual polish and icons for the native SLR/SLS UI | Planned |
| V10 | Verified third-party resource overrides | Planned |
| V11 | Iris/shader/no-shader compatibility and optional lighting/bloom | Planned |
| V12 | Low, Balanced, High and Cinematic presets; client/performance regression evidence | Local shared-renderer quality preference implemented; performance tests pending |

Sans is the reference implementation: classic, crimson/black, void, divine,
frost and free custom colors. Independent skull material, eye, charge, beam
core, beam glow, aura, bone material/glow, soul aura and shortcut trail colors.
Changing colors is cosmetic only: native mana, cooldown, rank, skills, damage,
awakening, and mechanical warning colors are unchanged. Dark materials use
contrasting emissive accents, not an assumption that black emits light. No
grinding or rank prerequisite for cosmetic colors. Preserve the existing
SLR/SLS status and skill interfaces, and reuse the approved HD skin renderer.

Core visual assets needed by abilities belong in the addon at integration time.
Optional environment/compatibility packs remain separately installable.
No third-party models, textures, sounds or binaries may be copied without an
asset-level license/attribution check. Codex owns combat and animated assets;
this track owns visual profile data, original effect textures, appearance UI,
and client presentation. The main gameplay track owns simulation and progression.
Use pull requests and a shared appearance adapter contract rather than
concurrent edits to combat files. Compilation or a successful server boot does
not prove effect rendering, shader compatibility or physical-input playability.

## Later power candidates — not part of the initial build

Bloodcraft, spatial manipulation, marked teleportation, resonance, seals/wards and
other selected coherent families. Rarity describes the kind of power; rank and
potential determine its strength. New effects should plug into the same native
System, not introduce another XP economy or skill tree.

## Evidence standards

Compilation, rule tests, native GameTests, pack startup and client playtesting are
different checks. Report each honestly. Never replace missing visual/gameplay
evidence with a successful server boot. Keep test worlds and third-party binaries
out of source control, and preserve existing player progress in Studio updates.
