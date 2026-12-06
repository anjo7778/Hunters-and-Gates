# Native melee acceptance

## Status and scope

**This document defines the acceptance contract; it is not execution evidence.**
Exact-source original GameTest XML, run records, and the associated PR report
establish execution outcomes. The contract does not declare an unexecuted build,
GameTest, hosted workflow, or complete native suite to have passed.

The contract separates two questions: whether ordinary ticking native AI can use
the paid item with complete evidence inside its existing observation window, and
whether the original native hit and miss branches both preserve that item's
ownership and accounting. There are **16 existing natural AI cases and 32 new
required controlled cases**, for 48 cases in this matrix. The separate existing
unsupported-role/loadout control is retained and is outside that count.

This is a test and evidence change. It does not change production combat rules,
native accuracy, damage, AI selection, clocks, fatigue, cooldowns, or item
ownership. The natural AI fixture retains its original profile identity scheme,
fresh native bodies and targets, authored loadout, and 700-tick observation
maximum. Only the separately named controlled cases arrange initial readiness,
authored initial geometry, a new target identity, and equipment synchronization
before dispatch to exercise both branches predictably.

The source owners are:

- [NativeSocietyExpandedWeaponGameTests](../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyExpandedWeaponGameTests.java): paid setup, natural AI observation, public native dispatch for controls, native damage provenance, and complete item lifecycle.
- [NativeSocietyExpandedMeleeGameTests](../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyExpandedMeleeGameTests.java): the existing polearm, katana and blunt natural AI cases.
- [NativeSocietyWeaponContractGameTests](../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyWeaponContractGameTests.java): the required controlled matrix and its declared inputs.
- [NativeWeaponRollObservation](../addon/src/gameTest/java/com/huntersandgates/test/NativeWeaponRollObservation.java) and its [RETURN mixin](../addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeWeaponRollObservationMixin.java): passive copies of the original native result.
- [NativeWeaponRollEvidence](../addon/src/testSupport/java/com/huntersandgates/test/NativeWeaponRollEvidence.java): immutable bounded facts and independent consistency checks.

## The original failure remains a failure

The original PR227 main native job, run `47589589219`, source
`08a3dd9d718311bf5e27db54e4804cabc68f4b11`, retained artifact `15962821437`.
Its XML reported 1,041 native cases and one failure in
`nativeTankerUsesPaidWornWarhammerWithoutRankGrant`. At the unchanged 700-tick
deadline, it recorded 11 native skills used, two original `rollHit` returns,
zero true returns, and last recorded accuracy `0.8875`. Its last skill was
`Taunt`.

Those observations prove that the old positive-hit requirement was not met.
They do not identify both skill names, both accuracies, the two seed input
tuples, or independent random trials. The last accuracy is not a trace of both
calls. The pinned owner permits legitimate misses and does not promise a hit
within that window. No probability is inferred by squaring a single miss rate.

The prior artifact and result stay unchanged. A later pass in another profile
does not relabel that original failure. This candidate adopts a prospective,
explicit contract with separate required branch coverage; it does not claim to
replay the missing historical inputs or repair native chance outcomes.

The first execution of this new matrix, local source
`4761ad7265e6ccba28a5fdb732fb6733a40623c4`, also remains a failed run: 12 of 48
cases completed and 36 failed. Eleven controls incorrectly assumed every native
selected loadout contained a non-major `STRIKE`. The other 25 failed cases
recorded true native rolls and target health loss but no accepted paid-modifier
damage event. Those failures are retained separately from this source correction;
they are not relabeled as passes or used to select successful native identities.

## Required matrix and common paid setup

Each row is exercised by both **Fighter** and **Tanker**:

| Item family | Lower-damage registered item | Higher-damage registered item |
| --- | --- | --- |
| Battleaxe | `argentite_battleaxe` | `primordium_worldsplitter` |
| Polearm | `argentite_spear` | `primordium_skyspike` |
| Katana | `argentite_katana` | `primordium_heavens_edge` |
| Blunt | `argentite_mace` | `primordium_earthshaker` |

The common fixture prepares an ordinary S awakening and trains through the
native XP API to the native maximum level before the purchase. The original
native class supplies its skills and single-hand `MELEE` or `HEAVY` style. This
is explicit test setup, not evidence that the item grants an awakening, level,
rank, or skill.

