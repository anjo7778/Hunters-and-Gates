# Native regional locker checkpoint component

The corrected native component passed on 2026-12-08 at source
`e4ca27b3f74956c17990be1c6c6781e72537a556`. The original setup failure and its
separate JUnit results are retained below. This result qualifies only the
checkpoint component described here.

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
  The bounded lane correction is test-only; its successful native outcome does
  not replace the original failed run.

## Observed execution and retained evidence

| Execution | Exact source | Result |
| --- | --- | --- |
| Initial compilation, holder isolation and JUnit | `25063f56d5f2e306b8e51edf803d48dfc428b640` | Production, test and GameTest compilation; 291 holders linked; 12 JUnit cases across four suites passed, with no failures, errors or skips. |
| Initial native component | `25063f56d5f2e306b8e51edf803d48dfc428b640` | One selected case failed during position setup, before identity marker injection; native and Gradle exit 1. |
| Corrected native component | `e4ca27b3f74956c17990be1c6c6781e72537a556` | Corrected GameTest compilation and 291-holder isolation; exactly one matching native case passed, with no failure, error or skip; process exit 0. |

The initial root tree is `04d349c115e515c9a3e8ab3d3a9c20fbeae71251` and the
corrected root tree is `e8651a51ca51cb10e3eea7ff2d6ff99902e2d6aa`.
The 12 JUnit cases belong to the initial source: five locker NBT cases, two
admission cases, three coordinator cases and two recovery cases. **They were
not rerun on the corrected source.**

The holder was subsequently renamed from
`NativeRegionalLeatherCheckpointGameTests` to
`NativeSocietyRegionalLeatherCheckpointGameTests`. Its filename now follows
the existing `withoutSociety` exclusion for `NativeSociety*GameTests.java`,
because its native chunk checkpoint requires the Society-scoped
`WorkshopChunkMapInvoker` mixin. Only the holder name, filename and constructor
changed; the method, exact filter, 240-tick bound and all assertions remain
unchanged. The passing execution recorded here remains attributed to the
original `e4ca27b` source and original holder filename. This rename does not
claim a native rerun; optional-runtime compilation and isolation qualification
are separate results.

The successful native run selected one of 1,297 discovered cases. Its log
contains the expected injected save exception for fixture chunk
`-106250,-106250`, followed by a passing native case, all-dimensions-saved
notification, normal GameTest-server shutdown and `BUILD SUCCESSFUL`. The
executing root collected process exit 0 and independently matched the XML and
log hashes. The callback-count assertion proves that the injected failure
occurred once; repeated printing of its exception does not count as another
injection. Successful save/readback and unchanged identity/inventory are
assertions of that passing component, not an independent process-restart test.

The complete logs and original XML are stored in `positive/`, `setup-failure/`
and `junit/` as gzip files. [verification.json](verification.json) records both
compressed and original byte counts and SHA-256 digests, source identities,
case counts and qualification limits. [commands.json](commands.json) records
the exact corrected command, environment and output redirection. The complete
initial shell command was not retained and has not been reconstructed; its
observed compilation, test and native tasks remain in the complete failed-run
log.

The original failed world was retained separately. The successful native world
was also left intact during evidence capture; neither was reused or edited to
create these records. The files preserve 185,859 original artifact bytes in
29,604 gzip bytes, with exact decompression verified.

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
