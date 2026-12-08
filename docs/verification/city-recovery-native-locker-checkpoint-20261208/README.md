# Native regional locker checkpoint component

## Scope

`regionalLockerIdentityCheckpointRetriesSameNativeSnapshot` exercises an actual
Minecraft overworld barrel and the existing `WorkshopSaveCheckpoint` chunk
save/readback owner. Its declared fixture identity uses the production marker
encoder, live/saved parser, native envelope discovery and first-enrollment retry
decision through test-only reflection. The test does not duplicate those
decisions or introduce a production hook.

The test first saves the complete original unmarked barrel, including existing
items and unrelated persistent data. A one-shot `ChunkDataEvent.Save` listener
then throws only for that fixture's exact level and chunk. In the pinned
NeoForge 21.1.259 native `ChunkMap.save`, this event occurs after serialization
and before the native write is submitted. The actual checkpoint must report
failure, the saved barrel must retain its complete previous unmarked NBT
snapshot, and the live barrel must retain the same original identity
and complete marked snapshot.

After removing the listener in `finally`, the production retry decision must
accept those unchanged native snapshots without modifying them. The original
native save/readback then runs twice. Both runs must persist the same complete
NBT and UUID with exactly the original item counts. A saved marker must prevent
the first-enrollment retry decision from admitting it again.

The fixture remains in its disposable GameTest world for evidence. It does not
delete a prior save or rewrite region files. The injected failure may produce
an expected native chunk-save error report; passing requires the test's actual
failure and subsequent successful readback assertions, matching passing XML and
a successful native process/shutdown.

The fixture allocates a distinct bounded native lane using a monotonically
increasing index, 1,024-block spacing and a 4,096-invocation cap. Its coordinates
remain inside the unchanged `CityLifeState.Position` bounds, and the actual
position is validated before any barrel is placed. The test requires the
dedicated native `GameTestServer`, refuses a chunk already loaded or present in
native storage, then requests its target chunk through the original native
owner and refuses a nonempty target cell. It adds no forced chunk or persistent
ticket. The save listener is removed in `finally`; the original fixture chunk
and barrel remain preserved in the disposable world instead of being cleared
for reuse.

## Execution contract

- Exact native filter: `regionallockeridentitycheckpointretriessamenativesnapshot$`.
- Native fixture bound: 240 ticks, using the existing small-component bound.
- Production code, runtime registration, save/read timeouts and existing tests
  are unchanged.
- Source added on 2026-12-08. The initial native run failed during fixture setup,
  before marker injection: its template origin had z=13,648,976, outside the
  unchanged position contract. That failed result remains retained separately.
  The bounded lane correction is test-only; its compilation and native outcome
  must be recorded separately and do not replace the original failed run.

## What this does not qualify

The companion branch does not contain the recovery infrastructure policies
required by `NativeRegionalLeatherLocker.initialize`. The test therefore does
not call that full enrollment endpoint or bypass its mapping checks. It proves
only the native checkpoint failure, unchanged-snapshot retry decision and
same-identity persistence component when executed successfully.

No food shipment, paid source retirement, public treasury settlement, regional
facility admission, protected locker access, physical delivery, source/city
integration, callback-interrupted insertion, separate process restart or
filesystem power-loss durability is claimed. Pending insertion markers retain
their existing blocked behavior. The native leather endpoint remains
unregistered; full activation requires separate integration and qualification.
