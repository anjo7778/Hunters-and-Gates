# Presence candidates require existing completed FULL data

This two-file production correction is prepared against exact source7bffa218beb0731a061711d7f33fb78bca28f635/treeeb93802788290244bbd828dc177cac9c4586bbc6. It addresses the source path actually observed in the AIR deadline stack: HunterPresenceManager synchronously requesting chunk data while testing an ambient spawn candidate. It does not claim the full flight deadline is repaired.

## Exact change

The existing optional-Society HunterPresenceManagerMixin receives two small guards. Immediately before the one native getHeight invocation in findDryHunterSpawn, the first guard reads the actual selected x/z locals7/8. If that column has no already-completed existing FULL result, it returns the method's native null result. The second guard leaves the original null level/feet predicate intact, and returns false before a direct isDryHunterSpawn world read when that column is unavailable.

NativePresenceChunks reads only the existing visible holder and its existing FULL future through getNow(null), followed by ChunkResult.orElse(null). Missing holder, incomplete/null result, failed ChunkResult, cancellation and exceptional future completion are unavailable. Only CancellationException and CompletionException are caught. It requests no chunk, ticket, asynchronous work or future completion, and never joins or waits.

The loaded path continues through the original method body, with original native height/fluid/block/shape checks and return values. No native loop is copied. No terrain value, RNG draw, actor, profile update, authority approval, deadline or clock is introduced. Existing Society config/requiredMods and all previous mixin methods remain unchanged.

## Native fallback and limits

The complete pinned manager is recovered as class4b98896465f475c6f25bb98e9acf8e04666c3c87 and reversible full javap view9c0bb9bcbe14f2904dd7ce57db4a80cc8c539659. Complete literal method selections and exact offsets are retained with this package.

The center finder returningnull causes native assignment to return0 before its direct presence-field writes. A member finder returningnull skips that member and retains earlier successful members. An ambient anchor-repair finder returningnull causes the native spawn method to returnnull before addFreshEntity/UUID binding; native reconciliation retains the existing anchor for its ordinary retry. The native provisional entity creation already precedes validation and is not added or duplicated here.

The first unavailable evaluated candidate aborts the remaining attempts for that finder invocation. Only the already-consumed RNG prefix and actual candidate values are preserved; unvisited or later RNG results are not claimed identical to a blocking run. Native200tick maintenance and40tick reconciliation remain unchanged.

All direct dry-test positions have the same X/Z column, but collision-shape implementations and native noCollision may query other positions. This correction does not claim all external geometry callbacks are nonblocking or that completed FULL availability establishes entity-ticking/admission.

## Validation

The full two-file/four-hunk patch reconstructs and reverses exactly. Removing only added imports and guard methods recovers the complete original mixin byte-for-byte. Actual pinned native descriptors, the one getHeight offset110 and x/z LVT lifetimes are independently bound.

Client peer240c343fbb931529577585319f194e492f2570ea and CIpeer2eb6d833dcc0fc8062c0c71008fb9f7edef948a3 are clear on the unchanged frozen sources. Source preservation checks are V8-only. No local Java, JVM, native test or new original evidence request was performed.

Official MixinExtras documentation supports immutable @Local capture by LVT index: https://github.com/LlamaLad7/MixinExtras/wiki/Local . No pinned Local.class implementation is newly claimed. Exact local selection, optional absence behavior and application remain hosted compiler/Mixin/runtime gates.

Java21 getNow exception behavior is documented at https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html#getNow(T) . The retained native public getter excerpts and already-executed external-package API usages are separately bound in the source review.

The new source remains unqualified until authentic hosted compilation and the required native/source gates complete. Existing original Windows/Linux/CORE/AIR outcomes remain separate.
