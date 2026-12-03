# Phase 6 modern fixture repairs and outstanding runtime proof

## Current evidence reconstructed on 2026-12-03

This status was reconstructed after the execution environment reset from the
original reports restored at `61f9a8aa850899b1bca3b346394b35ce9f839cc2`, exact
source records and the retained recovery manifest. New receipt summaries are
marked as reconstructions. Original reports, logs and PNGs are unchanged.
Candidate **0.6.0-alpha.2** remains unaccepted as a combined source; active pack
**0.5.0-alpha.7** and PR #190 head `779595` remain separate.

### Completed components and retained failures

- **Road occupancy:** the reviewed `101069` source, tested at PR merge
  `0af715ad39d7a562304bdc8149dfddf2ac3c70a2`, passed 605 native cases and 402
  without-Society cases. Its [receipt](evidence/phase6-road-native-101069/receipt.json)
  keeps both different trees explicit. The original hitbox sweep and red/dark
  signal controls remain; road-crossing occupancy excludes unrelated arms and
  retains genuine on-path pedestrians. This native proof does not complete
  the generated full passenger journey.
- **Shrine reservations:** reviewed `407ecd30`, tested at merge
  `b9384e6194c13c8b3777b042ec38b5b8e1f19b63`, passed 608 native and 405
  without-Society cases. The [native record](evidence/phase6-shrine-native-407ecd30/receipt.json)
  does not promote the other failed workflow components into passes.
- **Coastal ferry:** exact `1691583ea46067f26e7b07bed8dfb25925b7da05` passed
  the hosted strict ferry job: 179 checks, nine captures, actual paid outbound
  and return travel, the deliberate native pause and original-world save/rejoin.
  [Original report and captures](evidence/phase6-ferry-1691583/receipt.json)
  retain the pass separately from the parallel failed rail job.
- **Earlier combined trial:** `779595` was checked out as equal-tree merge
  `fab23318`. Its ferry stopped at endpoint exploration, normal journeys failed
  the return-train 512 m unexplained-jump assertion, and client rendering
  failed a native portrait/nameplate guard. Native modern passed 839/839;
  without-Society passed 490/491 with the sanctuary accessor failure. All
  remain preserved in the [trial receipt](evidence/phase6-integration-trial-779595/receipt.json).

### Cold-load and rail limits

The successful 169 ferry run used the canonical **8 GiB heap** and the unchanged
**240-second ordinary step watchdog**. Its cold endpoint exploration took
**236.398 seconds**, leaving only **3.602 seconds** of margin. This is a real
completed fixture, not a comfortable cold-load performance guarantee. The
original endpoint timing and ticket reviews are retained alongside that
receipt; no route preloading or relaxed arrival assertion is implied.

The same source's strict rail journey still failed after the disposable
observer drifted/fell while awaiting boarding. Native door geometry and the
clock had valid observations; the exact cause remains unproven. The next
candidate uses ordinary native crouch for the controlled platform wait. Its
full hosted replay at `0b7851a`, [run 47158185570](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47158185570),
is active at this checkpoint. Acceptance remains pending and must retain the original train, route,
ticket, movement continuity, destination and common save/reopen checks.

The later full client at `80a9b81f` passed all three strict verifiers, 3,528
checks and 400 captures after the narrow native-vault metadata repair. It
covers that client component; it cannot substitute for the incomplete modern
rail/air/charter/private-aircraft journey or final combined-source generation
and absence gates. See [client evidence](evidence/phase6-client-80a9b81f/receipt.json).

All historical diagnoses below retain their original scope. Their references
to unexecuted fixture candidates or unchanged heap describe that earlier
checkpoint and do not override the later measured results above.

## Historical records preserved from the restored checkpoint

The sections below retain the earlier implementation and acceptance history.
Their present-tense status, older version numbers, default-off policy and
remaining-gate descriptions apply to those recorded sources; the current
status above supersedes them without changing their original evidence.

### Phase 6 modern fixture repairs and outstanding runtime proof

Two original hosted modern checks failed on PR #183 head
`05738461fe233bff07ff08f79282ada89981d8f3`. Their checkout merge commit was
`280e6a6cf4e02ccf4e4781347c8f43ba9a8efaf6`, with the same source tree
`2c7114b90d50d95f7f1989ba6b6da3aa133cb1d9`. The failures have different
mechanisms and remain separate from the passing native AIR, gate and workshop
receipts.

The original downloaded archives, SHA-256 digests, decoded reports, logs and
watchdog stacks are retained in
[`phase6-modern-hosted-failures-05738461`](evidence/phase6-modern-hosted-failures-05738461/receipt.json).
The candidates below preserve the existing 240-second ordinary step deadline
and 45-minute fixture deadline. Their source checks do not establish a passing
rendered replay.

The v17 canonical main, optional-Society-absence GameTest and client
compilation passed with both candidates present. The original successful build
log is retained beside the failure receipts and is labeled as later candidate
evidence. It does not change the original hosted failures into passes.

#### Coastal ferry: return to native ticks while a requested endpoint generates

The [original ferry job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47067459752/job/144118015659)
expired while exploring only the existing endpoint footprints, before its paid
journey could begin. The terminal server stack waited for a native POI read
inside a synchronous `getChunk(FULL)` call. Actual city FEATURES work continued
until about 15 seconds before the watchdog. No earlier heap exhaustion,
rejected executor work or failed chunk-store operation was found in this
retained ferry log. A terminal stack does not prove a 240-second POI deadlock.

