# Bounded actual admission and rail guide observation

This is an observation-only follow-up to source `0f659e43d14039fa69ce98bfdcc2752faecd570e`, tree `e6fb5c083fe264e3ea1f6c6e157adfec3a6d5ce3`. That source is the sole intended parent. This diagnostic does not change the walking algorithm, admit a rejected passenger, widen a timer, or qualify the integration source.

## Why this observation is needed

The [original 0f failure bundle](../phase6-rail-protocol-0f659e43-failure) retains the actual failed Metro leg-1 platform-height guard and unchanged strict failure. All 74 protocol events were retained without drops/errors. The real car-0 packet reached the server, the existing grouped departure guard refused it, and actual server disembark/client Exit cleared native riding state. The individual false grouped operand and intermediate guide waypoints/invalidation history were not recorded. These missing facts prevent selecting a specific correction from that run.

The original report, collector log and once-fetched hosted log are preserved losslessly. The exact 24-file bundle map, archive member hashes, source bindings and independent client/CI/root reviews remain source-specific. No prior run's cause is inferred from this new instrumentation.

## Frozen source scope

Only three client-test source files differ from the parent:

| File | Exact final blob |
| --- | --- |
| RailPassengerProtocolObservation.java | `c7ab111c9991d0fba4b77ae8e4510ba9b00b44f9` |
| RenderedModernTransitJourneys.java | `69ee539cb66487dc453908b208e4a183b89d9d8b` |
| RailTicketAdmissionObservationMixin.java | `72436487192a08f1359043fcc698c80a9c5258bf` |

The 13-hunk patch `a5ba5eeca5e95495a9d4261b1871a970b4220478` applies and reverses byte-for-byte against the exact parent blobs. The [root source review](root-source-review.json), [final CI review](independent-ci-source-review.json), [final client review](independent-client-source-review.json) and [compiled target proof](compiled-guard-target-review.json) distinguish static clearance from native execution.

Eighteen operation wrappers capture values returned by original admission calls only when those calls execute. They forward the original receivers/arguments once and return the original values. The enclosing original guard call, result, exception flow and short-circuit order remain unchanged. Optional results record presence only. Missing operands remain unobserved; no authority, infrastructure, distance, platform or route query is repeated to reconstruct them. A scoped ThreadLocal capture masks unarmed nested calls and restores the prior observation scope in the original finally path.

Eleven guide observation sites use only the current call's already-held path, index, waypoint, source point, door target, body and original support booleans. They record the original returned plan and actual branch labels. Compound invalidation labels do not identify an unevaluated subcondition. The original door selection, planner, movement decisions/input writes, native boarding timer, server acknowledgement and failure guards remain unchanged.

## Bounds and the final retention correction

The original protocol bounds remain 16 contexts, first 16 events, last 80 events and 128 KiB total final output. Admission capture is limited to 24 fields. Guide capture uses a separate buffer with at most three contexts, first two and last six state transitions, a latest row, one latest nonnull-body row, and first/latest returned plans containing their first at most 32 nodes. Original plan size and node truncation are explicit. Invalidation keys are bounded to 16, and repeated same-phase/waypoint inputs coalesce.

The final helper corrects a concrete observation-retention gap in the reviewed draft: a later bodyless no-door row could overwrite the latest body-bearing observation. It now retains the existing immutable nonnull-body row separately, with its own original ordinal, time, phase and waypoint. It performs no additional read and never relabels that earlier position as a later sample. The other two source files remain byte-identical to the first reviewed draft. Final reviews supersede draft retention wording.

Representative Python payload controls remain below the unchanged 131,072-byte cap. They are not a universal Gson/native-output guarantee. Original terminal cap/error behavior, original runtime result and strict-verifier outcome remain authoritative. Instrumentation overhead is unmeasured. Terminal closure clears the guide buffers along with the existing context/actor references.

## Exact isolated workflow

The added `.github/workflows/phase6-rail-approach-diagnostic.yml` targets only push branch `diagnostic/phase6-rail-approach-20261204`. Relative to the reviewed earlier wrapper, only its display name and exact branch differ. The complete native rendered-journey job remains byte-identical, including its existing dedicated observation flag, original action pins, 90-minute job, 78-minute command, 75-minute fixture, strict verifier and always collectors. The parent diagnostic wrapper is preserved but its distinct branch trigger does not match this branch. All 19 canonical workflows remain unchanged.

The root verifies the complete tree and ordered parent and obtains independent tree review before branch creation. Runtime compilation/injection, actual captured facts and unchanged strict acceptance are separate future outcomes of this exact diagnostic source.

## Current completion boundary

Integration `60b78010071ae6f75c6512a1f1bd585a65ec01c9` still has its original 19 passing and two failed required jobs. The separate ranked-site correction `7b06c002d5c58b86a392e5690a9ce023ad25b698` passed its complete original client workflow and all three unchanged strict replays; its source/evidence are preserved at [checkpoint d801d483](https://github.com/anjo7778/Hunters-and-Gates/tree/d801d483dceb9abdab8724b65af404b5c1e47a65/docs/evidence/phase6-rail0f-terminal-and-site7b-review). It is not part of this rail diagnostic and does not qualify a later combined source.

The final corrected combined source still needs all 21 required jobs, a qualified merge, 12 native release jobs and the separate publisher, actual public alpha.2 bytes, separate 16-archive/schema-3 activation, released-pack server/Windows delivery evidence, and final completion documentation. Alpha.1 remains active; alpha.2 is unpublished and inactive at preparation.
