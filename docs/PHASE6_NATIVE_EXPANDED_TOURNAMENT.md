# Expanded ordinary melee tournament review

The Phase 6 tournament review covers the nine D-through-X registered items in
each of `BattleAxeContent`, `PolearmContent`, `KatanaContent` and
`BluntWeaponContent`. Equipment grade remains a minimum competition division;
holding an item does not grant the actor that Hunter rank, level or progression.

## Native mechanics under review

| Family | Actual native implementation | Additional native modifier |
| --- | --- | --- |
| Battleaxe | `AxeItem`, ordinary attack damage/speed, two durability per native player hit | None |
| Polearm | `SwordItem`, ordinary attack damage/speed, one durability per native player hit | Main-hand entity interaction range +1 |
| Katana | `SwordItem`, ordinary attack damage/speed, one durability per native player hit | None |
| Mace/warhammer | `SwordItem`, ordinary attack damage/speed, one durability per native player hit | Main-hand attack knockback 0.3–0.9 |

The blunt family is not vanilla `MaceItem` and does not introduce its falling
smash. Native player durability costs above differ from the pinned Society NPC
skill manager, which reads the held attack attribute but does not call an item's
hit/wear callbacks. Neither compatibility review changes those native paths.

The existing tournament limiter already caps actual damage, attack speed and
player reach. Its item validator separately checks each native component
modifier, enchantment maximum, fixed equipment grade, reinforcement validity,
and saved socket/evolution state. Any reviewed exact item must still pass those
existing checks. New catalog profiles are not automatically reviewed.

## Mechanical candidate, then actual admission

`TournamentExpandedWeaponGameTests` first left production tournament admission
unchanged. Four independent native fixtures cover every registered item in the
four families. A real `ServerPlayer` uses the public game-protocol connection
registration, so the normal server loop drives equipment and attack cooldown
ticks. The test never calls the player tick or applies item attributes itself.
It observes the original main-hand damage/speed and reach/knockback modifiers,
then issues the ordinary `Player.attack` action against a real nearby hostile.
Actual health damage, native call provenance, attacker attribution and the
original item's native wear cost must agree.

The first stage explicitly required the new family to remain denied. An
empty-hand diagnostic lease then checked the existing division limiter with the
same real equipment modifiers and original worn item. That controlled setup was
mechanical compatibility evidence, not successful tournament admission.

All six mechanical cases passed in the completed direct native
`phase6-native-tournament-v6.xml` and matching log, with process exit zero and
the compiled-source manifest retained. The initial v5 setup had attempted to set
one absorption point while the native maximum remained zero; the fixture was
corrected to establish a real maximum before spending it down. The no-refill
assertion stayed at exactly one point and the production limiter was unchanged.

After that completed proof, the production allowlist now includes only the
thirty-six exact reviewed IDs. The current fixture begins normally with the
original weapon already equipped, rejects the immediately lower division,
requires a real capped native hit, and repeats the lease without refilling
resources. No candidate switch or empty-hand admission bypass remains in the
fixture. `EquipmentContentGameTests` also sends all thirty-six items through
the existing per-grade and enhancement restrictions, alongside the original
twenty-six reviewed items.

A fifth fixture uses the actual native anvil UI operation to buy reinforcement
levels one through three for a D-grade item from each family. It checks the
exact finite crystal and experience costs, retained wear/components, installed
native reinforcement modifier, and the same actual equipment/limiter path.
Suppression entry, maintenance and exit must retain spent health, absorption,
mana, experience and item wear. Permanent native level and stats must remain
unchanged, and original maxima must return without resource restoration.

The sixth fixture checks every registered melee item against excessive and
nonfinite attributes, malformed reinforcement, valid but unreviewed evolution,
unknown sockets and enchantments above the native maximum. It also buys a real
precision socket through the anvil for each family and verifies that the
legitimately paid socket remains excluded from tournament admission.

## Scope retained outside ordinary admission

Active artifacts, exceptional or unique relics, evolved gear and socketed gear
retain their separate restrictions. Expanded ranged weapons remain denied:
their custom projectile and finite-ammunition behavior requires its own actual
mechanical acceptance. A passing server test does not certify rendered Epic
Fight animations, an entire tournament bracket, or the Phase 6 release gate.

## Completed normal-admission result

The final v7 run passed all six normal-admission cases in the completed
twenty-three-case NPC/tournament report, with process exit zero and no missing,
duplicate, skipped or extra cases. It observed forty actual native player
attacks: all thirty-six ordinary items and four legitimately reinforced D-grade
items. Every attack dealt positive health damage within its equipment grade's
division ceiling and consumed the expected native wear. All observations record
`admitted=true`; the tested source contains no candidate switch or empty-hand
entry bypass. Actual native rank, class, System-player state, level and stats
remain unchanged by the suppression lifecycle.

The [verified receipt](evidence/phase6-native-melee-admission-v7.json) records
each item's grade, real health damage, wear and observed player ticks, plus
relevant source and compiled hashes. The
[native XML](evidence/phase6-native-melee-admission-v7.xml), exact success-log
observations and complete compressed launch-time compiled manifest are retained
beside it. The original full log is identified by its hash. Contextual Git HEAD
alone is not an exact-source claim for this uncommitted local build.

All twenty-three final NPC/tournament cases are now mandatory in the existing
preflight verifier, bringing its required matrix to fifty methods. The exact
anchored filter is 2,666 UTF-8 bytes, below the unchanged 4,096-byte test-mod
limit. Report verification still rejects missing, extra, duplicate, failed or
skipped methods. The separate release gates listed above remain independent.
