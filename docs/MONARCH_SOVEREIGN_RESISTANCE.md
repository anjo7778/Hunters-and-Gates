# Earned Sovereign Resistance

This is the shared, finite Sovereign Resistance capability from the Monarch design. It is an optional refinement of an existing Spiritual Body Manifestation. It does not grant Partial Authority, Complete Authority, a fragment, an attunement, a new mastery stage, or a new currency.

## Earning and ownership

An authenticated Monarch with earned and effective Master mastery can earn the certificate in its existing primary-family portfolio. Player prerequisites still require the original native System selection and level 100. Native Hunter prerequisites still use the Society character, claim and progression owners. World progression pauses stop new evidence without deleting existing records.

The challenge requires twelve useful native melee outcomes during that character's **paid transformation step**, against at least four distinct opponents across at least three encounters. Outcomes must be at least forty ticks apart and must pass the existing hostile, pressure, temporary-summon and encounter anti-farming filters. A target contributes at most once per encounter. Idle casts, summon damage, additive control callbacks and unpaid direct-engine execution do not supply this melee evidence.

The record is `monarch_<identity>_sovereign_resistance` in the existing `FamilyProgress.completed` set. Partial evidence uses the existing bounded `ChallengeProgress`. Ordinary Master and Transcendent requirements are unchanged. The optional certificate is not a renamed Authority stage.

Native player Shadow remains under its upstream army and form controls. This adapter covers the other eight native player Monarchs and all nine supported managed NPC manifestations, including the separately owned NPC Shadow adapter.

## Playable effect and counters

Each newly admitted manifestation snapshots whether the refinement was already learned. Learning during a form does not add an allowance to that existing cast. Once that exact manifestation receives its original positive native payment, its original runtime helper can answer at most three accepted hostile controls. Each answer removes at most twenty ticks and at most half of the control's remaining duration. A cast prevents at most sixty ticks in total. Every accepted control therefore still lasts at least one tick.

| Identity | Resistance | Accepted addon control modes | Named counters |
| --- | --- | --- | --- |
| Shadow NPC | Umbral Resolve | Stasis, soul lock | Roots, forced movement, suppression |
| Destruction | Unbound Dragon | Root, tether, lift | Stasis, soul lock, suppression |
| Judgment | Lucid Soul | Soul lock, confusion, interruption | Roots, forced movement, suppression |
| Frost | Glacial Stability | Pull, metal pull, lift | Roots, stasis, suppression |
| Evolution | Instinctive Escape | Root, tether, confusion | Stasis, soul lock, suppression |
| Plague | Distributed Will | Stasis, interruption | Roots, forced movement, suppression |
| Iron Body | Unyielding Body | Pull, metal pull, lift, reverse gravity | Roots, soul lock, suppression |
| Creation | Maker's Focus | Confusion, interruption, stasis | Roots, forced movement, suppression |
| Void | Spatial Equilibrium | Pull, lift, blue soul, soul slam, reverse gravity | Roots, stasis, suppression |

Confusion and interruption retain their existing NPC AI effect; they do not spend a player's allowance when they have no native player effect. The adapter does not intercept arbitrary effects belonging to other mods, damage-over-time, native immunity or general attributes.

Each original hostile cast can consume at most one response. A continuing field can reapply its controls after the first shortened pulse; it cannot repeatedly drain or renew a resistance response from the same invocation. Other control types, continued pulses, outlasting the finite form, and exhausting the three responses remain effective counterplay. There is no permanent stat multiplier or global immunity flag.

## Payment, admission and cleanup

The defending allowance belongs to the exact `PowerRuntime.Active` helper and its original `StepLease`. A second helper constructed around an observed lease is not an owner. Adjacent summon steps do not prove a paid transformation.

The incoming control is first admitted by its existing support, range, sight, target and source rules. Only `PowerOperations` can create its opaque `AcceptedControl` witness. The witness rechecks that the exact original control is still stored, live, on the owning server thread, and has a real supported effect on that target. Immunity, missing required soul markers, replaced controls and source cancellation fail closed.

If the hostile native cast has not committed yet, resistance is deferred to the existing native commit boundary. A failed or cancelled cast spends no resistance. An already committed delayed effect must still match its original owner, cast identity, ability, world, session and positive payment proof. Borrowed casts are not accepted. The original player receipt wrapper is unchanged. Managed NPC proofs use a separately bounded weak-keyed cache: at most 256 actors and eight receipts per actor, for at most 1,200 ticks. Capacity exhaustion fails closed for this optional effect. Removed actors, changed sessions/worlds and expired proofs retire normally; server stop clears the cache.

After the finite allowance is debited, the same control deadline is shortened without invoking intervening callbacks. Its existing owner performs movement-modifier, AI, marker and history cleanup when that shortened deadline expires. Source invalidation, death, departure, policy/mastery loss and normal form expiry retire the defending runtime helper. Only certificate/evidence records survive serialization; live responses and prevented ticks are never saved or transferable.

## Verification boundaries

The new JVM scenarios cover all nine identity profiles, the finite count and tick budgets, half-duration bounds, unsupported modes, same-cast replay, invalid inputs, clock reversal/overflow, retirement and the existing optional-certificate progression rules.

The new native scenarios are authored in:

- `MonarchSovereignResistanceGameTests`: actual opposing-player payments, a learned 80-to-60 tick root with real expiry, unpaid form and incoming-cast negatives, wrong-owner/reconstructed-helper rejection, cancellation at native commit, suppression counterplay, form expiry and player attachment round-trip. The learned-benefit scenario explicitly supplies its certificate.
- The same class's earning scenario supplies only native Master/job prerequisites, then performs twelve real sword hits during three paid manifestations across separate encounter windows. It uses original cooldowns and one initial finite mana reserve, and tests that the last existing form cannot gain a retroactive allowance.
- `NativeSocietyMonarchSovereignResistanceGameTests`: actual managed fatigue/cooldown receipt, exact paid form registration, unpaid and wrong-owner negatives, helper duplication rejection, delayed proof, original Society profile serialization and session cleanup. This is a learned-benefit fixture, not an NPC acquisition playthrough.

Source presence is not evidence that a scenario passed. Build and native test results belong in the current change's validation report; these scenarios do not establish balance acceptance, a full nine-identity player/NPC campaign, or genuine Authority completion.

## Remaining true Authority work

`POWER_EXPANSION_CONTRACTS.md` assigns real fragment instances, attunement and Authority grants to the **existing world-power owner**, with durable transactions and item-instance UUIDs bound to the same typed holder and native inventories. That is the accepted implementation route. No such completed fragment-custody/attunement transaction loop is supplied by this resistance change.

In the current Judgment qualification path, `SansQualification.nativeAuthorityAttuned` and `nativeGodQualification` deliberately return false. Distinct Authority and Ascension trials are additional gates; a level, generic mastery value, historical ability name or optional portfolio certificate cannot replace them. The missing work is the accepted real item custody and validated transfer/claim lifecycle, durable holder-specific attunement, the distinct playable trials, and the integration that can prove those gates for the supported families and native actors. The absence of an upstream API does not make that contract impossible; it makes an unverified local Boolean or certificate shortcut insufficient.

This implementation leaves unsupported Sans Authority/Ascension roots locked and does not claim that war, succession, cross-family Authority or the rest of the accepted Monarch roadmap is complete.
