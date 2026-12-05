# Proposed passive native entity-promotion observation

Status: ready=false; design frozen for root review. No implementation, ref, runtime, original or retained-copy action is included.

## Purpose and source role

The current native checkout e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f, based on head157af49f3f8073843c6bb5a89d70df3dc34ec2a5, failed the original roadside180-observation and residence240-observation guards. The complete current analysis is e810defcc61fc728d384c72743658c940b30a75a; its evidence map is998c1bcbe7296dd8a00c46178824f5298559bc7d.

All19 roadside keys were later FRESH/HIDDEN with their own FULL future completed but ENTITY_TICKING pending. Residence retained10FRESH/HIDDEN,4LOADED/TRACKED and2LOADED/TICKING keys. The missing fact is which stage of the actual entity-promotion chain is pending. Empty shared entity-storage queues do not answer that question.

The proposed runtime source parent is the real combined head157af, not either artifact-reader helper8ca363 or252e76. The root will choose and bind the diagnostic branch, complete wrapper and actual resulting source/tree. Those future identities remain null/pending.

## Exact scope and fixture bridges

Observe only the two failed methods:

- NativeTransportRecoveryGameTests.nativeRoadsideRecoveryPreservesOneCargoBearingVehicleAcrossPaymentClosureReloadAndCollection.
- NativeSocietyCityLifeGameTests.hiddenNativeSectionsKeepCivilianIdentityWithoutAllocationOrChunkCopy.

Use one new helper, NativeEntityPromotionObservation, with exact held GameTestInfo, level and server-thread identity. Keep its flag off by default. A scope begins before the original force/setup operations it must observe.

For roadside, an observer construction scope surrounds the one original Fixture construction. Inside that existing constructor, after its authored chunks set is complete and immediately before its unchanged force loop, a no-throw bridge records that same level and key set. Other Fixture callers have no armed construction scope. Restore construction ThreadLocal state in finally; do not move or repeat construction work.

For residence, pass an optional observation scope only from the exact hidden-sections caller into the existing preparation helper. The other whenResidenceReady caller remains unobserved. Immediately before each existing newly-forced setChunkForced call, retain its already-computed ChunkPos/key. Do not compute or force a new border, include already-excluded keys, or change the existing forced list.

Observe the original boolean results through passthrough helpers around the existing areEntitiesLoaded and isPositionEntityTicking expressions. Each helper returns exactly the supplied boolean. Preserve the existing allMatch order and && short circuit: isPositionEntityTicking remains uninvoked when areEntitiesLoaded returned false. Reset only observer state at the start of that original predicate evaluation, then retain the first actual false key and whether the ticking operand ran. Preserve readyTicks/ticks, original assertions, messages, exception paths,180/240 counts and all other callers.

No new test callback is registered. Close on the existing readiness success/failure/cleanup paths. A separate noncancellable GameTestInfo.finish HEAD observer, matched by exact stored testInfo, releases any otherwise-unclosed references without reading futures or claiming a test outcome. The source-bound native finish body is53fd80e72a8f371c56a5a0aeaec2a33f4fa02a32:226–233. This fallback is disjoint from CI's Arsenal lifecycle component.

## Capture the original chain, without adding work

The native hook set is confined to ChunkMap and ChunkHolder, plus the cleanup-only GameTestInfo hook. No synthetic lambda name, JDK implementation mixin or replacement functional callback is needed.

| Original site | Retained information | Required preservation |
| --- | --- | --- |
| ChunkMap.prepareEntityTickingChunk | Exact map/level/holder argument; original returned entity future | WrapMethod calls the original exactly once; finally restores scope |
| Its original getChunkRangeFuture call | Same parent map/holder, radius2; original returned range future | Mask any nested/unscoped call, preserve mapper and all arguments |
| Original getUpdatingChunkIfPresent within that range | Actual native key and returned holder, including first null | No second lookup; the early unloaded-list branch remains explicit |
| Original IntFunction.apply sites in that range | Actual supplied distance and returned status | Same mapper and invocation; two source sites, only owned radius2 is retained |
| Original Util.sequence(list) | The actual local list's at-most25 future references and original sequence return | Forward the same list unchanged and call the original once |
| Actual entityTickingChunkFuture writes in ChunkHolder.updateFutures | Exact just-assigned field reference | Noncancellable AFTER PUTFIELD observation, two source sites; no setter or replacement |
| scheduleFullChunkPromotion | Exact supplied map, holder, assigned entity future and ENTITY_TICKING target | Same original call once; mask unrelated FULL/BLOCK/demotion work |
| Its original thenRunAsync(Runnable,Executor) | Actual receiver confirmation bridge and original returned delivery stage | Original Runnable and Executor are passed unchanged; no added callback |

