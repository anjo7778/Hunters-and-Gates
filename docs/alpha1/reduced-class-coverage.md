# Alpha 1 reduced-runtime ordinary class coverage

Reviewed 2026-12-10. This is an executable component inventory, not a native run
receipt or natural-survival acceptance. The ordinary-class portion of the
versioned inventory retains **68 cases**: all previous 57 entries in their original order, ten unchanged
ordinary-class/control methods from the existing GameTests, and one bounded
Alpha-only player Ranger method. Existing legacy inventories and assertions are
unchanged. Two [native Waystone cold-load cases](waystone-cold-load-review.md)
and four [Alpha service and transport-policy components](transport-policy-native-coverage.md)
bring the complete declared inventory to **74**, retaining all of these 68 entries.

## Why these additions are required

The original Alpha inventory checked all six class kits, native learned skills,
archive migration, runestones, paid Fighter/Healer casts and managed NPC Ranger
motion. The complete historical class suite is broader, but its earlier results
cannot establish enabled ordinary-class behavior under this different reduced
runtime. The selected additional methods use ordinary native classes without
qualifying a deferred advanced job. They retain their original cost assertions,
timeouts, templates, gameplay outcomes and cleanup.

| Role or contract | Required evidence in the 68-case inventory | Scope |
| --- | --- | --- |
| All six ordinary roles | Existing `HunterClassesGameTests.nativeClassKitsDoNotAssignAnIndependentPowerFamily`, class changes, archive, rune and command cases | Actual native role/learned-kit ownership, slot reconciliation and preservation; does not claim every technique has a useful-action test |
| Fighter | Existing `NativeCastCommitGameTests` cases, including `aReceiptFollowsRealPaymentAndCooldownWithoutARecentCastCache` and `zeroManaAndUnlearnedRefusalsCannotPublish` | Original `super_strength_1` native invocation, exact payment/cooldown and meaningful refusal/commit provenance |
| Mage | Added `FireFieldGameTests.nativeMageResourcesGateItsOwnSpellWhileRetiredWarmthAndPrimordialStayDenied` and `actualMageAreaDamageNeedsNoRetiredKindleOrChainedColumnGrant` | Original paid `fire_1` projectile damage, zero-mana refusal and paid `fire_2` area damage |
| Tank | Added `FireFieldGameTests.nativeTankProtectionIsFiniteAndRetiredFirebreakCannotLeaveAnInvisibleWard` | Original paid `reinforcement_2`, real protected-versus-exposed hurt and finite effect cleanup |
| Tank native defense | Added `NativeDefenseGameTests.nativeTankSwordGuardResolvesBlockedDamageSpendsStaminaWithoutRetiredEnergy` and `nativeTankParryUsesNativeWindowAndStaminaWithoutRetiredEnergy` | Original Epic Fight guard/parry result and stamina debit; these assert the native defense result, not a complete networked health transaction |
| Assassin | Added `OwnedStatusReentrancyGameTests.applicableForeignCarrierCannotKeepOwnedHiddenContributionAfterCancel` | Original paid `poison_1` projectile, actual native poison application/merge, precise source cleanup and retained foreign contribution |
| Ranger player | Added `Alpha1OrdinaryClassGameTests.nativePlayerRangerSlipstreamPaysOnceMovesAndRejectsUnaffordableOrCoolingCasts` | Original learned/equipped `wind_2`, unaffordable refusal, one paid dash, immediate cooldown refusal and actual native player displacement |
| Ranger NPC | Existing two `NativeSocietySquadGameTests` Slipstream cases | Managed native Ranger motion from fresh intent, exact paid fatigue and stale/foreign-intent refusal; does not substitute for the player case |
| Healer | Existing `HunterClassesGameTests.healerSkillPaysNativeManaOnceAndKeepsItsCooldown`, plus added `CreatureSummonGameTests.nativeHealerRestoresTheWoundedPartyWithoutRevivingRetiredDeer` | Original `healing_1` self heal and `healing_2` wounded-party support, both with actual native costs/cooldowns |
| Native slots and controls | Added `NativeHunterGameTests.nativeSlotsRoundTripOnlyLearnedSkillsAndClearOnForget`, `automaticEquipPreservesOccupiedSlotsAndAvoidsDuplicates` and `nativeHotbarControlsCastBeforeSystemUnlock` | Original learned/unknown/out-of-range slot checks, occupied/full-slot behavior, and native skill/cycle handlers before System access |

The three slot/control tests use the existing test-only contract skill. They
verify the native slot/message contract and do not provide the paid gameplay
evidence attributed above to the real class skills. All these tests construct
controlled native Survival fixtures and set fixture resources or historical
archive inputs where their original definitions require them. They do not
establish naturally earned awakening, equipment, progression or combat balance.

## Bounded player Ranger component

The new Ranger test uses the existing Beginner formation fixture, assigns the
original native Ranger class, and reconciles its learned kit. It requires the
actual Alpha profile, Survival mode, level one, no System, no Vessel and no
independent family attachment. The real `Hunter Slipstream` skill is equipped
through the original native slot adapter and cast through
`HunterAbilityRegistry.cast`.

With zero mana it checks immediately and again after two server ticks that no
mana, cooldown, dash, buff or displacement appears. With declared fixture mana,
it requires the original native debit and cooldown, then immediately invokes
the original skill again and requires no additional debit, dash or buff. After
eight more server ticks, the actual player must have moved at least two blocks.
The test never moves the player after casting or manually advances the dash
owner. Native level, XP, gold, System and job remain unchanged. Cleanup runs on
pass, failure and timeout. Its 100-tick timeout does not import the historical
18,000-tick Wind archive journey or any advanced-job path.

## Exact inventory and evidence boundary

`Alpha1NativeRunner` normalizes short or fully qualified holder names to exact
canonical Java names so the original Fire and Creature holders can be selected
without copying their tests. Every holder, public static method, original
`GameTest` annotation, native registered name, template, timeout and batch must
still match. Every case is required and must complete once, without retries or
skips. With the two Waystone cold-load and four Alpha service/policy cases,
the runner and `alpha1-native-inventory.json` both require exactly 74.
`tools/verify_alpha1_native.py` already reads the versioned count and compares
the exact ordered holders/methods/names and complete original XML; it does not
need a second hard-coded count or a relaxed acceptance rule.

Compilation and structural checks do not establish a native pass. A fresh
normal seed-9 Alpha process must execute this complete expanded inventory from
the integrated exact source, and the original verifier must accept its original
summary/XML/runtime inputs. Previous 57-case evidence remains historical and
cannot qualify the expanded source. Even a passing 68-case receipt is explicitly
component-only. Earned Cartenon/System access, natural Gate rewards and purchases,
first Job Change, progressed-player process reopen and physical-input/rendered
acceptance retain their separate evidence requirements.
