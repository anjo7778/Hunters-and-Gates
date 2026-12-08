# Native regional locker clean-reopen component

One same-world, two-JVM native component passed on 2026-12-08 at source
`97d73058867ed9b2706ad8f0a1e8cf4ad4a729ce`, root tree
`8a0d2fa8f43920657ea3c917f30c2b99d9d59cc8`. The first normal dedicated server
successfully retried its declared native checkpoint failure and stopped
normally. A second normal dedicated server reopened that same world and
recovered the original locker UUID, complete native barrel NBT and exact
inventory before its first game tick. Both processes exited 0 through native
saving. The host runner also exited 0, observed by the executing root in
session 52544.

This result qualifies **orderly reopening after a successful marker
checkpoint**. The injected failure occurred before the successful retry and
normal stop. No process was killed at the failed checkpoint, and no crash or
power-loss recovery is claimed.

## Observed native run

| Stage | Actual PID | Native clock | Declared checkpoint failures | Exit | Host elapsed time |
| --- | --- | --- | --- | --- | --- |
| Create, fail once, retry, save and stop | 21 | Boot 0; saved and finished at tick 5 | 1 | 0 | 38.732 seconds |
| Reopen the same saved world | 107 | Boot and finished at tick 5 | 0 | 0 | 37.044 seconds |

The run identifier is `6cfa4706-b6ad-44e2-8640-41407f0782f3`. Both JVMs observed
locker UUID `a68e9161-daa4-491b-87f6-d5df112bad78` at native position
`(-1699992, 80, -1699992)`. Slot 0 retained seven sticks, slot 4 retained two
leather, and every other inventory slot remained empty. The original unrelated
persistent owner value also survived. The saved marker remained unapplied,
with pending false and no applied receipt.

The observed runtime was Minecraft 1.21.1, NeoForge 21.1.259 and Java
21.0.13.1 on Linux, using `sun.nio.fs.LinuxFileSystemProvider` and ext4. The
native seed was 606. Each process had the unchanged 240-second host bound and
the requested 2,048 MiB heap. The exact profile was
`pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz`.

The elapsed durations above come from the host monotonic clock. The retained
native `ProcessHandle.startInstant` values precede their host launch records
by about 0.77 seconds; they remain unchanged in the original reports. Process
ordering is established by the host waiting for the first exit before the
second launch, the distinct actual PIDs and the native clock observations.
No subsecond comparison between those different timestamp sources is used.

This is a test-only normal dedicated-server component. It is not a discoverable
GameTest holder and produces no new GameTest XML. The earlier single-case
GameTest result at `e4ca27b` remains separately attributed in
[the checkpoint evidence](../city-recovery-native-locker-checkpoint-20261208/README.md).
The earlier 12 JUnit cases were not rerun by this component.

## What the native observations establish

`NativeSocietyRegionalLockerRestartGameTests` is inert unless the explicit
`huntersgates.regionalLockerReopen` property is enabled. The runner uses the
prepared normal dedicated launcher, with the workshop restart, monster save
migration and experimental native workshop scenarios disabled. The Society
name follows the existing optional-runtime source exclusion.

The create process starts from a fresh disposable flat-world template and
waits for five real game ticks. It refuses an already loaded or previously
saved fixture chunk and a nonempty target cell. It creates an actual native
barrel and saves the complete unmarked inventory through
`WorkshopSaveCheckpoint.regionalLocker` before adding the declared fixture
identity. The production marker encoder, native envelope discovery, retry
decision and live/saved identity parsers are called through test-only
reflection.

A one-shot `ChunkDataEvent.Save` listener throws only for that exact level and
fixture chunk. The real checkpoint must report failure. An independent native
read must still return the complete original unmarked disk snapshot, while
the live barrel retains the original UUID and complete marked snapshot. The
listener is removed in `finally`. The unchanged-snapshot retry decision then
accepts the original identity, and the real native checkpoint/readback must
persist it. The process saves through the original owners and stops normally.
The expected injected exception in the create log is not a second fault or a
process crash; the native report records the actual callback count of one.

After that process exits, the host hashes the stopped `level.dat` and owning
region file, retains exact byte copies and checks that the original files have
not changed before the second launch. It does not recreate or replace the
world. Both native reports name the same original world directory.

The reopen branch runs at `ServerStarted` before the normal tick loop. It has
no fixture construction, block or item setter, enrollment or checkpoint call.
It first reads the original chunk from native storage before requesting a
loaded chunk, compares the complete saved barrel NBT, then loads the actual
barrel and compares its complete NBT and production-parsed identity again.
The evidence NBT is used only for comparison. The source never writes it back
into the world.

The stopped native clock of 5 and seed 606 must survive actual level loading.
The retained startup `level.dat` differs only in the native `LastPlayed`
timestamp; the verifier checks its type, increase and observed startup time
window. The complete original region bytes remain unchanged through all
pre-tick reopen assertions. Normal native saving occurs afterward during
shutdown. The expected, pre-load disk and loaded live barrel snapshots are
byte-identical, SHA-256
`d28e10dc52c42ca06e950e9aa6a811e24260d042bfbcb9ca11c73b23359972f3`.

## Supporting checks and retained preparation failure

