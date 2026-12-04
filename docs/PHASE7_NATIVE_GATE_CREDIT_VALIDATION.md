# Phase 7 native gate completion credit: diagnostic validation

## Result and acceptance boundary

The corrected test oracle passes the same two native gate cases that exposed the original assertion error. The passing diagnostic records **one native publication, an actual `finishRaid` credit increase from 0 to 1, and credit still 1 after ordinary native token consumption**. Its XML reports **2 passed, 0 failures, 0 errors, 0 skipped**, and the original process/job evidence records exit 0 and successful Gradle completion. The preserved preceding diagnostic remains **1 pass / 1 failure**, exit 1. [Before result](evidence/phase7-native-gate-credit/attempt-2/original/result.json) · [After result](evidence/phase7-native-gate-credit/attempt-3/original/result.json) · [Independent semantic audit](evidence/phase7-native-gate-credit/attempt-3/gate-independent-semantic-review.json)

**This is a test-oracle correction, with no production credit fix claimed.** The failed diagnostic already had the expected persistent credit. Its assertion incorrectly required the temporary completion token to remain queued after native cleanup had consumed it. The passing diagnostic verifies the credit and both valid queue lifecycle states separately.

The clean integration is commit `b9c967bb54dd76fd172a5b6e9f4896c7bf9f3a3f`, tree `509c8e9cbae4b0e7064d73bbd4d809d931b575d8`. These diagnostic results are **not results from that integration commit**. Its required CI matrix and the full transport acceptance remain pending. This document does not declare Phase 7 complete. [Clean integration source mapping](evidence/phase7-native-gate-credit/clean-integration-source.json)

## Exact source and run mapping

| Evidence | Before: original queue oracle | After: corrected credit oracle |
|---|---|---|
| Workflow run | [47204047728](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47204047728) | [47206962628](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47206962628) |
| Job | `144603215408` | `144613678191` |
| Remote commit | `0cca9c9363ad7eeb7d7401eb10c853a5d3eb1c71` | `b6e6f4ad310f4e974103332e2e4f6de11f3d6aa8` |
| Exact tree | `605d508c72d2b47fe051305f594ad78b32a1c44d` | `ee998b046f2dee9bbb6837682ac7e20a34d6373d` |
| Same-tree local commit | `f9ba035fd0990c8f1ffd61289cd6bbd7f8961a0c` | `54069d33e82615740c82bedb6f0460c33381e951` |
| Artifact | `15771429985` | `15774746945` |
| Native result | 1 passed, 1 failed | 2 passed |

Both jobs selected the same two test identities from 773 registered cases:

- `nativesurpriseredgatepersistslockoutandreturnsonlyafteractualbossdeath`
- `nativecompletedreturnremainscreditedafteroriginaltokenconsumption`

The actual 20 mod ID/version records, selection expression, and official VM, program and classpath argument files match between the jobs. The independent audit authenticated the original compressed/plain files and all 16 recorded source inputs. Between the diagnostic source trees, the only changed paths are the gate test and the workflow matrix, which was reduced from `modern-cadence, full-city` to `modern-cadence`; the selected profile's launch inputs stayed unchanged. [Before verification](evidence/phase7-native-gate-credit/attempt-2/verification.json) · [After verification](evidence/phase7-native-gate-credit/attempt-3/verification.json)

## What the raw witnesses establish

The real-cadence case returned through the original native portal at gate tick 39 and actual entry age 35 in both runs. It waited for that existing cadence; it did not change clocks or invoke the consumer. The relevant native log sequence is:

| Witness | Before | After |
|---|---:|---:|
| Publication world tick | 144 | 120 |
| Actual `finishRaid` HEAD profile total | 0 | 0 |
| Actual `finishRaid` RETURN profile total | 1 | 1 |
| Original consumption world tick | 145 | 121 |
| Gate tick at consumption | 40 | 40 |
| Current profile at final validation | solo 1, party 0, total 1 | solo 1, party 0, total 1 |
| Final native token queue | Empty | Empty |
| Return distance squared | 9.25 | 9.25 |
| Real-cadence outcome | Failed old queue-present clause | Passed corrected oracle |

