# All-family starter-kit verification — 0.4.0-alpha.1

The complete family-kit implementation passed [hosted run 46584131175](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46584131175)
at source `d28585b42c1df881c928b3bbb78ed72a888ed4f0`. The subsequent test-harness
revision explicitly fixes its camera perspective before captures and waits for
the actual client scale on scale-changing transformations. Release publication
still requires all checks for its exact final source, including those assertions.

The subsequent integration with the updated main roadmap separates implemented
kits from automatic acquisition. Natural draws retain the original four families
and weights; every other kit remains assignable. An additional unit regression
checks that boundary. The final-source pipeline must reverify the updated catalog
hash before publication; the earlier run below remains historical evidence.

| Evidence | Result |
|---|---|
| JVM unit tests | 24 passed |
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

The hosted client was capped at 30 FPS: 4,476 measured in-world frame intervals,
mean 36.37 ms, p95 52.65 ms and p99 70.26 ms. These include setup, skill changes
and reconnect; they are diagnostic samples, not a steady-state FPS promise or
proof of 200 simultaneous families. Allocation-spam safety is tested separately.

This verifies starter-kit behavior and rendering. Wider fictional move sets,
human combat/camera/audio acceptance, broad multiplayer balance, custom body
integration and expanded society growth remain tracked development. Promotion
adds the immutable release, actual distributable-pack checks and Studio
synchronization/rollback evidence before changing the installed pack pin.
