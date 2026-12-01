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

## 3. Hunter society — native growth integration in progress

The branch now extends existing Hunter Society character records with stable
hidden potential, earned training, rare capacity unlocks and delayed public rank
evaluation. Identity follows the native hunter profile rather than a presence
entity. Inline native persistence keeps growth and activity checkpoints together;
duplicate observations do not award native XP or extension growth twice, and
malformed extensions are preserved in quarantine without replacing the character.

First enrollment waits for native bootstrap, population migrations, canonical
initialization and initial world history to finish. Existing native outcomes are
checkpointed. Native classes, mastery, equipment, injuries, scheduling and combat
AI retain their ownership; the extension projects earned numeric power through
native recalculation. These changes are not yet a new active pack release.

Human ranks are E, D, C, B, A, S, SS, SSS, EX and X. Starting strength, current
strength, registered rank and fixed potential are different values. No NPC gains
a limitless System or scales automatically to the player. Native rank fields
retain E..S, with higher extension ranks represented through numeric power.
Only the player has the planned path beyond the human ceiling to God.

See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md) for provisional balance,
native integration and validation boundaries. NPC use of the new custom power
families, shared ability targeting/resource/teamwork behavior, expanded encounter
and loot mappings, and client play verification remain incomplete. Retaining
native combat AI does not complete that custom-family integration.

Additional combat, visual, city, economy and gate mods are tracked separately in
[MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md), with their Phase 2/4 placement,
dependencies and candidate status. Their availability does not mark Phase 3 done.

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
