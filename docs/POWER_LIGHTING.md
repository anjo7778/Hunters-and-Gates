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
