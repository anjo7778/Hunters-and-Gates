# Bounded equipment resonance reinforcement

The first paid equipment-enhancement implementation is deliberately narrow. The 10 current first-party weapons, 16 armor pieces and Guardian Pendant have exact runtime grade and rarity tooltips consistent with the versioned catalogue. These are equipment metadata, not Hunter rank requirements, unique claims, or gate licences. Guardian Pendant is labelled but excluded from enhancement.

| Level | Crystals consumed | Base XP levels | Cumulative weapon attack damage | Cumulative armor toughness per piece |
| --- | ---: | ---: | ---: | ---: |
| +1 | 1 | 6 | +0.5 | +0.25 |
| +2 | 2 | 12 | +1.0 | +0.50 |
| +3 | 3 | 18 | +1.5 | +0.75 |

Use an ordinary native anvil with a finished gear item in the left slot and existing Resonance Crystals on the right. The anvil event builds a copied result with a bounded item-stack custom-data level; vanilla owns actual pickup, ingredient and experience payment. The native prior-work cost is included, with a 39-level cap. No durability is repaired or reset. Existing enchantments, name, native attributes, other custom data, and repair paths are retained. Renaming and reinforcing in one operation is rejected. An existing result owned by another mod is not overwritten. Invalid stored levels fail closed; a valid level never scales by human rank or powers. Native item attribute queries recompute one deterministic additive modifier on the actual mainhand or armor slot. The level persists through ordinary stack serialization. No duplicate combat engine, rank permission, currency or unique artifact lifecycle is added.

The costs and bonuses are provisional balancing decisions; these are vanilla/NeoForge attributes, not yet proof of Epic Fight/WoM damage calculations or NPC purchasing decisions. Tooltips are initial English text. Native Forgeworks remains the manufacturing owner, and this separate operation is not a substitute for native manufacturing. The source includes pure-rule regression tests, catalogue consistency checks, and actual native anvil menu transactions covering both a weapon and armor, paid pickup, saved stacks, actual modifier queries, ordinary repair, invalid levels, unrelated items and insufficient XP. Exact-source CI is still required. No merge or release.


## Separate paid evolution candidate

This is an additional progression axis, not a replacement for +1–+3 reinforcement. Fully reinforced first-party weapons and armor may be evolved at a normal anvil, using existing Corrupted Crystals (finite-trophy manufacturing) and native XP. No new item, currency or awakening is introduced. These provisional balance values are subject to gameplay review.

| Stage | Crystals for transition | Base XP levels | Additional weapon attack damage | Additional armor toughness per piece |
| --- | ---: | ---: | ---: | ---: |
| Dormant | — | — | 0 | 0 |
| Awakened | 2 | 12 | +0.5 | +0.25 |
| Resonant | 4 | 18 | +1.0 | +0.50 |
| Ascended | 6 | 24 | +1.5 | +0.75 |
| Transcendent | 8 | 30 | +2.0 | +1.00 |

Evolution adds a distinct deterministic modifier on the correct native equipment slot, on top of the existing paid reinforcement. Native anvil preview and pickup own payment; the same prior-work and 39-level cap apply. A full evolution path costs 20 Corrupted Crystals and 84 base XP levels, in addition to prior reinforcement. The item's grade, rarity, registry identity, damage, name, enchantments, other components and native repair ingredient remain unchanged. Missing evolution state is Dormant; malformed, future, or inconsistent evolution metadata fails closed. Ordinary reinforcement cannot legitimize such data. Artifacts and unrelated vanilla gear cannot evolve. Evolved gear is conservatively excluded from tournament bouts until balance review; no ordinary adventuring Hunter-rank restriction is added.

Pure rules, catalog checks, existing tournament equipment acceptance, and real native anvil tests cover the candidate. Full Epic Fight/WoM combat balance, physical source-specific CI, and NPC commission/selection remain outstanding. No merge or release.

### Latest verified accessory evidence (prior checkpoint)

PR #51 run 46823824986 recorded HG_CURIOS_ARTIFACTS_PASS in the actual pinned Curios 9.5.1 client, including genuine equipped Eternal Aegis activation, same-lineage token rotation, stale hand-copy denial, duplicate mint denial, unequipped denial and its 3600-tick persistent world cooldown. This is not reconnect proof. The full rendered job subsequently failed when National native entry stopped before the native generator call, so the run as a whole is red. The new evolution commits require their own tests.
