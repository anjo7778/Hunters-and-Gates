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

The first row passed the combined eight-pack baseline at 4ebc00d5a7d3670dc021f59f07140b0966e18164 (run 46585433584). The isolated shader-off experiment passed at 4cad3f9c80a5ac04557d55cdf4cb5e4e71d22f2f (run 46589984067). The shader-enabled experiments are implemented below; their results and toggle coverage remain unverified. Do not install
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

## Isolated shader-active experiments

The shader-off run passed its existing six checkpoints and complete native
client regression without changing the recorded upstream metadata or the
managed pack. V13's patched eye layer and nine-pack artifact also passed the
regular rendered-client run 46590024505. These receipts are not shader-active
proof.

The experimental workflow now runs an independent matrix of `iris-off`,
`complementary`, and `photon` with fail-fast disabled. Each active mode stages
only its reviewed Iris/Sodium pair and selected original shader ZIP. Gradle
checks all selected file hashes and copies the shader into a separate disposable
client directory (`client-complementary-test-world` or
`client-photon-test-world`), with explicit Iris pack selection. Neither active
mode changes a managed manifest, launcher configuration, donor archive, shader
source, or production classpath. The shader's original settings are retained
in the first experiment; four-chunk distance and the existing 960x540 smoke
viewport constrain CI load. Software OpenGL limitations may cause a real failure.

Run locally in a disposable build profile (after the normal full-pack fetch):

```sh
python tools/prepare_shader_test.py --mode complementary
cd addon
./gradlew -PfullPackRuntime=true -PshaderSmokeMode=complementary runClientSmoke
# From the repository root after the client exits:
# python tools/verify_client_smoke.py --shader-mode complementary
```

Use `photon` in all three commands for the secondary candidate. Every active
run must verify the actual loaded mod versions/JAR hashes and selected shader
ZIP hash, Iris configuration enabled, loaded pack name and no fallback. A
world pipeline is mandatory after joining, reconnecting, activating/restoring
packs, and at completion. The title checkpoint may lack a world pipeline but
must still select the reviewed pack without fallback. Nine key screenshot
captures also require live active-pipeline checks in the same frame, including
blaster, beam, Shortcut, reconnect, animated effects, Omega and resource
reload/restoration. The existing visual and gameplay evidence gates remain
unchanged; Python fixtures explicitly reject wrong identity/hash, fallback,
inactive world frames and missing receipts. Failed runs retain bounded diagnostic
artifacts. Active-shader results are pending; runtime toggling, dynamic colored
illumination and physical RTX 3070 visual/performance acceptance remain separate.

## Opt-in runtime shader toggle round trip

Prepared independently on the `development/visual-shader-toggle` candidate
branch so the active shader matrix on `development/visuals` can finish
without cancellation. Run this additional test only after the matching
shader-active baseline succeeds. The ordinary smoke path remains unchanged
unless `-PshaderToggleSmoke=true` is explicitly provided; the verifier must
also be given `--require-shader-toggle`.

```sh
python tools/prepare_shader_test.py --mode complementary
cd addon
./gradlew -PfullPackRuntime=true -PshaderSmokeMode=complementary -PshaderToggleSmoke=true runClientSmoke
# From the repository root:
# python tools/verify_client_smoke.py --shader-mode complementary --require-shader-toggle
```

The opt-in run uses its own `client-complementary-toggle-test-world` directory
(or `client-photon-toggle-test-world`). It calls the real Iris API on the
client thread to disable and restore the same selected pack, without
rewriting shader files. Three ordered comparison screenshots reuse the
same Cinematic effect gallery and retain its existing geometry and red/cyan
framebuffer gates. Separate runtime receipts require on/off/on pipeline
state, the expected loaded/selected pack identity, no fallback, and the
reviewed archive hash at every comparison frame. Assertions check the same
world and player identity, selected resource-pack order, local visual
quality and absence of stale eye cues after each transition. The full
ordinary regression and subsequent resource restoration checks still run.
Python fixtures reject absent receipts, failed restoration, wrong pack/hash,
fallback, stale/unordered images and missing preservation checks.

This is candidate test implementation, not a claim of a successful native
shader toggle or real dynamic lighting. The first active-shader matrix is
still pending; no managed profile or production shaders are touched.

