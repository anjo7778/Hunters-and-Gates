# All-family starter-kit verification — 0.4.0-alpha.1

The immutable [0.4.0-alpha.1 starter release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.4.0-alpha.1)
passed [final-source run 46591574597](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46591574597)
at source `1caa512db286d7907229f634a3b3f99b92d09163`. Publication completed only
after the build, native tests and rendered client passed for that source.

Catalog SHA-256: `113292698e721723c1c85b486eaaf3b3da62c9ed40a7e0f7c1e7aebae2365897`.
Released JAR: 1,154,092 bytes, SHA-256
`697b960ec7ca08fffae9a3df952d61cfc3e3944a1996148b8c525265404a7dd4`.
The downloaded published bytes, checksum asset, mod identity/version, packaged
contents and all 35 asset records were independently verified before pinning.

Natural draws retain the original four families and weights; every other kit
remains assignable. The tests include that acquisition boundary, fixed camera
perspective and actual client scale for scale-changing transformations.

| Evidence | Result |
|---|---|
| JVM unit tests | 25 passed |
| Native Minecraft GameTests | 199 passed, none skipped |
| Full player matrix | All 223 skills across all 74 families |
| Full NPC matrix | All 149 starters across all 74 families |
| Player-only progression | All 74 NPC Authority attempts rejected |
| Rendered client | 1,889 steps, 243 current frame captures |
| Imported/derived asset records | 35 verified, packaged notices retained |
| Compatibility in the rendered run | Epic Fight 21.17.3.1 and WoM 2.0.178 loaded together |

The native matrix checks real damage, healing, repair, attributes, movement,
control, summons, clones, borrowing and defensive outcomes through native state.
Additional regressions cover multi-target temporal control/expiry, saved AI
restoration, actual projectile reversal, one-use rebirth, safe phase recovery,
shared allocation limits, out-of-combat NPC healing, native NPC casting and summon
reward protection. Native player rank/class/level are preserved during execution.

The client uses actual native SLR hotbar/network input. Every new skill must
spend native mana and produce a source-specific production renderer callback in
a captured frame; cooldown alone is insufficient. Summons require their native
model in view, beams require a firing-stage frame, and phase uses native movement
through solid blocks followed by collision/gravity recovery. Both native tutorial
screens use their existing session-only Later handler in this disposable fixture.
Artificial System/level-100 Authority setup is restored before real save/reconnect.

Test evidence is bound to the exact source SHA and catalog-byte SHA-256. Changed
images, stale kit definitions and incomplete family coverage fail closed. The
release bundle excludes all test mods/classes and third-party runtime classes.

The hosted client was capped at 30 FPS: 4,323 measured in-world frame intervals,
mean 37.73 ms, p95 62.16 ms and p99 80.35 ms. These include setup, skill changes
and reconnect; they are diagnostic samples, not a steady-state FPS promise or
proof of 200 simultaneous families. Allocation-spam safety is tested separately.

This verifies starter-kit behavior and rendering. Wider fictional move sets,
human combat/camera/audio acceptance, broad multiplayer balance, custom body
integration and expanded society growth remain tracked development. Promotion
adds the immutable release, actual distributable-pack checks and Studio
synchronization/rollback evidence before changing the installed pack pin.
