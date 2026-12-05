# Prospective civil aging in original life and family records

## Scope and authority

This implementation adds an explicit civil-calendar aging adapter for the
existing `LifeState` biographies and `FamilyState` dependents. Adoption is
optional. New and existing saves keep their original native-cycle ages until
the world owner explicitly adopts the adapter.

Chronological age, experience, physical condition, and lifespan remain separate,
as required by [NPC and monster progression](NPC_AND_MONSTER_PROGRESSION.md#6-schedules-ambitions-and-aging)
and [Living Time](LIVING_TIME_AND_HISTORY.md). The adapter changes chronological
age and the existing eligibility checks which consume age. It grants no XP,
rank, attributes, items, health, fatigue recovery, money, population, or powers.

| Existing owner | Authority retained |
| --- | --- |
| `LifeState` | Original biographies, enrollment ages, native-cycle enrollment/history, relationships, and native status observations |
| `FamilyState` | Original dependent UUIDs, parents, guardians, birth cycles, frozen legacy year lengths, care, and lifecycle records |
| `LifeFamilyService` | Actual parent payments, guardian eligibility, and substitution of an eligible existing civil identity into an already-authorized native vacancy |
| `IndependentHunterPopulation` and original registration callback | Whether a replacement vacancy exists, native recruitment, original initialization of the Hunter, and final insertion of the same identity |
| `HunterStateManager` | Native injury, recovery, death, and revival |
| `HunterRetentionManager` | Native departure pressure and retirement |
| `HunterProgressionRules` | Native power and condition calculations; its condition factor uses injury/death state, not this chronology |
| `LivingTimeServer` | The committed original clock epoch, exact solar position, policy revision, and selected phase durations |

There is no new lifespan or immortality owner. Physiology-dependent decline and
earned extensions of life remain additional work. Reaching a high chronological
age does not prove that an actor has acquired immortality or invulnerability.

## Explicit adoption and conservative legacy mapping

The integrated world owner or a level-four dedicated operator can use:

```text
/hunterage status
/hunterage adopt
/hunterage pause
/hunterage resume
```

The existing Society phone exposes the same controls in World settings. Private
age descriptions remain inside the existing owner-only biography/family view.
Ordinary status reads neither adopt aging nor enroll identities or create life
history.

Adoption requires healthy, enabled, unpaused Living Time with daylight
progression, completed original Society initialization, and settled original
life/family cursors. It also compares every enrolled biography's active/dead
flags directly with its original native profile. A newly dead native profile
whose biography is still alive defers adoption until normal life work observes
the transition. Missing native profiles must already have inactive biographies.

The original birth and enrollment cycles, frozen `cyclesPerYear`, completed
awakening/medical records, care counters, and old birthday checkpoint are
retained. A single bounded preflight covers at most 16,384 biographies and 2,048
dependents. It installs one adopted chronology inside their original LifeState.

For an uncapped biography, the initial age is exactly its recorded enrollment
age plus its already-earned native-cycle fraction. A dependent uses its own
frozen original year length. For example, `17 + 364/365` remains that exact
fraction; adoption does not round it down or reset it to a birthday.

The former age projection capped at 100. A record which reached that cap starts
at its recorded 100 exactly and retains a `legacy_capped` provenance marker.
The adapter does not reconstruct discarded older chronology from a large cycle
count. Owner descriptions explicitly identify that older chronology as unknown.
An original unknown age, including the usual canonical age zero, remains
unknown. No historical civil birthday or date of birth is invented.

New biographies preserve the original enrollment age supplied by their existing
owner and start from the then-current admitted progress. New dependents start
at zero. An awakened dependent retains its existing age anchor and UUID. The
old biography enrollment field keeps its 0–100 compatibility encoding; the
dependent's complete adopted chronology is independent of that bounded field.

## Exact future progress and exclusions

For a known identity, age is:

```text
original exact age + (admitted civil days since its anchor - excluded dead days) / 365
```

The adapter reads the committed original calendar after level ticks, through
the existing Society server-post subscriber, before life consumers run. An
interval contributes only if its native elapsed ticks explain the complete
calendar change using the previous exact position and settings. Epoch,
settings revision, and ownership must be continuous. There is no independent
timer and no wall-clock calculation.

Ordinary native ticks and genuine native wait/rest/sleep ticks therefore have
the same chronological meaning. A solar jump with unchanged native game time,
such as the current Limited offline calendar recovery, fails this check. Family
aging is not added to that recovery policy's permitted domains. New epochs,
disabled or unavailable clocks, pending initialization, and unexplained changes
establish a new future-only boundary without banked age. A pause/resume operation
itself consumes its boundary even if there were no intermediate observations.

Native cycle provenance cannot move backwards. A regressing observation is
excluded while the last valid cycle checkpoint is retained. Status reports the
reason for the last exclusion and the observed native ticks excluded; it does
not invent an exact duration for an unobserved offline interval.

Age arithmetic is exact and bounded. The saved common denominator retains
canceled factors so all earlier actor, death, and receipt anchors remain
representable. Its bound is 280 bits, with a 320-bit arithmetic denominator and
512-bit numerator allowance. Accepted civil days cannot exceed
`CalendarPosition.MAX_SOLAR_DAY`. This supports chronological years far beyond
the former 100-year/int display limits while remaining inside signed long years.
Exhaustion retains earned ages and halts further chronology; it never rounds,
wraps, silently resets, or resumes by toggling the policy. Advances perform a
bounded amount of arithmetic, not a loop per tick, day, or year.

An observed original native death freezes the age projection at that observation
boundary. A later observation of an original native revival resumes from the
same earned age and excludes the dead interval. Retirement can continue to age.
The adapter does not cause any of these native lifecycle transitions. It does
not reconstruct an exact historical age at death from incomplete old records.

## Family events, care, and original vacancy ownership

Adoption gives each dependent a separate prospective birthday checkpoint at its
then-recorded age. It preserves the old checkpoint and emits no historical
birthday or coming-of-age memory. Later normal family work can record one
observed age transition; skipped ages do not create a loop of synthetic
birthdays. Coming of age is retained once.

The original native-cycle care, adoption waiting, and household-spacing policies
retain their units. Civil aging does not generate retrospective care charges or
free completed tasks. A child still needs an eligible original guardian and an
actual existing payer. Adult eligibility does not create a Hunter slot or grant
an awakening. The original vacancy factory and final registration callback remain
the admission authority.

Historical completed events keep their original validators. Prospective birth
parent eligibility, observed birthdays/adulthood, awakening, and Slumber onset
use typed age proofs tied to the exact dependent, original parents, adoption,
native event cycle, admitted progress, death exclusions, and clock checkpoint.

The original LifeState retains at most six canonical witness slots per dependent:
the two birth parents, latest observed birthday, once-only adulthood, awakening,
and Slumber onset. Family references must match these exact issued witnesses.
Only the latest-birthday slot can be replaced. No tick history or unbounded
epoch registry is kept. Missing, duplicate, mismatched, future, or unreferenced
witnesses are rejected. A historical proved age cannot exceed the original
current chronological age, including after death exclusions.

At the completed native load boundary, every adopted anchor, native status,
family event and embedded clock cycle is also bounded by the original Society
owner's loaded simulation cycle. Matching edits to both a family reference and
its canonical witness cannot make a future event valid. This bound deliberately
uses the original native owner: enrollment, death observation and family events
may legitimately continue while a disabled civil clock retains an older
checkpoint. The original biography and dependent cycles participating in this
chronology are checked against the same owner before any extension is exposed.

Birth construction preflights the identity, both parents, timeline, and all
anchor/witness capacity before installing any record. An invalid name, native
identity collision, or rejected birth leaves no partial anchor or orphan
witness. Old completed birth/awakening/medical records are never rewritten as
new civil events.

## Storage and compatibility

Untouched Life schema 1/2 and Family schema 1 retain their original native-cycle
behavior and current legacy write shape. Explicit adoption writes Life schema 3,
Family schema 2, and strict nested civil/witness schema 1. Pausing does not
downgrade those records or remove their provenance.

Malformed or future adopted records reach the existing `SocietyServicesStorage`
raw quarantine. The complete original services tag is retained and rewritten
verbatim; there is no fallback to a new clock, fresh identity, legacy age, or
empty family. The conservative simultaneous domain size bound includes all age
anchors and both witness/reference envelopes and remains below the original
512 MiB life-domain limit.

The optional Society subscriber retains its existing mod-presence guard. The
new native test holder uses the existing `NativeSociety*GameTests` naming rule
for the absent-Society profile. No EvolutionPolicy, talent, System, growth curve,
native physiology, or offline policy schema is changed by this slice.

## Evidence and limits at handoff

The isolated small-heap gate compiles the production sources and both native
fixture methods. The selected original LifeState/FamilyState regressions and
new chronology/codec tests cover exact fractional preservation, conservative
cap/unknown provenance, 365-day boundaries, large values, pause/resume with no
intermediate observations, pending/unavailable owners, offline-shaped
discontinuities, death/revival, new identities, original care/registration
gates, issued-witness integrity, strict raw quarantine, and rejected-birth
atomicity.

`NativeSocietyCivilAgingGameTests` has two deliberately distinct native cases:

1. A fixed original family-record prerequisite is followed by actual funded
   care, original native death/status preflight, authenticated owner adoption,
   real clock ticks on an untouched Society cycle, exact partial-age projection,
   phone/wire output, original file reopen and live extension rebind, pause,
   another file reopen, resume, and a real clock epoch discontinuity.
2. A clearly disclosed **already-adult legacy** prerequisite exercises the real
   original population vacancy factory/final callback with the same civil UUID,
   original independent initialization, no duplicate admission or inherited
   parent XP/equipment, actual native file reopen, and exact raw preservation
   after corrupting a future proof schema.

The exact near-adult crossing from `17 + 364/365` through one civil day is
chronology-model evidence. It is not presented as native historical gameplay.
Holding a fabricated high Society cycle during thousands of actual ticks would
let unrelated native actors acquire invalid future timestamps, so the native
fixture does not do that. Original disk reopen is not a claim of multiple-JVM
process-restart acceptance. Both actual native cases passed in the frozen
combined run of 68 native cases and 592 affected JVM cases. The exact 38 aging
observations retained their real Post checkpoint, while completion returned
through the original GameTest tick. [Retained failures and corrected evidence](RUNTIME_VERIFICATION_9D4F5A3.md)
distinguish that local result from fresh committed-source hosted qualification.
