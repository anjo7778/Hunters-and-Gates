# Final Judgment integration status on the newer Authority base

The Final Judgment choreography and its exact-source A2 full-client proof are complete. **PR #201 remains blocked by current merged-source CI failures.** No merge or release is claimed.

## Accepted choreography

[The saved A2 proof](hosted-a2dcbfe5/README.md) records 5,578 checks, 650 screenshots, all four original Authority roots and ten additional mobile-victim frames. The complete downloaded artifact passed independent verification. Twenty original Sans PNGs, the full original report and the client log are retained.

## Newer merged source

The live Authority ref advanced to `e0115e0efe2bd53c6899655f4cf84148a2888292`. [PR workflow 47244150790](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244150790) tests merge `26d0c5e8fadb121aeea079c677bde6375d74b3ba`, whose parents are that Authority commit and A2. Its tree differs from the accepted A2 tree. The PR response's older base SHA was stale; the Git ref and merge parents establish the actual source.

| Current merged build evidence | Result |
| --- | --- |
| Java unit tests | 987 passed |
| Final Judgment native cases | All 19 passed: 4 environment, 7 motion/lifecycle, 6 paid-controller, 2 gravity/ceiling |
| Complete main native suite | 1,044 passed; one arena-readiness failure |
| Without optional Society | Not run after the native failure |

The build failure occurs before the population fixture creates its cohort: only 9 of 25 required chunks were ready after 2,000 preparation ticks, which elapsed in 2,287 milliseconds.

The city job failed its native prerequisite before rendering cities. Its 1,086-case report contains four failures: the same population readiness boundary, a cold signal entity-chunk readiness boundary, an Arsenal cast that paid no mana or produced constructs, and a warhammer observation with two actual donor hit rolls and no successful roll.

The Arsenal message's `outcome=8` is encounter progress, not a cast rejection code. Its specific refusal reason was not recorded. The warhammer evidence establishes two native misses, but not why only two hit checks occurred within the window. No speculative changes to native gameplay, hit accuracy or assertions are justified by those records.

All four cases passed in exact Authority e011's 1,030-case native build. Its cityRuntime baseline was still queued at comparison. These failures therefore cannot be dismissed as established baseline failures or infrastructure failures.

## Concrete next work and execution blocker

Pinned Minecraft requires radius-two FULL chunk dependencies before a chunk becomes entity-ticking. The population fixture explicitly prepares only its 25 forced arena chunks. The existing tournament fixture already handles the finite dependency union. A narrow candidate is to use that established preparation pattern: 81 FULL dependency chunks, the original 25 forced tickets, unchanged readiness predicates and unchanged gameplay/cleanup assertions.

That candidate **has not been applied or tested**. The execution environment disconnected and the first preparation command was rejected before it could start. The accepted feature source remains A2. Resume with a focused native validation when execution is available, then address any remaining city-profile failures from actual diagnostics.

The current PR remains draft. The successful A2 client evidence is preserved on the separate verification branch and does not cancel or substitute for current integration checks.

See [the structured status and artifact digests](integration-26d0c5e8.json), [PR #201](https://github.com/anjo7778/Hunters-and-Gates/pull/201), and the [current integration workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244150790).