A real seller offers one registered item with 137 existing durability damage,
a custom name, and serial data. The native commerce API conducts the funded
auction and transfers the actual lot. The buyer starts with 1,000 gold, pays
20, and production role admission automatically selects the paid original.
The native equipment drawer must materialize exactly that worn stack. Neither
the test nor an item-ID default supplies a replacement weapon. Only the separately
controlled cases allow two ordinary entity ticks for the native equipment state
to synchronize before registering the target; they then verify the actual paid
weapon modifier before dispatch. Natural AI cases start immediately on their
original setup tick, with no new delay to their observation window. The controls
do not install the modifier manually, advance a clock, or add combat attempts
during this target-free preparation.

The actual body must remain the canonical SavedData profile's presence entity.
The hostile is a live Husk with fixed test health, no AI or gravity, and knockback
resistance. Natural AI cases retain the two-block starting distance; a control's
unregistered target may instead use its selected skill's nearest valid authored
range, as described below. Those are explicit fixture conditions;
they do not represent a natural encounter distribution. A nearby player keeps
the original presence fixture active. Each controlled case has its own batch
so the temporarily installed saved services are not shared by overlapping
instances of this fixture.

## Natural AI: complete observations within 700 ticks

The 16 existing cases continue to let the server tick the original native AI.
They do not call `tickEntity` to create additional attempts, rewrite native
readiness, assign a branch seed, select a successful target UUID, or retry a
miss. Their GameTest timeout remains 800 ticks and their combat observation
maximum remains 700 native ticks.

The fixture completes observation at the first accepted native damage event
with the exact paid weapon modifier, or at the existing elapsed-700 expiry poll
when no such event has occurred.
It assesses the current snapshot, including any return already observed on
that expiry tick. The assessor's interval is `[startedTick, observedTick + 1)`.
No later tick is admitted; a poll after elapsed 700 fails instead of extending
the window. Classifying the current expiry snapshot schedules no extra combat
tick or attack.

A qualifying snapshot requires all of the following:

- At least one original native damaging-skill roll for the exact actor and
  target, using a skill from that profile's captured authored loadout.
- Every retained return has its original tick, actor UUID, target UUID, skill
  name, accuracy, boolean return and distance. Ticks remain ordered and inside
  the observation interval; identities, counts and numeric values are valid.
- The independent JavaRandom calculation agrees with every original native
  return. It observes copies of facts and cannot provide a return to the native
  method, change its inputs, or deal damage.
- No observer fault, missing row, overflow, omission, or contradictory counter
  may be accepted. `NO_ATTEMPTS` and `INVALID` are failures, including a window
  containing only taunts, buffs or defensive skills with no damaging roll.
- A natural `HIT_OBSERVED` result requires at least one accepted positive damage
  event from the actual native `dealDamage` path, the paid weapon's exact native
  attack modifier, target health loss, attribution to the exact hunter, and
  native action pacing inside the original window. This is an aggregate contract:
  an earlier true return without an accepted equipment-synchronized damage event
  stays in the complete history. It cannot itself complete the case, and no
  one-to-one match is claimed for every earlier true return. Positive damage
  observations are retained separately from the accepted-event count.
- An all-miss result requires zero accepted damage events, zero accumulated
  damage and unchanged target health. It is labeled `MISSES_ONLY`, never a hit,
  and the natural case must have reached elapsed 700.

Both valid outcomes still perform every item, custody and payment assertion
below. Natural `MISSES_ONLY` therefore means that this bounded AI observation
made genuine native attempts and preserved the paid item; it does not prove
positive damage or an acceptable long-run hit frequency. Required controlled
cases supply separate positive and negative branch coverage for the same
item/role combination.

## Controlled native hit and miss branches

`NativeSocietyWeaponContractGameTests` generates all 32 required cases with
names beginning `huntersgates:native_weapon_contract_`. Each uses an independent
profile namespace for `controlled_hit` or `controlled_miss`, a new native body,
and a new target. No identity from the natural AI cases is changed.

Preparation rejects an actor that has already used a combat skill, accrued
fatigue, or lost its original body identity. It rejects an already registered
target. The owner initializes its combat profile, and the fixture selects an
authored non-major damaging skill from the **actual selected loadout**. The pinned
owner filters its class pool by rank, shuffles that pool using the profile
identity and normalized class, and takes five or six skills at level 100. A class
table containing Cross Strike or Shield Bash does not guarantee either appears
in a particular profile's selected subset. `skillsFor` and `ensureCombatProfile`
recompute that same selection; paid equipment is not an input to its seed, rank
eligibility, or level-based count. The fixture does not insert a missing skill,
rewrite the encoded loadout, or treat purchase as a loadout change.

