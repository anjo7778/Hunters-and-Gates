# Hunters & Gates — Visual Development

Target: Minecraft 1.21.1, NeoForge 21.1.259, Java 21. This workspace is
keeps appearance code under the addon's dedicated appearance package, separate
from combat/model files, pack locks and Test Studio. It contains original
resource assets, a standalone palette preview and server-side appearance
settings. It does not yet include the final renderer or a new power.

## Try the starter

- Open `appearance-studio.html` in any modern desktop browser. It works
  without a server, dependencies or downloads. Choose a preset, change each
  color independently, preview idle/charge/fire, and export/import the profile.
  Local saves are browser-specific. The schematic is original and does not
  represent Codex's final 3D Gaster Blaster.
- Run `python visuals/build_pack.py --check` from the repository root to
  validate the data, source textures and embedded preview definition.
- Run `python visuals/build_pack.py --output dist/HG-Visual-Starter.zip`
  to produce a deterministic 1.21.1 resource-pack ZIP; install that ZIP in
  the instance's resourcepacks folder. The pack introduces new namespaced
  textures only. It does not override vanilla textures, and has no visible
  gameplay effect until the renderer uses them.
- Run `node visuals/test_preview.cjs` to test the real editor validation logic.
  The [visuals workflow](../.github/workflows/visuals.yml) validates the pack,
  checks the editor logic and uploads the installable ZIP and standalone HTML
  when the run succeeds. This does not launch Minecraft.

## Ownership / coordination

| Work | Owner |
| --- | --- |
| Awakening, native SLR progression, society, gates, economy | Core |
| Skills, target selection, damage, hitboxes, animated models, licensed asset integration | Codex / powers |
| Appearance profiles, tint masks, particles, interface cosmetics, shader presentation, resource packs | Visuals |

Do not add another mana/cooldown system, combat animation framework, skill tree,
skill wheel or replacement System window. Coordinate names and asset licenses
before merging an adapter. No third-party assets are included in this starter.
The official power IDs stay under native gameplay ownership.

## Integration contract v1 — server-side foundation

Data definition: `resourcepack/assets/huntersgates/appearance/sans.json`
(resource ID `huntersgates:appearance/sans.json`). The root definition includes
schema, stable power ID, allowed fields, default preset, semantic colors,
texture resource IDs and five presets. A portable user selection exported from
the Studio has the exact form:

```json
{
  "schema": 1,
  "power": "huntersgates:sans",
  "preset": "crimson",
  "intensity": 0.9,
  "palette": {
    "skull": "#27212B",
    "eye": "#FF303D",
    "charge": "#FF4555",
    "beam_core": "#FFE3E5",
    "beam_glow": "#FF152E",
    "aura": "#10070C",
    "bone": "#35252D",
    "bone_glow": "#FF354A",
    "soul": "#FD284D",
    "shortcut": "#BC1636"
  }
}
```

