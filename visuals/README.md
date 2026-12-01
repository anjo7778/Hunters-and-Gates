# Hunters & Gates — Visual Development

Target: Minecraft 1.21.1, NeoForge 21.1.259, Java 21. This workspace is
deliberately separate from the addon, pack lock, Test Studio and Codex's
combat/model changes. It contains original, optional resource-pack assets and
a working offline palette preview, not an installed renderer or a new power.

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

## Proposed integration contract v1 (not wired yet)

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
actual ability ID; look up the selected palette through a future shared
appearance adapter. Capture immutable cosmetic colors at construct/cast spawn
or activation (including all synchronized charge and beam stages). Use an
ordinary classic fallback when the adapter or client resources are unavailable.
Existing model/animation/beam timing/position/damage stay owned by powers.
Map the skull to a tintable material, eye to an emissive mask, mouth charge to
a neutral charge effect, core/glow to separate beam layers, aura to a
translucent dark effect. No per-tick packets or per-color model/texture copies.
A later native bridge can supply a validated snapshot for NPC casts, too.
Coordinate final resource and class names before adding Minecraft-dependent
code. This document defines a proposal, not a Java API that exists already.

**Persistence/network (next step):** store a versioned per-player, per-power
cosmetic selection separately from the native progression attachment; retain
on death and across dimension changes. Validate known family/permission, bounded
payload length, allowed fields, finite intensity and exact hex colors server-side.
Reject unknown or malformed input without resetting an existing valid profile.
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

## Milestone gates

- V1 data, starter masks and offline editor: implemented in this branch.
- V1 renderer, tint of real assets, shader/no-shader rendering: not implemented.
- V2 actual in-game cosmetic screen, saved server data and network tracking:
  not implemented.
- Client testing: check idle/charge/fire, two owners with different palettes,
  NPC/default fallback, save/reload/death, resource reload, walls and
  telegraphs, shader on/off, low/high graphics and multi-blaster frame times.
  Capture screenshots in a disposable Test Studio client. Never use a server
  boot as visual evidence.
- Source assets and preview must validate via build_pack.py; an actual
  in-game check remains separate from this verification.
