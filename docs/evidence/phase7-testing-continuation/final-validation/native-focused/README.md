# Frozen combined candidate: focused native verification

All five requested native cases passed on commit `4e9d4b3b40a5f67e2b2f7b45e29544d65e846b58`, tree `6389cff839cb30979eb8087c48941223183ee7fc`. The native process exited **0** after normal world save and server shutdown. The diagnostic filter selected exactly **5 of 771** registered native tests. This is a focused integration check; it does not establish full native or rendered acceptance.

## Observed results

| Original native batch | Case | Observed proof |
| --- | --- | --- |
| `huntersgates_signal_three_states` | `actualSignalHeadsRespectFullBlockAndEntityTickingWithoutMovingTheClock` | FULL-only chunk remained unchanged for 601 ticks with original whole-chunk block hash; native BLOCK_TICKING updated heads for 601 ticks with marker ticks 0; ENTITY_TICKING then advanced the same marker 600 ticks. |
| `huntersgates_native_timber` | `originalCollectorWalksChopsAndListsFiniteOriginalOak` | Original native collector work, finite sale, conservation and callback controls passed. |
| `huntersgates_native_timber_post_control_isolation` | `postHarvestCallbackSetupKeepsBusyNavigationDenialAndIsolatesNativeControls` | Native unrelated path remained busy after completed original work (`bodyTicks=599`, `pathNodes=12`, `navDone=false`); denial and isolated callback controls passed. |
| `huntersgates_native_landmark_readiness` | `originalLandmarkWaitsBeyondPatienceBuildsOnceAndReleasesItsTicket` | Actual native age 650 before releasing the held future; original builder once, readiness, ticket ownership, saved state, reset and deliberate-exception cleanup all passed. |
| `native_landmark_ticket` | `huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket` | Original builder once with native readiness and original ticket held; 505 native blocks, 2 observed native ticks, 126 ms original managed wait. |

The four test source files are byte-for-byte identical to their respective original/tested revisions. `unchanged-tests.json` gives every comparison commit and SHA-256. Neither annotation budgets nor internal wall limits changed. Each case kept its original distinct batch; the pinned runner completed the current batch before a later test body began, so singleton landmark observers did not overlap. The observed order is recorded rather than imposed.

## Launch and provenance

Gradle preparation finished with exit0 before the native process began. Its exact tasks were `prepareGameTestEnvironment`, `prepareGameTestServerRun`, `verifyGameTestRuntimeIsolation`, and the external capture task. It linked all 140 holders; compilation was already up-to-date after the full build.

`launch-capture.gradle` reads the pinned ModDev `RunGameTask` provider fields that its `exec` method merges before invoking JavaExec. `run-focused.py` then invokes the freshly captured Java executable, classpath, VM arguments, program arguments and configured environment overrides after the build JVM exits. The game JVM kept the same 1536 MiB heap and 2 processor limit; preparation used 512 MiB and one worker. The exact current command is in `run-input.json`. `GITHUB_SHA` was explicitly the frozen source commit; no JVM-option environment override was present. Other executor environment values were inherited, and secrets were not recorded.

A resource preflight required 2.5 GiB available before launch and recorded 2,715,396 KiB available. It is an external startup guard, not a game/test deadline. No timeout, world clock, native tick, ticket, readiness result or production behavior was altered by the launcher. The game directory was absent before preparation, and only the pinned configuration existed when the single native run started.

## Evidence

- `gametest-results.xml` is the untouched native report, with all five exact names and no failures/errors/skips.
- `native.log` is complete native stdout/stderr, including all original proof markers and normal shutdown.
- `observed-native-proof.txt` and `.json` index the relevant lines in that complete log.
- `receipt.json` contains result scope, timings, observations, source/tree identity and launcher provenance.
- `source-inputs.json`, `runtime-inputs.json`, and `prepared-world-inputs.json` record exact input hashes. Every recorded source and runtime input hash was unchanged after execution.
- Captured VM/program args, legacy classpath, Log4j configuration, preparation input/result/log, resource preflight, and launch scripts are retained.
- `RunGameTask.javap.txt` is the byte-identical disassembly retained from the preceding signal proof; both source revisions pin ModDev 2.0.149. The launcher JSON and input paths for this run were captured afresh.
- `files.json` hashes this proof bundle. The disposable saved world remains in the combined build directory, outside this small evidence bundle.

No repository source, test fixture, assertion, deadline, batch definition or native driver was edited during this check. Full native, generation-order and rendered acceptance remain separate gates.