The pinned source explains the large operation behind one request. A FULL
endpoint in an unfinished city enters the original generation coordinator;
the observed domain required 81 FEATURES writers and 625 CARVERS dependency
chunks. This production dependency closure and its canonical ordering remain
unchanged. Native POI reads have higher queue priority than pending background
writes, so ordinary queued writes do not establish the suspected starvation.

The test client now holds at most one admitted endpoint request. It uses the
already present private native request invoker, whose future does not enter
the public server-thread `managedBlock` loop. A unique fixture ticket retains
that exact endpoint at FULL while ordinary ticks continue. Later polls read
only the completed future, require the exact requested position and FULL
status, and then advance the original endpoint queue.

The request set, order, 1,024-request budget and all native generation work are
unchanged. The fixture removes only its own exact ticket on success or failure;
server-side failure cleanup and the actual level unload are additional release
paths. It never cancels the shared original future. A separate read-only
lifecycle review found no concrete ownership or ordering defect. Complete
hosted ferry movement, fare, native arrival, captures and save/reopen still
decide acceptance.

#### Seed 29 reverse generation: allow native unloads before the final full save

The [original seed-29 order job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47067459752/job/144118015127)
completed the forward fixture. Its reverse fixture completed all 238 explicit
FULL requests and all 238 full-height scans, released its fixture tickets,
then entered `saveEverything` in the same server task. The log records actual
Java heap exhaustion during chunk serialization, followed by the existing
finish-step watchdog. The observed high-water visible-holder count was 7,572;
these are native chunk holders, not a claim that all were FULL or ticking.
Sampled heap use reached 4,285,468,048 bytes against a 4,294,967,296-byte limit.

The immediate full save runs before ordinary native unload ticks can drain the
released cold region. This is an avoidable fixture ordering problem; the
retained evidence does not establish that changing it alone resolves every
source of memory pressure. The candidate stages the existing finish step:

1. Finish and retain every original scan, plan identity and native completion
   proof, then remove the fixture's own original retention tickets once.
2. Return to ordinary server ticks. Require an actual later
   `LevelTickEvent.Post`, which follows the native chunk-source tick and ticket
   updates.
3. Observe each original target without loading it. A target either has an
   actual native `ChunkEvent.Unload` and no current FULL chunk, or has a live
   original non-fixture native ticket whose exact source coordinate and level
   cover it under the pinned native propagation rule.
4. Run the same original full native save, then require the same normal world
   shutdown, saved `level.dat`, released plans and closed FEATURES session.

The seed-29 report placed every manifest chunk at least 26 chunks from both
spawn and the initial player; the client uses view and simulation distances
of five. The candidate also handles other legitimate native owners explicitly.
A read-only getter observes the original `DistanceManager.tickets` map after
native updates. It never removes or refreshes native tickets and rejects a
remaining fixture ticket. Original `UNKNOWN` tickets cannot justify an external
owner: the fixture's own FULL requests create those expiring tickets too.
They remain untouched while ordinary native purge/unload proceeds.
Their current coverage also blocks an old unload witness from being reused
while a new request is unresolved. A later actual chunk-load event invalidates
the previous per-target unload witness.
Legitimately retained chunks still receive the final
native save. There is no requirement that the complete world's holder count
fall to zero or to an invented threshold.

The independent comparator requires an exact disjoint partition of the
original manifest into observed unloaded and originally retained targets. It
checks native unload events, elapsed native ticks, original ticket type,
position, propagated level and the absence of missing or foreign targets.
Six Python tests pass, including controls for fabricated native ownership,
out-of-range ticket coverage, retained fixture tickets, missing unload events
and missing native ticks. Explicit UNKNOWN and pending-reload negatives close
the independent review's two ownership/lifecycle findings. These controls validate evidence handling; the
hosted forward/reverse generation and full saved-world comparison remain
pending.

#### Later hosted replay at the preceding d2f3155f checkpoint

The next hosted source replay ran before either candidate above was uploaded.
Its original artifacts are retained in
[`phase6-hosted-d2f3155f`](evidence/phase6-hosted-d2f3155f/receipt.json), including
the exact checked-out tree identity. This later evidence qualifies the earlier
diagnosis:

- Seed 29 completed both independent worlds and passed its original strict
  comparison. Independent re-verification with that source's exact comparator
  found all 238 chunks and 23,396,352 full-height blocks per world equal. The
  earlier heap failure is sensitive to workload and memory; it is not an
  unconditional failure of every final save. This pass does not exercise the
  staged-save candidate.
- The ferry runtime completed both actual paid legs, the real 24-second server
  pause, all nine captures, native receipt reload and normal shutdown. Its
  independent verifier still failed: the shared transit helper unconditionally
  appended the unrelated `journeys.air_pose_math` calibration receipt, while
  the ferry profile requires exactly its two journeys and reload receipt.

For diagnosis only, removing that single unrelated key from an in-memory copy
made every unchanged ferry verifier check and all nine original decoded-frame
checks pass. The original report remains unchanged and rejected. The source
repair now schedules all 54 original A320 geometry comparisons only for the
full AIR journey profile. Ferry and generation-order profiles do not emit that
AIR receipt. The exact three-key ferry verifier is unchanged, and a negative
control confirms it still rejects an unrelated calibration. All 16 ferry
Python controls pass; the corrected source still requires hosted replay.

No additional chunks, route preloading, manual garbage collection, changed
heap, discarded native chunk data, production cache eviction or longer timeout
is introduced by either candidate.
