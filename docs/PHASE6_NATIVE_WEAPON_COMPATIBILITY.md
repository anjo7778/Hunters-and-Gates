# Phase 6 native NPC weapon compatibility evidence

## Pinned contracts

This review uses the actual runtime dependencies, not a substitute combat model:

| Dependency | SHA-256 |
| --- | --- |
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `SLHS-1.0.11.jar` | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |

The pinned `HunterEquipmentManager` assigns ordinary Fighter profiles the
`MELEE` style and Tanker profiles the `HEAVY` style, with an empty offhand.
Its native draw uses the profile's item ID after the existing natural-assignment
and render-safety checks. The addon custody hook supplies the paid original
stack at that existing draw operation, retaining wear and components.

The pinned `HunterCombatAIManager` makes its normal utility decision, selects a
native skill, and uses the attacker's current `ATTACK_DAMAGE` attribute in
`dealDamage`. Its original damage source attributes the hit to that hunter.
Native skill fatigue, global pacing and skill counters remain the native
manager's responsibility. Its `dealDamage` does not call the held item's
`hurtEnemy` or `postHurtEnemy`; it does not spend held-item durability per hit.
This applies to existing native NPC weapons as well. Compatibility evidence
must therefore distinguish actual native damage from preservation of wear that
the item already had.

The native ranged skill also resolves damage through the manager. It does not
demonstrate firing the registered bow/crossbow or consuming finite ammunition.
No custom projectile engine or extra ammunition is introduced by this review.

## Reviewed ordinary native loadouts

The first candidate was the exact registered `BattleAxeContent` family, for
ordinary single-hand Fighter and Tanker loadouts. These items are actual
`AxeItem` subclasses with native attack attributes and the shipped
`epicfight:axe` capability preset. The candidate does not imply a change to
canonical unarmed/manifested loadouts, other classes, or native attack timing.

The other expanded families have separate basic damage/custody acceptance
fixtures. Their twelve controlled cases passed in the completed v5 report.
An ordinary native damage hit can justify that bounded behavior
without claiming the additional NPC behavior below:

| Family | Additional behavior that an ordinary native damage hit does not prove |
| --- | --- |
| Polearm | NPC reach and spear-specific movement |
| Katana | Uchigatana draw and combat behavior |
| Blunt | Intended knockback behavior in the actual selected native attack |
| Ranged | Actual bow/crossbow discharge and finite ammunition accounting |

Server damage and custody evidence also does not certify rendered animations.
The existing client presentation acceptance requirement remains separate.

## Controlled compatibility fixtures

`NativeSocietyExpandedWeaponGameTests` contains four separate positive batches,
covering D and X battleaxes in both native roles. Before changing autonomous
admission, each fixture purchased one pre-worn marked item through the
production funded auction, then selected that paid lot as a controlled native
loadout. The current fixture requires production ownership to select the paid
original automatically. No manual diagnostic selection remains in the shared
fixture used by all sixteen admitted melee cases.

The current fixture uses an ordinary S-rank awakening and the donor's actual
`awardXp`/`xpForNextLevel` APIs to train the character before the purchase. The
donor then assigns its own five-or-six-skill class loadout. This avoids confusing
a newly awakened level-one Tanker's sparse, low-accuracy attack opportunities
with item incompatibility. Native random seeds, hit accuracy, utility selection
and cooldowns remain unchanged, and the observation deadline is unchanged. A
test-only return observer records the native hit/miss result without replacing
it. Rank, trained level, XP and native potential must remain unchanged by the
subsequent purchase and attack.

The test does not call a damage method or manually invoke the combat manager.
Ordinary server entity ticks must produce a real positive health-damage event.
A passive observer verifies that the event occurred inside the pinned native
`HunterCombatAIManager.dealDamage` call and that the exact held axe's native
attack modifier is installed. A vanilla melee goal or addon power cannot stand
in for that required native-skill evidence. The test also requires the native
selected skill, pacing, attacker attribution and unchanged rank/level/potential.

The same paid item is then sheathed through the native manager. Its commerce
owner is serialized, deserialized and installed as the active runtime owner
before another native draw. Wear, identifying components and ownership must
survive. A separate real vanilla durability operation breaks the physical
original, after which native sheath/draw must consume its custody and cannot
recreate the item. The native gold transaction must remain conserved.

The initial combined diagnostic `phase6-combined-focused-v3.xml` supplies
positive actual native-hit and complete custody-lifecycle evidence for both
Fighter axes: D used Cross Strike and X used Ground Slam. Both began with wear
137 and passed exact restored redraw, actual break, no-regrowth and conserved
payment assertions. The initial level-one Tanker cases did not meet the
positive-hit deadline; a successful native skill counter also includes misses
and defensive skills, so it cannot be used as evidence of damage.

The trained-character revision passed all four axe cases in the completed direct
native run `phase6-native-melee-cap-v4.xml` and `.log`, with process exit zero and
the corresponding compiled-source SHA manifest retained. That run also passed
both native player-level default/persistence cases, for six total successes.
The recorded v4 report retains the original `GodBattleaxe` method names. The
current source corrects those newly introduced names to `XGradeBattleaxe`:
`primordium_worldsplitter` is X-grade equipment, not craftable God/Omega gear.

The completed `phase6-native-melee-sanctuary-v5.xml` records passing results for
all four automatic axe cases and the unsupported-loadout ownership test, plus
all twelve polearm/katana/blunt candidate cases. That report has nineteen passes
and five unrelated tournament fixture failures; it is not an overall passing
release report. The five tournament setup failures were corrected and all six
tournament mechanical cases subsequently passed in their separate v6 run.

The resulting `NativeMeleeLoadouts` policy contains exactly thirty-six reviewed
melee IDs for noncanonical, assigned Fighter/MELEE and Tanker/HEAVY loadouts with
an empty offhand. It has no rank, level or training requirement and grants none
of those properties. Unsupported classes, unassigned or incompatible styles,
offhand loadouts and canonical characters retain the paid original in storage.
The negative matrix now buys an X-grade original from each of the four families
in eight unsupported states, for thirty-two actual stored-ownership cases.

The final sixteen automatic-selection cases and expanded negative matrix all
passed in the completed v7 admission run, together with six normal tournament
admission cases: exactly twenty-three required native cases, no missing,
duplicate, skipped or extra cases, process exit zero. The NPC observations
explicitly record `automaticSelection=true`. All thirty-two unsupported-state
subcases retained the funded original in storage.

The [verified receipt](evidence/phase6-native-melee-admission-v7.json) records
twenty-five relevant source hashes, eighty verified compiled-file hashes and
the hash of the complete launch-time compiled manifest. The
[native report](evidence/phase6-native-melee-admission-v7.xml), original
success-observation log lines and compressed complete compiled manifest are
retained beside it. The contextual Git HEAD is not presented as the tested
commit because this local run used an uncommitted working tree.

Ranged mechanisms and rendered animations retain their separate acceptance
boundaries. These native subsystem results are not full Phase 6 release
acceptance.
