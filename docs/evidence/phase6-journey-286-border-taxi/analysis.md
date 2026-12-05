# Actual Journey 286: border-taxi checkpoint deadline

## Result and source

The actual push source 286959d27d47b25adcb912190cd5af2ab163de9c failed the original ordinary STEP deadline while waiting for `border_taxi travelled checkpoint 256m`. This is a road-journey failure, before the later rail, AIR, private-aircraft and reload work. It is not the earlier AIR total-deadline episode.

Run 47478348972 / job 145543057965 finished FAILURE. Actual native-client step 7 failed; strict independent verification step 8 was skipped; collector 9 and upload 10 succeeded. Root's one original full-log request is permanently spent. This analysis uses only the saved exact 650,253-byte UTF-8 log 865326ece447969faee1ac0250bf1d2be59363a2 (SHA256 b703952ff9ad0fba0a7cc0a5e0dc568bbc0905e27b0ede9935d28de1e3d51270), terminal fe8ab3ac7edcb92e3a794b262d6a1010a1196a0c and custody 756f35ea2874ead996d5bf79954f7a0461b4b842. No original endpoint or archive was requested by this reviewer.

Exact executed-source raw paths were independently fetched and hashed. Road fixture 53eb8e1421d3dca9e3e43497d2fc31f6c650c41b, WorldSmoke 32691ce2c487a3d8863e2427fa7ea91bdb2c398a, RoadTrafficServer 33be2c873a69e71acb3f0742ea6096b9e16545f8, RoadFurnitureServer 2960cda40569380a7ba5aebd71a8c6dba5513b9d, watchdog 9f45488951617244f11d0ed01b9bdb815af89581 and wrapper 443934e26d808d38acad2ffee19af0c683856d68 are bound with line/byte excerpts in source proof 396f4a1bbe61679b22eb9bc1af8bcf8382704205.

## Complete logged road chronology

All 81 native-road diagnostic rows are retained, including 29 bus and 52 border-taxi rows, together with all 296 matching Modern-verification announcements. The complete original literal/byte-bound evidence is 7c5f23982141e13d450885d40c31f0bb42477677. The actual-data checker 7607dbe7ca04aeaeaabf69b4e26c40ddcc01f8c6 produced proof 5abd23087560d89d81b1796f68b6203c666122f0: all 1,206 checks passed. This is preservation/arithmetic verification, not synthetic gameplay or an acceptance replay.

The log advances past the bus's actual-alighting predicate to camera restoration and then taxi selection. This establishes the preceding fixture predicate completed in this execution; the independent strict verifier did not run, and complete receipt values are still in the unacquired original artifact.

Taxi purchase logs an exact 14-gold reservation and subsequent one-ticket/debit verification. Boarding uses the actual service button; the next original checks require the ticket's saved native vehicle identity, the same actual AutomobileEntity, its expected model and the real passenger seat. The boarded frame records 1,376 sampled colors; the moving frame records 1,553. These are original logged capture results, not an independent inspection of PNG pixels.

The 256 m checkpoint is announced at original line 3238, 2026-12-05T04:39:49.3855727Z. Its watchdog failure is line 3290, 2026-12-05T04:43:50.2847153Z. Their emitted timestamp difference is 240.8991426 seconds. The source's unchanged step bound is 240,000 ms. Exact monotonic elapsed/total values must come from the original watchdog file; the emitted log timestamps do not replace them. The ordinary serverAwait uses nativeClock=false, so this checkpoint has no native-schedule deadline refresh. Exit 124 follows at line 3302.

The last taxi row, line 3289, has world tick 11,437, native tickCount 1,534, position (-689.146062566247, 71.0, -286.4997151464179), accumulated observed displacement 222.1973194076048 m and projected route progress 230.353937433753 / 1743. The actual completion predicate compares projected progress against 256, not the separately accumulated travelled field. The same passenger UUID is logged, with active route and commanded signal stop. Arrival and remaining travel were not reached.

## Distinct observed pauses

Four groups have identical sampled automobile position, displacement and native tickCount, while sampled world ticks advance. Every row in these groups reports clear signal, signalStop=false and forward input. The next row after each group records resumed native ticks and movement.

| Original lines | Samples | World ticks | Unchanged auto.tickCount | Emitted first-to-last seconds |
| --- | ---: | --- | ---: | ---: |
| 3239–3246 | 8 | 6680–7386 | 467 | 35.3009395 |
| 3248–3259 | 9 | 7587–8396 | 574 | 40.5002173 |
| 3261–3275 | 15 | 8596–10023 | 703 | 71.3014501 |
| 3277–3281 | 5 | 10224–10629 | 763 | 20.1979132 |

These disjoint sampled spans total 167.3005201 seconds. They are observed endpoint/sample intervals, not complete per-tick traces or proof that no other writer could affect the counter. The original log is retained in full, and intervening non-road lines are not silently assigned a cause.

RoadTrafficServer explicitly formats nativeTicks from `auto.tickCount`. Its stuckTicks counter advances in the separate road-driver tick; loadedAhead checks `level.hasChunk`, not native entity-ticking eligibility. Accordingly, loadedAhead=true does not establish that the automobile's own entity was ticking. The frozen native counter is evidence to investigate; this log does not contain the automobile's current entity-ticking eligibility, holder/future state or a causal dependency during these intervals.

## Later actual signal stop

From line 3282 onward the taxi is stationary at 222.1973194076048 observed metres, while its native tickCount advances again. Seven of the eight final sampled rows report the ordinary red_phase gate. Line 3284 is more specific: world tick 10,931 / phase 131, physical_head_not_green, actual red_stained_glass, registered=true, entitiesLoaded=true, entityTicking=false.

The original east/west phase function allows phases 40 through 179, so phase 131 passes the mathematical phase but the actual physical head still refuses motion. The ordinary signal update requires both entity-loaded and entity-ticking readiness before changing the head. This explains the source meaning of the recorded refusal. It does not prove the entire final 35-second sampled interval had the same predicate, nor explain the four earlier clear-signal native-counter plateaus. Red-phase diagnostics short-circuit before querying/reporting the physical-head predicates.

## Required next evidence and limits

The original artifact is reported as 15916250395, 24 files, 5,731,656 bytes, SHA256 dccff0133e92a23df9b6706e68fe0b2a75158ca9e9b0bf1acadf21e139e34172, named for the exact 286 source. Root owns its unconsumed acquisition budget.

A fixed custody-only recovery should preserve the whole original result.json, diagnostic-watchdog-modern-smoke.txt and original collector output, with exact whole values for runtime_cost, memory, journey_movement_chunk_observation, native_journey_observations, native_waits and completed journey receipts when present. WorldSmoke binds these existing report keys. The watchdog source establishes the diagnostic filename and that timeout result.json is derived from the last completed report without new world queries. Thus a movement or road snapshot can be older than the timeout, even though the report's terminal fields were updated. The downloaded archive manifest must establish each member's actual presence.

The saved full log has no complete watchdog thread dump or complete movement observer JSON. It supplies neither an actual current movement-request/future link nor a cause for all native counter pauses. No old Presence, chunk-worker or AIR stall cause is transferred. No timer, speed, geometry, preload, ticket, actor, signal or authority change is proposed from this evidence alone. The full current source remains unqualified.
