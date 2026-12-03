# Hosted failure-only red-return diagnostic: non-reproduction

The one reviewed PR188 ordinary-profile diagnostic passed **656/656 native cases**, including the unchanged red-return assertion. Its failure-only observer produced **zero samples**. This is a **non-reproduction**, not a cause, repair or canonical acceptance. Both original canonical failures remain preserved and unresolved: [attempt 1](../phase7-canonical-fd144/native/README.md) and [attempt 2](../phase7-canonical-fd144/native/attempt-2/README.md).

## Exact source and outcomes

| Item | Verified value |
| --- | --- |
| Run / job | [47096383865 / 144218352234](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47096383865/job/144218352234) |
| Diagnostic PR / remote head | PR188 / `098a824fadafc995e7824cf1f8767fa7e28ddfdf` |
| Actual CI merge | `92ba9893ce3141dc04ab4d1d3d1afdc1035ba5e5` |
| Diagnostic tree | `8dc22220bbd5466500e963da2d6a1c22bf7e8cca` |
| Frozen production head / tree | `325831dc42f04978855347aed131f55f88fccbf6` / `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f` |
| Original canonical merge | `fd144fd78bdcce226f7992bcd5d79e3aba5b5729` |
| Full ordinary native | 656 passed; 0 failed, errors or skipped; native exit 0 |
| Original red-return case | One case, XML position 506, reported duration 0.888 s |
| Failure-only observations | 0 in the native logs and complete job log |
| Python | 466 passed |
| JUnit/build | Original build step passed; the exact JUnit count was not separately retained in this diagnostic artifact and is not inferred |
| Society absence | Not included in this diagnostic workflow |

The complete [original native XML](original-native.xml), [original result](original-result.json), [original verification receipt](original-verified-receipt.json), [job metadata](github-job-final.json) and [independent verification](independent-verification.json) preserve these outcomes. The read-only [remote commit verification](remote-merge-verification.json) confirms the actual CI merge tree and its frozen-base and diagnostic-head parents.

The original native success log records seven dungeon chunks, nine killed native bodies and 57 elapsed native ticks for this encounter, with `nativeReturn=true`. These are observations from this execution. Differences from other procedural encounters or durations are not assigned a cause. All 89 logged batch names, test counts and batch order match both original canonical jobs. The XML reports have the same 656-case name inventory, but their record order is not identical; no ordering cause is inferred. The exact comparison and original success line are retained in the [independent verification](independent-verification.json).

## Observation-only source boundary

The reviewed patch adds **57 lines and deletes none** in `NativeSocietyGateLifecycleGameTests.java`. It catches the unchanged original return assertion only after that assertion throws, attempts the read-only snapshot, and rethrows the same original exception. No snapshot executes before the assertion result. Because the original assertion passed here, the failure observer did not execute and no false predicate was observed.

The patch SHA-256 is `42dd121fa9e8188559c2229807beee2a7ea1c92f36e57c4478b395b60fdaaea6`; the executed target SHA-256 is `38bcdddb04df4255ac1ee13348229ad3af2a1d188db8727261c2f8999712b677`. All **3,177 original tracked files** were authenticated unchanged before applying the patch. Independent verification of the hosted manifest covered all **3,179 candidate files**, including their Git blobs, modes, byte lengths and SHA-256 values. Applying the exact patch in memory to the frozen original recreates both hosted source copies byte-for-byte. [Source authentication](source-authentication.json); [independent verification](independent-verification.json).

The [preflight workflow review](preflight/independent-workflow-review.json) identifies local reviewed commit `90e3bd70f87b05d76f3746db453f24f6c2434544`, whose tree is identical to the hosted diagnostic tree above. It is not mislabeled as the executed remote commit. The [reviewed workflow](preflight/reviewed-workflow.yml.gz), [observer source receipt](preflight/observer-source-receipt.json) and [ordinary compile log](preflight/ordinary-compilation.log.gz) preserve preparation separately from hosted execution. The [frozen original test source](source/frozen-original-test.java.gz) matches the hosted before-patch hash. The complete original archive retains the exact patch, applied diff, authenticated manifest, and separate patched source copies from before and after the run.

## Original command and limits

The workflow retained the original Python, pinned dependency, native resource, asset and build prelude, followed by exactly one direct invocation of `./gradlew --no-daemon -PfullPackRuntime=true runGameTestServer`. The original build command was `./gradlew --no-daemon -PfullPackRuntime=true build`. There was no retry, test filter, heap override, extra native JVM option, `tee` around native output or Society-absence invocation. The **30-minute job limit**, **120-second fixture wall limit** and **30,000-tick fixture limit** remained unchanged. [Original result](original-result.json); [reviewed workflow](preflight/reviewed-workflow.yml.gz).

The [repository environment audit](repository-environment-audit.json) found no job/ref/source-SHA-dependent red-return setup, seed, readiness, admission, predicate or cleanup in the recorded repository paths. The located ordinary-test use of `GITHUB_SHA` records provenance; other identified uses belong to separate rendered/calibration tasks. This bounded audit supplies no concrete environment-key mechanism for the original failures. It does not cover every external dependency, prove hosted-machine equivalence or establish timing neutrality.

The earlier [hosted read-only diagnostic pass](../phase7-red-return-hosted/README.md) remains a separate non-reproduction. Neither diagnostic replaces the two original failures, and no production fix is claimed by this checkpoint.

## Complete original retention

The unchanged [original artifact ZIP](original-artifact-15714635983.zip), artifact **15714635983**, is **327,862 bytes**, SHA-256 `e3046336cccfaac6bacd9a8af636dfbcb8286fe1bb228a6da03b03f343bad3fb`. All **11 original members** are retained. The [artifact manifest](original-artifact-manifest.json) records their exact sizes, CRCs and SHA-256 hashes. The ZIP includes complete native debug/latest logs, full native XML, source/patch proof and original exit/result records. Its final native XML is present; the collector's only missing-file entry is the optional partial XML.

The complete decoded [original job log](original-job.log.gz) is retained losslessly: 916,592 uncompressed bytes, SHA-256 `ccf1a8f37cb39a94e8cf6c2886464f997cbc2a54b81e868fb25a7693c740c12b`. The collector's original member hashes and all raw/compressed log hashes were verified. No original lines were dropped. The [compression receipt](compression-receipt.json) covers additional compact source copies, and the [retention receipt](receipt.json) hashes every file in this checkpoint.

The [preceding backup receipt](preceding-evidence-backup.json) records the separately completed PR187/canonical-attempt-2 evidence backup. This PR188 checkpoint appends documentation only; it does not alter that evidence, canonical implementation, workflows, assertions or bounds, and it launches no new game or test.
