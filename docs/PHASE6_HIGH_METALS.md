# High-grade specialty material prototypes

Aetherium (S–SS), Abyssium (SS–SSS), and Astralite (SSS–EX) now have distinct registered ore blocks, raw material items, ingots, refining recipes and weapon prototypes. The nine 16x16 ore/material textures derive from the licensed Polyy source sprites, and three 128x128 color palettes derive from the original licensed voxel weapon atlas. Each transferred binary blob was checked against its local Git object hash. Models deliberately reuse already imported native geometry; these are color/material variants rather than new unique weapon silhouettes.

| Weapon | Provisional grade | Vanilla damage | Attack speed | Durability | Enchantability |
| --- | --- | ---: | ---: | ---: | ---: |
| Aetherium Blade | S | 9 | 1.9 | 1250 | 26 |
| Abyssium Reaver | SS | 12 | 1.0 | 1450 | 16 |
| Astralite Edge | SSS | 11 | 1.6 | 1500 | 24 |

Each prototype weapon consumes its own metal and a native SLR S mana crystal plus a distinct catalyst (resonance crystal, corrupted crystal or echo shard). These are provisional ordinary crafting recipes, not confirmed Forgeworks recipes. Mining requires diamond-tier tools; ore is creative/command-only until finite gate acquisition is integrated. No automatic damage absorption, mana efficiency, spatial effects, rank bypass, unique ownership, new crystal currency or overworld generation is implemented. Existing native threat labels are unchanged. Actual SLR/Epic Fight balance and use, advanced material acquisition and final visual integration remain unverified.

Static tests check native crystal input, source palette references and disabled gate/grade enforcement. The existing native metal registration test now covers all five specialty-metal families. The new checkpoint must pass CI before promotion.
