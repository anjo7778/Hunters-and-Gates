# First wearable rune armor sets

Runefrost and Runeblaze are native C-grade mithril armor prototypes using unchanged Minecraft-format layers and inventory icons from Cleannrooster's MIT asset library. Each has a helmet, chestplate, leggings and boots. Twelve actual source PNGs (four 64x32 worn layers and eight 16x16 inventory icons) and the complete license are retained with archive/member/output hashes.

Each set provides 15 armor points (2/6/5/2), 1.0 toughness per piece, enchantability 18, no knockback resistance, and a durability multiplier of 24. Pieces consume mithril ingots and one matching frost or flame crystal; repair uses mithril. The sets are mechanically equivalent for this slice. No elemental resistance, automatic spell use, set bonus, special power unlock or rank bypass is granted. Native Minecraft armor attributes, slots and damage handle equipment. The pixels depicting glowing runes are not inherently emissive.

Static and native GameTests cover license integrity, recipes, registration, actual humanoid equipment slots, durability and repair. Epic Fight rendering, NPC economy/equipment selection, specialist forging, final 3D armor modeling and artifact effects require further verification.

Retain the parallel visual branch's renderer and asset validation policies when merging. No world generation, release or installed pack pin change.


## Elemental protection candidate

The original equal-stat armor prototype above is preserved as historical context. The new candidate differentiates the two C-grade sets in actual native health damage handling:

- Runefrost: each correctly worn piece reduces native freezing damage by 7.5%.
- Runeblaze: each correctly worn piece reduces damage belonging to the native fire damage tag by 7.5%.
- A full matching set provides a bounded 30% reduction; mixed armor protects against each element only in proportion to the matching pieces.
- Effects use the actual living entity's equipment slots and apply to players and NPCs without extra mana, permanent attributes or periodic potion effects. Ordinary physical damage, other magical damage and ambiguous dual-element sources receive no reduction. The native final health-damage amount is reduced without replacing native armor, damage ownership or durability systems.
- Tournament suppression and protected tournament contexts disable this additional elemental benefit until explicit balance review. No rank bypass, immunity, full-set spell or new awakening is introduced.

The existing crafting, grade, appearance and repair contracts remain unchanged. The proposed 7.5% value is provisional. Added runtime tooltip, catalogue checks and actual native damage GameTests covering partial/full sets, opposite-element controls and generic damage. This new checkpoint awaits CI; actual dungeon balance and Epic Fight rendering still require review. No release or merge.

Prior exact-source checkpoint cdae6f08bf6b0cd1920a831d7fc9d938ec5cbb38 passed 305 Python, 479 full native and 326 Society-absent required tests in addon run 46887450524. This includes the separate equipment evolution implementation. Curios equipped Aegis proof passed again, but the rendered job stopped at an intermittent SS native admission callback before generation. Preserve that failure as an outstanding integration blocker, not an armor or evolution failure.
