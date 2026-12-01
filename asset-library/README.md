# Licensed reusable visual library

`manifest.json` records every imported/derived file, original URL/path, author,
license evidence, required credit, SHA-256, modifications and intended use. Only
MIT and CC0 third-party imports are currently admitted. Original Hunters & Gates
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
| Kenney Particle Pack | Five reviewed reusable sprites stored for future particle providers; not yet enabled in gameplay | [CC0](licenses/Kenney-CC0.txt); voluntary credit retained |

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
