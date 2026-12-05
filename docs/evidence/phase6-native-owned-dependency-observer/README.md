# Native owned-dependency observation — source author receipt

This package is an observability-only refinement of exact D216. It does not change the native landmark or cold-signal acceptance, and it does not claim that the prior failure was a deadlock, cancelled work, or a production defect.

## Frozen source and purpose

The four-source map is `f390297dd423b7f314c8742b3185c4b17dd2081d`. The final helper is `419f10b24c478b08056392b79614a76c10df41c4`. There are three gameTest replacements and one new gameTest mixin. The fixture classes, production classes, other native observer mixins, property plugin, build configuration, native input pins, ticket lifecycle and cleanup are unchanged. The separate diagnostic workflow is an addition, not a rename or replacement of the original workflow.

The actual D216 evidence exposed a specific coverage gap: the old-check observer retained no nearby calls while an outside call and a native old-data join appeared in the failure snapshots. An outside dependency position is not itself proof of ownership. This patch observes the original center task and its original dependency-holder argument, then admits only the synchronous old-data call carrying that exact context. It does not use an enlarged radius as a substitute.

## Exact native call and arming boundaries

The unchanged landmark fixture arms immediately before its original `raise` invocation. The cold-signal fixture arms at its existing transition immediately before the original ordinary forced-ticket call. Neither ordering proves that no native task already existed before arming. A pre-arm or reused task without a captured normal task return remains unavailable.

A noncancellable `ChunkMap.scheduleGenerationTask` RETURN hook receives the original status, position and returned task. It selects only the original FULL scheduling call whose actual map is the held scope owner and whose supplied position is the fixture center. The native method constructs and queues the task, then returns; its own body does not run generation. The observer performs no task lookup, task request or future registration.

The new wrapper targets exactly `ChunkGenerationTask.scheduleChunkInLayer(ChunkStatus,boolean,GenerationChunkHolder):boolean`. Its actual receiver must be reference-equal to the currently retained original task. It receives the actual holder argument and only labels the original BIOMES or NOISE status. It forwards `original.call(status,generation,holder)` once and returns the same Boolean value. A finally block observes completion and restores observer state; it does not catch or replace the native exception.

The preserved sources establish the synchronous boundary: `scheduleChunkInLayer` calls that holder's `applyStep`; the status winner enters `ChunkMap.applyStep`, then `ChunkStep.apply` calls `doWork` before attaching a future continuation. The biome/noise task evaluates `Blender.of` synchronously, which can call the original WorldGenRegion → ChunkStorage → held IOWorker old-data predicate. The source binding retains complete literal spans and provenance distinctions. Source evidence is not a new installed-bytecode or Mixin-application proof.

The asynchronous region producer is a different boundary. Native `createOldDataForRegion` uses its own asynchronous supplier and later joins scan futures. This patch adds no context propagation or future callback. Shared-worker scan activity remains expressly unlinked to a particular region future unless an already-observed original call itself supplies that relationship.

## Identity, nested scope and retention

Coordinates only select an already-occurring center scheduling invocation. Subsequent task matching uses exact reference identity; the holder is the original native argument. Identity-hash values in output are readable hints, not the matching predicate and not globally unique identifiers.

The current task reference is kept once per existing scope. The first and latest task-return maps and replacement count disclose what was observed. Replacing that reference excludes later entries for an older task. An already-entered original call retains its entry-time task/holder context until that native call unwinds; it is not retroactively relabeled.

The per-thread dependency scope masks both an enclosing dependency scope and the existing old-call scope before admitting nested work. An empty blocker keeps only restoration state, with no unrelated task/holder references. Top-level unscoped work allocates no blocker. The original normal/abrupt unwind restores the previous scopes. Capture failures are counted through the existing observer error mechanism and cannot change original method returns.

A new admitted old check still requires the actual held chunk IOWorker, not the entity-storage worker or a positional match to an unrelated world. The original nearby rule remains exact. The report distinguishes nearby checks, outside checks, owned checks and total admitted calls; overlapping categories are not silently treated as exclusive.

Common context explanation, retained once here instead of in every scalar row:

> Same held owner; task reference matched at entry; actual native holder argument; synchronous call stack only.

Each emitted dependency map retains the actual origin, task sequence, dependency sequence, task identity hint, holder identity hint and phase. The existing actual old-call context binds an original region-factory return to its original join. The new code does not add a native or future-status-read callsite; the baseline bounded observation of actual returned futures remains unchanged.

The registry still has at most two scopes, two held workers per scope and eight current future keys per scope. New references consist of one current task per scope and original in-flight call contexts. There is no separately accumulating history or observer task queue. Context lifetime follows the native call stack; if an original call remains blocked, its bounded context remains on that original stack. Fixture finish unregisters the scope and clears task, world, helper, worker and future references. The original in-flight frame can retain its context until ordinary unwinding; no callback prolongs it.

## Serialization and unavailable states

The unchanged runtime guard rejects any complete record larger than 32,768 UTF-8 bytes or any serialized line longer than 512 characters. Its original unavailable marker and finally cleanup remain. No cap was increased, no field was silently truncated, and an absent diagnostic file is not proof that no native call occurred.

The complete conservative ASCII schema projection in `57d13182eedbd569c14cefb32bac3e998d3cfa7e` is 32,660 bytes, 646 lines, with a longest line of 225 characters. It populates all eight future keys, both worker snapshots and both twelve-frame stacks, all new scalar contexts, and the retained first/latest shapes. Numeric values are deliberately represented by quoted signed-long text, making this projection larger than ordinary numeric serialization. It is a static size calculation, not a runtime record or a universal bound for arbitrary escaped Unicode. Such values still use the original explicit unavailable fallback.

The final compaction removes only repeated static explanatory prose from dependency maps. It changes no actual identity, phase, counter, selection or lifecycle value. Its exact delta is `da47578c74853bcda895361403ba4d29dea6e0cb`. The earlier empty-blocker reference refinement is separately reversible in `3d20768c3b5dbb36c59836808f8967013d87d0ff`.

## Verification and unchanged workflow

The final pure-V8 reconstruction proof is `d720f30f19f4d6974fa4522318a54d92fe75b61c`, with checker `f1da0767745fa1e326ee6c58567972700c11576f`. It passes 1,511 text checks: all 25 indexed spans, all 15 source hunks, the three wrapper header spans in one unified hunk, and 33 complete unchanged helper method/constructor bodies. The original entity-ticking wrapper body is exact. Thirteen native/fixture source identities, eighteen literal spans and four fresh narrow D216 source directories are bound in `e7444952b932422488579e193d68e9f4ab4dd385`.

The wrapper `d606262bfb9b1c91e249c0d800a72b11dd1ae3f7` changes only the name, isolated push branch and concurrency group. Its complete `jobs:` suffix is exactly 7,257 bytes, Git `6b800ac282df75c0c1107a619b84a821da42ec89`, SHA256 `2f504c6ea2c2ded35781c0afce311f9cb61d96d2c58bce45d5181402a68043ee`. That suffix is now actually uploaded and read back; it was previously only a computed identity. All ten declared steps, both existing runtime opt-ins, resources, deadlines, full/absence profiles, strict verification, collector and uploads remain exact.

The client's independent wrapper peer is `baea4a67b1dbd30ea91f3fcfebb84a2df4a8dd92`. The independent source peer is pending at this author snapshot. The external contract remains ready=false, candidate/tree/run/job fields pending. It is metadata, not a workflow bypass.

Root owns the concrete tree, independent tree gate, refs, launch and every original log or archive request. No local JVM, native run, original endpoint request, acceptance change or behavior-repair claim was made while preparing this package.
