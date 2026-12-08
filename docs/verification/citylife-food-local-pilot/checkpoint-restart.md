# City food: reopening a saved receiver receipt in a second native process

This continuation of draft PR #301 is based on `2cfb8d8a1a8f291a7e7c4fa227edf2446b386cdf`. It adds test-only qualification, evidence tooling and CI coverage for **one commissioned local full-checkpoint restart**. Two actual normal dedicated JVMs used the same original world. The first halted after saving receiver intake but before supplier acknowledgement; the second automatically completed that invoice, both physical returns and one further delivery.

The implementation keeps the existing production owners, movement rules and 20/200-tick cadence. The local pilot remains disabled by default. The runtime profile is the existing full Society/city/transport **preserve-baseline** profile with no optional food or currency mod. This differs from the preceding builtin-currency cycle profile and does not qualify a Lightman bank restart.

## Exact interrupted boundary and result

The first JVM commissioned the established finite-stock warehouse/SHOP scene. After setup, ordinary registered server events performed admission, pickup, native walking, arrival and ordered owner saves. The observer required exact primary source `READY`, the matching saved receiver receipt, and no live or saved supplier ACK. It then performed an explicitly declared full native checkpoint, reread and hashed its evidence, wrote the fault witness, and called `Runtime.halt(73)` without shutdown saves or fixture cleanup. After confirming that exit, the host retained and reverified the interrupted native files before launching resume.

The host verified all retained checkpoint hashes and the prepared source, compiled classes, dependencies and launch arguments before opening the **same directory in a new normal dedicated server**. Resume constructed no fixture, owner, actor or delivery scene. It loaded the original world clock, exact existing Food/Society records and infrastructure, and the original saved civilian driver. The existing commissioned infrastructure object was republished under its persisted disabled generation policy.

| Observation | Interrupted checkpoint | After recovery and next delivery |
| --- | ---: | ---: |
| Native process | PID 148, exit 73 | PID 205, exit 0 |
| Saved / resumed world clock | 801 | Reopened at 801; finished at 2221 |
| Source bread, from initial 16 | 8 | 0 |
| Shop bread, from initial 16 | 24 | 32 |
| Completed supplier acknowledgements | 0 | 2, once each |
| Receiver external payment | 32 Credits | 64 Credits |
| Unacknowledged supplier payment | 32 Credits | 0 |
| Food accounts, including driver wages | 1,100 | 1,164 |
| City accounts, including public funds | 999,968 | 999,936 |

At interruption, account balances plus the exact unpaid 32-Credit invoice total **1,001,100**. Finally, actual Food and City balances total **1,001,100**, with no unpaid invoice or pending shipment. Ordinary wage transfers and the shop's 80-Credit internal non-food replenishment transfer to public funds are independently reconciled; they are not counted as another food payment.

| Shipment | Admission | Physical arrival | READY first observed saved | Receiver first observed saved | Supplier ACK first observed saved | Return to dock |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 201 | 269 | 601 | 801 | 1001 | 1152 |
| 2 | 1201 | 1263 | 1601 | 1801 | 2001 | 2161 |

These are first-observed world ticks, not filesystem-write timestamps. The first ACK occurred after actual process restart. The second admission followed the first saved ACK and physical return. The last **220 ticks after the second ACK** produced no extra reservation, delivery or payment.

## Original body and continuous motion evidence

The driver UUID remained `31fbc24d-62c8-4f52-9aba-ea440c5472cc`. Its one actual disk-load event occurred at tick **803**, with exactly the saved position. The original helper attached at **822**, after **1.760312 blocks** of already observed native movement. A test-only event observer covers that interval and all subsequent work, without moving the body, configuring its AI or supplying an arrival result.

The motion record spans **1,419 consecutive world ticks**, includes **1,418 server Post observations**, and records **64.418697 blocks** walked after reopening. The maximum observed displacement was **0.433507 blocks per tick**, below the unchanged one-block observation limit. The saved-position tolerance remains below 0.25 blocks, and the receiver radius remains 1.4 blocks. Duplicate joins, replacement bodies, observation gaps and movement jumps fail the test.

