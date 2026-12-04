# Phase 6 modern fixture repairs and outstanding runtime proof

## Current evidence — 2026-12-03

Candidate **0.6.0-alpha.2** remains unaccepted as a combined source. The active
pack is **0.5.0-alpha.7**. PR #190 head `2978b98c` and its executed merge
`f9182fa8` share tree `8d513c2ae5ea43ff0ee097f210125e3af34fdb73`. The original
[combined powers run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180)
finished with failed build packaging, native modern, client and full-journey
leaves. Its city/generation controls and coastal ferry passed. See the
[current acceptance ledger](PHASE6_NATIVE_COMPLETION_STATUS.md) for each gate.

### Native repairs and separate replay evidence

- **Road occupancy:** reviewed `101069`, executed at merge `0af715ad`, passed
  605 native and 402 without-Society cases. The [receipt](evidence/phase6-road-native-101069/receipt.json)
  preserves both different trees. The original hitbox and red/dark signal
  controls remain; crossing occupancy excludes unrelated arms and retains
  genuine on-path pedestrians.
- **Shrine reservations:** reviewed `407ecd30`, executed at merge `b9384e61`,
  passed 608 native and 405 without-Society cases. The [native record](evidence/phase6-shrine-native-407ecd30/receipt.json)
  does not promote other failed workflow components into passes.
- **Native modern wallet observation:** combined f918 failed one of 846 cases
  at the Tanker mace compound funds assertion. Read-only replay `36cd0064`
  passed all 846, retaining 21 actual canonical wallet/escrow snapshots. The
  earlier failure did not reproduce. [Both original outcomes](evidence/phase6-native-weapon-funds-36cd006/README.md)
  are retained; no economic repair is claimed. The bounded observation helper
  has separate [full/absent/full compilation proof](evidence/phase6-native-funds-isolation-5981936/README.md).

### Coastal ferry qualification and cold-load limits

The latest combined f918 ferry passed **179 checks and nine original captures**,
actual paid outbound/return travel, a 24.002-second server pause with unchanged
native clock/tick, and actual reopen without duplicate tickets. Cold endpoint
exploration used **186.100 of the unchanged 240 seconds**; warm exploration took
2.299 seconds. Each leg retained its 24 endpoint requests and zero corridor
preloads. [Original results, frames, timing and source binding](evidence/phase6-ferry-f9182fa8/README.md)
are preserved independently from the failed full-journey job.

The earlier `1691583` ferry also passed the strict 179-check/nine-capture gate,
but its cold exploration took 236.398/240 seconds. That [original source-specific
pass](evidence/phase6-ferry-1691583/receipt.json) remains valid within its recorded
scope. Neither measurement establishes a universal cold-load guarantee. Both
used the canonical 8 GiB heap and original endpoint footprints.

### Full journey failures and unresolved cost

The original `1691583` rail attempt failed after the observer drifted/fell while
waiting to board; the precise cause was unproved. The reviewed fixture uses
ordinary native crouch during the finite rail/metro platform wait and releases
it before the original standing/door-walk check. It changes no body position,
velocity, collision, gravity, native door geometry, fare or timeout.

The isolated `0b7851a` replay and combined f918 trial each recorded **993 checks
and 46 capture keys**, including paid outbound/return train, both metro legs and
public-flight arrivals. Both then failed the original **75-minute total fixture
budget**, before a complete charter or reload. The isolated charter wait had
reached **146.440 seconds**; combined f918 had reached **45.569 seconds**. Those
are cumulative boarding waits, separate from the watchdog's current-step age.
The strict full-result verifier was skipped after each native client failure.

The [0b originals](evidence/phase6-rail-0b7851a/README.md) and
[combined f918 originals](evidence/phase6-rail-f9182fa8/README.md) retain their
failed statuses, exact reports/logs/watchdogs, selected arrival PNGs and explicit
image limits. Return/metro framing partly occludes some views. Actual original
alighting receipts support native arrival; those stills do not prove charter,
reopen or complete flight continuity.

Original observations record substantial wall-time gaps during flight. The
combined 44-observation span is 987.252685 wall seconds for 2,664 server ticks
and 133.2 native seconds. This is observation-to-observation timing, not the
cost of one `tickServer` call. The existing HEAD/RETURN probe excludes outer
event-loop work, and the retained terminal watchdog sampled the later charter
wait. No expensive call path has yet been attributed from those records.

Diagnostic source `701f13f`, [run 47180204992](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47180204992),
adds a bounded read-only Java-stack observer during the existing paid AIR leg.
Its sampling labels lifecycle transitions and heartbeat changes and reads no
native world objects off-thread. Seed 24, 8 GiB heap, view/simulation distance 5,
30 FPS and original 75/78/90-minute fixture/shell/job deadlines remain unchanged.
The diagnostic is not a performance repair or acceptance waiver.

All train, route, ticket, native motion, destination, charter/private-aircraft
and common save/reopen assertions remain mandatory on the final combined tree.
A separate passing rendered-client source cannot substitute for this journey,
independent-world generation or optional-runtime absence.

### Recovery provenance

Earlier evidence and missing derived summaries were restored after an execution
environment reset through `61f9a8aa850899b1bca3b346394b35ce9f839cc2`. Regenerated
summaries identify themselves; original reports, logs and PNGs remain unchanged.
The historical sections below retain their original source and diagnosis limits.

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
