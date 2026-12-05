# Journey 286959: recovered taxi deadline evidence

## Outcome and custody

The original journey run **47478348972**, job **145543057965**, on source `286959d27d47b25adcb912190cd5af2ab163de9c` failed at **border_taxi travelled checkpoint 256m**. Native step 7 failed; strict step 8 was skipped. The original log remains consumed exactly once. Root's reviewed custody helper recovered the complete original report and watchdog plus a separately labeled whole movement-observer value. All four helper frames were complete, with zero omissions. Recovery is evidence preservation, not a native pass.

The complete original report is `30cc84550b10a05736d381687eb9887302c5c84a` (79,473 bytes); watchdog is `48a7f6965162090c5ec62d016fb7b2852ff8ac2a` (26,354 bytes). The original report bytes and numeric spellings are retained unchanged. The derived movement wrapper `cd9784ef908a1be0b6fdb419dd2400afe485c394` was compared to the whole original section. Root's recovery proof is `8978fb8cda5192f2366ad727e4d53df50d0fdf7c`.

This analysis supplements the earlier complete original-log episode map `151e992073805acf7a9629a36484d09b666a2975`, which retains all 81 road rows and 296 step announcements. It does not replace that chronology or infer unrecorded middle events.

## The original budget and progress

| Measure | Actual preserved value |
| --- | --- |
| Ordinary step limit / elapsed | 240,000 / 240,089 ms |
| Total limit / elapsed | 4,500,000 / 1,039,199 ms |
| Total time still available | 3,460,801 ms |
| Current projected route progress | 230.353937433753 m |
| Required projected checkpoint | 256 m |
| Separately accumulated sampled distance | 222.1973194076048 m |
| Taxi route length | 1,743 m |

The checkpoint predicate uses nondecreasing **projected route progress**, not the separately logged distance. This was an ordinary STEP timeout; it was not the earlier AIR total-budget failure.

The same saved ticket, native vehicle UUID, native entity UUID and player UUID remain in the taxi observation. It reports TRAVELLING, a fare of 14, and current gold equal to the recorded post-purchase balance of 929,921. The bus journey has its completed native arrival/alighting receipt. Taxi arrival, later journeys, reopen and the full strict qualification were not reached.

Four earlier groups of sampled taxi rows hold both native tickCount and position constant while world ticks advance. They span **167.3005201 seconds between emitted samples** in total. The sampled signal state is clear, and later samples show movement resuming. This is not an every-tick trace or proof that one Java object persisted throughout each interval.

The final eight road rows describe a later stop: seven report a red mathematical phase and one reports a physical head that is still red during a green phase. At that one green-phase sample, the head is registered and entities-loaded, but its position's entity-ticking predicate is false. These facts do not establish why the earlier clear-signal intervals were stationary.

## What the vehicle references prove

The actual fixture's Ride stores UUIDs, path, previous position and scalar progress, not an AutomobileEntity object field. Every server poll resolves the current server player. Every road observe/sample reads that player's current vehicle reference and checks the retained original entity and ticket-vehicle UUIDs.

RoadTrafficServer.diagnostics independently resolves the registered entity UUID through `level.getEntity(...)` on each sample. Its position and nativeTicks fields come from that returned AutomobileEntity. The active driver registry stores UUIDs and Drive trip/vehicle/path values; it does not cache the vehicle object.

This rules out a cached fixture/diagnostic AutomobileEntity field as the source of these samples. It does **not** record direct reference equality between the passenger's vehicle and the server lookup result, nor uninterrupted object identity across a natural unload/reload. The existing records also omit the subject vehicle's own removed state, entity-tick-list membership and original per-entity eligibility decisions.

The selected native source separately manages visible-entity tracking and ticking. ServerLevel's entity-ticking predicate requires both manager ticking visibility and distance-manager range. The entity loop has further removal, discard, freeze, range and riding branches. Fresh UUID visibility, FULL/read availability and entities-loaded status therefore do not establish actual ticking. The signal-head predicate is a sample at the head position, not the taxi's own lifecycle or eligibility record.

## Snapshot time and movement coverage