Use unsigned opaque sRGB RGB values (#RRGGBB); renderer converts to its
expected color space, multiplies neutral mask RGB, and preserves mask alpha.
Intensity is finite, clamped/validated in [0.1, 1.0]. Profile is cosmetic;
the aura is a dark material/smoke layer, not negative or black emission.
Keep a bright beam core, and ensure readability even when the chosen hue
is dark. Never change collision, targeting, damage, mana, cooldown, rank,
power ownership, attack duration or line-of-sight based on appearance.

**Integration handshake for Codex:** use the existing cast owner's UUID and
actual ability ID; look up the selected palette with
`AppearanceProfiles.snapshotForCast(owner)` on the server. Capture immutable cosmetic colors at construct/cast spawn
or activation (including all synchronized charge and beam stages). Use an
ordinary classic fallback when the adapter or client resources are unavailable.
Existing model/animation/beam timing/position/damage stay owned by powers.
Map the skull to a tintable material, eye to an emissive mask, mouth charge to
a neutral charge effect, core/glow to separate beam layers, aura to a
translucent dark effect. No per-tick packets or per-color model/texture copies.
A later native bridge can supply a validated snapshot for NPC casts, too.
The Java snapshot API exists in `com.huntersandgates.appearance`. The actual
construct synchronization and model/beam renderer must still be wired by
agreement with Codex; never read an unsynchronized player attachment on a
remote client.

**Persistence (implemented candidate):** a separate versioned NeoForge
attachment stores the immutable Sans palette, copying on death. Commands
validate living/awakened Sans ownership, exact hex RGB, bounded encoded length,
finite intensity and known version. Malformed edits preserve the prior selection;
unknown stored versions fall back to Classic without overwriting original data.
**Network:** owner-only editor open/save/ack implemented in source;
construct snapshot delivery uses tracked entity data in the V4 source candidate.
Use existing server-authoritative cast behavior and replicate cosmetics to
tracking clients only when needed. Reuse the native SLR UI or a separate
cosmetic-only screen; no change to skill activation. NPCs use deterministic
default or assigned styles. Classic is default, Crimson is optional. All
presets and color settings are cosmetic, available without rank restrictions.

**Mechanical readability:** blue bones retain the fixed blue warning color
and distinct marker/shape, regardless of selected cosmetics. Blue Soul's
mechanical indicator remains blue while its cosmetic aura may change.
Do not use cosmetic colors as the only way to distinguish dangerous effects.
Keep mandatory damage telegraphs visible at every quality setting. Optional
shader support enhances glow; fullbright and alpha effects must still be
readable with no shaders. Intensity affects presentation only.

## Native addon testing commands

These commands are implemented in the source branch; the managed installed
release is unchanged until integration and release testing. They use the
existing native family assignment; no cheats or System unlock are required
for cosmetics after an actual Sans awakening.

```text
/hunterappearance status
/hunterappearance edit
/hunterappearance preset crimson
/hunterappearance color skull 101015
/hunterappearance color eye FF303D
/hunterappearance color beam_core FF3333
/hunterappearance color beam_glow FF152E
/hunterappearance intensity 90
/hunterappearance reset
```

The palette offers all ten independent channels via completion or the
client-only appearance screen. The editor previews the actual neutral masks
for idle, charge and fire stages; skull material is a swatch, not the final
3D model. It has RGB sliders, a hex field, an intensity slider, presets,
Apply and Revert. Changes remain local until Apply; a bounded owner-only
server payload validates the entire draft and its last-known baseline.
Concurrent edits are rejected and the latest saved profile is returned.
Older clients can use the text commands without the optional UI channel.
If the scaled screen is too small, lower Minecraft GUI scale. Preset or
color changes do not cast an ability, change damage or consume mana. They
persist but do not visibly recolor an attack until the client renderer uses
the snapshot. An explicit reset restores Classic only for recognized saved
data. Unknown versions are preserved. `SansAppearance.readableBeamCoreArgb()`
keeps a bright core even for a very dark chosen color; `glowArgb()` scales
optional layers only. Keep semantic warning colors and telegraphs independent.
All eight neutral textures and profile data are also bundled under the
addon's assets; the source resource pack and bundled assets are checked for
byte-identical content. No pack-lock changes are needed for these assets.

## Asset handoff

The original 64x64/128x32/32x32 white RGBA masks live under
`textures/appearance/sans/`. They are neutral tintable textures, **not**
UV-mapped masks for a third-party skull model.

| Asset | Intended use |
| --- | --- |
| charge.png | Soft mouth charge billboard |
| eye_flare.png | Concentrated eye flare |
| beam_profile.png | Beam ribbon alpha profile (horizontal longitudinal axis) |
| aura.png | Soft dark aura when tinted, translucent |
| trail.png | Tapered shortcut ribbon |
| soul.png | Stylized neutral soul marker; use fixed mechanical color for actual indicator |
| spark.png | Tiny neutral burst |
| impact_ring.png | Thin expanding impact decal/billboard |

Use model-specific UV masks from Codex's approved model only when permissions
and UVs are known. Do not substitute this starter's flat charge/eye textures
for a final bone/skull UV map. Keep required runtime assets in the addon when
integrated; optional high-resolution or environment overrides belong in
separate packs. Do not activate the source pack through the managed lock until
client testing and an explicit pack delivery/rollback integration.

## Shared 3D effect renderer (V3)

`client.appearance.WorldPowerEffects` now exposes generic neutral-texture
beams and oriented billboards plus a Sans palette convenience wrapper.
It uses the ordinary depth-tested entity translucent/emissive render types.
Fullbright rendering is not the same as shader bloom or actual dynamic light.
The client renderer accepts only the visual start and **already collision-clipped**
end in the caller's local coordinates, and a local observer position. It never
chooses targets, raycasts, changes timing, or infers damage from geometry.
The caller owns the PoseStack coordinate frame, buffer lifetime and flush.
This avoids a dependency on a particular model or Photon version.

Example Codex-side integration, after synchronizing the immutable cast palette:

```java
WorldPowerEffects.sansBeam(pose, buffers, localMouth, localClippedEnd,
    localCamera, visualRadius, snapshot, ClientVisualSettings.quality(), packedLight);
```

The reusable generic `beam` accepts a ResourceLocation mask and independent
core/glow/aura colors for other families; `billboard` accepts caller-provided
right/up axes for charge, eye, soul, aura or impact textures. Beams reject
non-finite/zero geometry and inputs over 256 blocks or 3.5 blocks radius;
longer effects must be split into already clipped segments. The renderer
does not implement damage clipping by itself; keep the authoritative
clip endpoint and warning marker. The core's longitudinal extent never
exceeds the provided start and end. No global shader-color changes,
unbounded effect entities, or per-frame network messages are introduced.

| Local quality | Mandatory core quads | Optional glow quads | Optional dark aura quads |
| --- | ---: | ---: | ---: |
| Low | 2 | 0 | 0 |
| Balanced (default) | 2 | 2 | 0 |
| High | 2 | 3 | 1 |
| Cinematic | 2 | 4 | 2 |

Use `/huntervisuals` or `/huntervisuals quality cinematic` (client commands
available before awakening), or cycle FX in the Sans appearance editor.
Quality persists in the instance's separate local config, not the save's
palette or SLR attributes. It affects **this shared renderer only** until
other renderers use it. Even Low retains the core. Invalid config falls
back to Balanced; no existing config is rewritten on read.

The isolated rendered-client test adds an effect gallery with red and cyan
beams, a charge mask and an aura at Low/Cinematic detail, rendered in the
3D world using the same renderer helpers. It requires actual colored
framebuffer pixels and exact submitted beam-quad counts. Gallery effects
are test-only, not real casts or evidence of FxUndertale integration.
No final model, synced cast snapshot, shader-pack verification or mass-battle
FPS claim is implied.

## V3 animation and family profiles

The previous V3 shared 3D renderer and Low/Cinematic framebuffer gallery
passed native build, unit tests, GameTests and rendered-client verification
at commit 845b196e487fde0fdce6626335cd379e2bc1e7eb (Actions run 46564401234).

`PowerEffectStyle` defines distinct RGB defaults and cosmetic pulse curves
for Lightning, Spirit Arsenal and Kinetic. Sans derives a style from the
player's immutable palette; Fire is only a future style example, not a
new ability. These style defaults are independent of native power stats.

`EffectMotion` accepts normalized progress in [0,1] supplied by the actual
animation/cast integration. It never owns attack durations, triggers,
damage or world time. `AnimatedPowerEffects.charge` draws a pulsing core
plus optional glow; `impact` expands a ring and fades it completely by
progress 1. Calls outside the valid interval fail closed. The real attack's
mandatory warning indicator remains independently owned by the combat code.

`TrailMesh` builds continuous, tapered ribbon UVs with per-vertex fading.
Supply observed/collision-approved local samples oldest to newest, with
ages in ticks and an explicit connection flag. Set the flag false at any
teleport, obstruction, missing history or discontinuity. The renderer
rejects invalid data and caps raw history at 65 samples and each connected
segment at 4 blocks. It does not query blocks or certify path clearance.
The newest contiguous region is rendered with a local quality cap:
4/8/12/16 segments. No cross-gap interpolation, world state, new effect
entities, or network history is introduced. Trail lifetime is at most
100 ticks. Do not connect an arbitrary teleport destination to its origin.

Example:

```java
var style = PowerEffectStyle.sans(snapshot);
AnimatedPowerEffects.charge(pose, buffers, localMouth, localRight, localUp,
    visualRadius, authoritativeChargeProgress, snapshot.intensity(), style, quality);
WorldPowerEffects.trail(pose, buffers, SansEffectTexture.BEAM_PROFILE.location(),
    observedLocalSamples, localObserver, trailRadius, trailLifetime, style.trailArgb(), quality);
```

Actual ability rendering, synchronizing the cast snapshot, sampling the
real animated jaw/mouth transform, shader-pack testing and FPS tests
remain separate. The test-only gallery exercises these new helpers at
two fixed animation progress samples, checks geometry and warm pixels,
and requires two distinct framebuffer screenshots. It is not an
in-game gameplay integration or physical-input acceptance test.

## V4 actual Sans construct integration

The universal power platform and its licensed FxUndertale model, animation and
audio assets were merged from main (a0d82cb629e9e1473fdb6c034ef6f5902cdbded2).
The existing animation controller, geometry, mouth alignment, sounds, native
skill activation and authoritative clipped beam length are retained. The new
tracked SANS_VISUAL string captures the owning player's validated palette at
construct creation. NPC/unknown data falls back to Classic. It is decoded and
cached on demand, not per tick or per vertex. Existing constructs do not change
when the owner edits their palette, and every new construct uses the current
saved appearance. No new custom tracking packet is required.

The existing GeckoLib renderer now applies the bone/skull material tint and
separate eye emissive tint. The existing construct renderer uses the shared
charge and beam helpers with the authoritative synchronized age, charge ticks
and clipped direction/length. The charge and beam start at the prior visual
origin (the existing mouth-alignment convention), not an independently derived
target. The baseline bone/blaster vanilla particles still run, preserving the old
visible cast cues. A separate optional GeckoLib bone-emission layer tints
the same animated bone mesh at reduced opacity, leaving its dark material
visible. Low quality omits only the optional layer.

The verified integration of the original model, tracked Crimson palette and
red beam framebuffer passed combined run 46566963535 at 183f5cd462154c76f34348fb7add5c678957dfd9.
The next source candidate adds synchronized Shortcut endpoint bursts. The
actual validated native teleport supplies departure and arrival positions;
the existing successful teleport, velocity cleanup and sound are unchanged.
The player's original portal particles are the fallback if the cosmetic
allocation is refused. The new effect uses the existing 128-local-entity
budget, 16-tick lifetime and owner-session cleanup, with only two endpoint
pulses (never a beam across the jump). It captures the chosen Shortcut RGB,
glow intensity and optional dark aura once, and NPCs default to Classic.
Blue Soul and model bone-locator alignment polish still require future work;
no Blue Soul ability or player-eye layer is claimed here.

The combined tests retain all core platform checks and earlier visual tests.
New native tests check two actual constructs with independent owner palettes
and immutable cast snapshots. The rendered client must observe the saved
Crimson palette on actual bone/blaster entities and red pixels during an actual
blaster firing capture. Neither a gallery render nor the editor alone can
satisfy that check. Actual shader and human Windows playtesting remain pending.

## V5 Gate appearance foundation

See [the gate visual contract](../docs/GATE_VISUALS.md). Original neutral
surface, rim, warning triangle and unknown-state question masks, layered
world-space animation, independent rank/type/state inputs, and a Low-quality
mandatory warning path. Stable Red Gates and actual dungeon breaks are
visually distinguished. The renderer is stateless, not a new portal entity,
gate spawn system, dungeon or teleport operator. The actual gate-state adapter and full shader/performance testing remain
unimplemented. A read-only inspection snapshot, depth-tested world labels and
inspection panel are implemented as integration candidates.
The isolated rendered client passed stable and break gallery checks at
ec3cbdacf2bd2719aa1f45c048d05c79386fd2a1 (run 46568759822).
The expanded source adds an explicit Omega rank, dark eclipse mask and Ω
rank glyph, mandatory type ring, optional orbital sparks and a caller-driven
stabilization overlay. The Omega gallery passed combined native/client tests
at 7b4bd1f7c06715bca8a878702ef8d8d9ad1394f9 (run 46569791847).
Gallery checks are not functional gate gameplay.
The inspection helpers accept only caller-provided, authorized data, show
unknown/not-reported fields explicitly, never infer a countdown or safety,
and do not create a new SLR menu or gate interaction. Test-only snapshots
exercise the native screen, label culling and a reported state update.

## V6 Equipment visual foundation

See [equipment visual contract](../docs/EQUIPMENT_VISUALS.md). A separate
appearance snapshot records provider-reported equipment kind, rarity,
material and element. Rarity text and colors never assign power or change
elemental effects. Original rune and socket masks are shared between
client-local attached ornaments and a native sample gallery. The actual
equipment metadata provider, equipped item/armor hooks, per-model UV maps,
accessory integration and equipped Epic Fight/Weapons of Miracles playtests
remain pending. The original three-face armor sample demonstrates independent
UV material and emission passes; the weapon sweep consumes bounded observed
base/tip samples. Provider-only rarity tooltip formatting is reused by the
preview and exposes no stats or automatic item classification. No item properties, loot rules or gameplay stats are changed.

V5's base and Omega galleries, label culling and read-only gate inspector
passed all automated checks at 4419ce6b51ca75f2e3794b504aa759aef99f96c4
(run 46570236071). Native gate provider integration is still outstanding.

## V7 Modern city materials

See [the city resource-pack contract](../docs/CITY_VISUALS.md). Two optional
packs are generated deterministically with original 64x64 material art
and an offline swatch gallery. Architecture overrides a small list of
vanilla concrete, tile and glass textures; Roads overrides black concrete
and four selected glazed-terracotta models. The packs affect those block
types wherever used, not just in cities. They do not change collision,
blockstates, terrain, recipes, city generation or the managed pack.
The city assets are generated outside the addon's runtime asset directory,
with a separate per-file provenance/hash manifest.

```text
python visuals/generate_city_packs.py --check
python visuals/generate_city_packs.py --output dist/
python -m unittest discover -s visuals -p test_city_packs.py -v
```

The visual workflow uploads the two independently installable ZIPs, the
HTML material gallery and their manifest. Static validation passed at
344864e1ffaf32c1910d762943cef035fa90b426 (run 46572757811).
The rendered-client task now generates and tests both ZIPs in its disposable
instance, including native resource reload, all sixteen baked road facings,
actual block fixture screenshots and prior-resource restoration. Those checks
passed at 9e259f4e2fd16a9a2b3ae3ed66155bcb4c3815ff (run 46573402315).
The expansion adds twelve original interior textures, a vanilla office fixture
with native signage, additional baked-sprite and before/active render checks.
The expanded native checks and city-provider mapping remain pending. Current Studio 0.5.1
cannot automatically deliver/enable ZIPs; the next compatible delivery
schema must manage them transactionally without overwriting user options.

## V8 Dungeon environment materials

See [dungeon visual contract](../docs/DUNGEON_VISUALS.md). A third optional
resource pack generates 40 original 64px textures across cavern, ruins,
arcane temple, frost, demon castle, Omega, volcanic, enchanted forest,
celestial and corrupted palettes. It has no asset
overlap with the city packs except pack metadata/icon. Existing blocks
retain their native behavior; replacements are global while enabled.
No new dungeons, puzzles, gate progression or world changes are introduced.

```text
python visuals/generate_dungeon_pack.py --check
python visuals/generate_dungeon_pack.py --output dist/
python -m unittest discover -s visuals -p test_dungeon_pack.py -v
```

The disposable client now tests all three generated ZIPs together, including
40 baked dungeon sprites and actual demon/Omega, volcanic, forest,
celestial and corrupted material alcoves.
Static and native tests for the expanded source are pending. No activation
in the managed Prism profile.

## V9 Original System artwork

See [interface visual contract](../docs/SYSTEM_VISUALS.md). Original neutral
25-cell artwork atlas: seven skill-specific symbols, family/category
fallbacks and gate/equipment status icons. All 74 catalog families resolve
to artwork without changing enabled status. The source generator produces
the bundled and optional-pack atlas byte-identically. Existing addon
appearance, gate inspection and equipment preview screens use the shared
blitter; the exact pinned SLS resolver now has an optional client-only adapter candidate.
No new player skill menu or progression system is introduced. The initial
atlas test failed its visible-cell assertion; client captures revealed
background blur over custom art. The custom screens now explicitly own
their backgrounds; the strict visible-cell check and failure diagnostics
remain. The pinned SLS inspection confirmed both native skill windows use the same texture(String) method. The narrow optional mixin, exact-JAR checks, whole-texture artwork and actual equipped-skills window passed native verification at 9fa84742e5d52ea961169ed67ad6e2a11b6985dd (run 46579633237). Full native list navigation and human acceptance remain pending.

The combined V7/V8 environment tests passed at
15e38a84dd4f7a5f76ab619f3d5493ea4cc2098d (run 46575465999):
66 textures, four models, sixteen road orientations, twelve interior faces,
forty dungeon faces and restoration of 70 prior resources. Actual city/gate
providers and Studio ZIP delivery remain pending.

## V10 Optional native SLR compatibility artwork

See [compatibility contract](../docs/THIRD_PARTY_VISUALS.md). The first
optional override pack contains six original SLR skill textures, verified in
native reload and restoration at d799561ccc9de9becb39a067b3506bdbc1634dcd
(run 46580977552).
Its generator verifies the actual pinned SLR JAR and original dimensions,
refuses missing or animated targets, and exports original art only.
The full-pack client fixture builds the ZIP, captures the actual six
resource IDs before/after activation, verifies dimensions/loaded bytes,
and restores all resources. A bounded read-only inventory of all locked
mod JARs prepares future compatibility work. No candidate mod installation,
world generation, animation or gameplay changes. The Forgeworks pack adds four original opaque station-side textures with
exact JAR, dimension, opacity and model-binding guards. All native baked
bindings and restoration checks passed at a89ef28bfd2e5db7a62b9f47e98af6f5e4e89931
(run 46581867771). Native tests require actual baked sprite
consumers and restoration of every previous resource. Expanded model and
material-name inventory will guide Dungeon Expansion work without guessing
its block mappings. Two further independent candidates cover five original
Epic Fight and five original Weapons of Miracles dodge/guard skill textures.
The exact donor pin and native image dimensions are required. The expanded
client test captures both original/active icon sets and checks restoration.
The combat resource and gallery checks passed at
b17c6e459fd3097910cb4b0dc3e60d75c34b4153 (run 46583407101).
The audited Hunter Society guild computer has three identical opaque mount
textures, now a shared graphite replacement candidate. The screen, keyboard
and mouse remain original and their resource hashes are protected. Dungeon
Expansion entity atlases are deliberately not overridden. The eight-pack combined native tests passed at
4ebc00d5a7d3670dc021f59f07140b0966e18164 (run 46585433584).

## V11 Shader and lighting verification

See [shader compatibility contract](../docs/SHADER_COMPATIBILITY.md).
The existing renderer uses ordinary depth-tested emissive geometry and
packed light; this is not dynamic lighting or a bloom implementation.
The disposable baseline now records that neither Iris nor Oculus is loaded.
Complementary Unbound is the primary shader and Photon the alternative.
Exact Iris/Sodium/shader version candidates and a metadata-only audit workflow
are added. The audit verifies publisher digests and reports SHA-256/metadata
for a reviewed isolated test lock. Nothing is installed or executed by that
workflow. The audit receipt is committed as a test-only lock. A separate shader-off
experiment verifies actual Iris/Sodium file identity and public API state at
six runtime checkpoints. The upstream Iris metadata discrepancy is preserved;
normal NeoForge startup determines whether the candidate works. Shader-active
rendering and colored lighting remain pending; production pack and user
settings remain unchanged.

## V12 Indexed optional visual bundle

`index_packs.py` records a deterministic SHA-256 inventory of each generated ZIP
and every contained asset, the exact filenames, resource namespaces and counts,
and opt-in status. The core profile contains the starter and three environment
packs; the full profile contains those four plus the five reviewed compatibility
packs. It rejects missing/stale HG ZIPs, unapproved namespaces, unsafe/duplicate
archive members, conflicting asset ownership, unexpected pack format, resource
filters/overlays and detached texture metadata. All entries default disabled.
No donor JARs, shader ZIPs, user settings or installer are included.

```text
python visuals/index_packs.py dist/ --profile core
python visuals/index_packs.py dist/full-visual-bundle/ --profile full
python -m unittest discover -s visuals -p test_pack_index.py -v
```

The visual workflow builds and indexes the actual four core ZIPs twice.
After the existing eight-pack native resource round-trip passes, the rendered
client workflow assembles the eight exact fixture ZIPs with the validated
starter into a single nine-pack artifact and writes the full index. The starter
is independently validated; this is not evidence of a nine-pack simultaneous
native reload. Indexed nine-pack assembly passed in run 46590024505 (artifact 15459052603). The index is
an integrity/inventory receipt, not a publisher signature, compatibility claim
or production delivery schema. A future Studio consumer must verify the
trusted receipt and every downloaded ZIP before transactional installation,
preserve unrelated pack selection/order and support explicit opt-in/rollback.
No automatic enablement or managed Prism profile modification occurs here.

## V13 Cast-scoped soul and player-eye effects

A successful styled Shortcut now snapshots the independent soul color and
draws a short-lived soul echo at its existing validated endpoints. This
is cosmetic only, not the mechanical Blue Soul indicator. Sans constructs
and styled player Shortcuts also carry an optional presentation-only
owner association and a bounded eye pulse using the captured eye color.
The client samples already-tracked entities once per tick, chooses one
stable active cue per player, and clears expired or removed sources. No
new persistent profile, tick packet, skin PNG modification or gameplay
state is introduced.

The standard/slim player render layer uses the animated head transform
and a depth-tested full-bright mask at a conventional eye location.
It skips hidden heads, invisibility, spectators, sleeping and head-slot
equipment. Low retains one eye quad; higher quality adds a soft accent.
Outer-layer hair may occlude the effect. This is resolution-independent
head geometry, not automatic eye detection or proof of compatibility
with custom HD head meshes or nonstandard eye placement. No surrounding
block illumination is claimed. An optional Epic Fight patched-renderer
adapter now reuses the existing mask via its animated Head joint; it does
not replace the model or animation and requires compilation and rendering
verification against the locked JAR.

New unit and native GameTests cover the bounded pulse, independent
owner/tint snapshot and expiry. The disposable rendered-client check
requires an actual synchronized Crimson blaster cue, native player
head-layer vertex submission (test-only observer), and cue removal
after the cast. Vertex submission is not pixel-level alignment evidence.
The first current native client failed at the Gaster Blaster capture
(run 46588734669), despite successful compilation/unit/GameTests. The
alternate-renderer adapter is a candidate correction, not a proven root
cause or validated fix. Separate cue/submission/camera diagnostics have
been added; the original strict screenshot gate is retained. A dedicated
front-facing capture, custom HD skin validation, and successful current
CI are still required.
The main branch, managed modpack and user's Prism settings are unchanged.

## Milestone gates

- V1 data, starter masks and offline editor: implemented in this branch.
- V1/V3 generic 3D mask beam and billboard renderer: automated gallery,
  native build and GameTests verified at 845b196e487fde0fdce6626335cd379e2bc1e7eb.
- V3 animated trails, charge pulses, family-specific visual styles and impact
  rings: automated build, GameTests and animated gallery verified at
  6df4341afcfab017551f84a6401448cc129c4581 (Actions 46564955996).
- V2 saved server palette, validated commands and immutable cast snapshot API:
  verified in build and native GameTests at 6269a9418f007171a7c7fd5975a16ed60e64784c.
- V2 in-game cosmetic editor and optional owner-only save/response protocol:
  verified in rendered-client CI at 6269a9418f007171a7c7fd5975a16ed60e64784c.
  The existing isolated client test now opens the editor through the real
  command, clicks Crimson/Apply, verifies the server acknowledgment, captures
  the rendered menu, closes it and verifies the palette after actual reconnect.
  It uses synthetic input and does not certify Windows/physical input.
- V4 actual construct palette sync, skull/bone/eye tint and beam/charge rendering:
  combined native/client checks passed at 183f5cd462154c76f34348fb7add5c678957dfd9.
- V4 optional bone emission and actual Shortcut endpoint effects: combined native/client
  checks passed at 6897bccb2c4d387d0611017bbc7e1fa69d7be496 (run 46567675536).
  V13 adds the soul echo and standard/slim eye layer; the corrected rendered client passed in run 46590024505. Custom HD alignment still requires visual acceptance.
- Client testing: check idle/charge/fire, two owners with different palettes,
  NPC/default fallback, save/reload/death, resource reload, walls and
  telegraphs, shader on/off, low/high graphics and multi-blaster frame times.
  Capture screenshots in a disposable Test Studio client. Never use a server
  boot as visual evidence.
- Source assets and preview must validate via build_pack.py; an actual
  in-game check remains separate from this verification.

### Verified shader-off and active-shader test matrix

The unmodified isolated Iris/Sodium shader-off run 46589984067 passed all
required runtime checkpoints. The corrected V13 native rendered run
46590024505 also passed, including the actual Crimson eye-cue/layer submission
checks and nine-pack assembly. Those results do not prove a custom HD skin's
precise eye placement. The shader experiment now has distinct Complementary
Unbound and Photon active modes with locked shader ZIPs, actual Iris pack
identity and non-fallback world-pipeline receipts at nine captured frames.
See [shader compatibility](../docs/SHADER_COMPATIBILITY.md) for the exact
matrix and limitations. Shader-active runs remain pending; no automatic
shader installation or colored world lighting is claimed.

Initial shader-active run 46591276228 passed Iris-off; Complementary
failed a cooldown test after a slow screenshot and Photon fell back at
its shared-memory limit. The next isolated candidate disambiguates native
cooldown timing and tests the upstream-recommended Photon SH Skylight-off
option. Opt-in native shader toggle verification is integrated but remains
unverified. See the shader compatibility contract for evidence and scope.

## V14 Managed resource-pack delivery candidate

The shared delivery library now understands schema 3 with an explicit
`resource_packs` list. Studio candidate 0.5.2 uses the same library. Only
the nine reviewed HG filenames and namespaces are eligible, and every
pin includes the immutable visual release version/tag/URL, exact size
and SHA-256, pack format 34, and default_enabled=false. The existing
transaction, recovery and rollback own the installed ZIPs; unrelated
resource packs and options.txt remain untouched. The user selects packs
in Minecraft's resource-pack menu, never through an implicit settings edit.

The candidate preparation workflow runs the current baseline native
client and uses that same run's indexed bundle and verified frame receipt
to generate `resource-pack-pins.json`. It recomputes the entire index and
rejects mismatched archives. This is a preparation artifact, not an
already-published release. After both candidate code paths pass tests,
publish the reviewed ZIPs as durable assets under the receipt's exact tag,
then update the main pack definition to schema 3 with those pins and
release Studio 0.5.2. Do not pin expiring CI artifact URLs or publish
incomplete/mismatched ZIPs. Existing main pack lock remains unchanged.

### Durable optional visual release gate

The delivery workflow has an explicitly opt-in manual publication input
(`publish=true`, default false) restricted to development/visual-delivery.
Ordinary pushes still prepare only a CI artifact. The publication job has
its own narrow write permission and downloads the exact same run's native
receipt and reviewed bundle, recomputes the full index, validates all nine
ZIPs, compares the pin receipt and checksums, and verifies every uploaded
asset's server digest before publishing a new non-latest prerelease.
A conflicting tag, existing published version, altered draft, incomplete
upload or mismatched digest fails closed; no asset or tag is overwritten.
The original compatibility artwork contains no donor binaries or textures.
The main pack definition and Studio installation remain unchanged until
separately coordinated. No publication is triggered by this source change.

## Combined integration candidate

See [combined visual integration](../docs/VISUAL_INTEGRATION.md). The
candidate combines delivery, normalized local eye placement and isolated
Veil lighting implementation at their previously passing source revisions.
The default native full-pack regression will verify safe operation without
Veil installed. The main pack definition, shader compatibility experiment,
lighting experiment and Studio remain separately coordinated.

The initial combined build, both native shader toggle profiles and the
expanded native Veil lighting branch now passed independently. The next
integrated revision brings those exact sources together and verifies each
renderer environment separately on the same revision. See
[consolidation evidence](../docs/VISUAL_INTEGRATION.md). No managed profile
or release is modified by the integration workflow.
