# Current Core absence failure after complete log recovery

## Finding

The recovered file log confirms the same five-conjunct tournament-return assertion failure. It does not identify the failed conjunct or contain the existing observer's snapshot, unavailable marker or JSON fields. No gameplay correction is justified by this evidence.

I independently fetched all 21 bounded saved-Git chunks in manifest c0b652d9c78f55de9bf5698592433d3a8224eb38, verified every chunk identity and contiguous extent, and reconstructed exactly 9,740,984 bytes. The complete result matches SHA-256 994a265b5a597c9bcabbd08f1e301b9a10013524e7f75e11d202c0f69e14e5ac and Git ef2d89628bf3bb9ee319a8cea94f1f79bbea7fd9. The unsuccessful direct whole-blob readback was not retried. This is the complete collector-written artifact member gametest-without-society/logs/latest.log; earlier collector scrubbing or UTF-8 replacement is not reversed.

## Actual episode

The native_entity_departure batch of two tests started at 09:05:10.887 UTC. At 09:05:10.923, the LOGGER-based failure reporter logged nativetournamentreturnmovesonlyaftersectiontraversal and its original assertion: “Safe departure restores only the owned return, grants no health and preserves other section occupants.” The stack points to EntityDepartureGameTests.java:109, inside the unchanged finally assertion. At 09:05:47.233–234 the native summary reports 595 completed tests and exactly one required failure, naming the same case. These observations agree with the complete absence XML; the separate full-profile XML passes this case and is not evidence for the absence episode's cause.

The complete file contains zero occurrences of all 16 searched diagnostic tokens: the shared HG_NATIVE_TOURNAMENT_RETURN prefix, BEGIN/END/unavailable variants, report kind, selected snapshot keys, payload-bound and unexpected-directory labels, modern-native-evidence, STDOUT and UNAVAILABLE. All 18 ERROR/FATAL headlines are retained literally. They add no recorded tournament guard operands. Startup or later errors are not assigned as causes from proximity.

## Writer and collector boundary

Exact fixture 4be061794c037345f35c520408aed7abbe61ceac first computes safeReturn with Java short-circuit evaluation: distance, return-tag absence, pending-cleanup absence, no health increase, and original witnesses not removed. It then attempts the diagnostic only if false and asserts that same frozen Boolean in finally. An exception in the diagnostic can therefore be replaced by the same original assertion failure. The observed stack does not prove diagnostic completion or a successful write.

The observer first rereads held objects after the predicate, explicitly labeling its reads non-atomic and post-predicate. After bounded serialization, it writes a sibling modern-native-evidence/<profile>-tournament-return-failure-observation.json and prints BEGIN/JSON/END to System.out. Bound failure, unexpected-directory and caught Exception/LinkageError diagnostics also use System.out. A file-write exception occurs before the success markers.

The separate visible HG_NATIVE_FAILURE uses LogUtils.getLogger().error in current HuntersGatesTestMod dfb780e85dab1487fa76e3613e6c5976aa529807. Seeing that logger record does not establish that System.out is routed into this file log. The examined project build, collector and workflow do not bind the effective native Bootstrap stream redirection or logging-appender configuration. Client's independent routing receipt 7ba692cbfa25f611570bfa35a063a2ca65d0603a agrees: stdout inclusion is not guaranteed by the available source, and stdout exclusion is not proved either.

Core collector 51bfa843c00751b05250c4a5889e7e6470ee90e6 copies the native XMLs, logs/*.log and crash-reports/*.txt under the two known GameTest directories. It does not select modern-native-evidence. The complete original 262-member archive manifest contains no tournament snapshot member. The scrub function a0b8837c2bd983e88f77b5c51f0abb7febec9206 makes five targeted replacement passes for secret values, user paths, email, IP and UUID; it has no line-dropping or tournament-marker removal rule. No additional copy of this same archive can supply a file that was never retained in it.

## What remains unknown

The original short-circuit predicate's actual failed operand remains unknown. The full log provides no distance, return-tag state, pending owner, health comparison or witness removal result for this assertion. It also does not establish whether the observer finished formatting, wrote its separate file or printed to a different output channel. The original Core Actions console-log retrieval remains permanently spent and unavailable.

Existing production restoreReturn removes the return tag even if dimension, finite position, distance or standability refuse movement. Source predicates and the fixture's stone placement do not identify which condition held at the earlier restore. No inference about actual movement, health, cleanup ownership or witness removal follows from the compound assertion alone.

## Authorized next diagnostic scope

Root has authorized a passive diagnostic correction, not a gameplay repair. The concrete proposal is to capture only values returned by the original guard calls, in their unchanged order and short-circuit control flow; explicitly label later unevaluated operands. Preserve the original Boolean, assertion text, held actor and witnesses, one-tick delay, 100-tick bound, production return/cleanup behavior and all cleanup.

Format the bounded failure record from those captured values without native reevaluation. Use the established LOGGER output path for bounded records and retain the exact diagnostic file through the Core collector. An isolated workflow should run the original complete absence profile with original native limits and output custody, separately labeled diagnostic. No native run, ref action or gameplay correction is authorized by this analysis itself.

## Reproducible evidence

- Complete literal log and exact source spans: 284c2724905d80d238613cc01e6bf1bbd056400c.
- Independent static checker: 6f4cfeedc7b77eee8caf6f59627584b00895842a.
- Proof: 4bde786da4bab36094b8b3217c0eac8508662d9f, 400 passing checks.
- Inputs: 83cc53683c8fa46944093214d99e6ea9675dbf86.
- Prior complete XML/source boundary: 8d5e405b46be22b941faf2cb2139808bfe125f94.
- All proof work used saved Git bytes and source metadata. No original, retained-copy or log endpoint, native execution, reader factory or ref was invoked.
