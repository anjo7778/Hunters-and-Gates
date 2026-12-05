# IE-03: prospective native discipline talents

## Implemented slice and current qualification

This slice adds private discipline learning efficiencies to an already adopted
original Hunter Society growth record. The original Hunter UUID, canonical XP,
quadratic continuation curve, old rank history, fixed native aptitude scalar,
inventory, gold, fatigue, and native activity counters remain their existing
owners. Installation does not adopt talents or grant progress.

The independent owner/admin control is:

```text
/hunterevolution npc_talents enable
/hunterevolution npc_talents disable
```

The option defaults off, including for older saves and every older Java policy
constructor. An actor also needs its previously adopted continued-growth owner,
enabled NPC growth, the original world's dynamic progression permission, and
current native active/nonretired eligibility. Enabling talents does not enable
NPC growth, adopt an NPC System, migrate a legacy actor, or reconstruct old work.

Before integration, the combined frozen System baseline and talent production
sources passed isolated compilation and 75 focused unit cases. The integrated
source then passed **77 unit cases and all 13 actual native cases**, comprising
the four talent scenarios below, three paid-mentorship regressions, three medical
regressions and three NPC System regressions. Client acceptance sources also
compiled. The native result XML has SHA-256
`1780635a63febab905dcb90ddb36f8e559d98160673c56894eb2e77c167cb61b`.
This is a local combined-source result; fresh committed-source hosted
qualification remains separate. The fixture limitations below still apply.
The later owner-inspection addition has its own bounded presentation and wire
controls plus a native paid-lesson/permission scenario. Both later inspection
and wire cases passed in the combined 68-case native run with 592 JVM cases.
Its six production sources and both affected native holders passed isolated
compilation, and all eight selected presentation/unit cases passed with no
failures or skips. [The combined evidence](RUNTIME_VERIFICATION_9D4F5A3.md)
qualifies actual native inspection and packet handling; rendered client
screenshots remain a separate acceptance gate.

## Original ownership and stable initialization

`NativeEvolutionState` now optionally contains `NativeDisciplineTalents` under
the same `NativeGrowthState.hunterId`. The enclosing native profile remains the
only XP owner. Initial discipline values are derived from that exact native UUID
using explicitly versioned salts. Rank, morality, faction, family rarity, native
potential, physical presence ID, elapsed time, and the player's level are not
inputs to that derivation. The prior native aptitude still supplies its already
frozen compatibility scalar; it is retained separately and is never renamed or
reinterpreted as the new talent profile.

The supported set is deliberately small:

| Discipline | Actual supported learning source |
| --- | --- |
| Physical | A completed compatible frontline or protection academy lesson |
| Weapon technique | A completed compatible marksman or scout academy lesson |
| Arcane | A completed compatible arcane academy lesson |
| Healing | A completed compatible medic academy lesson, or authenticated useful medical work |

Compatibility, teacher capacity, original level gap, residence, credentials,
tuition, fatigue, injury, and availability remain the original academy's rules.
`GENERAL` biography specialties have no authored discipline mapping in this
version. Reading a biography, loading an entity, viewing a leaderboard, scanning
old counters, or publishing a civic achievement creates no talent profile.

The first newly admitted discipline award can initialize the profile while the
option is enabled. Existing talents are restored from their saved native owner.
The original profile replacement hook preserves the same record across a new
incarnation of the same UUID. Body replacement never rolls another profile.
No talent values are added to public rankings, names, public reports, or another
player's dossier. The separately authorized owner inspection described below
shows the frozen legacy scalar and four stored effective rates.

## Read-only owner inspection

The existing private evolution card now optionally carries four typed rates:
physical, weapon/technique, arcane, and healing. Each value is calculated by the
original `NativeDisciplineTalents.efficiency` method with the exact frozen base
scalar, so the displayed multiplier already includes that base. The supported
wire range is 1..10,000 permille, formatted as `×0.001` through `×10.000`.
These are learning multipliers, not rarity tiers, public rank, intrinsic power,
or a count of earlier work.

`NativeEvolutionPresentation.ownerView` still requires the exact current native
profile object in the original SavedData owner, a matching original growth UUID,
and `CountryServer.canEdit` for the viewing player. A visitor, revoked owner,
detached same-UUID profile, absent growth owner, or raw quarantined/foreign growth
record receives no private evolution card. A valid continuation with no adopted
talent record retains its old base-only card. Inspection never enrolls talents,
recomputes their initial values, consumes a source checkpoint, awards XP, or
writes the saved profile.

