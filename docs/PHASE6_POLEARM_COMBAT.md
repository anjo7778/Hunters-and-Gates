# Polearm and axe native preset candidate

Nine first-party D–X polearms use a real registered sword-derived melee item in the vanilla fallback, with exactly +1 native entity interaction range on the main hand only. In the managed Epic Fight environment, the weapon capability JSON points directly to the built-in `epicfight:spear` preset. The nine existing battleaxes receive the built-in `epicfight:axe` preset. The pinned Epic Fight dependency is 21.17.3.1 for Minecraft 1.21.1; no pin changes or new combat engine.

References reviewed:
- [Epic Fight item capability documentation](https://epicfight-docs.readthedocs.io/Guides/Weapons/page1/)
- [Upstream 1.21.1 preset definitions](https://github.com/Antikythera-Studios/epicfight/blob/1.21.1/src/main/java/yesman/epicfight/registry/entries/EpicFightItemCapabilityPresets.java)
- [Upstream capability reload listener](https://github.com/Antikythera-Studios/epicfight/blob/1.21.1/src/main/java/yesman/epicfight/api/data/reloader/ItemCapabilityReloadListener.java)

The 1.21.1 upstream source exposes both one-hand and two-hand spear movesets. These are source mappings, not exact pinned-binary gameplay receipts. The plain halberd and glaive variants share the spear preset for now; they are not independent bespoke movesets. Existing twelve blades retain their prior mappings and reviewed tournament policy.

Each polearm uses two matching metal ingots, one matching crystal, flint and one native handle. Upper-grade recipes include the existing exact crystal refinement; the no-Forgeworks fallback substitutes a vanilla stick for the native handle. All three authored intermediate/assembly stages fit the actual two-stack station and are distinct from the axe routes. Native repair and paid rune/upgrade fixtures include the new family. Temporary geometry is original simple block-textured artwork; alignment and scaling are unverified.

Pending: actual native capability reload and category test on the pinned binary; held poses, all combos and innate attacks, reach/hitbox reconciliation, NPC class/loadout integration, rendered client screenshots, numerical balancing, and full compatibility CI. No main merge or release is authorized by this source change.
