# Native offensive decision fixture correction

## Retained original failure

The Alpha 1 workflow for source
`04327a8aaf5b24a0e7ecc5f479a30adf6e754e7d`
([run 48640790250](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48640790250),
job `149493062329`) executed all 170 original legacy class cases. Its original
XML reports 169 passes and one failure:
`nativeDecisionCastsWithoutPlayerManaAndChargesFatigueOnce`.

The assertion expected the actual `fire_1` Cinder Lance construct. It observed
no construct, native fatigue `12`, native global readiness `11784`, last decision
`11668`, and native last skill `Magical Eye`. The live NPC and target were valid,
and the addon still admitted `fire_1`. These observations are retained as a
failure; a successful Gradle invocation, another source, or a rerun cannot replace
that result. The original legacy artifact is `16454315562`, 95,195 bytes, SHA-256
`da56ce8c5945be287abccda09c2899a90b8cbe0dee13b153dc4d58ed6bb27175`.

## Pinned native cause

The unchanged `SLHS-1.0.11.jar` is 2,664,252 bytes, SHA-256
`f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`.
Its `HunterSkillLibrary.ensureCombatProfile` derives a missing Mage specialization
from the profile's UUID, chooses among fire, storm, arcane, barrier and curse,
and builds the native loadout. `Magical Eye` is a `BUFF` in the arcane and curse
pools. The original fixture creates a random profile UUID and restricts only
the addon's class abilities; it does not restrict the native support choices.
Even declaring a fire specialization would leave a native escape choice.

The production integration deliberately preserves those native decisions.
`HunterCombatAIManagerMixin` offers an offensive slot, or an otherwise unused
native action window, to the addon. `NativeSocietyPowerBridge.replaceNativeOffense`
leaves `HEAL`, `GROUP_HEAL`, `DEFENSE`, `TAUNT`, `BUFF`, `STEALTH` and `ESCAPE` to
their original owner. The observed paid `Magical Eye` therefore contradicts the
fixture's assumption about its first action, not this production support policy.

## Narrow fixture condition

Only the existing offensive decision case now declares the current native
support skills to be on their original per-skill cooldown through its existing
40-tick deadline. The key is the pinned native owner's own
`hs_ai_cd_` prefix plus the skill name lowercased with `Locale.ROOT` and
`[^a-z0-9]+` replaced by `_`. `HunterCombatAIManager.chooseAction` reads that
deadline before scoring the skill. The existing Kinetic and Squad native
fixtures already use this same original cooldown owner for declared action
conditions. No cooldown is cleared, and no selected offensive skill's deadline
is changed by this setup.

The original `HunterCombatAIManager.tickEntity` still has to open its real action
window and cause the real Cinder Lance cast. The fixture still requires one
actual spell construct, no manufactured player mana, exactly one native skill
use, positive matching NPC/profile fatigue, unchanged XP, advanced native and
addon pacing, and rejection of a duplicate cast without payment or effects.
It additionally requires every declared native support deadline to survive
the offensive action unchanged.

Depending on its native loadout, the original manager may offer an offensive
slot or find no ready native skill and offer its unused action window. This
case tests the transformed manager's actual cast and payment contract. The
unchanged original Squad cases separately exercise offensive replacement,
native support/escape priority, and the unused-window path.

There is no production change, extra native case, new grant, changed assertion
of successful effects or payment, changed 170-case inventory, or extended case
deadline. Compilation and a fresh original native run are separate checks;
the retained failure does not become a pass when this fixture is corrected.