Controlled selection admits only non-major `STRIKE`, `DASH_STRIKE`,
`HEAVY_STRIKE`, and `RANGED` entries whose original execution delegates once
to `resolveHit` for the selected target. It prefers an entry whose authored
range already includes the initial distance, then uses the declared kind order
above and skill name as deterministic tie-breakers. No control uses AOE or
major-skill fallback. An unexpected subset without a qualifying entry still
fails instead of injecting a skill or bypassing the public owner.

The target keeps its two-block position when the selected entry permits it.
Otherwise the still-unregistered target is placed along its existing fixture
direction at the nearest valid authored range. Tank Leap requires three blocks;
the native ranged Sword Beam requires five. The immutable Plan records initial
distance and both participants' initial coordinates before dispatch. These are
declared control inputs, not a claim of traveled distance or simulated movement.
Sword Beam controls prove contribution of the paid weapon's native modifier to
the original ranged skill; they do not claim a melee swing. Natural AI geometry
remains unchanged.

Only this unused control receives the initial readiness arrangement already
used by the native squad tests: the selected skill's deadline is zero, other
authored skills have deadline `Long.MAX_VALUE`, global readiness is zero, and
the last-decision tag is the current tick minus 20. This is constrained branch
coverage, not evidence of unconstrained native skill choice. No spent action
or fatigue is reset and no game clock is written.

The pinned owner's original seed formula is:

```java
long seed = (gameTime * 31L)
        ^ actorUuid.getLeastSignificantBits()
        ^ targetUuid.getMostSignificantBits()
        ^ (long) skillName.hashCode();
boolean hit = new java.util.Random(seed).nextDouble() <= nativeAccuracy;
```

The two declared branch inputs are:

| Branch | Fixed JavaRandom seed | First `nextDouble()` |
| --- | ---: | ---: |
| HIT | `107038380838084L` | `0.0` |
| MISS | `142379987759401L` | `0.9999999999986651` |

They are derived algebraically from JavaRandom's 48-bit recurrence. With
multiplier `A = 0x5deece66d`, increment `C = 11`, and modulus `2^48`, choose the
first generated internal state `S1` as zero or `2^48 - 1`. Then
`seed = (((S1 - C) * inverse(A)) mod 2^48) XOR A`. These values lie outside the
pinned native accuracy range `[0.28, 0.96]`; the native owner still computes and
uses its original accuracy.

Before the target is inserted, its UUID's most-significant half is derived by
inverting the original seed XOR using the actual current tick, the unchanged
actor UUID and authored skill hash. Its least-significant half comes from the
control's namespaced profile identity and branch. Every server level is checked
for a live UUID collision. This constructs a new test input; it does not
reassign a live target, search observed rolls, or select inputs from the old
failure.

After the passive observers are registered and the target is inserted, the
fixture calls the original **public `HunterCombatAIManager.tickEntity` once**
on the declared tick. It does not invoke private `execute`, `resolveHit`, or
`rollHit` directly, override their returns, or issue test damage. Exactly one
matching native roll must occur on that same tick with the expected result.

The original public caller must also commit exactly one skill use, unchanged
major-skill count, the selected last-skill name, exact fatigue cost, and exact
per-skill/global deadlines. Expectations come from read-only reflection of the
pinned owner's pure `finalFatigueCost`, `finalCooldown` and `globalSkillDelay`
methods. Reflection failure fails the test; there is no substitute formula or
accounting write. A successful roll must produce real attributed native damage;
a false roll must leave the target undamaged while still paying the original
action costs. These cases establish branch compatibility under declared inputs,
not natural hit frequency or complete autonomous AI qualification.

## Pinned native damaging-kind boundary

The reviewed owner is `SLHS-1.0.11.jar`, SHA-256
`f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`, as pinned
by the repository lock. Its `HunterCombatAIManager.execute` and
`HunterSkillLibrary` bytecode support the following scope:

| Admitted kind | Original native execution |
| --- | --- |
| `STRIKE`, `HEAVY_STRIKE`, `ULTIMATE` | `resolveHit`, followed by `dealDamage` only for a true original roll |
| `DASH_STRIKE` | Native dash followed by `resolveHit` |
| `RANGED` | `resolveHit` with the original 0.92 damage multiplier |
| `AOE` | Original per-target rolls and damage only for successful targets; this fixture observes its exact target |