The four rates have a separate active flag. It is true only when the independent
talent option and the existing native continued-growth eligibility are both
active. Paused rates remain visible to the authorized owner with the explicit
wording **“stored rates, currently not applied.”** Active wording remains scoped
to eligible lessons and medical work; viewing a rate grants no source admission,
funding, fatigue exemption, or benefit to other kinds of XP.

The card uses the existing paginated detail area, with the four rates below the
frozen base. Ordinary `Row.lines` remains limited to five. The optional typed
`DisciplineInspection` field requires Society protocol **16** on both sides; the
seven-argument `EvolutionInspection` constructor remains available and supplies
an absent discipline field. No raw talent NBT, source receipt, improvement count,
or new public registration field crosses this wire.

## One original award, followed by prospective improvement

An eligible source uses this sequence:

1. Validate the original actor, source, and resource transaction.
2. Calculate the one existing canonical XP award using the **previous** saved
   discipline efficiency, or its deterministic initial value on first adoption.
3. Consume the original source checkpoint.
4. After the actual work commits, record the improvement for subsequent eligible
   learning. This step never calls the XP award method.

The original `NativeEvolutionState.efficiencyPermille` is unchanged. For an
enabled admitted discipline, effective efficiency is the integer floor of the
frozen scalar multiplied by the discipline modifier, divided by 1,000. The
existing native XP arithmetic then carries fractional XP in thousandths and uses
the same canonical quadratic level curve. The supported efficiency projection
remains 1..10,000 permille; earned modifier values are retained separately even
if that numeric projection saturates. This is not a terminal level, a new rank,
or permission to bypass native combat or family eligibility.

The authored initial modifier has 31 possible steps from 850 to 1,150 permille.
Each completed supported paid lesson adds one earned modifier permille. A
medical appointment adds one healing modifier permille only when it actually
restored at least 1,000 milli-health of authenticated hostile damage. Smaller
useful treatments retain their existing medical XP calculation and consumed
receipt, but do not improve efficiency. Earned modifier values use a nonnegative
long; reaching the storage envelope preserves the value and still consumes new
checkpoints. All these numbers are **provisional tuning**, not measured rarity,
population frequencies, clinical skill ratings, or calibrated play balance.

Ordinary raid/training rewards with no authenticated supported lesson context and
the separate original NPC System quest reward retain the frozen legacy scalar.
Talents do not award a second System reward, alter a System objective, convert a
quest into a training session, or cause the System's unadopted native award path
to enroll continuation.

## Paid academy evidence

`LifeService.lesson` retains its original transaction: debit the pupil and credit
the actual compatible instructor, increment the original training counter, call
the native XP producer, apply pupil/instructor fatigue, and commit the existing
LifeState lesson checkpoint.

`NativeLessonEvidence` opens a package-owned transaction only inside that
producer. Its private award capability exists only during the synchronous
original `HunterProgressionRules.awardXp` call. It binds the exact original
SavedData/profile objects, active biographies, local residence, teacher,
specialty, cycle, native training count, raw award, and observed wallet transfer.
The native growth bridge can consume it once. An ambiguous cumulative counter
backlog is not relabeled as one lesson and receives no discipline modifier.

The separate private completion capability requires the actual native call to
have returned, both original fatigue costs, the committed LifeState cycle and
training checkpoint, and the same settled canonical evolution. Only then may
the growth owner improve the discipline. A copied receipt, arbitrary counter
increment, string such as `academy_training`, ordinary observer callback, or
foreign replacement profile cannot construct these capabilities. Synchronous
contexts are bounded to sixteen and are removed in `finally`/`close` paths.

The saved last-lesson receipt includes the original Hunter and teacher UUIDs,
named discipline, cycle, training checkpoint, tuition, raw XP and deterministic
source identity. Both source cycle and training checkpoint must advance before
another improvement can be accepted. It records provenance, not a second XP
balance or synthetic activity counter.

## Useful medical evidence

The medical adapter consumes the existing `MedicalSupportEvidence.Completion`.
It continues to require a measured original hostile health write, a live actual
patient and original registered medic body, native combat quiet time, an actual
uncancelled `heal()` health increase, and the committed original professional
work appointment. The existing `NativeMedicalSupportReceipt` owns replay
protection; talents add no second medical counter.

The appointment's previous healing efficiency applies to its existing bounded
raw support XP, after which its useful recovery may improve healing. The exact
same original appointment still issues the separate private capability to the
independent NPC System adapter. That adapter and its settlement guards are
unchanged. Generic rescue/discovery reports, overheal, raw health edits, cancelled
healing, and repeated work without a new original appointment do not manufacture
talent evidence.

