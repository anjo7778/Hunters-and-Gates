# Licensed reusable visual library

`manifest.json` records every imported/derived file, original URL/path, author,
license evidence, required credit, SHA-256, modifications and intended use. Only
MIT and CC0 imports are currently admitted. Permissions were checked on the
primary project/author sources; unresolved candidates remain research links and
are not redistributed. Keep notices in `licenses/` and the addon JAR's matching
`META-INF/licenses/` entries. Our addon code's rights do not replace these licenses.

| Collection | In use | Notice |
|---|---|---|
| FxUndertale 1.21.1 NeoForge 1.1.0, dyed_fanxing | Gaster Blaster geometry, textures, emissive eyes, jaw animations, two sounds; bone geometry/texture and portable fade animation | [MIT](licenses/FxUndertale-MIT.txt) |
| Quaternius Medieval Weapons | Golden sword, claymore and sword 2, converted from original OBJ/MTL into bounded standalone floating meshes | [CC0](licenses/Quaternius-CC0.txt); voluntary credit retained |
| Kenney Particle Pack | Twelve reviewed sprites used by the production family renderer | [CC0](licenses/Kenney-CC0.txt); voluntary credit retained |
| Wings, Paul Fulham / pau101 | Four mantle textures and converted 16-part wing art; no donor equipment or flight code | [MIT](licenses/Wings-MIT.txt) |

No FxUndertale Java classes, full mod, equippable items or donor mechanics are
required. GeckoLib was already a pack dependency and is now declared directly.
No third-party mod JAR belongs in source control or a release asset.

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

## All-family development additions

The library currently verifies 35 licensed records. Twelve Kenney CC0 sprites
support themed family geometry; four MIT Wings textures and a converted 16-part
rig supply Angel/Phoenix/Devil/Dragon mantles. Source URLs, authors, exact archive
members, raw/derived hashes, license scope and notices are in `manifest.json`.
`tools/import_family_particles.py` and `tools/import_wing_art.py` reproduce these
bounded imports. No donor mod JAR or donor gameplay class is distributed.

## Original visual resource-pack handoff

The existing 35 licensed external records, including Wings and family
particles, remain unchanged. The visual handoff adds 27 separately
tracked original PNG/JSON records with identical resource-pack source and
bundled bytes, source-commit provenance and SHA-256. This does not assign
a new license to original work or relax third-party permissions. The same
verifier checks the full combined inventory, including the built JAR.