Ordinary Fighter's damaging authored skills use these six kinds. Its Provoking
Quake is a taunt. Ordinary Tanker's damaging skills are Shield Bash (`STRIKE`)
and Tank Leap (`DASH_STRIKE`); its remaining entries are taunt, defense and buff.
Every observed skill must also match the actual captured role loadout, so the
kind allowlist alone cannot admit another role's skill.

This is not a universal taxonomy of every native damaging skill. Native
`CONTROL` also performs a roll and can call `dealDamage` at multiplier 0.55
while applying debuffs. Neither ordinary Fighter nor Tanker has that kind in
the pinned class table. Expanding this fixture to other roles requires a new
owner review rather than assuming this role-specific allowlist is complete.

## Full item and escrow lifecycle remains required

All 48 matrix cases, including natural all-miss and controlled miss cases,
continue through the same lifecycle assertions after their observation:

1. The hand still contains the exact paid original with its 137 existing wear,
   name and serial components; rank, level, XP and power ceiling are unchanged.
2. Native `clearHands` removes the physical hand view and captures that same
   selected original into its owned commerce lot.
3. Commerce state is serialized and deserialized. The restored state must keep
   the same lot owner, equipped selection, stack and components. It is installed
   as the actual service owner before the next native draw.
4. Native redraw must use the restored worn stack. This is a saved-data
   round-trip in the running test, not a process restart or player rejoin.
5. A separate vanilla durability operation consumes the physical item. The
   following native sheath and redraw must leave the original lot consumed,
   unequipped and empty, with no recreated item from a remembered item ID.
6. The seller claims the original restored payable proceeds through the
   commerce API. Seller gold plus the buyer's remaining gold must equal the
   original funded principal.

The pinned native skills do not consume weapon durability per hit. The test
proves retention of existing wear and a separate real vanilla break; it does
not invent a native per-hit durability charge. It does not claim player combo
behavior, expanded NPC reach, impact mechanics, or every authored skill merely
because these item/role cases pass.

## Original receipts and outcome authority

Each GameTest invocation prepares `native-weapon-contract-run.json` with a new
UUID nonce, source identity, runtime profile, filter, generation timestamp,
available CI run/attempt/job identities, and hashes of selected source inputs.
Receipt preparation clears its prior test-owned receipt directory and run
manifest; native world state and clocks are preserved. A hosted or exact-source
local claim requires the actual 40-character commit identity. A manifest using
the permitted development label `local` is not an exact-commit receipt.

Each case writes its own original JSON under `native-weapon-contracts/`. It
includes the source, nonce, profile, exact case and item/role/scenario, bounded
native roll rows, separately retained positive damage observations, assessment,
faults/omissions, accepted damage facts, controlled input when
applicable, and lifecycle facts. The run manifest is bounded to 16 KiB, each
case receipt to 128 KiB, and native history to 128 rows with 64-byte skill names.
The first 12 rows may also appear in bounded console/XML diagnostics; truncating
that presentation is distinct from omitting required retained history. Any
actual history omission prevents qualification.

Receipts are emitted by the running test before `helper.succeed()`. An evidence
write failure fails the test. Initialization cannot overwrite an earlier case
receipt. A later test failure may replace this invocation's completed-assertion
receipt with failure evidence. Receipt status `native_assertions_completed`
therefore describes those assertions; it is not independent proof that the
server exited successfully or that the whole job passed.

The [collector](../tools/collect_addon_results.py) retains bounded original bytes
and records SHA-256, size, source/nonce/profile consistency and missing or invalid
inputs. The normal result path and modern native workflow retain the originals
on failure as well. The collector cannot manufacture a missing case, reinterpret
a miss as a hit, supply a missing observation, or convert incomplete execution
into acceptance. The Society-absent profile excludes these optional-owner test
holders; absence of their matrix receipts in that profile is not branch proof.

**Original GameTest XML remains the test-outcome authority.** A qualification
report must pair the exact-source XML, fresh run manifest, original case receipts,
process outcome and relevant logs. Unit tests of the evidence assessor establish
its parsing and consistency rules only. Validation results for this candidate
must be recorded after execution, with failures and incomplete runs retained.
