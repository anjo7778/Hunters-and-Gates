# V5 — Gate visual contract (first implementation)

This is presentation only. The main gameplay track and native SLR gate/dungeon
providers own actual gate identity, location, rank, type, state, countdown,
entry/exit, collision, rewards and break events. No new gate entities,
dimensions, teleport abilities, rank assignments, or countdowns are added.

## Design decisions — provisional visual palette

Standard gates keep blue dimensional energy. Red Gates retain red energy
even while stable. A potential persistent world gate has a teal core, but
WORLD is only a descriptive adapter input and not an implemented gate type.

| Rank | Rim color | Rank pips |
| --- | --- | ---: |
| E | Silver-blue | 1 |
| D | Pale teal | 2 |
| C | Green | 3 |
| B | Bright blue | 4 |
| A | Violet | 5 |
| S | Gold | 6 |
| SS | Amber | 7 |
| SSS | Pink-magenta | 8 |
| EX | Pale purple | 9 |
| X | White | 10 |
| Omega (Ω) | Luminous violet eclipse rim | Dedicated Ω glyph |
| Unknown | Neutral grey | 0 |

These accents are not the official balance ladder or native SLR colors.
An explicit Omega gate rank is now supported above X in the visual catalog.
OMEGA and Ω map to a dark eclipse interior, luminous violet rim, and dedicated
Ω symbol. The inner energy ring preserves the actual gate type color.
Omega is not automatically unstable or a dungeon break. Only the authoritative
gate provider can classify a gate Omega. Player God-class progression is
separate; GOD is not a gate rank alias. Spawn rate, difficulty, eligibility,
and NPC ceilings are not defined by this renderer.
Unknown rank labels are preserved in gameplay; the visual adapter shows '?'.

| Authoritative state | Mandatory visual |
| --- | --- |
| STABLE | Portal surface and rank rim; no warning glyph |
| UNSTABLE | One amber warning triangle |
| BREAK | Two red warning triangles |
| CLOSED | Muted rim and rank pips, no active surface |
| UNKNOWN | Question marker and dimmed surface; not marked safe |

Warning geometry is independent of the portal's type/color and local detail.
Use `GateInspection` for accessible text in the gate UI and map adapter.
Native labels and a read-only inspection screen are source candidates; the
real gate provider must explicitly invoke them with an authorized snapshot.
Never translate a missing countdown into BREAK, or treat any RED type as BREAK.

## API

```java
var appearance = GateAppearance.of(rankId, gateTypeId, authoritativeStateId);
GateVisualRenderer.render(pose, buffers, localCenter, localRight, localUp,
    visualHalfWidth, visualHalfHeight, renderTicks, appearance,
    ClientVisualSettings.quality(), packedLight);
```

The supplied plane remains aligned to the gate. The helper draws a slow
internal swirl and soft optional halo, plus independent surface/rim/rank/warning
masks. Caller owns the local transform, resource availability, culling, buffer
flush and gameplay/network lifecycle. Gate geometry is depth-tested and does
not require a shader pack; actual bloom/dynamic illumination require further
integration. Half-width is bounded to 0.2–3 blocks and half-height to 0.3–5.
Rank pips (or the dedicated Omega glyph) and warnings remain on Low.
High/Cinematic Omega gates add four/eight orbiting dimensional sparks.
Closed gates retain the muted rank emblem without an active surface.
No packets, world queries, chunk loads, saved data or autonomous effects.

## Stabilization and dimensional turbulence

The integrator may call GateVisualRenderer.stabilization with authoritative
normalized progress. It draws a contracting teal rim and fades out. It
creates no gate, state change, timer or effect entity; invalid/completed/closed
calls draw nothing. It must not suppress mandatory warning shapes.
Rotating masks and sparks simulate dimensional turbulence, not shader
refraction or screen-space distortion.

## Read-only gate information and inspection

The provider supplies an immutable `GateInspection` with a `GateAppearance`
and optional nonnegative reported break ticks. It is responsible for filtering
information the particular viewer may know; unknown or concealed values must
be passed as unknown/not reported. There is no scanning, packet handler,
prediction, local countdown clock or client state mutation here.

The report displays rank (including Omega spelled out), gate type, current
status, and the reported countdown rounded up to whole seconds. Unknown
timers are not reported; breaking/closed gates display not applicable.
A reported zero timer never implies a break or automatically changes the
state. The consumer may update the screen with a fresh provider snapshot.
Stale snapshots are explicitly labeled reported, not a live clock.

