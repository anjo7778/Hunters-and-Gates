# Forge capture sequence — 2026-12-04

The test fixture now stages three actual rendered framebuffers from one genuine forge strike and publishes their receipts together. **Seven sequence/ownership unit tests passed; final client and native test compilation passed. This correction has not yet passed the full rendered client gate.**

## Original failure and scope

The [original hosted rendered-client job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331344630) tested source `bc1e157a9327c97eef1dd521f00c843641f3f33e` through merge `57bed37be591f5225d4d9ea7cec99818d047a400`, tree `8e9f47892725e94642ad793888520031993d95a1`. It timed out at the original 120-second forge-impact wait. A valid raised frame from hammer `95358fb5-948b-4c60-88b3-5bbcadfece31` was retained at actual age 0, world frame 19,371; no impact image was present. The impact diagnostic counted 3,588 `SOURCE_NOT_DRAWN` rejections.

The complete original result, exact raised PNG and compact audited failure description are retained here. Their hashes match the original artifact. `SOURCE_NOT_DRAWN` is a generic rejection reason: it does not establish which native predicate rejected the frame or why the impact window was missed.

Source inspection found that the old fixture permanently selected its first captured strike UUID. If that strike's impact window was missed, later genuine strikes could not complete the capture. The old capture path also encoded its first PNG and could write a scripted progress report before the next phase. The new code removes those operations from the interval between phase readbacks; it does not claim that the old artifact measured their latency.

## Test-only correction

`ForgeCaptureSequence<P extends AutoCloseable>` has no Minecraft dependency, clock, writer or publication callback. It accepts only the expected phase from the latest actual rendered witness: raised ages 0–2, impact exactly age 4, recovery ages 7–9. Every completed set has one UUID and strictly increasing actual world-frame numbers.

A partial set is retired only after an actual observation misses its next phase or a later unretired strike is rendered. A null/no-draw observation supplies no expiry evidence. Retired IDs cannot restart. At most three payloads are owned, with at most 30 observed/retired identities and 30 retained rejection rows. Exceeding the existing native strike budget fails closed. Rejected fresh payloads remain caller-owned; accepted payloads close on retirement or final cleanup. Cleanup is idempotent and attempts each owned payload once even if one throws an exception.

The client captures immutable metadata from the exact renderer witness before framebuffer readback. It stages the images in memory and runs no forge PNG encoding or scripted report between phases. The original raised wait is one `Step`: its initial report runs before arming, and its single 120-second deadline continues across retries. The impact and recovery saved-check labels remain in the script. The native probe still has 30 attempts at its original 18-tick cadence. Original actor, hand, workstation, camera, attachment, angle, lifetime and ordinary-tick predicates remain in force.

After all three phase images exist, the client validates each framebuffer, writes every PNG and computes every hash. Only then does it add the three receipts to the client-thread screenshot map. Completion refusal removes the group. Image ownership is guarded immediately after readback, and failure diagnostics cannot prevent cleanup. Up to 90 immutable scalar readback records retain phase, strike, ages, actual frame counters, timing and outcome for both completed and discarded candidates; they retain no images and perform no I/O.

Standard capture diagnostics preserve their existing accounting: a considered frame is rejected once, staged and later rejected once on retirement, or counted as the one finally published frame. Incomplete attempts do not set `captured=true` or expose partial screenshot receipts.

## Verification

| Verification | Actual outcome |
| --- | --- |
| Focused `ForgeCaptureSequenceTest` execution | 7/7 passed, zero failures/errors/skips; 0.079 seconds, Gradle exit 0 in 21 seconds. |
| Final combined compilation | `compileClientTestJava` and `compileGameTestJava` executed successfully; process exit 0 in 31 seconds. Its focused `test` task was `UP-TO-DATE`, reusing the original exact-source result rather than executing another seven tests. |
| Existing strict verifier controls | 2/2 passed in 3.457 seconds: wrong actor/timing/repeated forge frames and unbounded/contradictory capture counters remain rejected. |
| Preliminary compilation | A prior integration compiled in 19 seconds. Its log is retained and explicitly does not certify the final cleanup/history revision. |
| Actual rendered replay after this correction | Not run locally; final full rendered CI remains required. |

The unit cases cover a missed A impact followed by a complete B, no-draw preservation, later-strike retirement, mixed identities, reordered phases, duplicate/stale frames, unavailable partial results, exact phase windows, bounded state, non-restart of retired IDs, and failure-safe partial cleanup. The six helper class files loaded by the unit compilation are byte-identical to those produced by both final client and native-test compilation.

`receipt.json` binds the exact source, compiled classes, logs, commands and original artifact bytes. `source-changes.patch` contains the four-file correction against base commit `42ebfb6e3bf6b9716c8c8c601a4df768315936d8`. `source-review.json` records the independent review and verifies that `tools/verify_client_smoke.py`, its existing tests and `addon/build.gradle` are unchanged from that base. Source sharing already existed through `src/testSupport/java`; no production source or build configuration changed.

The final CI must still produce and validate all three real forge images and the complete original rendered acceptance result on the final committed source. Unit and compilation evidence do not substitute for that gate.
