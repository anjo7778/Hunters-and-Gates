# Earned native medical support XP

This adapter adds one narrowly defined source to an NPC's existing continued
progression: a completed original medical-duty appointment that restores an
observed hostile wound. It does not implement general rescue, discovery,
scouting, logistics, or artifact-support XP.

## Original producer and ownership

The production entry remains `ProfessionDutyService.interact` or its existing
bounded daily worker observation. `MedicalDutyService.treat` checks the current
public medical profession, original native profile/body, jurisdiction, patient,
distance, visibility, available daily work, and the original 200-tick quiet
period. It calls native `LivingEntity.heal`, then commits
`LifeState.recordProfessionalWork` only if physical health actually increased.

The adapter acts after that original work commitment. The original biography
checkpoint and the NPC's inline growth record both save in
`HunterSocietySavedData`. No separate XP account, fake training session, raid,
win, salary payment, injury recovery, or calendar advancement is created.

The health observers load through the existing conditional Society mixin
configuration. Evidence cleanup listeners register only when the optional
Hunter Society provider is installed.

The medical service remains the same finite daily appointment. It continues to
heal at most two health points under its original rules and charges no new gold,
mana, item, or fatigue cost. This implementation does not claim that the original
free first-aid appointment is a paid hospital course.

## Authenticated recovery

The observer sees the native health write inside `actuallyHurt`, after native
defenses and cancellation. Player damage has its own original implementation,
which is observed separately. A synthetic event-bus damage report cannot supply
this source. The initial supported hostile source is an actual hostile `Enemy`
mob targeting the patient, with native target/team protections intact.

Only real survival players and canonical native Hunter patient bodies qualify.
Self, allied, farm-marked, summoned, decoy, and unsupported neutral sources do
not produce medical XP evidence. A raw health setter cannot create a wound.

Each real wound has a runtime budget of at most eight health points, expires
after 1,200 original game ticks, and belongs to the exact patient body. At most
256 patients are retained per server; old or expired evidence is discarded.
Every health increase consumes the available wound budget, including ordinary
regeneration and other healing. An unproven health decrease invalidates old
evidence. Evidence is discarded on patient removal or server stop and is never
reconstructed from saved missing health.

For a medical appointment, the observer identifies the native `heal` call's own
uncancelled health write. A cancelled heal earns nothing. A nested callback's
heal cannot lend its result to the original appointment. Partial recovery is
measured from actual health, and only the remaining hostile-wound budget can
count. The observer does not change damage, healing, cancellation, or resources.

## Conservative authored calibration

The pinned native training formula is:

```
raw training XP = 20 + 8 * max(1, rank) + random integer from 0 through 20
```

Its rank-one minimum is 28 raw XP. A complete two-health-point first-aid
appointment is assigned **seven raw XP**, one quarter of that minimum. This is
an authored conservative starting value, not a measured balance result.

Useful recovery is rounded down to thousandths of a health point, then the raw
award is:

```
floor(7 * useful recovered milli-health / 2000)
```

The existing frozen native learning efficiency applies once to that award in
the same canonical `EvolutionProgress`. For example, a one-health-point
treatment supplies three raw XP. A full treatment at 1,050 permille supplies
seven XP and 350 thousandths of XP. There is no additional fractional-XP bank.

The flat award does not grow with the medic's level, the player's level, or the
patient's maximum health. Continued levels become more expensive under the
existing curve, so basic treatment has diminishing relative value.

## Adoption, disabled periods, and replay

An actor that has never adopted continued progression retains that absence.
Medical work does not enroll, migrate, or scan historical work counters.
Quarantined growth remains preserved and receives no medical progression.

An already adopted actor records a valid completed source even when continued
growth or original native dynamic progression is disabled. That appointment
cannot be replayed when the setting changes. The original daily work checkpoint
also prevents repeated healing and repeated work from the same appointment.

The existing inline continuation stores one latest medical receipt with its
original Hunter identity, patient identity, hostile wound event, aggressor,
native work cycle, recovered amount, and versioned source identity. Duplicate
or regressed cycles and repeated use of the latest wound are rejected. The
receipt owns no XP balance and changes no native training, raid, win, legacy
rank-training, or activity-sequence counters.

The outer growth schema remains 2 for continued actors. The inner continuation
uses its original schema 1 while medical evidence is absent; the first committed
medical source uses inner schema 2. Original schema-1 continuations load without
a source receipt. Wrong field types, mismatched identities, invalid amounts,
missing versioned receipts, and unknown rule versions are rejected through the
existing growth quarantine boundary. Medical receipts require exactly the
reviewed fields; unknown future fields cannot be silently discarded.

## Qualification boundaries

The integrated local build passed all three native medical cases and 68 affected
unit cases without skips or failures. The earned case recorded seven XP and
350 thousandths at the frozen 1,050-permille efficiency, with native training,
raid and win counts unchanged. The disabled case consumed its authentic source
with zero XP. These are actual local runtime results; the next exact-commit
hosted gate remains required for the combined source.

`NativeMedicalSupportReceiptTest` and `NativeMedicalSupportCodecTest` cover
calibration, exact native efficiency, same-owner state, no invented activity
counters, absent adoption, disabled consumption, replay, rollback, strict source
identity, and the existing native inline codec.

`NativeSocietyMedicalSupportGameTests` contains actual producer-path fixtures:
native hostile attacks, actual quiet ticks, original medical-service admission,
native healing/cancellation, original work commitment, canonical awards, and
original Society save/load. Its setup explicitly supplies registered native
actors, already-adopted baselines where stated, and a controlled real opponent.
Raw health and fabricated civic reports appear only in negative controls.

These fixtures also cover farmed/allied/cancelled damage, cancelled and partial
healing, generic recovery, raw setters, nested healing, disabled actors and
never-adopted actors. A native codec reload is not a process-restart claim.

Generic civic `RESCUE` and `DISCOVERY` labels remain disconnected from XP. The
current production emergency report names a guild, not attributable individual
rescuers. Additional sources need their own authentic producer and settlement
adapter before they can earn experience.