The actual consuming event class is `net.neoforged.neoforge.event.tick.EntityTickEvent$Post`. Publication and settlement counters are each exactly one. The before run's failed snapshot is original native log line 427; the after run's successful validation snapshot is line 431. Both record the cleared session, removed participant and instance, returned overworld position, and unoccupied gate. These are raw counter and state observations, not conclusions based only on a logged success flag. [Exact original key-event lines](evidence/phase7-native-gate-credit/raw-key-events.txt) · [Complete derived witness set with original lines](evidence/phase7-native-gate-credit/attempt-3/gate-independent-witnesses.json.gz)

The after run's natural companion supplies the other valid state: publication and settlement at world tick 59, validation at tick 60, persistent credit 1, the unique token still queued, the original gate still present, and zero consumptions. The corrected oracle passes both cases.

At the consumption wrapper callback, the native queue field can still contain the token: the original caller has not yet assigned the returned string. The evidence keeps `queueFieldAtCallback`, `queuedCallBefore`, and `queuedCallAfter` separate. The original removal returns an empty queue, and the later final validation observes the actual field empty. This ordering is not a failed consumption.

## The test correction and retained assertions

The original final `cleared.contains(gateId)` and string-uniqueness clauses treated the consumable queue as permanent completion history. Their replacements require:

1. Exactly one real publication of the same gate's unique token.
2. Exactly one actual native `finishRaid` HEAD/RETURN pair, with profile credit unchanged from the journey baseline at HEAD, increased by one at RETURN, and still increased by one at validation.
3. A consistent native queue state: either no consumption, one queued token and the same live gate; or exactly one observed original `EntityTickEvent.Post` consumption, no queued token and the removed gate.

All original physical/session return clauses remain: the player must be back in the overworld without the active-gate session; `dungeoning` must be false; the instance tag must be empty; the player must be removed from participants; distance squared from the original return origin must remain **less than 100**; the saved native instance must be absent; and the gate must be unoccupied. The preceding real encounter-death, red-lockout release and single native return-portal checks remain. The red fixture's **30,000 native tick / 120-second** limits are unchanged. [Diagnostic correction patch](evidence/phase7-native-gate-credit/gate-credit-oracle-correction.patch) · [Clean integration source mapping](evidence/phase7-native-gate-credit/clean-integration-source.json)

The test observers attach to the original native operations: publication at `markGateCleared` TAIL, settlement at `finishRaid` HEAD and RETURN, and consumption around the original `GateCompletionTokens.remove` invocation. The consumption observer calls the original operation once and returns its original result. These hooks record evidence; they do not grant credit, replace token removal, or schedule native cleanup.

## What is excluded and what remains open

An earlier artificial diagnostic invoked the original consumer directly at publication. That experiment is separate from this before/after comparison: neither selected case took its forced branch. The clean six-file integration excludes the artificial test, its force flag/state, and the direct `IsGateClearedProcedure.execute` call entirely. It adds no diagnostic selection filtering or timber instrumentation. It retains the natural case, the ordinary native-cadence regression, and the gate observations. [Clean integration source mapping](evidence/phase7-native-gate-credit/clean-integration-source.json)

These observations establish the reproduced queue-oracle failure. They do not establish the credit counters of the earlier full CI gate failure, which lacked this credit witness. The separate original city/timber failure also remains unresolved: its later 714/714 diagnostic did not reproduce it. This package does not include the full-city artifacts or claim that failure is fixed. [Separate full-city verification receipt](evidence/phase7-native-gate-credit/limits/full-city-verification.json)

## Evidence package

[MANIFEST.json](evidence/phase7-native-gate-credit/MANIFEST.json) inventories the compact package and its SHA256 hashes. It contains unchanged original compressed native/job logs, XML, result/source/process receipts, launch arguments, acquisition and source/runtime verification receipts, the sealed independent semantic audit, exact diagnostic source files, and selected untruncated original witness lines. The original artifact ZIP hashes and CRC verification are retained in the acquisition receipts; the ZIPs are not duplicated here.

The copied seal inventories describe the larger original evidence folders. This package intentionally contains a documented subset, so those inventories can reference files outside the package. The package manifest identifies every included file and its provenance. Original failures remain failed; original bytes are unchanged. The clean integration's required CI and full transport result must be evaluated separately.