The watchdog's failure writer parses the **last completed report**, then changes status, recorded_at, step, error and watchdog fields. It does not query the world or take fresh nested observer snapshots.

The retained road observation is game tick **11,336**. The original console later reaches **11,437**. Runtime totals end at completed tick **11,430**. The movement section explicitly says `current_retained_nonterminal_state`, with `closed_nanos=0`. Its arm-to-snapshot duration is 569,029,024,175 ns; that is not time to watchdog expiry. The last memory sample is at integer-truncated elapsed second 1,036. Exact earlier report publication time and absolute age for every nested sample were not retained.

The whole movement section records:

- 200 scoped movement invocations and 200 normal returns, zero abrupt exits.
- Zero scoped downstream position/chunk requests, factories, holder returns, waits or joins.
- 1,797 masked nested scopes; zero observer errors or active-scope refusals.
- No active or retained completed request records.

The packet wrapper covers the one original `ServerPlayer.move` call in the non-passenger branch. The recovered packet source's passenger branch uses other original calls and bypasses that invocation. The Entity wrapper covers only the existing guarded `setPosRaw -> Level.getChunk` call while the held player/world/thread movement scope is active. These counts establish no request/future/holder relationship for this failure; they do not describe all passenger or vehicle simulation, global chunk activity or every player movement path.

The complete report has no `native_waits` key. Its writer omits that key when the map is empty; this road checkpoint uses ordinary serverAwait and does not report MTR native-clock progress. Missing native_waits is not evidence that native vehicle work was absent.

## Runtime, memory and the captured stack

There are 11,431 completed server tick samples totaling **525.536142425 seconds**, with a mean of **45.974642851 ms** and a maximum of **2.939397704 seconds**. One tick is active at the retained snapshot. The journey window contains 9,426 completed samples totaling 446.489613966 seconds.

The 11,334 transport passes total 0.362035132 seconds and return 4,329 work-list IDs. The recorded maximum requested and returned work budget is eight, with zero violations. Those IDs are not completed trips. Visible holder/entity high-water counts are not counts of fully simulated chunks or vehicles.

Sixty memory samples peak at 6,175,125,056 used bytes against an 8,589,934,592-byte maximum heap. Across sampled elapsed seconds 811–1,036 within this checkpoint, cumulative GC time increases by 5,673 ms. These MXBean samples are not a synchronized pause trace. They do not identify the stationary intervals' cause or justify changing heap, pacing or deadlines.

The watchdog contains all 34 selected thread records, at most 40 frames in any record. The current server thread is **RUNNABLE**, in CompletableFuture completion work called from **ChunkMap.processUnloads**, then the normal chunk/server tick chain. It is not the earlier AIR managedBlock/getChunk or Presence.isDry stack. The dump has no request operands, future identities or object locals. One processUnloads frame does not establish a prolonged stall or a specific taxi unload. Eight named I/O workers are timed-waiting at that instant; that does not classify every queued producer.

## Next step

No gameplay correction is justified by this episode alone. Root authorized preparation of a narrow passive witness on the same exact source after this evidence freeze: compare the already-held passenger vehicle with the result of the original RoadTrafficServer UUID lookup, and observe original native ticking-start/end and per-entity eligibility calls for the exact trip vehicle.

That witness must distinguish an eligibility call that never occurred from one that returned false. It must preserve actors, authority, native calls and exceptions, histories/caps and cleanup. It may not add entity/chunk requests, future polling/callbacks, tickets, preload, clocks, deadlines, pacing, forced poses, actor replacement or guard changes. The existing movement counts retain their original narrow meaning. Source/API proof and independent review precede any root-owned launch.

## Reproducible evidence

Analysis: `4da55096f8eb53a7a582bd301ef47aa55153b3c7`.

The independent checker `155f4db3cc11cd535f63de00c323f719acb4b272` verifies exact raw slices and hashes, all 81 original road rows, seven whole original report values, ten complete source identities and 26 source selections. Its proof `04e910500ab32d228101133f9f2c3395a9da5a0d` passes 378 static checks and preserves the arithmetic above. No synthetic acceptance input, native model, original endpoint, archive acquisition or gameplay execution occurred in this analysis.