A normal source range enumerates25 FULL dependencies. If the original code returns early because a required updating holder is absent, report the actual observed prefix/null result and returned range stage; never manufacture25 inputs.

The actual list supplied to Util.sequence is authoritative for input-future identity. Original lookup/status results are paired only within that same scoped native range invocation, in its source-defined order, with count/order checks. Any capture gap prevents claiming a complete child association. Coordinates are labels from original operands, not substitutes for holder/future reference identity.

The returned entity future is initially a candidate. It becomes the current assigned chain only when the observed original field write supplies the same holder/map/future references. A later assignment or demotion invalidates the old chain and releases its references. A candidate that was never assigned is not presented as current.

The confirmation bridge and delivery stage come from the native call that already registers status delivery. Keeping its returned future adds no callback and no executor task. Existing Util.sequence internal join calls remain inside the unmodified original method; the observer neither adds nor invokes a join.

## Bind the failed key to the actual current visible holder

Capturing an assignment does not alone prove that its holder remains current at failure. Reuse the existing NativeEntityReadinessFailureObservation367b3b8e0e3cad05ef0c0b2660b44ba247c30d44, which already obtains the visible/updating holder and already invokes getEntityTickingChunkFuture once per holder description.

Add a reference-passthrough bridge to that private holder formatter and its two existing callers:

1. Pass the already-held helper/key and whether this is the visible or updating row.
2. Save the one existing getEntityTickingChunkFuture return in a local.
3. Compute the existing future label once, write the original row exactly as before, then pass the same holder/future/label to the new helper.
4. Do not repeat the getter, future conversion, holder lookup, ticket read or any world query. Preserve all original row fields, original getNow inside the old formatter, its call count, original128KiB cap and original file output.

Only the visible-row bridge for the actual first-false original predicate key can select the full chain. Require exact original test/level/thread, holder-reference equality, current entity-future reference equality and the observed native assignment. If any link is missing or replaced, report unobserved/pre-arm/replaced/ambiguous; do not inspect a retained old chain merely because its coordinates match.

At that bridge, snapshot at most30 unique held futures: up to25 actual inputs, sequence result, range result, assigned entity result, confirmation bridge and delivery result. Reuse the existing419f helper's nonblocking state convention: isDone, isCancelled and isCompletedExceptionally only, once per unique reference. Do not call get, getNow, join, complete, cancel or add a callback. The original old-observer getNow call remains the existing call and is not repeated by this component.

Keep the old observer's already-computed entity-future label beside the new later state flags. Timestamp the new snapshot start/end separately. State reads are non-atomic; worker completion can occur between them. A completed-normally future is not asserted to contain a successful ChunkResult.

This refinement is essential: it resolves current reference ownership without any additional native lookup.

## What a result can and cannot distinguish

The original stages provide separate boundaries:

- Actual input future(s) still pending: generation dependency completion is unfinished; no particular IO producer or deadlock is inferred.
- Inputs completed but sequence/range stage unfinished: original aggregation/validation has not completed at those read instants.
- Range completed but assigned entity stage unfinished: original main-thread projection has not completed.
- Assigned entity stage completed but confirmation not completed: original success-confirmation branch is not established; normal future completion alone does not distinguish a ChunkResult error from a racing callback.
- Confirmation completed but delivery stage unfinished: the already-registered original delivery stage has not completed.
- Delivery completed normally, with exact current references: the registered original delivery Runnable finished normally according to its own stage; any mismatch with later entity-manager state still requires careful ordering analysis.

These observations do not prove permanent loss, queue starvation, deadlock, fairness, or eventual completion. They must not be labelled a production repair or a guaranteed failure reproduction. Observation overhead can change an isolated diagnostic's timing without changing any acceptance predicate.

