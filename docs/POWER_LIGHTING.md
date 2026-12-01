# V15 — optional colored power lighting candidate

The existing emissive textures remain the default and require no new mod.
The separate experimental Veil 4.5.2 bridge adds actual client point lights
through the documented renderer API, not invisible world light blocks.
It uses a bounded allocation plan derived from synchronized construct and
effect state. Gaster Blaster charge, clipped firing beam, bones, and Shortcut
endpoints use their existing saved cosmetic colors. Black does not emit.
The aura masks, game simulation and attack geometry remain unchanged.
Low uses no allocated lights; Balanced/High/Cinematic cap at 4/12/24.
Beam samples stay inside the server-clipped interval. Allocation is
per-client, nearest/prioritized, and freed when a cast expires, quality
changes, the level/renderer changes, the client disconnects, or the user
disables the feature. No player settings or worlds are rewritten.

Veil 4.5.2 (Modrinth release IpGnlNgK, NeoForge 1.21.1) documents the
PointLightData, LightRenderer and LightRenderHandle APIs. Its current
Sodium integration requires a newer line than our locked shader experiment.
This candidate therefore refuses Iris/Sodium/Oculus entirely; a later
separate Veil + Iris compatibility audit must review a mutually supported
renderer stack. It never modifies the existing pack lock or bundles Veil.
See https://modrinth.com/mod/veil/version/IpGnlNgK and the official
https://foundrymc.github.io/Veil/ API reference. Shader-aware Veil
compatibility mods are candidates, not approved dependencies.

After an independently reviewed Veil-only profile is available, enter
/hunterlighting on in that disposable world; /hunterlighting off removes
owned handles. The feature defaults off and is session-only. The pure
budget tests and addon compilation can run without Veil. A metadata-only
audit verifies the original candidate bytes against the publisher's hashes.
A separate exact runtime pin and native positive/negative framebuffer
comparison (light on stone, occlusion, simultaneous colors, expiry,
resource reload/reconnect) are required before claiming lighting works.
No GPU performance, shader-active lighting, or other power family lighting
is certified by this implementation.

## Dedicated native lighting verification

The exact Veil 4.5.2 JAR and API audit passed in run 46595598010.
The reviewed bytes are recorded in addon/veil-test.lock.json. An opt-in
`-PveilLightingSmoke=true` client test (with `-PfullPackRuntime=true`)
uses client-veil-test-world and only the original pinned Veil JAR. It
does not mix the Veil receipt with the shader-free regression receipt.

The first real lighting experiment constructs an unlit smooth-stone room,
freezes only the disposable simulation, and spawns one genuine synchronized
Crimson charging construct. It captures the same wall patch before,
during, and after enabling the real Veil backend, away from the construct's
geometry. Required evidence includes a red-channel surface increase,
restoration, unchanged vanilla block/sky light, valid native handle
allocation and cleanup on actual source removal. The original JAR hash,
frame hashes, ordering and complete lifecycle are checked separately.
This is a new experiment; native success is pending. Beam/Shortcut multi-
light tests, occlusion stress, quality transitions and actual hardware
testing remain separate milestones.

## Successful surface-light verification and crowded-source follow-up

Native Veil-only run 46655717276 at 10b41a85 passed 32 checks and three
actual frame captures. The nearby stone wall's mean red channel increased
20.2254, the floor increased 24.9868, the far-wall control was unchanged,
and the light-off restoration and source-removal checks passed. The tested
source is a real synchronized Crimson charging construct. This certifies
that isolated Veil lighting path, not Iris coexistence or all power families.

The next disposable fixture spawns 26 frozen cosmetic charging sources,
with independently snapshotted Crimson and custom blue palettes. This is
not an alteration to gameplay's cast cap. It verifies 4/12/24/4/0/12/0
actual native handles through quality changes and final source removal,
inspecting Veil's light registry directly for the expected immutable RGB
and position, duplicate handles and occlusion flags. The framebuffer
comparison remains mandatory. The crowded-source verification is pending
until the new run completes; performance, beam/Shortcut lighting and
shader coexistence remain separate.

## Verified crowded-source budget and native path follow-up

Run 46656988231 at 80d27dce passed 56 native checks, including all 26
independently snapshotted charging sources, direct Veil registry inspection,
4/12/24/4/0/12/0 native allocations and both red/blue colors. Wall and floor
illumination and restoration were reverified. The next disposable test
advances actual construct and effect ticks in the frozen stone fixture;
it measures the charge-to-firing transition against the real seven-and-a-half
block collision-clipped beam, verifies both validated Shortcut endpoints,
tracks a moving bone and checks natural expiry/collision cleanup plus black
non-emission. It never writes synchronized render fields to fake a firing
state. Native light data must match exact positions, RGB, radius, brightness
and occlusion. The renderer now skips re-uploading unchanged lights while
continuing to update moving or fading sources and invalidated handles.
These new path checks and optimization await native retest. Shader coexistence
and physical GPU performance remain unverified.
