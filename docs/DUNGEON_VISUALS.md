# V8 — Dungeon environment visual foundation

One additional optional Minecraft 1.21.1 resource pack (format 34):
HG-Dungeon-Environments.zip. It provides 40 original 64×64 RGBA textures
in ten compatible material palettes. The generator uses the same
deterministic PNG/ZIP helpers as the city packs. It distributes no third-party
art or mod JARs, and adds no blockstates, recipes, structures, entities,
dimensions, puzzles, sounds, or gameplay mechanics.

| Theme | Reserved existing vanilla materials | Appearance |
| --- | --- | --- |
| Cavern | Tuff, calcite, dripstone block, deepslate tiles | Rough rock, sediment, mineral deposits |
| Ancient ruins | Stone bricks, cracked/mossy/chiseled stone bricks | Weathered masonry and decorative seals |
| Arcane temple | Prismarine bricks, dark prismarine, chiseled/cut sandstone | Teal and warm carved stone |
| Frost dungeon | Packed ice, blue ice, snow, light-blue terracotta | Glacial facets, snow and frozen panels |
| Demon castle | Nether/red Nether bricks, polished blackstone bricks, gilded blackstone | Dark crimson masonry and gold veins |
| Omega realm | Obsidian, crying obsidian, amethyst block, purple terracotta | Dark violet dimensional fractures and crystal panels |
| Volcanic realm | Smooth basalt, blackstone, red/orange terracotta | Fractured volcanic rock and warm mineral bands |
| Enchanted forest | Moss block, rooted dirt, mud bricks, stripped dark oak log | Moss, ancient roots, weathered shrine walls and wood grain |
| Celestial temple | End stone bricks, purpur, gold block, chiseled quartz | Ivory masonry, pearlescent stone, gold and engraved star relief |
| Corrupted wilderness | Soul soil, soul sand, warped/nether wart blocks | Ashen granular soil and contrasting teal/crimson growth |

The mapping is provisional and purely cosmetic. Omega is not restricted
to one theme by this code. The main gameplay track determines a real
gate's rank, theme, inhabitants and difficulty. A frost gate is not
automatically lower rank than a demon gate. Decorative seals do not imply
puzzle requirements. Crying obsidian retains its native light level;
bright violet markings are not a new emissive shader. The volcanic palette
uses solid stone/mineral textures, not altered lava or misleading liquid art.
Soul sand retains its native recessed geometry and movement behavior. Log,
blackstone and chiseled quartz side textures preserve their existing end
textures. Model bindings were checked against the exact 1.21.1 assets.

## Delivery and compatibility

Run `python visuals/generate_dungeon_pack.py --output dist/`.
The output contains the ZIP, actual texture swatch HTML and a SHA-256
manifest. The 40 texture paths are disjoint from both optional city
packs. They are vanilla replacements everywhere while the pack is active;
this is not a dimension-local texture system. The main dungeon provider
must choose appropriate block palettes. Future model-specific or
dimension-specific visuals require a separately verified provider adapter.
Test Studio automatic delivery remains pending; no production activation.

## Evidence

Unit tests require exact scope, distinct texture data, opaque block masks,
no city conflicts, and reproducible artifacts. The disposable client
installs and enables the generated city and dungeon ZIPs together,
checks all 66 loaded textures and four model files against their originating
ZIPs, validates 40 baked dungeon faces in addition to twelve city interior
faces and sixteen road orientations, and captures demon, Omega and the four
new themed alcoves. The Omega baseline/active frame
must change and all resource hashes must restore on disabling the packs.
The combined resource and rendered-client tests passed at
15e38a84dd4f7a5f76ab619f3d5493ea4cc2098d (run 46575465999).
A fixture does not prove
actual dungeon generation, live gate hooks, shader compatibility or
human acceptance.
