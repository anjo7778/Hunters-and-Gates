# V10 — Optional third-party resource compatibility

The first target is the actually locked SLR 1.3.3 resource namespace. This
is a separate optional `HG-SLR-Skill-Art.zip`, format 34, not bundled into
the addon JAR. It replaces six explicit existing full-texture native skill
resource paths referenced by the inspected SLS resolver.

| Texture in sololeveling:textures/screens/ | Intended original visual |
| --- | --- |
| icon_magicmissiles.png | Magic missiles |
| icon_shadowstep.png | Shadow step |
| icon_telekinesis.png | Telekinesis |
| icon_swordbeam.png | Sword beam |
| icon_slashfury.png | Slash fury |
| icon_groundslam.png | Ground slam |

These are texture names, not a new skill catalog. Existing native
names, access, slots, mana, cooldowns, shaders and animations are unchanged.
The pack does not replace the generic fallback icon, native warnings,
the System panel textures or any addon namespace resources. It is opt-in
and affects any renderer that already uses these exact texture IDs.

The generator verifies the pinned SLR1.3.3.jar size and SHA-256, reads only
metadata/dimensions/digests of the six existing original PNGs, and refuses
missing, ambiguous, animated or unsupported targets. Every original
replacement retains its native image width and height. The actual art is
drawn from original procedural line/shape primitives, not sampled from
the donor pixels. No mod JAR, donor image, donor code or model is
distributed. The output manifest records source/target digests/dimensions
and ZIP hash. The gallery shows our original 64px design masters.

Run after preparing verified full-pack dependencies:

```text
python tools/fetch_addon_dependencies.py --full-pack
python visuals/generate_slr_compat_pack.py --output dist/
```

The read-only inventory reports exact locked mod filenames, digests,
namespaces, texture counts and bounded candidate block/GUI paths. It does
not approve those paths for override. SLR Forgeworks, Dungeon Expansion,
Hunter Society, Epic Fight and Weapons of Miracles need separate mapping
and native model/animation/UV checks before any texture replacement.
Proposed Lost Cities, furniture, vehicle and other external mods are not
assumed installed.

The disposable client builds and activates the fourth optional ZIP with
the existing environment packs, checks the six actual resource dimensions
against their previous loaded images, validates all 72 texture resources
and four model files against their ZIP bytes and pack origins, captures
the original and active SLR artwork fixture, and restores all 76 prior
resources including the six native icons. The actual SLS renderer and
native access checks from V9 remain mandatory. The six-icon candidate passed static, native reload, rendered artwork and
restoration tests at d799561ccc9de9becb39a067b3506bdbc1634dcd
(run 46580977552).
No full interactive third-party UI or shader compatibility is claimed.
Automatic Studio ZIP delivery and production activation remain pending.

## Forgeworks station-side materials candidate

The verified mod inventory exposed explicit slrforge block texture paths.
The new independent `HG-Forgeworks-Materials.zip` generator targets only:

- forge_side.png — Graphite forge housing
- gem_cutting_station_side.png — Precision cutter housing
- mana_anvil_side.png — Dark mana anvil steel
- mana_pylon_base_side.png — Pylon base alloy

It verifies the pinned slrforge-1.0.0.jar SHA-256 and size, requires opaque
nonanimated images and explicit conventional block-model texture references,
and preserves exact native dimensions. The artwork is independently generated
brushed alloy, not recolored donor pixels. Front, lit-front, top, crystal,
energy pool, GUI and equipment textures remain untouched. If any candidate is
missing, transparent, animated or unbound, the build fails closed.

The combined client fixture checks all 76 texture resources and four model
files, all four station textures' source dimensions and actual baked sprite
bindings in loaded slrforge block states, before/after material captures,
and restoration of all 80 resources. The new Forgeworks checks are pending.
The expanded read-only inventory also reports bounded conventional model,
blockstate, geometry counts and material-like paths outside textures/block.
Dungeon Expansion currently has no conventional block-texture candidates;
no replacement will be selected without actual binding evidence. Candidate
external city/furniture mods remain unpinned. No production activation.
