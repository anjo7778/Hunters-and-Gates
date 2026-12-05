# Independent source peer: bounded observation before the first rail rider input

**Verdict: CLEAR for source composition and a separately authorized hosted diagnostic.** No source revision is requested. This is an observation change; it is neither a gameplay correction nor evidence that the earlier metro failure has been repaired.

## Exact reviewed source

| Path | Final Git blob | Bytes |
| --- | --- | ---: |
| addon/src/clientTest/java/com/huntersandgates/test/client/RailBoardingControllerObservation.java | 5ec8fcef1238577d08e899420fa7e8dca94e80b6 | 31,775 |
| addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java | f14036dea84663e9c38dd83cbbaea23a77581dd4 | 165,831 |

The source episode is c5526fa75a0f7e34846b0f512a47be13b93b1da6. The Transit baseline is 48c24b1671b01ea92fdc3a420f92bc0c83766e48. The helper is derived from the separately proposed thread correction 70588b5b9351d49b1c4da0ca257b5d70f1d1315f, itself derived from the executed helper 2df0418a150d7c4fb1a154fd1a015adc22fca466.

The complete 25-span derivation 2ca281d1797d5657896eed7c032b1adbefd5e5a1 reconstructs both whole files in both directions. The separate 12-span correction 40082dd0d1f49865c8fd7be11fb1b779bf167f4e reconstructs the final pair from the superseded ca48f59a/e5a2987d pair. The inherited thread derivation 1ceea2a3c9c414dbd4595ec093d66093115fc350 contains three sequential indexed spans; its full forward and reverse reconstructions also pass. Superseded sources are evidence inputs only.

## Original behavior and Java call boundaries

The independent checker removes only the new observation taps, the observation try/finally, return markers and six inert grouping pairs, then compares the **entire** rider method with the original, preserving strings and all non-whitespace tokens. The complete original resource callback, including its three internal returns, is also byte-identical. All 13 outer return sites retain their original conditions and order.

The original offset getter is called once. Its three right() calls, two right().left() calls, one leftInt() call and all three existing leg.vehicle evaluations in this method remain in their original order. The getter's actual argument now passes through riderRequested(trace, leg.vehicle), which returns that already-evaluated long unchanged. There is no second field read. The earlier Frame.requested value belongs to the earlier isRiding invocation and is used only as a comparison scalar; it is not substituted for the getter argument.

The added primitive taps return either their original primitive value or an unconditional true marker, and contain observer failures. The original method has no new catch and no new synchronized region. Its finally invokes a no-throw observation completion path. Native calls, model callback, keys, crouch, player yaw/pitch, selected path, timers, request bound and receipt calls remain intact.

The first-forward observation occurs after the original keyUp=true, keyJump=false and request increment. It occurs before the original receipt and method return. Consequently, its frozen incomplete=1 is intentional: a later normal return or exception is outside that frozen record. It must not be reported as a normally completed rider method.

The changed private method has one caller, updated to pass the existing scalar Frame. The existing frame-building method returns that same token after complete(); disabled, refused and failed paths return null. Frame and RiderTrace have package visibility in the same Java package as Transit, and their observation methods are static with the matching primitive signatures. Hosted compilation and application remain separate gates.

The checker confirms 85 other complete matched Transit declarations and 27 existing helper declarations remain exact. That includes the original deadline-related controller methods, nativeWait, posture work, path/input logic and the whole publication/refusal implementation.

## Ownership, lifetime and bounded retention

The inherited thread correction binds only after the original watchdog publication slot accepts a step. The unchanged WorldSmoke tick/armNextStep path supplies that call from ClientTickEvent.Post; it is not bound at mod construction. Once bound, a foreign thread is rejected before it can replace the step context. Exact owner, step object, step sequence, active deadline and current thread checks remain required at capture and completion.

A prefix begins only from a completed original local-check Frame with an evaluated true result in an already admitted context. Its row ID refers to that context's first retained normal local-true row. The new data are a later aggregate linked to that row, not values sampled at the row's original time.

There remain four admitted contexts and six role rows per context. Each prefix has fixed counters for 13 returns, eight scalar stages and three normal-null-argument categories, plus one latest immutable scalar row. Entry/counter bounds stay at 131,072. No actor, native pair/vector, world, future, path, model, Throwable or new callback is retained. The transient token holds only scalars and helper-owned context references.

The three null categories require a normally returned null offset and a captured getter argument: zero; nonzero equal to this call's earlier local-query argument; or nonzero different. An unexecuted or unavailable argument is explicitly false/null, never zero. Stage aggregates commit on observation completion or first forward. Rejected/stale/closed/partial observations cannot establish absence. An observation error can leave an incomplete prefix and suppress later prefix capture; this is an evidence limit, not a native failure.

Frozen publication remains an immutable JSON string in the existing pure watchdog slot. No original native operation runs under its lock. Close and stale-completion behavior remain exact. New nanoTime values are helper observation points, not native instruction timestamps or a causal latency decomposition.

## Complete output projection and limits

The full source-derived projection 2539c0d898de29dbcef996456dddf6360d5853fe is independently replayed from script 97399be7f41235f96d0c348fa6a48738b4596e8b and the complete inherited projection 82e7dfd07a65ba33d8023e74e77881fd35d0f715. It preserves all 24 old rows and adds four complete new prefixes. No inherited row or role is reduced.

| Static width case | Conservative component bytes | Conservative line width | Result |
| --- | ---: | ---: | --- |
| Four full prefixes and all 24 ordinary ASCII rows | 65,459 | 364 | Fits |
| Pending prefixes | 63,851 | 364 | Fits |
| Abrupt prefixes | 65,351 | 364 | Fits |
| Unentered prefixes | 62,807 | 364 | Fits |
| Escaped inherited text stress | 92,435 | 380 | Explicit refusal |

The first case adds 65,437 actual parent JSON bytes and has only **77 bytes of conservative reserve** under the unchanged 65,536-byte guard. This is a complete field-union width model, not a universal fit guarantee or an observed runtime history. Wider inherited values or escaping can still trigger refusal; the stress case emits a 444-byte explicit refusal. The unchanged 512-character line limit and 256-unit/32-fragment limits are retained. Existing separately bounded posture copies stay outside this scalar subsection.

## Durable independent proof and scope

- Reproducible checker: b1b3b58027d23139e6901d1a326ac81ae58119da
- 518-check proof: 1a589a4189c4d206b4215c8e3154f7d4bf9bf215
- Complete input manifest: 9dcc32528c7713ae31ffda8675f64eec5f9da8c6
- Eighteen exact literal/source spans: 3b1b2810cc72d5584b49d89787541fe866e28507

All four artifacts and this review are saved as immutable Git blobs and fully read back. The checks use complete saved source bodies and static text-width models. No original endpoint, report-parser invocation, JVM/native execution, source mutation, ref update or launch was performed. Actual candidate tree composition is a separate peer gate, and the original failed episode remains a failure.
