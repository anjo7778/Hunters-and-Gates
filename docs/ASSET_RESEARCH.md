# Power asset research — 2026-11-30

Selection is based on useful art, performance and verified redistribution rights.
Availability for download and a code license alone do not establish permission to
reuse every asset. No excluded/unverified candidate's art is shipped. Version
ranges describe the research scope, not supported runtime dependencies.

| Primary source / author | Version scope | Finding / decision |
|---|---|---|
| [FxUndertale — dyed_fanxing](https://github.com/dyed-fanxing/fx-undertale) / [official release](https://modrinth.com/mod/fx_undertale/version/GGa0lBe2) | MC 1.21.1 NeoForge 1.1.0 | Downloaded and inspected the official JAR and source archive. Root MIT notice verified at commit `040d6cdc451750eeaf9ba9b5332bd5b005661171`; no asset exception found in the inspected source. Selected skull/bone geometry, textures, portable animations and two Gaster sounds. No donor runtime. |
| [Electroblob's Wizardry — Electroblob77](https://github.com/Electroblob77/Wizardry/blob/1.12.2/LICENSE.md) | Legacy 1.7/1.12 research | Custom redistribution restrictions include assets. Not imported; permission required. |
| [Iron's Spells — iron431](https://github.com/iron431/irons-spells-n-spellbooks) | Modern 1.20/1.21 research | Author's asset restrictions prohibit reuse without permission. Excluded. |
| [Ars Nouveau — baileyholl](https://github.com/baileyholl/Ars-Nouveau/blob/main/license.txt) | Modern 1.20/1.21 research | LGPL code does not cover reserved art. Excluded without asset permission. |
| [Spell Engine — ZsoltMolnarrr](https://github.com/ZsoltMolnarrr/SpellEngine) | Modern Fabric power/VFX framework | Repository metadata reports GPL; exact asset scope not cleared. No import. |
| [Psi — Vazkii](https://github.com/Vazkii/Psi) | Legacy programmable magic | Custom license needs further asset-specific review. No import. |
| [AcademyCraft — Paindar / LambdaInnovation](https://github.com/Paindar/AcademyCraft) | Legacy superpower implementation | Inspected project metadata/readme; fork/origin and asset permissions unresolved. No import. |
| [Tricksy Foxes — Lyinginbedmon](https://github.com/Lyinginbedmon/TricksyFoxes) | Modern magical mobs | Metadata suggests CC0; origin and per-asset exceptions not verified. No import. |
| [Wings — Paul Fulham / pau101](https://github.com/pau101/Wings) | Older 1.16-era art | Inspected the source archive at `174929878d09490b012dbfa4e8d23d56f02b5add`: root MIT notice, no art exception in the inspected source. Imported four wing textures and converted the 16-part avian model geometry into declarative data. No equipment, flight mechanics or donor Java bundled. |
| [Actually Additions — Ellpeck](https://github.com/Ellpeck/ActuallyAdditions) | Legacy/modern adjacent effects | MIT source inspected; no selected power art worth importing. |
| Roots legacy candidate | Legacy nature magic | Initial source lookup was unavailable. No inferred permission or imported art. |

The official FxUndertale JAR SHA-256 is
`59b1a53e9f152a9dc6059641aacb0dbb73d9eccfecfda3381f0d06a9459e0bd7`.
Download metadata's SHA-512 was also verified before extraction. Bone animation
import retains only portable fade sequences; donor-specific Molang mechanics are
excluded. Original model/texture bytes and modification notes are in the manifest.

## External libraries

| Source | Author / permission evidence | Decision |
|---|---|---|
| [Kenney Particle Pack](https://kenney.nl/assets/particle-pack) | Kenney, author page and included CC0 notice | Downloaded and inspected 80 sprites. Selected twelve 512px transparent sprites for family flame, smoke, slash, vortex, dirt, light, trace and magic effects. Used by the production family renderer alongside original geometry. |
| [Kenney Impact Sounds](https://kenney.nl/assets/impact-sounds) | Kenney, CC0 author page | Researched; not downloaded/imported in this wave. |
| [Medieval Weapons](https://quaternius.com/packs/medievalweapons.html) / [itch.io](https://quaternius.itch.io/lowpoly-medieval-weapons) | Quaternius, official CC0 pack and linked Drive License.txt | Downloaded three original OBJ/MTL pairs from the author's linked folder. Converted to 1.5-block colored meshes, 942–1,033 triangles each. Raw sources retained with provenance. |
| [Forked Lightning](https://sketchfab.com/3d-models/lighting-pack-2-forked-lightning-ae1340ba8cb647dda502d884e5c1b862) | re1monsen, listed CC Attribution | 162,400 triangles: unsuitable for repeated lightweight combat effects without substantial adaptation. Not downloaded or redistributed. |
| [Lightning flash propagation](https://sketchfab.com/3d-models/lightning-flash-propagation-7520848af47247a9b202085b8990fc8f) | Indiana University Advanced Visualization Lab, listed CC Attribution | Scientific point animation rather than a lightweight combat asset. Not selected. |
| [Electricity Sound](https://freesound.org/people/NachtmahrTV/sounds/556717/) | NachtmahrTV, primary page lists CC0 | Candidate for a later sound pass; no original file downloaded/imported. No claim of an audition or sound integration. |

Sketchfab attribution requirements would need to travel with any derived asset.
Listings containing third-party commercial/game characters were not treated as
permission from the underlying rights holder. Download buttons and search result
license labels alone are not used to clear those candidates.

Weapons of Miracles is downloaded only as a pinned compatibility dependency. It
is All Rights Reserved; no WoM assets/code are extracted or redistributed.

## Next acquisition waves

1. Fire, Ice, Wind, Water, Earth, Healing and Barriers: coherent emit/impact/loop
   sets, readable silhouettes, full sound set and crowded-combat review.
2. Gravity, Telekinesis, Teleportation/Portals, Light/Darkness and Poison: confirm
   depth/target cues, wall clipping and comfort before enabling awakenings.
3. Summon/weapon/transform families: rigged meshes, animation retargeting and
   NPC/player parity. Require explicit licenses for model, textures and audio.
4. Domains, time/probability/reality, Copy/Theft and Authorities: native progression
   contract first, then distinct art. Do not relabel a generic ring as a finished
   family. Good licensed assets can be mixed across sources for visual quality.

## 0.4 acquisition record

The pinned official Wings source archive SHA-256 is
`8147df5fe15def72904e1712afb410f78dc24a41ae3353879f299de120c4213d`.
`tools/import_wing_art.py` requires that exact archive and extracts only the four
selected textures plus converted model-art data. Original MIT copyright/permission
text is retained in the library and production JAR. The flap animation is our
own renderer; no donor gameplay/runtime or item renderer is included.

Angel, Phoenix, Devil and Dragon use this textured rig as attached mantles while
preserving Epic Fight's real player model. Native mob art is resolved from the
Minecraft runtime for temporary summons and the beast mantle; those files are
not redistributed. The Shrine structure is original procedural geometry.

[Quaternius Animated Monster](https://quaternius.com/packs/animatedmonster.html)
was also researched as an official CC0 rigged-model candidate. No archive/model
was imported from that pack or from third-party mirrors. Dedicated summon rigs
and richer sounds remain an acquisition/polish task after starter-kit review.