## Active matrix failure review and next candidate

Run 46591276228: iris-off passed; Complementary reached gameplay with the
active pipeline, but the cooldown-repeat check failed after a three-second
framebuffer capture. Bone Barrage's real cooldown is 60 ticks. The native
hotbar repeat assertion now calls the actual SLR handler twice in one server
task in a fresh disposable fixture. It still requires a paid first cast,
active cooldown, unchanged construct count and no second mana deduction.
The original real-input first-cast and frame checks remain mandatory. This
removes the timing ambiguity; it does not assert the old failure was proven
to be a cooldown expiry or change the production cooldown.

Photon's default shader failed at title: deferred4_a shared memory
36860/32768. The upstream author recommends disabling SH Skylight for
this exact error (https://github.com/sixthsurge/photon/issues/357). The next
CI-only Photon candidate retains the immutable ZIP and verifies that its
settings contain SH_SKYLIGHT before writing an Iris option sidecar setting
SH_SKYLIGHT=false. The sidecar is checked at startup/completion/toggle
frames. Receipts label this profile separately from original settings;
no shader source, production configuration or hardware limit is modified.

The toggle candidate's Python preflight found a missing legacy diagnostic
word in the missing-beam screenshot error; that contract is restored.
Toggle code is included in the visual branch but remains explicitly opt-in
via the documented Gradle and verifier flags. A normal push reruns the active
matrix without toggling. No success claim until current runtime evidence.

### Shader gallery comparison correction

Run 46596483972 retained the failing actual framebuffer. The earlier camera
orientation change did not solve it: the upper red beam is visibly pale pink
against the bright sky, while the player's body occludes the lower beam.
The next test uses a temporary neutral gray wall, fixed first-person camera,
and hidden HUD. An effect-free reference frame and both active effect frames
require actual shader pipeline receipts. In active shader modes the localized
red/cyan test requires brightness increase, a minimum hue difference and a
minimum chromatic change against the matching neutral scene, independently
in the upper and lower bands. The original strict absolute tests remain for
shader-free and toggle-disabled frames. Geometry budgets are unchanged.
No production palettes, shaders, or attack parameters are modified. Native
shader-active results remain pending.

### First complete active shader regression

Run 46656027681 at a1b12674 passed the entire Complementary Unbound
original-settings client regression. This includes all previously required
actual casts, localized gallery colors, reload/restoration and reconnect
receipts. The isolated Iris-disabled row failed its warm animation pixel
check after the new first-person neutral backdrop was introduced. The
Photon SH Skylight-off row reached Omega stabilization but failed its
absolute violet check. Both had successful previous actual blaster captures.

The neutral backdrop is now restricted to shader-active tests, restoring
the earlier native shader-free fixture. Failed animated and Omega frames
are retained for diagnosis. The decorative stabilization pulse is moved to
an outer band (radius 1.32–1.56 times the gate rim, peak opacity .64), so it
does not directly blend over the mandatory violet rank rim. This is a
production cosmetic change, not a change to gate state or a relaxed pixel
gate. New tests retain the existing color and geometry requirements.
The complete current matrix and the optional off/on round trip still need
successful native results; no hardware FPS or combined Veil support is claimed.

## Complete fixed shader matrix and dedicated off/on follow-up

Run 46657639613 at be6e10df passed all three independent renderer rows:
Iris/Sodium shader-off, Complementary Unbound original settings, and Photon
with the audited SH Skylight-off test profile. Native cast captures, gallery
checks including the corrected Omega pulse, and resource reload/restoration
passed. The shader-disabled and shader-active successes refer to those exact
isolated configurations, not arbitrary driver settings or RTX hardware.

The old shader-toggle branch now follows that successful source. Its push
workflow explicitly runs the full client in each active shader profile
with the opt-in off/on round trip enabled. Additional server-side snapshots
verify the immutable saved Crimson appearance, family, native class/rank,
System access and all native equipped slots/learned addon powers before,
during and after the native Iris transition. No transient mana/timing state
is frozen or restored. All prior actual pipeline/frame/hash and local world,
pack order, quality and expired cue gates remain mandatory. The dedicated
round-trip result is pending; the already-passed ordinary matrix is retained.
