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

The first row passed the combined eight-pack baseline at 4ebc00d5a7d3670dc021f59f07140b0966e18164 (run 46585433584). The second row now has an isolated experimental test; the shader-enabled and toggle rows remain unverified. Do not install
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

## Approved test candidates

Complementary Unbound is the primary visual target; Photon is the secondary.
Both remain optional. Use known compatible release versions, not the latest
release at build time. The initial test candidates are:

| Role | Exact public release | Modrinth version ID |
| --- | --- | --- |
| Iris | 1.8.12+1.21.1-neoforge | t3ruzodq |
| Sodium | mc1.21.1-0.6.13-neoforge | Pb3OXVqC |
| Complementary Unbound | r5.6.1 | LXrX6oqm |
| Photon | v1.2a | rz2vlXVm |

The version pages and primary download references are recorded in
`addon/shader-test-candidates.json`. These are audit candidates, not installed
or tested binaries. The metadata-only shader audit workflow validates exact
Modrinth project/version identity, loader, Minecraft version, dependency
references, file URL, publisher SHA-512/SHA-1 and size. It inspects archive
metadata without executing or redistributing binaries and records SHA-256
for a separately reviewed test lock. The launch integration must use
reviewed immutable file hashes; do not execute a dynamically resolved
unreviewed mod.

The first actual shader run should use Iris + Sodium with shaders disabled.
Then test the approved primary shader at a low-cost CI profile and retain
separate shader-active evidence. Photon is a second matrix target. For
human RTX 3070 testing, start at High, 12 chunks, medium volumetrics,
2048 shadow resolution and motion blur/DOF off; these are proposed settings,
not an FPS prediction. No production shader lock or active profile change.

### Initial candidate audit finding

All four original artifacts passed published size and digest verification in
run 46585428562. The actual Iris 1.8.12 JAR declares an internal Minecraft
range `[1.21,1.21.1)` even though the release page advertises 1.21.1.
That range excludes the exact target, so file identity is not treated as
proof of compatibility. The read-only alternate release audit now inspects
Iris 1.8.8, 1.8.7 and 1.8.6, their exact required Sodium version IDs and
actual JAR descriptors/API signatures. No modified mod descriptors or
loader dependency bypasses are used. The recorded numeric range is a metadata discrepancy, not by itself an observed runtime failure. The experimental launch uses the original bytes and normal NeoForge dependency validation. Do not claim compatibility unless startup and the full runtime check succeed.

## Isolated shader-off experiment

The reviewed audit receipt from run 46585428562 is now recorded as
`addon/shader-test.lock.json`, independent of the managed pack lock.
The first launch experiment retains Iris 1.8.12 and its exact required
Sodium 0.6.13. The source metadata conflict is recorded rather than
edited. `tools/prepare_shader_test.py --mode iris-off` stages only the two
reviewed JARs into ignored addon/.shader-test-libs, validates SHA-1,
SHA-256, SHA-512, size and original metadata, and never modifies a player
profile or installs the shader ZIPs. Both shader ZIPs have reviewed hashes
for later experiments.

Run `./gradlew -PfullPackRuntime=true -PshaderSmokeMode=iris-off runClientSmoke`
from addon after preparing the usual full pack and test-only artifacts.
The opt-in mode adds these JARs only to the client-test runtime classpath,
uses a separate build/client-iris-test-world, and sets enableShaders=false
only in that disposable profile. It does not bypass dependency or GPU checks.
The actual loaded JAR identities and Iris API configuration/active state must
be verified at six checkpoints: title, join, reconnect, resource activation,
resource restoration and completion. All existing gameplay, rendering and
pack checks remain mandatory. A loader error, wrong bytes, silent fallback
without the expected mods, or missing API evidence fails the experimental job.
The ordinary baseline workflow remains independent. Shader-enabled and
colored-lighting functionality are not claimed by this test.