## Original files, cleanup and independent verification

The host retained nine interrupted native files and nine final files: `level.dat`, original Food/Society/infrastructure/generation-policy owners, `chunks.dat`, scene regions and the native entity region. Before resume they remain byte-identical. Normal startup changes only `level.dat`'s `LastPlayed`; both Java and the independent Python verifier compare the complete typed record with only that field removed.

The initial GameTest runner owns one forced chunk and the commissioned scene adds 90. Their exact union persists through restart and the final verified checkpoint. Native successful batch completion then clears the vanilla `Forced` array. The verifier permits precisely that typed array becoming empty; every other field, including mod-ticket metadata, remains identical. It also requires exact final hashes for the other verified primary owners. The disposable world is retained for inspection.

The verifier independently decodes the actual retained Food and Society payloads, checks exact receipts and ACKs, stock, account conservation and the original materialized civilian, and requires one passing native XML case. Source/compiled/dependency identities are checked before both JVMs and after recovery. A separate CLI verification of the copied artifact passed as well.

Native reports are retained without rewriting in [interruption proof](checkpoint-restart-fault.json) and [recovery proof](checkpoint-restart-resume.json). Their marker remains `source_sha: local`. The [validation record](checkpoint-restart-validation.json) contains the exact eight changed source blobs, prepared manifest, native-file/report/log hashes, process identities, prior failures and limits. The source base is context; it is not relabeled as a commit that contained these uncommitted additions.

## Executed checks and earlier attempts

| Check | Result |
| --- | --- |
| Pinned dependency and generated-source integrity gates | Passed normally |
| Full Society/city/transport compilation and dedicated launch preparation | Passed |
| Native interruption/reopen pair | Expected halt 73, then exit 0; neither timed out |
| Native resumed GameTest | One case passed, no failures/errors/skips |
| Independent retained-artifact verification | Passed |
| Python evidence rejection controls | 17 passed |
| Selected native Society-absent startup/activation case, new bridge compiled and present | One case passed, no failures/errors/skips |

The first paired attempt failed before admission because it incorrectly required an empty forced-chunk set. The fixture now preserves the native runner's existing chunk and separately verifies normal completion cleanup. The second attempt successfully saved and reopened the original records, then failed a position comparison made after the helper's normal twenty-tick loading delay. Its old failure did not log the live position. The corrected actual-load observer proves the saved position and accounts continuously for movement before the helper attaches; this passing run records 1.760312 blocks in that interval. Neither earlier attempt is counted as a recovery pass.

One preliminary absence diagnostic selected a Food case excluded by the baseline profile and produced no native cases. That result was rejected despite Gradle returning zero. The final diagnostic used the baseline's actual optional-owner activation case and completed native startup, execution and shutdown. It is not a full 699-case rerun.

## Reproduction and limits

In a disposable development checkout with Java 21, prepare the original pinned dependencies and launcher:

```bash
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  prepareWorkshopRestartRun prepareWorkshopRestartEnvironment --no-daemon --max-workers=2
cd ..
python tools/run_city_food_restart.py --source "$(git rev-parse HEAD)" \
  --heap-mib 1536 --output test-results/city-food-restart
python tools/verify_city_food_restart.py --source "$(git rev-parse HEAD)" --require-os Linux \
  --report test-results/city-food-restart/host-result.json \
  --output test-results/city-food-restart/verified-provider.json
```

Omit `--source` only for a deliberately labeled working-tree diagnostic such as this local execution. Evidence output must be a new directory. The two JVMs have a 240-second deadline each; observed process durations were 47.224 and 54.973 seconds. Logical cadence was unchanged; those launch timings are not a throughput benchmark.

This establishes **one explicit complete-checkpoint cut on Linux/ext4**. Interrupted writes, save failures, hardware power loss, other settlement cuts, Windows provider behavior, natural city admission/placement, regional freight and performance qualification remain outstanding. The test does not qualify the six separate workshop restart cuts. [Published-source CI](automatic-cycle-ci.md) records the preceding increment's passing main/food gates and remaining winter/client failures; those results are separate from fresh CI for these restart additions. PR #301 remains draft, with no release or world activation.
