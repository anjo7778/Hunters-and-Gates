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

## Experimental actual-equipment texture pilot

The separate visual-equipment branch adds 21 original Minecraft 1.21.1
texture overrides: 15 inventory/held item sprites (sword and four armor
pieces for iron, diamond and netherite) and six worn humanoid armor UV
sheets. Iron uses cool steel, diamond turquoise, and netherite dark
graphite with crimson engraved accents. Etching is ordinary-lit art,
not actual elemental emission. No assets are copied from the donor.
The source uses the native armor layer addresses and the standard item
sprite addresses; UV art and cutout silhouettes are independently authored.

The pilot is deliberately outside the existing reviewed nine-pack
delivery index. It is optional, disabled by default, and globally
retextures those exact vanilla resources only while selected. It
does not change a model, animation, gear stats, enchantment, item
identity, rarity, progression, skin, managed lock or user settings.

The dedicated candidate workflow runs deterministic generation,
unit checks and the real disposable client. Three actual armor stands
wear and hold the corresponding native pieces. The harness requires
all 21 original-resource addresses, 15 actual baked item sprites,
all six armor layers, native ArmorStandRenderer callbacks before,
during and after selection, exact selection/hash restoration, and
localized world pixel differences that substantially revert. These
are candidate gates, not yet verified results. Player-specific Epic
Fight armor and held renderers, native SLR/WoM custom-model gear,
provider-reported materials/elements, actual emissive UV layers and
animation-driven weapon sweeps are still separate acceptance steps.

## Independent native sword glow candidate

The ordinary 21-resource equipment source f2d19605 passed run 46691639511.
This independent branch starts from that verified source, not the currently
testing armor overlay. HG-Weapon-Glow-Pilot.zip supplies three original
two-layer sword models and six matching textures. All three use the native
NeoForge 1.21.1 item_layers loader and inherit minecraft:item/handheld.
Only the engraving layer specifies both baked light channels at 15. The
ordinary material layer is byte-identical to the existing pilot sprite;
its copy lives in the addon namespace to make the new optional ZIP
standalone and avoid shared asset addresses. No item attributes, rarity,
element assignment, hitboxes, animation or renderer code is changed.

The separate pack replaces exactly the three vanilla item model addresses
while active, including ordinary GUI/drop display contexts. It may conflict
with another resource pack replacing those models; this pilot is not included
in the managed bundle. Removing it restores prior model selection. Unlike
the independent native armor overlay, this pack has no quality-based switch;
pack opt-out is its control. Baked fullbright light is not point lighting or
guaranteed bloom. Epic Fight custom models and Weapons of Miracles are not
claimed to use these native vanilla item models.

The native fixture requires the actual baked model passes and sprite bindings
for each sword, independent base/fullbright light values, all original
handheld transform matrices, actual equipped armor stand renders, a visible
nighttime framebuffer difference, and exact resource/selection restoration.
Both the static and native gates for this new source are pending.

## Native Epic Fight trail artwork pilot

The native sword glow candidate b27c0a66 passed static and rendered
verification (46694858419); the separate armor glow source 70ae6650
passed run 46693926289. This branch adds an independent optional
HG-EpicFight-Weapon-Trails.zip outside the managed bundle.

Use Epic Fight's documented item_skins resource contract and exact locked
21.17.3.1 JAR, not a second animation or sweep system. The generator
requires three native skin records with only the reviewed trail fields,
identical native joint-space begin/end coordinates, 4-tick lifetime,
five interpolations and native swing_trail particle. Changed donor data
fails closed. Only color, texture and minimum light change; native
animation timing, joint selection, attack, collision, particle lifecycle
and interpolation remain Epic Fight's. Original 128x64 neutral masks
provide froststeel, mana-crystal and crimson ribbons. No donor PNG or
animation is redistributed. This pack does not replace the sword models.

The new fixture requires native item renderer selection/restoration for
three materials and the actual local hunter playing SWORD_AUTO1 with
netherite. A disposable test-only observer records native moving trail
edges and the real vertex call. The screenshot is gated on that call.
Idle and natural expiry are checked. These gates are not yet passed.
Blade alignment to redesigned silhouettes, other attack variants,
WoM, shaders, physical input and crowded performance remain separate.
No production renderer, gameplay code, main branch or managed pin changes.

## Verified previous candidate and optional native glow

The ordinary 21-resource equipment pilot at f2d19605 passed its static
and native jobs in run 46691639511. All previous full integrated visual
matrix jobs at 38855cc8 also passed (run 46689443949), including both
active shader round trips and the isolated Veil test. These exact-source
receipts do not prove the new glow candidate.

The second, separately selectable HG-Equipment-Glow-Pilot.zip contains six
original 128x64 masks. Each mask emits only the exact corresponding authored
accent pixels of the already-reviewed armor UV artwork. Iron is cool blue,
diamond turquoise, netherite crimson. The first ZIP and its 21 resources
are unchanged. Both ZIPs must be active and own their exact resource paths
before the adapter renders. If a different pack overrides either surface,
the glow fails closed. Low quality disables the optional layer; other
qualities use one additional fullbright cutout pass per native armor piece,
bounded to 96 overlays per frame. No shader, dynamic point light, item
component, equipment rarity/element inference, attribute or model mutation
is introduced. The original layer, trims and glint continue through
NeoForge's existing pipeline. Custom substituted armor models are excluded.