| Check at the same `97d7305` source | Observed result |
| --- | --- |
| Python evidence-checker controls | Five tests passed, exit 0. These include a valid synthetic control and rejection cases for failed/incomplete processes, source/identity mismatches and altered typed NBT. They are checker tests, not native evidence. |
| Absent-Society compilation and runtime isolation | 207 GameTest holders linked; exit 0. |
| First full-profile preparation | Exit 1: strict isolation rejected the obsolete generated `NativeRegionalLeatherCheckpointGameTests.class` left after the holder's Society-profile rename. |
| Same full-profile preparation after bounded archival | The source and gate were unchanged. Only the obsolete generated class was moved to its preservation directory. The gate linked 291 holders and prepared the native launcher; exit 0. |
| Actual normal-server create/reopen pair | Both real JVMs and the host runner exited 0; the original evidence verifier passed. |
| Independent verification of the exported original evidence | Exit 0. |
| Verification after extracting this deterministic archive | Exit 0, with the same qualification result and every archived original byte preserved. |

The complete failed preparation log remains in `logs/`, alongside the
successful rerun. [stale-output.json](stale-output.json) is the original
bounded archival record: it identifies the single obsolete generated class,
its preserved destination and its SHA-256 digest. The preserved class was
checked against that digest during evidence capture. No native world was
cleared, and no source, runtime exclusion or isolation requirement was relaxed.
Holder-link counts describe compilation and isolation, not execution of all
those GameTests.

The prepared manifest contains hashes for 3,420 source inputs, 5,720 compiled
files and 15 native dependency JARs. The runner checked the exact committed
source, prepared source/classes and selected runtime before both launches.
The original prepared manifest SHA-256 is
`e91da8d0332308d8222bc10382887b0e679becdf16a7609b50fed3585fc8f5c9`.

## Retained artifacts and commands

| Artifact | Contents |
| --- | --- |
| [native-run.tar.gz](native-run.tar.gz) | All 25 files from the original compact export, under the original `locker-clean-reopen-97d7305/` root: host/native receipts, preparation manifest, launch argument files, both native logs, stopped level/owning-region bytes, native NBT observations and original qualification. |
| `logs/*.log.gz` | Original checker, absent-Society, failed preparation, successful preparation and host-runner logs. |
| [commands.json](commands.json) | Exact outer argument order, working directory, declared environment overrides, output paths, process exits and retained session identifiers supplied by the executing root. |
| [independent-verifier.json](independent-verifier.json) | The executing root's original independent verification result. |
| [archive-verifier.json](archive-verifier.json) | Fresh verification of the extracted archive, without Java, Gradle or a native rerun. |
| [verification.json](verification.json) | Source identities, result summary, scope, every archive-member byte count and SHA-256, support-artifact hashes and compression details. |

The exact outer commands and Gradle argument order were retained. Expanded
per-JVM command lines were not separately printed; they are defined by the
committed runner and retained prepared launch files. The command record states
that limitation explicitly.

The native archive preserves 3,644,620 original file bytes in 565,243 gzip
bytes. Its SHA-256 is
`fd905c1a480fd250abb971fd906fb07f124b85ddacddfe8434ae8f9238fd22a2`.
Members are sorted regular files in USTAR format with fixed mode, zero
timestamps and numeric ownership, empty owner names, and a gzip timestamp of
zero. Original file contents are unchanged. The supporting gzip files also
use a zero timestamp and were verified by exact decompression.

The original live world remains separately retained at
`addon/build/regional-locker-reopen/runs/6cfa4706-b6ad-44e2-8640-41407f0782f3/case/native-world`.
The archive contains the relevant stopped level/region snapshots, not a second
copy of that world. Neither this capture nor its verification opened or
modified the live world.

To verify the extracted evidence without running Java, from a checkout
containing the recorded verifier:

```sh
mkdir -p /tmp/locker-reopen-evidence
tar -xzf docs/verification/city-recovery-native-locker-reopen-20261208/native-run.tar.gz -C /tmp/locker-reopen-evidence
python3 -B tools/verify_regional_locker_reopen.py \
  --report /tmp/locker-reopen-evidence/locker-clean-reopen-97d7305/host-result.json \
  --source 97d73058867ed9b2706ad8f0a1e8cf4ad4a729ce \
  --require-os Linux
```

This checks the retained run and its declared source attribution. It does not
recompile that source or repeat the native execution.

## Source mapping at capture

The actual run and all original receipts refer to local source
`97d73058867ed9b2706ad8f0a1e8cf4ad4a729ce`. The executing root separately
prepared repository commit object
`7df25e5964cfc8c6104a7bf6cb797e3d22c19153` and verified that its root tree is the
same `8a0d2fa8f43920657ea3c917f30c2b99d9d59cc8`. At this evidence capture, the
companion branch reference was still
`ac3d9a9bf67cc0914fa9c6b879b9d4fac2ee0db2`, with publication pending the final
documentation. This is a tree-identity mapping, not a claim that the prepared
remote commit SHA was executed. The evidence retains the actual source SHA.

## Qualification limits

The component does not call `NativeRegionalLeatherLocker.initialize`. It does
not qualify full enrollment, regional facility mapping or protection, food
shipment admission, source retirement, public payment, receipt custody across
the food/city owners, physical delivery or integration activation. It does
not exercise pending material insertion or interrupted delivery callbacks.
Production registration and the existing pending-marker guards remain
unchanged.

The successful retry was already persisted before the first process stopped
normally. There is no failed-save crash, abrupt-stop or power-loss claim. The
observed provider is Linux/ext4; other operating systems and filesystems were
not qualified. The preserved component result does not replace broader City
Recovery acceptance or the separate original checkpoint evidence.