`GateLabelRenderer.render` draws two readable world-space lines (rank/type,
status), using depth-tested font rendering and the supplied camera rotation.
It caps the label width at 1.35 world units to reduce nearby overlap,
rejects invalid or >24-block distances, does not use see-through labels,
and does not locate or disclose hidden gates. The native renderer must pass
a suitable anchor above the gate and its existing warnings. `GateInspectionScreen`
is a read-only panel; the only action is Close. The future native adapter
owns targeting, interaction, authorization, lifecycle, and server updates.
No additional progression interface replaces the existing SLR UI.

## Testing

Pure JVM tests check independence, unknown/closed states and bounded periodic
motion. The rendered-client fixture draws a stable B standard gate and stable
S Red Gate, then switches only the Red Gate to a break-warning state at Low
quality. It checks expected surface/rim/pip/warning counts and blue/red pixels
and captures both frames. Those checks passed at ec3cbdacf2bd2719aa1f45c048d05c79386fd2a1.
The expanded Omega gallery (Low, break Cinematic, stabilization overlay)
also passed the combined native and rendered-client tests at
7b4bd1f7c06715bca8a878702ef8d8d9ad1394f9 (run 46569791847).
The next isolated fixture also checks nearby label submissions, far-label
culling, a real read-only inspection screen and an explicit provider update
from unstable to break, with mandatory framebuffer captures. These checks do
not establish native provider authorization or visibility.
The fixture is not a live dungeon; native gate mapping,
visual alignment, human readability, shader compatibility and many-gate frame
times must still be tested when gameplay integration is ready.

## Native provider ABI candidate

The current main gameplay branch uses GuildGateHelper for entry/identity and
Hunter Society's GateEntryManager for server-side civic authorization. Those
entry hooks are not client visual disclosure permissions. The read-only audit
inspects the exact locked SLR 1.3.3, Dungeon Expansion 0.34.1-beta and Hunter
Society 1.0.11 JARs after size/SHA-256 validation. Bounded class declarations,
JVM descriptors and relevant tracked-data/renderer call sites are retained
in a CI receipt. No arbitrary NBT access, gate mutation, server scan, new
packets, inferred rank or renderer replacement is installed. The actual
client-disclosed fields and existing renderer transform must be established
before enabling a native gate presentation bridge. This audit is pending.

## First actual native gate UI binding

The inspected Hunter Society GateEntryScreen constructor receives a
CompoundTag and the existing rank display reads gateRankLabel. The
optional exact-byte-pinned constructor adapter retains only that bounded
explicit rank label as an immutable GateInspection. No unreviewed type,
stability, break timer, arbitrary NBT, server access or new packets are
used. The native screen is not replaced: an additive rank accent and
reported-rank label are rendered by the existing screen's post-render
event on sufficiently large viewports. Missing/unsupported ranks or
provider bytes leave the screen unchanged. This is a native client
presentation path, not yet a real server gate state or world-renderer
binding.

The next actual rendered-client test opens the real native entry screen
through its existing constructor with a disposable explicitly disclosed
S-rank fixture. It requires the optional mixin, unknown-field preservation,
visible independent gold rank accent in the actual framebuffer and close
without entry. A synthetic payload is not evidence that the real server
provides Omega, stability or timer metadata. The deeper renderer/payload
ABI audit identifies the reviewed render callback and exact disclosure
keys for the next provider adapter. Native verification is pending.

## Native gate UI validation and first world-space attachment

Run 46664810681 at 8dac0f5a passed 366 native checks and 55 screenshots,
including the actual optional GateEntryScreen constructor, immutable
reported-rank snapshot, independent visible gold badge and closure without
entry. The focused donor audit also found that Dungeon Expansion calls
setCustomNameVisible(false) for some named datapack gates. No hidden name
or rank is read, parsed or exposed in the world renderer.

The next native world candidate listens to the exact reviewed SLR RedGateEntity
and RedGateRenderer via GeckoLib's actual entity post-render callback. An
isolated per-world-pass nearest set is bounded to 16 sources within 24 blocks.
Only alive, visible, line-of-sight native gates receive an additive camera-
facing red rim and optional orbiting sparks based on native entity dimensions.
Low leaves the original gate alone; Balanced/High/Cinematic add 1/5/9 quads.
The native portal mesh, texture, entry behavior, rank, state and timers are
unchanged. No private gate labels, provider NBT or arbitrary entity scans are
used. This is a type-only decorative aura, not a full native UV or portal-plane
replacement, nor authorization to expose Omega/Red status on datapack gates.
The new native fixture creates the reviewed actual Red Gate entity in a frozen
disposable world, checks native renderer invocation at Low and High, captures
actual frames and discards it before restoring simulation. The candidate
remains unverified until the new build passes. Real gate gameplay state and
full provider-aligned portal designs remain separate.

## Model-fit visual review and correction

