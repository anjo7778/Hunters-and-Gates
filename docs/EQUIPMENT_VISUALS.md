# V6 — Equipment visual contract

Presentation only. The equipment provider determines actual item identity,
rarity, attributes, rank requirements, materials, elements, ownership and
drop rules. This code does not create items, equip them, change their rarity,
grant enchantments, register ores, or replace any combat/animation framework.

## Provisional presentation palette

| Rarity | Accent |
| --- | --- |
| Common | Silver |
| Uncommon | Green |
| Rare | Blue |
| Epic | Violet |
| Legendary | Gold |
| Mythic | Rose |
| Unique | Teal |
| Unknown | Grey |

These labels are a suggested display mapping, **not an approved gameplay
rarity hierarchy**. Unique need not mean stronger or higher than Mythic.
Material (Steel, Gold, Obsidian, Crystal, Draconic) is a separate neutral
tint parameter. Element (Fire, Frost, Lightning, Shadow, Light, None,
Unknown) owns the optional glowing rune/socket color. Two Legendary items
can have completely different materials and elemental effects. Unknown
values remain unknown; no automatic equipment promotion or emission.

## Integration

```java
var snapshot = EquipmentAppearance.of(kind, rarity, material, element);
EquipmentVisualRenderer.render(pose, buffers, localCenter, localRight, localUp,
    halfWidth, halfHeight, renderTicks, snapshot, ClientVisualSettings.quality(), light);
```

The existing item, armor or accessory renderer supplies a correct animated
local anchor and surface axes. This is a flat decorative mask helper, not a
model UV remapper. Use a model-specific neutral UV mask for arbitrary
surfaces; apply materialTintArgb only to such an explicitly tintable
layer, never indiscriminately to another mod's artwork. Preserve existing
model, glint, render transform, attachments and skeleton. The core elemental
ornament draws one quad for supported elements on every preset; Low,
Balanced, High and Cinematic add 0/1/2/3 optional quads respectively.
No world scans, damage effects, network messages, shaders or dynamic lights
are introduced. Do not claim an item has an element based on appearance alone.

## Native gallery and evidence

EquipmentPreviewScreen shows unmodified vanilla sample icons, independent
material swatches, rarity/element text and actual rune/socket masks. It
does not grant the example items or alter any item data. Its fire/shadow
samples deliberately use the same Legendary label. The isolated world
fixture renders existing licensed sword geometry with explicit decorative
rune masks and a socket sample at Low/Cinematic quality. Unit tests cover
independence and bounds; rendered client checks require geometry budgets,
warm/violet pixels and both native preview screen captures.

The native metadata adapter, inventory tooltips, model-specific material
and emissive UV masks, actual armor/accessory hooks, animation attachment
and shader/performance tests are still future integration work.
