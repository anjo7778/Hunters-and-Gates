# City food checkpoint restart: published-source CI

**The published restart increment passed its actual two-process CI job and an independent reread of the original uploaded evidence.** This report qualifies head `60c6eb788c10548dd23f230586fdbd39e3a3d96e` and its tested PR merge `5a66309b5718234bbcae2f9b4ec65276c631fc87`. It does not qualify later save-failure additions.

Snapshot: **2026-12-08 11:22:21 EST** (16:22:21 UTC). [The machine-readable record](checkpoint-restart-ci.json) retains exact source identities, artifact/report/native-file hashes, process details, case counts and the observed workflow snapshot.

## Exact published source and original evidence

| Identity | Value |
| --- | --- |
| Published head | [60c6eb788c10548dd23f230586fdbd39e3a3d96e](https://github.com/anjo7778/Hunters-and-Gates/commit/60c6eb788c10548dd23f230586fdbd39e3a3d96e) |
| Tested PR merge | [5a66309b5718234bbcae2f9b4ec65276c631fc87](https://github.com/anjo7778/Hunters-and-Gates/commit/5a66309b5718234bbcae2f9b4ec65276c631fc87) |
| Head-to-merge comparison | One merge commit ahead; **zero changed files** |
| Addon workflow | [Run 48086447657](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657) |
| Restart job | [147548388626](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/job/147548388626), passed |
| Original restart artifact | [16187622976](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/artifacts/16187622976), 3,113,983 bytes |
| Restart ZIP SHA-256 | `935a42f411a29840dfc965c889a0f5b76c1c688c313ad001b27b9c752a7eb828` |

The host and both native reports identify the tested merge directly, with **`source_mode: exact_committed`**. Their eight changed source files match the published head and the prepared manifest. An independent CLI check used immutable verifier sources taken from the published commit, required that exact merge and Linux, and accepted the copied artifact. Its result equals both original CI qualification outputs.

## Actual interruption and automatic recovery

The first JVM, PID **3207**, completed and checked the native checkpoint at tick **801**, then halted with **73** before supplier acknowledgement. After retaining and rechecking the original files, the host opened the same world in PID **3304**. The second JVM reopened at tick **801** and exited **0** after recovery. Neither process timed out; their observed wall durations were **45.360** and **51.571 seconds**.

The original driver `0545e260-0f6b-497e-b7f6-014c1342acb1` loaded once from disk at tick **803**, exactly at its saved position. It walked **1.548961 blocks** before the normal helper attached at **822**. Continuous evidence covers **1,419 ticks**, with **1,418 server Post observations**, **31.843341 blocks** walked after reopening and maximum displacement **0.228001 blocks per tick**. The original movement limits and 20/200-tick cadence remain intact.

| Shipment | Admission | Physical arrival | Receiver first observed saved | Supplier ACK first observed saved | Physical return |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 201 | 269 | 801 | 1001 | 1108 |
| 2 | 1201 | 1263 | 1801 | 2001 | 2105 |

At the interrupted checkpoint, source/shop bread is **8/24**, with a **32-Credit** receiver payment and its exact supplier invoice still pending. At completion, bread is **0/32**, both supplier acknowledgements occurred once, receiver food payments total **64 Credits**, and no shipment or invoice remains pending. Total money stays **1,001,100 Credits**, including the exact pending invoice at interruption and actual accounts after completion. Ordinary wages and the internal non-food replenishment transfer are reconciled. The following **220 ticks after the second ACK** produce no replay.

All nine interrupted and nine final native files pass independent verification. The exact **91-entry** forced-chunk set survives recovery; only normal successful GameTest completion clears the vanilla `Forced` array. The final verification finishes at tick **2221**. This remains the declared full-checkpoint experiment, rather than an interrupted-write or power-loss test.

## Passed native and main CI gates

| Check | Result |
| --- | ---: |
| Restart rejection controls | 17 passed |
| Dedicated launcher compilation and preparation | Passed |
| Native resumed XML | 1 passed; no failures/errors/skips |
| Independent exact-source artifact verification | Passed |
| Main unit XML | 1,500 passed |
| Main full native XML | 1,180 passed |
| Main native XML without Society | 699 passed |
| Required Society cases | 193/193 passed |
| Current city-profile native XML | 1,221 passed |

[Main job 147548379524](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/job/147548379524) passed collection, retention, packaging and uploads. Its [original artifact 16183528010](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/artifacts/16183528010) was downloaded and its ZIP digest verified; unit and native XML counts were parsed independently. It contains the complete **20,005,354-byte** full native log, SHA-256 `4b3458c2170ae5df14973bc6a3af5f80b81154452d11b541581eaf822390075f`.

The enabled and disabled food-cycle jobs, all four native food profiles, rendered food, and the three observed native currency profiles passed. [Compatibility run 48086447684](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447684) and [packaged parking run 48086447780](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447780) also passed.

The exact previously failing winter case, `briefHeatAndExitBetweenWinterPulsesResetShatterBuildup`, passed in the current [city artifact 16181554766](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/artifacts/16181554766). This establishes a successful current observation; it does not diagnose the historical failure.

## Remaining workflow observations and qualification bounds

[Rendered-client job 147548382392](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/job/147548382392) failed before a world opened, while scrolling the creation-world mastery list: **`Native list could not reveal settings control: Balanced`**. The original [artifact 16180514988](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/artifacts/16180514988) records 601 rendered frames, zero world frames and the failure at `RenderedClientSmoke.java:3909` through the plan at line 474. Gradle returned zero; the evidence verifier correctly rejected the failed native result. This is a different observed boundary from the preceding head's caster-screenshot timeout; its physical cause and causal relation to changes are unproven.

A subsequent review of the original [native-modern artifact 16187463143](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48086447657/artifacts/16187463143) verified its ZIP digest and parsed **1,298 native cases: 1,296 passed, two failed, no errors or skips**. `unpaidDirectExecutionCannotEarnIronCertificates` failed its original melee-opportunity observation; `monsterIntelligenceDodgesPaidBeamThroughOrdinaryNavigation` failed to observe the expected delayed dodge intent. The complete original assertion messages and file hashes are recorded in the JSON supplement. Their physical causes remain unproven.

At the recorded job snapshot, rendered-journeys and legacy-wallet-with-bank were still running and the overall addon workflow remained in progress. The connector returned the first job page, and this report makes no exhaustive-workflow or release-pass claim.

The restart proof covers the original commissioned scene and one explicitly completed checkpoint under the full Society/city/transport preserve-baseline profile on **Linux/ext4/Java 21**. Real save failures, interrupted writes, hardware power loss, Windows and Lightman-bank restart providers, generated-city admission, regional freight and performance remain separate qualifications. The local pilot remains disabled by default and PR #301 remains draft.