Original conventional first aid has a finite native work limit and no gold,
mana, or fatigue charge. This change preserves that contract; it does not invent
a fee to claim resource coverage. Academy acceptance separately checks its real
tuition and both fatigue costs.

## Disabled periods, saves, and quarantine

Disabling future talents does not delete earned values or XP. Admitted ordinary
work uses the original frozen scalar while disabled. Existing native training
and medical checkpoints continue to consume their sources; an adopted talent's
last completed lesson advances without improvement. Enabling later cannot scan
or replay those sources. If talents have never been adopted, disabled work leaves
the talent field absent and the original checkpoints still prevent backfill.

Policy schema 2 remains the default unadopted representation. Explicit NPC System
adoption retains schema 3. First talent enablement introduces policy schema 4;
it requires a strict talent flag and retains the separate System adoption marker
only if Systems were explicitly adopted. Either adoption order preserves the
other feature's choice. Unknown flags, wrong types, missing required fields, and
unsupported future versions retain the exact raw policy quarantine.

The original outer growth schema remains 2 for continued actors. Nested evolution
schema 1 remains valid without medical receipts; schema 2 remains valid with
medical receipts and no talents. Talent adoption introduces nested evolution
schema 3 and a named talent schema 1 with exact field sets. Every discipline,
initial UUID derivation, earned numeric value, receipt identity, field type and
original training checkpoint is validated. Talents cannot be smuggled into an
older schema. Unknown/malformed adopted records are rejected to the existing
raw growth quarantine; they are not discarded, repaired with a new roll, or
silently downgraded.

## Native acceptance fixtures and limits

`NativeSocietyDisciplineTalentGameTests` supplies four concrete native tests:

| Native method | Observations required to pass |
| --- | --- |
| `originalPaidLessonsImproveOnlySubsequentLearningAndSurviveNativeDiskReplacement` | Actual compatible teacher admission, four production lessons, exact one-award arithmetic, conserved original gold, both fatigue costs, disabled receipt consumption, original file reopen, same-ID native profile replacement and replay refusal |
| `originalFundsFatigueCompatibilityAndUnknownRawGrowthStillControlTalentAdmission` | Original incompatible teacher, insufficient funds, overflow and fatigue rejection; no adoption while disabled; exact raw unknown-schema quarantine through the original native profile loader and later paid work |
| `changingOnlyAnAbsentPlayersNativeLevelCannotChangeTheSameActualPaidLesson` | Two independent branches of the identical original native SavedData baseline, actual academy transaction in each, only the absent player's real native capability level changed from 1 to 100,000, identical talent/XP/receipt/gold and fatigue outputs |
| `actualUsefulNativeTreatmentsImproveHealingProspectivelyWithoutDuplicateXpOrPresenceRerolls` | Actual native hostile hits and quiet ticks, useful original healing, previous-efficiency arithmetic, original work receipt, disabled-period consumption, native disk reopen and a new original body for the same medic UUID |

The later owner-inspection scenario
`ownerInspectionReadsOnlyAdoptedTalentRatesAndPreservesPublicRegistration` uses
one original paid compatible lesson before inspecting its resulting native
record. It checks actual owner/visitor and revoked permissions, a detached
same-UUID object, original portal cards, unchanged public registration and full
native actor saves, independent pause gates, and the original native file
reopen. Its negative cold-load controls use the original profile loader for
absent, future-version and foreign-UUID records; they never create a positive
talent receipt. The separate optional-dependency-safe wire scenario
`ownerDisciplineInspectionRoundTripsBoundedTypedRates` covers a full page of
active/paused/base-only cards and rejects each out-of-range field and an
inconsistent active state through the real packet decoder. Both scenarios passed
the combined native gate; the actual paginated rendered card remains pending.

The fixtures disclose generated native actors, funded starting wallets,
already-adopted continuation, controlled initial level/health capacity, local
residence, and prescribed native cycle/fatigue readiness between samples. They
never insert a positive talent receipt or earned modifier. The player-level
comparison discards its first isolated branch before reopening the same baseline;
it is a counterfactual comparison, not two awards in one saved history. Medical
login positioning uses original connection teleport packets and their actual
acknowledgements. Disk qualification uses `DimensionDataStorage`, completed IO,
and the original Society factory; it is not a multiple-process restart claim.

This slice does not implement physiology/longevity, new power families, mana
control/summoning/spatial discipline producers, artifact breakthroughs, research
rewards, sparring evidence, calibrated rarity tiers, or editable talent management.
Those accepted behaviors still need their own original producers, consumers and
native acceptance. Passing this slice must not mark all of IE-03 complete.
