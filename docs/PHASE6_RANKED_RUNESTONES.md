# Ranked equipment runestones and socket expansion

The ordinary equipment runestone target is implemented as 50 registered, craftable grade variants: ten native attribute effect families at C/B/A/S/X grades. This is ten different effects, not fifty different mechanics. Higher grades have stronger bounded effects, higher XP cost and matching crystal ingredients. Existing Precision, Protection and Swiftness IDs and base effects are unchanged. No skill learning, unrelated family power, God equipment craft, automatic NPC acquisition, or exceptional runestone acquisition is asserted.

| Family | Target | C-grade effect | X-grade effect |
| --- | --- | ---: | ---: |
| PRECISION | weapon | 1 Attack damage | 3 Attack damage |
| PROTECTION | armor | 0.5 Armor toughness | 1.5 Armor toughness |
| SWIFTNESS | armor | 0.025 Base movement speed | 0.075 Base movement speed |
| FURY | weapon | 0.08 Attack speed | 0.24 Attack speed |
| IMPACT | weapon | 0.15 Attack knockback | 0.45 Attack knockback |
| BULWARK | armor | 0.5 Armor | 1.5 Armor |
| VITALITY | armor | 1 Maximum health | 3 Maximum health |
| TENACITY | armor | 0.025 Knockback resistance | 0.075 Knockback resistance |
| FEATHERFALL | boots | 0.6 Safe fall distance | 1.8 Safe fall distance |
| LEAP | boots | 0.02 Jump strength | 0.06 Jump strength |

Each recipe consumes actual Resonance Crystal, matching grade mana crystal and unique effect catalyst. Existing C-grade runes still work on earlier reviewed gear. Higher variants require gear grade at least the rune grade. Rarity capacity is Common/Uncommon 1, Rare/Epic 2, Legendary/Mythical 3, Unique/Divine 4 on eligible weapons/armor only. Same effect family never stacks within a single item. The first socket retains the original string representation; a second migrates to a bounded list, preserving unrelated data and exact first modifier identity. Invalid, over-capacity, wrong-slot or mixed-format saves fail closed. Native anvil pays one rune and 8/10/14/18/24 base XP plus prior work; permanent sockets cannot be overwritten. Appraisal adds 20 percent per valid filled socket. Tournament denial remains unchanged. Vanilla attributes are used directly; Epic Fight-specific combat effectiveness is not yet verified. All icons are temporary existing native textures.

Native GameTests cover the exact 50 recipes, duplicate-family and higher-grade denial, actual paid two/three-socket output and saved attributes, existing single-socket behavior and recipe metadata. Higher-grade armor sets must be available before the highest armor variants can be fully exercised. New gameplay tests and release acceptance still require CI.
