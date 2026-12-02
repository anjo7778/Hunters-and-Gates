# Bounded equipment resonance reinforcement

The first paid equipment-enhancement implementation is deliberately narrow. The 10 current first-party weapons, 16 armor pieces and Guardian Pendant have exact runtime grade and rarity tooltips consistent with the versioned catalogue. These are equipment metadata, not Hunter rank requirements, unique claims, or gate licences. Guardian Pendant is labelled but excluded from enhancement.

| Level | Crystals consumed | Base XP levels | Cumulative weapon attack damage | Cumulative armor toughness per piece |
| --- | ---: | ---: | ---: | ---: |
| +1 | 1 | 6 | +0.5 | +0.25 |
| +2 | 2 | 12 | +1.0 | +0.50 |
| +3 | 3 | 18 | +1.5 | +0.75 |

Use an ordinary native anvil with a finished gear item in the left slot and existing Resonance Crystals on the right. The anvil event builds a copied result with a bounded item-stack custom-data level; vanilla owns actual pickup, ingredient and experience payment. The native prior-work cost is included, with a 39-level cap. No durability is repaired or reset. Existing enchantments, name, native attributes, other custom data, and repair paths are retained. Renaming and reinforcing in one operation is rejected. An existing result owned by another mod is not overwritten. Invalid stored levels fail closed; a valid level never scales by human rank or powers. Native item attribute queries recompute one deterministic additive modifier on the actual mainhand or armor slot. The level persists through ordinary stack serialization. No duplicate combat engine, rank permission, currency or unique artifact lifecycle is added.

The costs and bonuses are provisional balancing decisions; these are vanilla/NeoForge attributes, not yet proof of Epic Fight/WoM damage calculations or NPC purchasing decisions. Tooltips are initial English text. Native Forgeworks remains the manufacturing owner, and this separate operation is not a substitute for native manufacturing. The source includes pure-rule regression tests, catalogue consistency checks, and actual native anvil menu transactions covering both a weapon and armor, paid pickup, saved stacks, actual modifier queries, ordinary repair, invalid levels, unrelated items and insufficient XP. Exact-source CI is still required. No merge or release.
