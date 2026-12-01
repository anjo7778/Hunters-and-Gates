# Phase 6 material art pilot

Imported four 32x32 item icons from the exact user-provided CC0 archives: Silver Ore Chunk, Iron Ingot, Sapphire Twins and Arming Sword. Three Polyy inputs are 8-by-4 sprite sheets; crop one 48-pixel cell, not the full sheet. The sword is an icon-based handheld fallback, not the FBX mesh. The ore block itself still references the vanilla deepslate iron ore texture. No rendering evidence is claimed.

The separate phase6-art.json manifest records source archive/member hashes and exact packaged PNG hashes. Both bundled license notices are retained verbatim. First-party model and language definitions are hash-pinned separately; shared visual-track files and the main manifest are untouched. The asset validator still rejects unrecorded art. Coordinate its additive verifier changes with the visual lane when merging.

Ore now has native-style Silk Touch and Fortune loot definitions and a blasting recipe. These require native recipe/loot testing; no worldgen, gate rewards or pack lock changes.
