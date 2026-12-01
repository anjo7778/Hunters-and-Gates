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

## Forgeworks station-side materials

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
and restoration of all 80 resources. All Forgeworks checks passed at
a89ef28bfd2e5db7a62b9f47e98af6f5e4e89931 (run 46581867771).
The expanded read-only inventory also reports bounded conventional model,
blockstate, geometry counts and material-like paths outside textures/block.
Dungeon Expansion currently has no conventional block-texture candidates;
no replacement will be selected without actual binding evidence. Candidate
external city/furniture mods remain unpinned. No production activation.


## Epic Fight and Weapons of Miracles skill artwork candidates

Two separately installable packs retain the actual locked mod PNG dimensions
and replace only the exact standalone dodge/guard resource paths confirmed by
the read-only inventory. No cooldown, stamina, guard timing, combat modes,
status overlays, gauge artwork, weapon models, skill trees or animations
are changed.

| Mod | Original replacement designs |
| --- | --- |
| Epic Fight 21.17.3.1 | Roll, Step, Guard, Impact guard, Parrying |
| Weapons of Miracles 2.0.178 | Precise roll, Ender step, Counter attack, Perfect bulwark, Vengeful parry |

The generator `visuals/generate_combat_compat_packs.py` verifies both exact
locked JAR sizes/digests and existing static image dimensions, refuses missing,
ambiguous or metadata-bearing images, generates original colored line-art
and exports two ZIPs plus a provenance manifest and portable gallery.
The combined native client now requires all 86 texture hashes, four road
models, all prior baked/renderer checks, both five-icon original/active
texture galleries and restoration of all 90 resources. It checks actual
resource IDs and dimensions; these galleries do not certify that every
interactive skill screen or HUD state uses the replacement art correctly.

### Remaining mod audit boundaries

The actual Dungeon Expansion inventory has zero blockstates/conventional
block models and 276 geometry entries. Its material-like filenames are
entity/item textures, not established environmental block bindings.
Do not replace dungeon entity UV atlases using a generic material mask.
Hunter Society exposes one guild computer block model and six computer
textures; the next inventory includes dimensions, original digests, face
texture keys and UV ranges without copying any donor model or texture.
No computer, operating display, keyboard or status indicator override is
approved by that metadata alone. No new dependencies are installed.
The combat resource and before/active gallery checks passed at
b17c6e459fd3097910cb4b0dc3e60d75c34b4153 (run 46583407101).
No production activation.

## Hunter Society office materials candidate

The verified guild-computer audit (run 46583407101) recorded 36 faces and six
explicit texture bindings with UVs in [0,16]. The three mount textures
bras, supp and connect are all 16x16 opaque PNGs and have identical source
SHA-256. An independent optional pack replaces these three resources with a
single original graphite alloy finish. Its exact-JAR and per-image checks
require the reviewed texture keys and face mapping, source digests, native
dimensions, opacity and absence of metadata. The screen, mouse and keyboard
are explicitly excluded and their actual resource hashes must remain intact
before, during and after activation. Native tests require all three actual
guild computer baked sprite bindings and before/active texture captures.
The combined eight-pack fixture now requires 89 texture resources, four
models, and restoration of all 93 prior resources. New checks pending.
Dungeon Expansion has no conventional environmental block targets; its
entity/item art is intentionally left original until an explicit UV/model
asset integration is justified. Candidate city mods remain unpinned.

The first combined Hunter Society run (46584299621) passed build/GameTests,
resource generation and source checks but the original computer gallery failed
the generic 33-color screenshot threshold. The replacement test uses bounded
opaque texel probes against the actual six displayed source textures on a
contrasting backing, requires all six matches before and after, and keeps the
original byte/hash/dimension/model and protected-texture checks. Other world
screenshot color thresholds remain unchanged. Retest required.

The corrected six-texture probe checks, native baked guild-computer
bindings, protected-resource hashes and combined eight-pack restoration
passed at 4ebc00d5a7d3670dc021f59f07140b0966e18164 (run 46585433584).
V10's reviewed resource replacement scope is verified; interactive manual
acceptance and managed ZIP delivery remain separate gates.
