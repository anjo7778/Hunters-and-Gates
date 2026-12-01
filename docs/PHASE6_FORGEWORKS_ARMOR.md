# Native two-stage armor manufacturing

All sixteen pieces of Runefrost, Runeblaze, Adamantite Guardian and Orichalcum Arcanist now have a conditional Forgeworks route. Their original metal quantities and one matching crystal remain intact; a rank-matched native armor lining is added. Twelve complete shaped blanks (four per metal) are shared across the four sets. A blank represents the entire metal portion of one piece.

1. Use native shaping with the exact slot pattern and original ingot quantity.
2. Assemble the blank, original crystal and rank-matched lining in the native **Mana Anvil** (assembly mode), connected to a charged Mana Pylon. The Forge itself owns alloying.

Each stage uses the audited native C/B/A mana and tick scale (160/320/640). Assembly takes three inputs; shaping takes at most eight. The crafting-table route loads only without Forgeworks. Missing donor ingredients fail closed. Optional blanks remain registered without a recipe if Forgeworks is absent. Blank models are simple temporary original native plate silhouettes with vanilla material textures.

The audited donor recipe codec and IDs support these definitions. Tests exercise native recipe matching, exact output, wrong pattern and omitted inputs across all sets. This checkpoint requires its own CI verification; physical workstation timing and mana consumption, actual gate acquisition and NPC production are still pending. No release or pack pin change.