## Bounded retention and cleanup

Proposed explicit caps:

- Two active fixture scopes, exact world/thread/testInfo; ambiguous same-key ownership across scopes is refused.
- The original failure observer's64 watched-key ceiling, using only the fixture's authored key set.
- One current assigned chain per key; at most two owned in-flight frames; no completed-chain history.
- Up to25 input futures plus five stage futures per current chain.
- Temporary child-holder association references are discarded when the original range returns; only bounded current-chain references remain.
- One full terminal chain, selected by the actual first-false key and current reference bridge. Other key rows contain bounded counters/coverage markers, not extra terminal polls.
- A new whole-output cap32,768 UTF-8 bytes; strings bounded160 characters, explicit overflow/cap/capture-error markers. The existing readiness record keeps its original128KiB behavior unchanged.

Current chains are replaced, not accumulated. Record capture errors, cap refusals, missing input lists, early null holders, pre-arm factories, unmatched assignments, original abrupt calls, nested masks and unavailable current-reference bridges explicitly. Do not silently claim absence of work from a zero count.

Observers are no-throw and do not mask native exceptions. Every wrapper forwards original operands once and returns or throws the original result. Finally restores the previous context even on abrupt native exit. Empty masks prevent unrelated/reentrant work from inheriting an owned scope.

After taking immutable scalar/ID/state DTOs, close the scope, deregister it and clear helper/level/holder/future references before serializing/writing. Any already-in-flight observer frame sees the closed scope and only performs its own finally cleanup. Explicit fixture cleanup and native finish fallback perform no future polling.

## Output and shared wiring

Reserved names:

- Helper: NativeEntityPromotionObservation.
- Config: huntersgates.game_test.entity_promotion_observation.mixins.json.
- JVM property: huntersgates.nativeEntityPromotionObservation.
- Gradle property: nativeEntityPromotionObservation.

The direct sidecar belongs in the already-uploaded modern-native-evidence directory, with profile, fixture and exact original fixture-origin in its name. The root will bind final exact selectors/collector handling after source implementation. No new broad log transport or per-tick output is proposed.

The exact shared build baseline is e4172ae4e3eb149f5d0996e7318ea86e73e56ac3. The proposed independent forwarding line in the existing gameTestServer block is:

    systemProperty 'huntersgates.nativeEntityPromotionObservation', providers.gradleProperty('nativeEntityPromotionObservation').getOrElse('false')

The isolated wrapper supplies -PnativeEntityPromotionObservation=true. CI independently owns the arsenalPlayerLifecycleObservation line and flag. Root composes both lines and the two independent config additions into gameTest TOML baseline37c2d3769b1c4aaf84cbd14974fd9f57039f778b. Neither component overwrites the other's shared-file draft. Both properties default false, and plugin plus helper gating must demonstrate that the new hooks are disabled in canonical runs.

No existing GameTest filters, resource options, deadlines, actor setup, native clocks or complete job steps are changed. Root owns the complete isolated wrapper and its later concrete-tree/launch gates.

## Evidence and review gates

Source rationale c108e92af8644c53e9ec7812a3075a6d63a97f75 contains19 exact indexed spans from10 complete saved bodies. Native ChunkMap/ChunkHolder/GenerationChunkHolder/GameTestInfo bodies are individually historical member matches. Util e2b2462c2cee2b3bd71f891d200950daf667aea4 is explicitly contemporary regenerated source from the pinned21.1.259 pipeline, not a historical member or installed-bytecode claim. The historical whole archive remains unrecovered.

Static source proof3e8ebb6ecf2356cb21ddadd90912e58ee60e2102 passes91 checks, with checker56fa9d0d3b33af8a6e979e8d2c13feed1e24db0f and saved inputs a6d418c672d5c2d2c7fac5c259d5ac5aeaebf45f. These checks bind source declarations and design limits only.

Implementation requires root approval of this proposal, then complete exact forward/reverse source derivation, original-call and predicate preservation proof, independent source/ABI/lifecycle peers, full serializer assessment, root-composed whole wrapper and concrete tree review. Expected source-site counts are mandatory application gates, not claims that installed mixins have already applied. No runtime or new original budget is granted by this proposal.
