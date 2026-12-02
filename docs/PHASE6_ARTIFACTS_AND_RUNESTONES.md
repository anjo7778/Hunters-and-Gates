# Phase 6 artifact and runestone expansion

Accepted expansion target: up to 60 artifacts (including the original 11), 100 ordinary skill runestones, 50 ordinary equipment runestones and 15 additional exceptional runestones, for 225 distinct target entries. This is a long-term design target, not the current registered content count. Exceptional runestones must declare whether they are skill-learning or equipment-socket objects; their rarity must not create a second progression authority. Do not count donor items toward these first-party targets without an explicit scope change.

## Artifact plan

Keep Curios as the actual accessory inventory and the existing server-owned activation, charge, cooldown, and ownership contracts. Original artifacts: Guardian Pendant, Regeneration Ring, Eternal Aegis, Mana Heart, Phantom Cloak, Soul Anchor, Dimensional Ring, Spatial Compass, Suppression Bracelet, Kinetic Gauntlet, Monarch's Crown. Three are implemented; eight are still design candidates. Add further artifacts in batches of compatible passive, active, utility and exceptional relics, with bounded effects, finite manufacturing/loot, and native ownership. Do not grant an exclusive power family or authority by acquiring an ordinary accessory. Only open additional Curios slots when real items require them, with exact pinned slot/tag and client acceptance.

## Skill-learning runestones (planned)

Audit the exact pinned SLR registry, native learning interface, prerequisites, learned-skill persistence, duplicate handling, client rendering and NPC support before adding any first-party skill-learning item. Existing powers, ranks, innate awakenings and exclusive authorities retain their owners. A skill-learning item must use the native learning transaction, validate eligibility server-side, consume only on success, persist through reconnect, and deny duplicate or incompatible acquisition. Do not claim donor support for a specific interface until audited. Ordinary learnable techniques may include movement, guard, support and elemental techniques. Keep exceptional techniques explicitly distinct from exclusive family Authorities. No skill-learning implementation in the first socket slice.

## Equipment runestones — first candidate

Three actual registered equipment socket items use ordinary native shapeless crafting. Each consumes one existing Resonance Crystal and one native C mana crystal, plus one matching catalyst:
- Precision Runestone: arrow; one weapon socket; +1 native attack damage in the main hand (not a critical-hit implementation).
- Protection Runestone: mithril ingot; one armor socket; +0.5 armor toughness in the actual piece's slot.
- Swiftness Runestone: feather; one armor socket; +2.5% base movement speed per worn piece (up to +10% of base speed for four matching pieces).

Place a reviewed first-party gear item in the native anvil left slot and one rune on the right. Native result pickup consumes exactly one rune and 8 base XP levels plus prior-work cost, subject to the existing 39-level cap. The preview is a copy. One permanent socket per item initially; no replacement, removal, multiple sockets, artifact sockets or new inventory UI. Each item retains its grade, rarity, durability, name, enchantments, paid reinforcement/evolution and unrelated components. Malformed or wrong-kind rune metadata cannot confer a benefit or be overwritten via another enhancement. Native attribute queries add one deterministic slot-specific modifier. The socket is stored in the actual stack and works with ordinary equipment use, including an NPC wearing the item; autonomous NPC acquisition/selection is not implemented. No custom skill, reward or currency owner. Tournament admission denies socketed equipment until explicit balance review.

These costs and bonuses are provisional. Initial item-model definitions reference existing vanilla textures; dedicated artwork, higher socket capacity, elemental/on-hit runes, legendary runestones, native combat balance, NPC trade/acquisition and special artifact sockets remain planned. Added static catalogue/recipe tests, native recipe assembly, anvil payment and repair tests, serialized stack and modifier checks, and tournament exclusions. Require exact-source CI, rendered gameplay and pack verification before release.

## Previous checkpoint correction

Run 46890906891 failed asset integrity verification because the rune-armor tooltip localization changed without refreshing its manifest hash. This candidate regenerates that exact definition hash and records only the three newly added item models, without weakening the asset verifier. Its rendered run also independently stopped at the intermittent SS native admission callback; that failure remains mandatory. Neither a repaired asset record nor new socket code establishes a completed Phase 6 release.
