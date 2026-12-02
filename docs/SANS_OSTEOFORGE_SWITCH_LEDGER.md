# Osteoforge switch transaction — development checkpoint

The three-form switch ledger is an isolated policy and transaction component.
It never authorizes funding, changes an inventory, or grants a weapon.
An eventual native custody owner must implement its port using the pinned
Epic Fight/Weapons of Miracles APIs and the paid admission boundary.

- One owner/source/generation; reject stale, foreign and reentrant requests.
- Independent immutable provider snapshots for Spear, Staff, Eclipse.
- Reject incompatible provider changes, including an unverified Wukong port.
- First visit delegates native initialization; subsequent visits require the
  exact provider to restore state and account for elapsed native time.
- Preserve generation on failed attempts; roll back partial equipment changes.
- Failed rollback or revoked source requires retirement, never free re-equip.
- Added a read-only native preflight candidate which requires Epic Fight's
  actual hand-switch permission, native combat state, and original WoM items.

## Verification

The two standalone Java 21 files were compiled and executed in the local
container: **40,055 assertions passed**, including 10,000 repeated cycles,
state isolation, immutable payloads, mock timer expiry, invalid owner/source,
native-window refusal, off-thread and reentrant calls, partial mutation,
rollback failure, and revocation during replacement/verification.

The test port is synthetic. It does not establish actual WoM charge, passive
or timer preservation. Native preflight compilation, exact skill-container
capture/restore, native paid custody, real original weapon attacks, client
synchronization, summon and morph visuals, save/rejoin and release remain
required. No player-facing manifestation or form-cycle action is registered.

## Native read-only snapshot candidate

The follow-up adds `OsteoforgeNativeSnapshot` and a native GameTest. A snapshot
requires the exact held WoM stack, nonempty native capability/attack motions,
and the actual initialized innate and passive slots. It records resource,
stack, duration, activation and replacement cooldown. Native registered data
keys are encoded using their own Epic Fight codecs into bounded independent
bytes, with deterministic codec round-trip checks; mutable objects are not
retained. The disposable test equips each original item through the ordinary
held-item lifecycle, checks the actual native skill and Moonless passive data,
and checks that reading does not mutate the equipped stack.

API signatures were reviewed against the upstream Epic Fight 1.21.1 branch:
https://github.com/Antikythera-Studios/epicfight/tree/1.21.1
The exact pinned binary still needs to compile and execute this candidate.
This is not a verified capture result, native state restore, or a playable
weapon manifestation. The previous standalone switch policy is unchanged.
