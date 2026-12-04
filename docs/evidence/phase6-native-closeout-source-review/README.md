# Phase 6 native acceptance corrections

**This is a reviewed source candidate. Complete fresh source, release and activation qualification is still required.** It preserves the current main production source and active alpha.1 pack pin.

Release qualification exposed assumptions in the test connections, native return lookup, fuel checkpoint and rendered rail approach. This change keeps the real engine paths and their original acceptance requirements:

- The test connection replies to the actual outbound keepalive challenge through its original native listener.
- The NPC return lookup uses the original dungeon instance's current exit as the center of its existing search box. It keeps the same size, exact instance filter, actual portal interaction and 4,000-tick deadline. Failure snapshots record the query that actually ran.
- The fuel fixture advances an INSERTED receipt once and retains an already SETTLED receipt for the original held-surplus check. Native payment, physical charge, reload, final release and no repeated burn remain required.
- The rail passenger binds the selected vehicle before input, recovers onto actual support and uses the original supported path with ordinary walking and jumping. Native boarding, ticket ownership, height checks, clocks and deadlines remain authoritative.
- A failed native readiness check can retain bounded existing chunk/ticket state without requesting work or changing its result.

The NPC diagnostic at `27bbf4d5` actually collected the core, then recorded 3,973 empty player-centered portal searches. Native class/resource review supports the stored-exit lookup, but the old run did not measure its exit location or portal suppression. The new source must earn the complete acquisition; the earlier failure is retained.

The modern release run at `6dbf8145` also failed three preparatory entity-readiness guards and one weapon cast. Their precise underlying predicates are unrecorded, and source review supports no further behavior or timing change. Those exact checks remain mandatory. Their separate success at `27bbf4d5` does not qualify this candidate or establish a cause for the old failures.

[The exact source review](source-review.json) records all seven code blobs, original observations, independent reviews, preservation boundaries and coverage limits. Historical originals are preserved on the [evidence branch](https://github.com/anjo7778/Hunters-and-Gates/tree/diagnostic/phase6-source-evidence-20261204/docs/evidence), and the [original27 inspection](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47258802359) contains the verified archives and complete report.

The first candidate (`ad4ab888`, tested merge `b28398bd`) registered only 17 of the 21 required leaves because four original workflows use narrower pull-request path filters. This follow-up adds this review directory to those four existing filters, so delivery, history, currency and Curios checks also run. Each edit adds exactly one 64-byte path line; removing it reproduces the complete original workflow. All job commands, assertions, permissions, concurrency and time limits are unchanged. The seven source-code blobs are unchanged from the first candidate. Any initial-candidate runs remain attributed to that candidate.

The synchronized candidate must pass all 21 required source leaves. Publication then requires the complete source-bound release graph. The actual published alpha.2 JAR must subsequently pass separate 16-archive managed-pack server and Windows install/update/rollback/resync/repair qualification. No placeholder release digest or activation pin is introduced here.
