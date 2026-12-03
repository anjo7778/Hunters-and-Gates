# Phase 6 expanded native NPC melee compatibility

This adds actual combat and original-item custody cases for polearms,
katanas and blunt weapons. It uses the pinned native combat and equipment
contracts documented in `PHASE6_NATIVE_WEAPON_COMPATIBILITY.md`. Production
admission now covers the exact 36 first-party battleaxe, polearm, katana and
blunt IDs for the proved ordinary Fighter/Tanker role policy. Ranged items and
other native styles retain their exclusions.

## Native role and item matrix

`NativeSocietyExpandedMeleeGameTests` uses the common unchanged native AI and
paid original-lot fixture in `NativeSocietyExpandedWeaponGameTests`.

| Family | Native role | D original | X original | Native style |
| --- | --- | --- | --- | --- |
| Polearm | Fighter | `argentite_spear` | `primordium_skyspike` | `MELEE` |
| Polearm | Tanker | `argentite_spear` | `primordium_skyspike` | `HEAVY` |
| Katana | Fighter | `argentite_katana` | `primordium_heavens_edge` | `MELEE` |
| Katana | Tanker | `argentite_katana` | `primordium_heavens_edge` | `HEAVY` |
| Blunt | Fighter | `argentite_mace` | `primordium_earthshaker` | `MELEE` |
| Blunt | Tanker | `argentite_mace` | `primordium_earthshaker` | `HEAVY` |

Each cell is an independently registered native GameTest, with the same
800-tick test limit and 700-tick observation deadline as the axe cases. The
ordinary S-rank native owner is trained through the donor's XP API before the
purchase. The D/X items cover the lowest and highest native damage for each
family's single registered implementation class. The blunt pair also covers
both the mace and warhammer forms. Existing item tests verify all nine
definitions, registered attributes, matching metal repair and actual loaded
Epic Fight capability presets in each family.

The fixture funds the actual purchase, retaining wear 137, custom name and
serial components. Production admission must automatically select that paid
original for the assigned supported role; a manual fixture selection cannot
satisfy the final acceptance cases. Ordinary native
entity ticks must then produce positive health damage from the exact pinned
`HunterCombatAIManager.dealDamage` call with the exact item's attack modifier
installed. A successful skill counter, particle or target assignment cannot
substitute for this event.

Native selected skill, pacing, physical owner identity, and unchanged rank,
level, XP and potential remain required. The original then passes through
native sheath, actual commerce serialization/deserialization installed as the
runtime owner, and native redraw. A separate vanilla durability operation
breaks it; another sheath/draw must not recreate it. Native gold is conserved.

## Precisely supported NPC behavior

The pinned donor's `dealDamage` reads the hunter's actual `ATTACK_DAMAGE`,
then applies its existing native skill potency, level, rank and role factors
and its original damage cap. This can use these families' original melee
damage modifiers without adding a combat owner.

The donor selects skill ranges and attack timing from its native class skill
library. That path does not consume the held weapon's interaction-range,
attack-speed or attack-knockback attributes, does not invoke player katana
combos, and does not call the held item's wear operation per skill hit. These
cases therefore make no NPC-specific reach, extra impact, Uchigatana moveset,
attack-speed or per-hit durability claim. They preserve the native class's
existing behavior and all original item data. Player item capabilities and
player combat remain separate contracts.

The narrow autonomous policy covers only assigned noncanonical Fighter
`MELEE` and Tanker `HEAVY` loadouts with an empty offhand. The actual paid
negative matrix preserves canonical, unassigned, offhand and other-style
loadouts, and the native Ranger, Mage, Healer and Assassin classes. Their
distinct behavior remains outside this matrix.

## Ranged exclusion

The ranked bow/crossbow bonus is implemented by the actual native
`ProjectileWeaponItem.customArrow` hook. Existing player tests create a real
arrow, debit one ammunition item and one durability, verify crossbow charged
components, and reject firing/loading without ammunition.

The pinned native Hunter Society `RANGED` skill instead resolves its selected
hit through `dealDamage` and a direct `mobAttack` damage source. It does not
create that arrow, invoke the ranked bow/crossbow hook, or debit finite
ammunition. A native direct damage event while holding one of these weapons
would not prove its ranged equipment behavior. Ranged NPC admission remains
excluded; this review introduces no substitute arrow engine or ammunition
grant.

The completed v5 run passed all twelve candidate melee cases before production
admission changed. The completed v7 admission run then passed all sixteen
automatic NPC cases (four axes and these twelve), the expanded paid unsupported
role/loadout matrix, and six independent tournament cases: 23/23 tests with a
successful native process exit. The source-bound XML and result hashes are in
`docs/evidence/phase6-native-melee-admission-v7.*`.

These results prove the precise native damage and custody contracts above.
They do not add unsupported NPC weapon-specific reach, knockback, combo,
per-hit wear, projectile or ammunition claims. Rendered animation evidence is
a separate acceptance surface.
