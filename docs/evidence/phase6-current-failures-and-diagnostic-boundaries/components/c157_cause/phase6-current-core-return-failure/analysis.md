# Current Core failure: compound return assertion, cause still unresolved

The current absence profile contains **595 testcase records, 586 unique classname/name pairs, one failure, no errors and no skipped records**. Its only failure is `huntersgates:formation_arena / nativetournamentreturnmovesonlyaftersectiontraversal`. The full profile contains **1,011 records, 1,002 unique pairs, no failures/errors/skips**, including a passing record for that same test. Record counts and unique-pair counts differ because two stage-advancement test names repeat. The collector independently reports 951 passing unit records, 1,011 passing native records and the single failing absence record.

These are the actual head 157af / checkout e364 Core results from run 47501304718, job 145615714735. They do not establish a failure of optional-class loading or transfer a cause from an earlier episode.

## What the failed assertion establishes

The exact 284-byte XML record identifies the assertion reached after the test's original one-tick delay. The native section-boundary check and earlier assertion that the actor had not moved, the tournament departure was pending and the return tag remained present had already completed in this source path.

The failing assertion combines five conditions: the actor is within the original squared distance .001 of the saved destination; the return tag is absent; no departure cleanup remains pending; health has not increased; and both original witness entities remain unremoved. The XML establishes the combined result was false. It does not identify which condition was false or supply the actor's terminal position, health, tag, queue or witness values. The later explicit synchronous-departure assertion and success call are unreached on this failing path.

## Source boundary

The exact current fixture is 4be061794c037345f35c520408aed7abbe61ceac. It retains the original native actor, two native witnesses, one-tick delay and 100-tick test bound. It installs one stone floor block at the saved destination. That setup alone does not establish every safety condition at the later restore call.

The exact production return path in fb059a033900815af2e840c31cce582f92faf576 requires the same dimension, a finite destination, distance below 128² and the original standable predicate before moving. It then removes the saved return tag whether movement was admitted or refused. The standable predicate in 476de68a0b597f9bfac6e6ef6e0145bb6f64f176 requires a loaded/unobstructed translated body, loaded support, no liquid and a sturdy floor. These source conditions are not measurements of this failure.

EntityDepartureCleanup 6fac6258331d6a768b2cd1adbe2effe68f266b73 preserves the held actor and per-owner work in an identity queue, drains after traversal at highest-priority ServerTick.Post, and removes the pending entry after its queued actions finish. Source inspection does not establish the actual failing episode's drain timing or the values seen by restoreReturn.

## Existing evidence to recover

The fixture already emits a bounded `HG_NATIVE_TOURNAMENT_RETURN_FAILURE_BEGIN` / JSON / END record and writes a separate modern-native-evidence JSON. The observer rereads after the original predicate has failed; it explicitly labels these reads non-atomic and post-predicate. It omits earlier restoration load/collision/liquid/support and intermediate actor changes. It may instead emit an explicit unavailable marker if serialization or output fails.

The complete 262-member Core manifest contains no separate tournament observation JSON because the Core collector does not include that directory. Its existing `gametest-without-society/logs/latest.log` is 9,740,984 bytes with SHA256 994a265b5a597c9bcabbd08f1e301b9a10013524e7f75e11d202c0f69e14e5ac, but the first reader omitted it under the fixed 8 MiB selected-file cap. The full-profile latest.log is missing. Thus 14 transported frames and zero aggregate frame omissions recovered 13 selected originals; they did not recover every selected member. The log's ef2d896… Git identity is currently a first-receipt computed identity, not a saved body available to this analysis.

## Decision

No behavior correction is justified from the compound XML. The next discriminator is the already-retained complete absence file log, including any existing failure snapshot or explicit unavailable marker. A separate reviewed retained-copy reader is prepared with the exact known-file identity and an explicit 9,740,984-byte selection under the unchanged 32 MiB overall member/gzip ceiling and 4 MiB portable budget. It preserves the archived collector-scrubbed bytes and cannot restore prior collector transformations or the unavailable native Actions log.

No actor, return policy, health, custody, item, fund, safety gate, delay, deadline or cleanup behavior was changed. No native rerun, original endpoint or ref action was performed.
