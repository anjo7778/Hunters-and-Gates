# Licensed reusable visual library

`manifest.json` records every imported/derived file, original URL/path, author,
license evidence, required credit, SHA-256, modifications and intended use.
Third-party visual imports are restricted to MIT and CC0; the three separately
reviewed typefaces retain their exact SIL Open Font License 1.1 notices.
Original Hunters & Gates
visual assets use a separate `first_party_assets` section with restricted paths,
source-commit provenance and byte-identical source/bundled SHA-256 checks. This
does not assign a new license to project-owned work or relax import permissions. Permissions were checked on the
primary project/author sources; unresolved candidates remain research links and
are not redistributed. Keep notices in `licenses/` and the addon JAR's matching
`META-INF/licenses/` entries. Our addon code's rights do not replace these licenses.

| Collection | In use | Notice |
|---|---|---|
| FxUndertale 1.21.1 NeoForge 1.1.0, dyed_fanxing | Gaster Blaster geometry, textures, emissive eyes, jaw animations, two sounds; bone geometry/texture and portable fade animation | [MIT](licenses/FxUndertale-MIT.txt) |
| Quaternius Medieval Weapons | Golden sword, claymore and sword 2, converted from original OBJ/MTL into bounded standalone floating meshes | [CC0](licenses/Quaternius-CC0.txt); voluntary credit retained |
| Kenney Particle Pack | Twelve reviewed sprites used by the production family renderer | [CC0](licenses/Kenney-CC0.txt); voluntary credit retained |
| Wings, Paul Fulham / pau101 | Four mantle textures and converted 16-part wing art; no donor equipment or flight code | [MIT](licenses/Wings-MIT.txt) |
| Quaternius Ultimate Animated Animals | Reviewed wolf and stag geometry plus original idle, movement and attack clips, converted into bounded skinned meshes | [CC0](licenses/Quaternius-Animated-Animals-CC0.txt); voluntary credit retained |

No FxUndertale Java classes, full mod, equippable items or donor mechanics are
required. GeckoLib was already a pack dependency and is now declared directly.
Raw third-party mod archives do not belong in source control or this visual
library. The separately attributed native staff runtime and corresponding source
component are governed by the strict bundle checks in [the release policy](../docs/RELEASING.md).

`tools/verify_asset_library.py` checks permissions, permanent source URLs, hashes,
complete tracking and packaged notices. It also checks the actual built JAR with
`--jar`. `tests/test_assets.py` rejects altered bytes/unverified permission and
reproduces all three converted weapons. To reproduce one mesh:

```text
python tools/convert_spirit_mesh.py asset-library/sources/quaternius/sword_golden.obj asset-library/sources/quaternius/sword_golden.mtl output.json
```

This does not edit the manifest or grant permissions. Review a new source first,
then record its source and derived hashes. Raw mod archives and research downloads
remain outside this repository. See [the research log](../docs/ASSET_RESEARCH.md).

## Original modern-world construction and vehicles

`modern-infrastructure.json` records the 44 code-defined building blueprints,
their dimensions, floor counts, underground/overhead reservations, rotations,
public terminals and transport anchors. The production chunk writer constructs
these from native Minecraft blocks during the authorized first FEATURES pass.
There is no WorldEdit requirement and no downloaded schematic is bundled.
Harbors additionally require water and road-access admission; the manifest is
a blueprint portfolio, not a promise that every optional building occurs in
every town.

Six original Automobility bodies supply a car, taxi, eleven-seat bus, ambulance,
delivery van and freight truck. Their models and color atlas are hash-pinned in
the main art manifest. Native frame definitions, dimensions and passenger-seat
counts are included in the infrastructure manifest. Automobility retains the
vehicle mechanics; the project supplies its own body geometry and service
integration.

The matching [original asset notice](licenses/Modern-Original.txt) is packaged
verbatim in the addon. `tools/update_modern_asset_manifest.py` records only the
fixed original modern asset paths; it cannot authorize a new third-party source.
The permission verifier also rejects relabeling donor assets as original art.
The building collision/room-access, reversed-order generation, native vehicle
handling and actual rendered-world tests remain separate acceptance gates.

## All-family development additions

The combined library verifies 738 records: 75 manifest assets, 27 first-party
visual assets and 636 separately recorded Phase 6 assets/generated definitions.
Twelve Kenney CC0 sprites
support themed family geometry; four MIT Wings textures and a converted 16-part
rig supply Angel/Phoenix/Devil/Dragon mantles. Source URLs, authors, exact archive
members, raw/derived hashes, license scope and notices are in `manifest.json`.
`tools/import_family_particles.py` and `tools/import_wing_art.py` reproduce these
bounded imports. These visual imports distribute no donor gameplay classes.

The independent soul-state markers use three unchanged MIT FxUndertale sprites.
The wolf and stag preserve their original CC0 rigs and selected animations; only
useful geometry/materials and sampled poses are packaged. Their actual native
summon leases and opaque Minecraft rendering have local checkpoint evidence.
That evidence does not complete the Ten Shadows moveset. Additional creature
candidates, including a bull for Piercing Ox, remain explicitly unshipped until
their conversion, Minecraft visuals and mechanics pass. Rejected candidates are
retained only as provenance in `candidates/creature-models.json`.
