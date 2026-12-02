# Phase 2 — development checkpoint (not release acceptance)

Base: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`. Active pack/release remains 0.5.0-alpha.5.
Branch: `feature/phase2-combat-appearance`; branch version `0.5.0-phase2-dev.1` is a development identifier, not a reserved publication version.

## Implemented in this candidate

- Local singleplayer HD UV PNG selection (64–8192, power of two) and exact slim/classic model choice.
- SAO native skin import design recovered from `anjo7778/sao-mod` at `284763658d64a730f5b440287c7bf10825d528e7`, without importing SAO progression, controls, or floor system.
- Bounded input, actual OpenGL texture dimension check, world-local atomic save, account/cape/elytra fallback, invalid-input rejection.
- Configurable Open Appearance key, deliberately unbound by default. Options > Controls > Key Binds > Hunters & Gates; select Slim or Classic, drop one UV PNG, Restore account skin to reset.
- Native mapping inspection for Agony and Moonless in WoM-present GameTests, independent of optional-absence testing.
- Disposable integrated client smoke fixtures (64 classic, 1024 slim, 8192 slim), armor and held items, native first-/third-person cameras, malformed replacement, real world disconnect/rejoin, original framebuffer PNGs, actual binding inventory and diagnostic frame intervals.

These are new **test definitions**, not recorded passing results. The native mapping probe does not perform attacks. The framebuffer probe does not certify Epic Fight pose deformation, all weapon/armor layers, chest geometry, or camera feel. Test fixtures are original synthetic textures; no personal artwork is included in GitHub.

## Dependencies

Development pins retained: Minecraft 1.21.1, NeoForge 21.1.259, Epic Fight 21.17.3.1, WoM 2.0.178. WoM is not present in the managed release.
Parkour investigation: CurseForge ParCool 3.4.3.3 NeoForge file 7760593 (project 482378), Epic ParCool 21.0.0 NeoForge file 7490217 (project 1259252). Upstream Epic ParCool branch declares Epic Fight >=21.14.4 and ParCool >=3.4.2.0, not an observed compatibility result. Obtain bytes, check embedded metadata, hashes, required/transitive dependencies, then test native/client fixture before any managed-pack promotion. Do not publish unverified pins.

## Still required before marking complete

- Native input: real combo execution, guard/parry/dodge, innate costs/cooldowns, weapon and offhand switching, interruption/recovery, NPC combat, existing powers and tournament suppression. Retain native ownership.
- Parkour: actual compatible JARs, dependency pinning, safe traversal and combat transitions, physical input conflicts including SLR/Tablet and movement keys.
- Appearance: locate the accepted standalone torso/chest geometry and settings (not just texture relief); bind them to actual Epic Fight skeleton and slim mesh; validate armor/first-person arms, clipping, holes, attachments, high-resolution performance, reset and persistence. Blinking optional.
- Real first/third-person gameplay including stairs, low ceilings, tight corridors, obstacles, weapon transitions and casting. Review original captures; distinguish automated assertions and human feel.
- Run unit/native/optional/rendered/city-regression gates against reconciled source; publish only a new unused version through RELEASING.md; verify public JAR/checksum; activate only after published-pack compatibility and Windows install/update/rollback/resync/repair checks. Preserve saves, personal settings and other instance.

No Phase 2 completion or publication is claimed by this checkpoint.