The native adapter hooks the NeoForge 1.21.1 Model overload after the real
armor layer draw, using the original layer's own inner/outer model, pose,
slot visibility and matching depth state. The shader shadow pass is
excluded. This is a fullbright cosmetic mask, not guaranteed bloom or
physical lighting. The new fixture requires actual native mask draws in
low block light, six exact source hashes, brighter world pixels and
substantial pixel restoration both at Low and after pack opt-out. It
retains the existing base-art restoration checks. The shader-free native
test is pending; Epic Fight patched armor, mod-specific model UVs, held
weapon glow, shader compatibility of this new layer and animation-driven
sweeps remain separate work. No managed pack, main branch or published
release is changed.

## Combined equipment pilot candidate

All four individual components have passed their separate gates:
base equipment f2d19605 (46691639511), armor glow 70ae6650
(46693926289), sword glow b27c0a66 (46694858419), and native Epic Fight
trails eda09b63 (46697909815). This branch combines their existing
source with both branch parents preserved. The production armor
adapter and original resource generators are unchanged.

The standalone base/armor/weapon reload, rendering, Low quality,
pixel reversion and opt-out checks remain required. After those tests,
a single combined resource reload selects the armor and sword glow
packs plus the native trail pack while retaining base artwork. Require
36 equipment resources, six trail resources, native baked ordinary and
fullbright sword layers, matching armor glow callbacks from all six
masks on the actual three equipped stands, and a new combined image.
The existing real Epic Fight attack capture now also requires all four
packs remain selected during native moving edge/vertex observation.
All three effect packs are removed together, original native skins
and item model/armor resources are verified restored, the base art
is restored independently, and the temporary stands are removed.

The independent equipment bundle index requires exactly 42 resources
in four optional ZIPs with zero overlapping paths. It is not the
managed nine-pack index or a release. A combined native pass is pending;
previous separate green receipts do not prove this exact tree. Player
Epic Fight patched armor, WoM custom weapons, combined active shader
equipment rendering and human acceptance remain separate.

## Combined equipment shader matrix

The previously verified combined four-pack candidate at 1c97c7b0 is
the base. A separate test-only Gradle property equipmentShaderSmoke
requires an exact pinned Iris profile and full isolated runtime. Its
own disposable game directory and explicit equipment-shader-only
receipt prevent the narrower run from being accepted as ordinary
full client regression. Existing full shader and baseline plans
remain unchanged.

The dedicated matrix checks Iris-off, Complementary Unbound and
Photon (the existing locked SH Skylight-off software-renderer test
profile). Each uses the real combined equipment plan with all
standalone native resources, native armor and weapon glow, actual
Epic Fight moving trail vertices, pixel reversion, Low-quality
suppression and exact opt-out restoration still required. Every
equipment screenshot requires the actual pinned renderer state;
shader shadow callbacks do not count as visible stand or trail
evidence. The independent verifier checks the same strict combined
equipment assertions and current screenshot hashes, plus exact
renderer checkpoints. The original full regression verifier is
not replaced. The matrix is a candidate until its jobs pass; WoM
special weapons and the separate Epic Fight skinned armor bridge
are not included in this test source.

## Epic Fight skinned armor candidate

The combined four-pack source 1c97c7b0 passed native and static
verification in run 46700454539. This isolated branch adds the
optional native Epic Fight WearableItemLayer bridge. It uses the
existing skinned mesh, live armature and pose matrices in the same
render call as the ordinary material layer. Only the twelve exact
vanilla equipment IDs and their known vanilla-model baked meshes
qualify. The bridge excludes a custom animmodels resource, a
substituted armor model, unknown preexisting mesh cache entries,
invisible entities and non-visible passes. A weak bounded cache
records mesh identities as observed during native baking, and no
mesh is mutated or owned by this addon.

The common armor overlay budget and exact base/mask resource owner
checks still apply. Low disables glow. A distance check prevents the
offscreen armor visibility bake from being mistaken for a visible
native draw. The original native mesh draw, trims, glint, part
visibility and attack animations are not replaced.

Native acceptance equips actual full netherite armor on the local
Epic Fight player, verifies all four animated base/glow calls with
both mask addresses, records a changed joint-pose signature during
the real SWORD_AUTO1 moving trail capture, tests Low and resource
opt-out while the animated base layers remain present, restores the
original four armor stacks, hand stack and day time, and retains all
existing combined equipment and restoration checks. The new source
is not yet verified. Slim and wide skin-specific appearance,
first-person armor, other player renderers and active shader
combinations require further dedicated visual checks. No release or
managed profile is changed.

## Animated player equipment shader integration

The animated armor source f351f6e passed static and native
verification in run 46706601919. This two-parent integration combines
that exact native adapter and its acceptance fixture with the dedicated
gear shader matrix (d5d2e9ce). No art, native pose math or shader binary
is changed. The dedicated scope is retained and requires the three extra
animated armor frames and real Epic Fight idle/attack base and mask
submissions, changed joint pose, Low suppression, opt-out and original
armor restoration. All prior four-pack resource, model, shader, pixel
and native attack checks remain in place. Both active shader profiles
and Iris-off are exercised on an isolated client. The original matrix
continues independently. This is an exact-source candidate, not a claim
that the combined shader run has passed or a release approval. WoM
weapon-specific effects remain outside this matrix.

### Dedicated shader receipt label correction

The original equipment matrix produced successful Minecraft receipts
for Iris-off and Complementary, but its external verifier expected the
ordinary screenshot helper's completion label for the native Epic Fight
attack capture. The actual attack loop uses the more specific moving
vertex submission completion label. The Iris-off artifact (run
46707594061, artifact 15519486914) recorded passed status, all 117
checks and 12 screenshots; the only missing generic label was
`epic_trail_crimson screenshot saved`. Require the actual named
native attack completion check instead, while retaining every screenshot
hash, frame, motion, resource, pixel and restoration assertion.
Report exact missing check names on failure. Rerun the exact corrected
source; do not relabel the old failed workflow as green.
