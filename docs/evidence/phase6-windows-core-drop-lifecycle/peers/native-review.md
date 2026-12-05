# Independent original-drop event observer peer

**CLEAR within actor, event, lifecycle, preservation, and bounded-output source scope.** No source change is requested. Hosted compilation, public-listener application, actual event coverage, and the cause of the prior drop disappearance remain unproved.

## Exact inputs and reconstruction

The sole candidate is `addon/src/gameTest/java/com/huntersandgates/test/NativeCoreCollectionObservation.java`, b212dbacd6ddb971b5d91521b9dd4ec0ca058619 (33,630 bytes), against exact db6aa parent helper 23bb3e48335c8dac49041152843f898a2d3f0cbb (21,464 bytes). I independently fetched and rehashed the candidate, patch a4f04e0723af24f2d779677a6ba4404a76529713, indexed derivation 1e6b89cc78094fee501716fcc29acbc1f911fb26, manifest 05610348c87d9b90bbd0b477c0fcab0c826b32a2, and one-file source map d87e6f69219a2b5e8e397eb399af35203dae68ba.

All seven indexed edits and all six unified hunks reconstruct the complete file in both directions. All 24 protected original static methods are byte-identical. Removing the exact single observer bridge from each of arm, finish, and close restores each complete original method. This preserves the original collection, authority, target, return, exception, actor, phase, clock, delay, inventory, movement, and custody operations. This receipt does not substitute for a full candidate-tree review.

Independent checker: aa6a3942389dac80981aa9faf7c517a60d0ecbdc. Exact proof: aadded46ad45f0e29d3bde0dee1b89fefe2a20ef.

## Exact actor and event scope

The existing genuine NPC acquisition Watch is still the sole entry. The new state additionally requires the already-present npcCoreDamageObservation property. The extra arm call occurs immediately after the unchanged damage arm, before returning to the unchanged fixture placement; no fixture or wrapper edit is needed.

The callbacks use the exact held ItemEntity reference. A replacement with the same UUID is ignored. Capture then revalidates the active state, current Watch identity, closed state, creating thread, original Level reference, and the leave event's supplied Level under the state lock (candidate lines 414–430). Removed/dead items remain eligible for leave observation; there is no alive filter concealing the observed disappearance.

Pickup callbacks record the actual supplied Player. They compare its reference and UUID with the already-held fixture player; they do not filter out a different recipient. Unknown original-player context is explicitly represented. The common original identities are captured once. Rows hold only immediate scalar/string/map snapshots, never event, Player, ItemStack, or mutable world objects.

Pre records its current decision, delay boolean, pickup-target UUID, and item state. Post reads the public original-stack copy count and remaining-stack count once each. Neither event is mutated. No inventory scan, chunk lookup, persistent-data getter, target selection, pickup reservation, delay change, item mutation, discard, or forced motion is added.

## Primary API binding and its limits

I independently rehashed all six retained official source files and read their relevant declarations and posting paths at the declared immutable NeoForge revision:

- Pickup event 70c69ac5a34f132214b5bf6fefd389af4f8f7629: original item/player getters; Pre's current TriState; copied original stack and live remaining stack.
- Leave event 68421037a0e46c24fa69bf3a0c83480cdf4986a0 and EntityEvent 20b956e4971e7d272736cdc765bac72c1ba77c42: supplied entity/Level references and tracking-end scope.
- ItemEntity patch 71d2564a7f6dd67dea58bdc981b3ad1658bee539: Pre before the native delay/target/Inventory.add branch; Post after Inventory.add returns true, before take/discard; public getTarget returns the target field.
- EventHooks c0202f84b30303c24e14d41eeebb5f0161c31552: synchronous posting with original item and player references.
- ServerLevel patch 30cdaf00ed7bc897b27e66024ae37422106f68c2: leave posting after onRemovedFromLevel at tracking end.

Binding 81e333581dc92e0e7aa8841d230f933e4d12f8f8 links the version-specific 21.1.259 changelog to a merged immutable official source revision. **It is not a newly extracted installed-class or source-JAR byte comparison.** Current NPC 986d supplies the existing public addListener/unregister usage pattern. Production c678f5e3497408cb8939f076c4404ebe3dd35dad line 149 and existing observation mixin 2a3fce0b26951a6bbd0072a1179729a4e8ecfd7d lines 94–96 bind the already-compiled ItemEntity.hasPickUpDelay()Z call and recorded return. No new native getter body is claimed.

Pre remains event-point state, with later equal-priority handlers possible. Post establishes the supplied player in a native path whose Inventory.add returned true; its live remaining count is still a callback-point value, so the difference is not an independently measured transfer under arbitrary other handlers. Leave alone means tracking ended. The actual removal reason and observed caller stack must support any later classification.

## Registration, cleanup, and exception containment

The three static Consumer instances capture no Watch, actor, or Level. Capture becomes active only after all three registrations succeed. Before the first registration the state marks cleanup pending, so a partially successful registration followed by an exception still attempts all three unregister operations independently.

A previous failed unregister leaves only static listener references. A later arm retries removal before registering new listeners; unsuccessful cleanup leaves the new capture inactive. Finish disables capture under the state lock and attempts unregister before building the report. Close retries incomplete cleanup, reports its bounded status when relevant, and clears the added Level and Watch-state references before the original close body.

Callback, registration, reporting, and added cleanup failures are contained by the new observation paths. Their counters/availability flags are diagnostic, not acceptance conditions. This is ordinary source-level containment, not a claim of recovery from a fatal JVM failure. Existing event/gameplay operations are neither retried nor replaced.

## Fixed retention and complete report bound

Pre/Post/leave retain first and latest successful snapshots within the first 64/16/4 matching callbacks respectively. Match and omitted counts remain explicit; a sole retained event is not duplicated. A snapshot failure is counted, so retained first/latest rows must not be treated as a complete event history.

The first reached leave capture requests one StackWalker walk, inspects at most 25 frames, and stores at most 24 strings bounded to 128 characters. The availability, deeper-frame, and truncated-frame fields are separate. The stack is stored **once**, in the top-level first_leave_stack field; it is not copied into either leave row. It describes that callback's bounded stack after the skipped observer frame, not necessarily the original initiating removal operation.

I independently ran the supplied static ASCII-size projection 20db85bb2218e48796ff929841327c642674d9cc and matched all 25 projected top-level fields to the actual report. The complete supplied shape, with all six retained event rows and 24×128-character stack strings, is **8,079 bytes**, with a longest line of 152 characters and 113 bytes of headroom.

That is a V8 measurement of the stated populated ASCII shape, **not a universal upper bound for every escaped/non-ASCII value or a Java/Gson execution result**. The new record alone uses disableHtmlEscaping, avoiding predictable expansion of constructor angle brackets; the original markers' serializers remain exact. Candidate lines512–515 measure the entire serialized UTF-8 record after all rows, counters, context, and the stack are included, and independently enforce 512 characters per line. Oversize or serialization failure emits the explicit HG_NPC_CORE_DROP_UNAVAILABLE marker without changing the original collection result. No source edit is needed to preserve this distinction.

## Outcome and remaining gate

This passive source is suitable for the reviewed full original Windows diagnostic. It may supply actual recipient/removal evidence, but its success and the old disappearance cause are unknown. Pre-arm events, callbacks after cleanup, capped events, failed snapshots, hard-exit output loss, and explicit payload unavailability remain coverage limits. No Java/native execution, original endpoint, source mutation, ref action, or launch occurred in this peer.
