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