Run 46666452992 passed 382 native checks and 57 screenshots, including the
first real native Red Gate entity render and removal. Visual review of
native_red_gate_high.png exposed a flaw in that first implementation:
the native model is much larger than its collision box, so the added red
rim was small and near its base. The actual frozen native fixture renders
a blue portal. Passing a red-pixel count was not proof of proper alignment.

The corrected candidate samples the already-animated baked model vertices
using the exact pinned GeckoLib native model-render pose; it does not use
collision size or mutate the donor model. A bounded fit uses the dominant
model plane for planar geometry and a camera-facing rendered-bounds fit
for other shapes. The original portal remains. If the native matrix,
geometry or selected texture is unavailable/out of bounds, it draws no
extra geometry. The cached tint derives only from the actually selected
visible PNG's chromatic pixels, invalidates on resource reload, and never
infers a rank, emergency state or concealed gate type. The fixture now
frames the full portal from farther away and requires actual model-sized
bounds, texture-consistent tint, geometry budget and distinct frames.
This correction awaits native retesting and screenshot review. No new
third-party artwork, gameplay logic or managed pack settings are added.

## Verified native model alignment and expanded portal styles

Run 46670959904 at 4c5a2836 passed 382 native checks and 57 screenshots.
The actual native blue portal measured 720 rendered vertices, half-width
3.96875 and half-height 4.0, with a native-plane fit and selected
sololeveling:textures/entities/portalgate2.png tint. Screenshot inspection
confirmed the centered fit but a subtle rim. Inspection of the existing
original 64px rim mask shows its brightest band at approximately 82% of
its extent; the new 1.22 scale places that band near the model's outer
edge. The rim core is lifted 18% toward white, sparks 36%, retaining native
hue and the 0/1/5/9 quad budgets. The independent native framebuffer
comparison now requires changed chromatic outer pixels, not a generic
scene hash or blue count. The RedGateEntity class does not itself disclose
a gate's actual type or rank.

The next candidate includes exact ordinary Portal1Entity and DatapackGateEntity
renderer pairs, verified through their actual registered entities in the
isolated world. It requires independent Low and High screenshots, native
geometry and texture receipts and removal for each; unknown renderers are
excluded. The red-gate fixture also checks synchronized invisibility and
actual opaque-wall occlusion, then restoration. No private names, hidden
rank, entry or dungeon logic is consulted. Real Omega and stability still
require a disclosed authoritative provider field, not a purple texture.
The expanded candidate is not yet verified. No managed profile is changed.

### Expanded portal preflight correction

Run 46673040464 passed the focused donor audit but its plain JVM unit job
failed to compile NativePortalFitTest, because the standalone geometry tests
intentionally do not include Minecraft classes. The fit now uses the existing
pure EffectMesh.Point kernel; only the native adapter converts Vec3 inputs
and output coordinates at the renderer boundary. No fit thresholds, frame
checks or provider state rules are relaxed. The exact audit confirms that
DatapackGateEntity extends Portal1Entity and that a separate
DatapackGateRenderer class is absent in the pinned SLR artifact. The
allowlist and independent evidence verifier therefore no longer accept
that nonexistent renderer. Focused GateOpener/registry call-site audit is
expanded to identify the real registered datapack entity. Native tests
still must execute the real registered portal variants; a passing audit or
unit job cannot substitute for the full rendered-client result.

### Expanded baseline passes; active renderer promotion

The corrected pure geometry unit job, gate ABI audit and full native
baseline passed 46683005654 (06d69874): 414 checks and 61 screenshots.
The three actual native models produced 3,599 / 585 / 582 changed
outer-effect samples respectively. The red gate measures roughly 8 x 8
blocks; ordinary and datapack models measure roughly 4 x 4. All three
use their actual native texture and plane; visibility, opaque-wall
occlusion, resumption and removal passed. Direct screenshot review shows
centered rims on each full model. No hidden rank is revealed.

The earlier unified provider promotion run 46683210652 passed ordinary,
Iris-off and native Veil but Complementary timed out waiting for the
Low native gate callback. Collection previously depended on AFTER_SKY,
which is not guaranteed by an active shader pipeline. The expanded
provider revision is now promoted to the unified candidate with a frame-
start collector instead. The optional public Iris isRenderingShadowPass
API explicitly rejects shadow-pass callbacks/stages and fails closed if
unavailable. The actual visible AFTER_ENTITIES pass consumes the bounded
collection exactly once. No native rendering buffers, world scans, gate
state or rank are changed. The fixture separately confirms the synchronized
entity and camera before requiring the native callback, retains bounded
pass diagnostics and requires actual active shader identity at all six
native portal screenshots. A fresh full five-environment matrix is
required; active shader native portal compatibility is not yet certified.
