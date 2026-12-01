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

## UV-bound material layers and weapon sweeps

EquipmentUvMesh validates a bounded authored surface (256 faces max), with
independent UVs and normals. EquipmentMaterialLayers uses a designated
neutral material texture with ordinary light and a separate, slightly
offset emissive pass with the reported element's tint. The original
three-face plate sample has its own material and rune-mask atlas; it is
not an equipped armor model. No arbitrary third-party texture is recolored.
A real armor model requires a reviewed UV mapping and existing animated pose.

EquipmentTooltips.lines/append formats only supplied provider metadata;
unknown items receive no invented tooltip. The native sample gallery
uses it for its text and hover tooltip. No global tooltip event or actual
item classification is installed before a provider is available.

WorldPowerEffects.weaponSweep draws continuous ribbons between actual
caller-supplied blade base and tip samples. It does not simulate an attack
or modify Epic Fight animations. Samples must be oldest-to-newest, from
the same observed animation history; break the history on a teleport,
dimension/equipment change, obstruction, or unknown movement. Maximum
65 input samples, 4-block blade/endpoint jumps, 100-tick lifetime, and
4/8/12/16 segments depending on quality. Unenchanted and unknown equipment
do not produce an elemental sweep. A fixture exercises a dark frost plate,
a neutral steel plate without emission, and a sampled weapon arc.

Native metadata/tooltip integration, actual equipped UV assets, armor and
accessory hooks, Epic Fight pose sampling, shader and load testing remain
future work. The fixtures do not establish equipped-item compatibility.

## Native advanced-tooltip provider candidate

The native item stack is now the first actual equipment metadata source.
For native SwordItem/BowItem/CrossbowItem/TridentItem and ArmorItem subclasses,
the adapter reads ItemStack.getRarity() rather than inferring from a name,
texture or enchantment. The advanced tooltip (F3+H) appends a single
explicitly labeled Native rarity line in the existing rarity palette.
Normal tooltips, null-player search indexing, other items and native lines
are untouched. Material and element remain UNKNOWN; the native property
must not be interpreted as an SLR-specific combat rank or trigger emission.
The client fixture reads actual ItemStack tooltips through NeoForge's
ItemTooltipEvent, verifies the custom native rarity component is respected,
normal/null-player/non-equipment exclusion, and no item mutation.
The candidate's real runtime test is pending. Actual held-item UV/animation
hooks and custom SLR material or elemental metadata remain separate.

The native advanced-tooltip adapter passed in run 46662834413 and all
later provider baseline runs, including 46670959904. It uses the actual
native item rarity and leaves material/element unknown. It is included
in the promoted visual candidate; cross-renderer validation is pending.
