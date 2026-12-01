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
native access checks from V9 remain mandatory. The new candidate's static
and exact-source native tests must pass before it is described as verified.
No full interactive third-party UI or shader compatibility is claimed.
Automatic Studio ZIP delivery and production activation remain pending.
