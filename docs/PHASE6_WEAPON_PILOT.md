# Native baked voxel weapons

The Argentite Sword now uses the supplied Voxel Weapons & Loot sword_long GLB geometry, and Argentite Dagger is a second registered SwordItem prototype. The native item models preserve 127 and 84 original colored rectangular faces, respectively, using the exact embedded 128x128 PNG palette. No new renderer or third-party runtime library is needed. Each quad becomes a single visible face on a thin native Minecraft element. Grip anchors and transforms are provisional until rendered client verification.

The dagger uses the same tier and repair ingredient as the sword, with lower base attack damage and faster attack speed in vanilla combat. This does not yet select a verified Epic Fight dagger moveset. Its ordinary crafting recipe consumes one argentite ingot and a stick. No change to gate generation, acquisition permissions, currency or pack pin.

The source archive and model SHA-256 hashes, compact source face records, and complete CC0 notice are retained. Verify reproducibility locally with Python 3.11+:
```sh
python tools/convert_phase6_voxel_weapons.py /path/to/weapons-loot-free.zip
```
The actual GLB archive remains external. Automated source-face geometry tests and native registry/recipe checks are included. Actual held-item alignment, inventory presentation, combat feel and NPC use remain unverified.
