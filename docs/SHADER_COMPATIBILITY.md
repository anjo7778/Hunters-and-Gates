# V11 — Shader compatibility and lighting verification contract

The current native rendered client uses NeoForge 1.21.1 with the exact pinned
mod dependencies, but neither Iris nor Oculus is part of the managed lock.
The existing renderer already has independent opaque materials, depth-tested
translucent/emissive masks, mandatory readable effect geometry and four
quality presets. Full-bright rendering does not illuminate surrounding blocks,
and shader bloom is not guaranteed by a bright texture.

## Test matrix

| Environment | Required evidence |
| --- | --- |
| Existing shader-free client | Iris/Oculus absent, actual frames, all original effect/pack checks |
| Optional pinned Iris, shaders disabled | Exact loader/dependency pins, successful resource reload and unchanged native effect semantics |
| Optional pinned Iris, compatible shader enabled | Actual selected shader identity and active state; red/black Sans, beams, bone/eye materials, Shortcut, gate warnings, world labels and icons |
| Shader toggled off/on, reload, reconnect | Restored resources, no missing textures, no stale effect or user-settings mutation |

The first row is the explicit new evidence field in the existing disposable
client; the other rows are not yet implemented or verified. Do not install
Iris or shader dependencies into the managed profile without resolving exact
NeoForge-compatible versions, artifact hashes and permissions. Shader packs
are optional user-provided or independently verified test resources, not
redistributed donor artwork. The CI software renderer is not a substitute
for RTX 3070 human playtesting.

## Rendering invariants

- Core, warning and rank shapes remain readable without bloom.
- Dark Sans materials remain dark; red or other bright accents stay separate.
- Render state, depth testing, native animation transforms and buffer ownership
  remain explicit. No shader-specific replacement of gameplay state.
- Resource-pack toggles and local quality choices remain independent.
- Actual dynamic lighting requires an explicitly supported optional backend;
  avoid invisible light blocks, world edits and fake gameplay light claims.
- Record whether shader loading actually occurred. Do not call the shader-free
  screenshots shader compatibility evidence.

The next implementation should verify optional Iris and shader-off startup in
a separate disposable profile before selecting any shader-enabled matrix.
No new shader binaries, active profile changes or compatibility claims in
this commit.
