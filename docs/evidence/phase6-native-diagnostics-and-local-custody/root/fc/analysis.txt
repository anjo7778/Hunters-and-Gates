# dbee10 Ferry: complete original episode and source boundary

## Finding

The original run failed its unchanged native-schedule deadline while still trying to board coastal_ferry leg 1. The supported approach and horizontal recentering worked in this episode. The controller then deliberately waited for the same prepared door to close and reopen, consuming its first usable origin opening. Its retained-door rule excluded another genuinely eligible boat later in the same fair fleet rotation. The complete report records no release from preparation, and the retained passive protocol snapshot records no successful native floor match or admission packet for the selected boat.

This supports a fixture sequencing correction. It does not establish a native admission defect, an Exit/floor-clear cause, or a need for another timetable rotation. No behavior change was authored for this analysis.

## Exact original and custody

| Role | Exact identity |
| --- | --- |
| Original source / parent | dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c / b0c9d0e12c1b2c04067f71e6339641b45fa64a17 |
| Original run / job / attempt | 47471492426 / 145520865885 / 1, push |
| Current controller | 06401be5cef3dd683d76f5e42554ac73b7f3319e, 143,617 bytes |
| Complete original job log | 3da1cc5bfde22d3ac0cbfc8ebebfe35af8c35da7, 958,959 bytes |
| Original log custody / terminal | 9994851d9c6d9b8a3f27c8142e648789e86b24e9 / cd5aecae7b9fb83571eebca4515696e2dc5c8e78 |
| Complete original report | cab499bd58c555e492650f26ea9956b8b4c9335b, 136,381 bytes, SHA256 5b93ec79f812602d4f42eb57df6fe6b25f9b901d399bf9ae2fc51dcbb3ec6d78 |
| Complete original watchdog | 5f47f528588b1e07a0be0910eabdd23506df7455, 26,876 bytes |
| Separately derived whole protocol value | 5b217f6b35f10c68b4b334434741ca0db1c757a7, 8,876 bytes |
| Reader inspection / root recovery | a55c5736c33ce008e29fcc21f6806719646c5ca0 / 621effdb3d843927f48751e436bcd2cf0853c447 |
| Exact value/log/source selections | 33731d2362a75bded279a070096c5d66f69b1594 |
| Independent static checker / result | bd560e7969e1d9bec2c59282b501f190c2bc12ff / a457a30981c3bcb3cc5d9ef1545546d04d9f566a |

The root-owned e79 reader recovered four complete frames with no omissions and checked original ZIP CRCs/member hashes and post-inspection hashes. The original report remains authoritative; the separately derived protocol document reproduces its entire existing protocol value. The reader performed no strict verifier replay and granted no native acceptance. The original ZIP and helper log are already consumed. This analysis used only their saved Git outputs.

## Outcome and reach

Fresh terminal metadata records native journey step 7 FAILURE, strict verification step 8 SKIPPED, and diagnostic collection/upload SUCCESS. The report says status failed, current step “walk through the actual native open doors for coastal_ferry leg 1”, and “Disposable city fixture watchdog: native-schedule deadline exceeded”.

The ticket transaction is real: player 2c6c04d7-358b-3034-a651-77d6014b06da bought ticket ae55c61d-693e-4464-8d51-878d4a20bf02 for two gold, balance 1,000,000 to 999,998. The last completed check is the paid first-leg departure wait. The report contains creation and coastal_ferry_ticket screenshots only, no completed journey receipt. Authenticated boarding, motion, arrival, the return trip, its unchanged 24-second server pause, and same-world reopen were not reached. No image or later acceptance is inferred.

## Complete preparation and native chronology

The full fresh-ferry history has events_total=5, events_omitted=0, history_limit=8. It exactly equals all five original console JSON rows. The last-eight report therefore confirms the whole transition history, not merely the first eight logs.

| Actual client tick | Transition | Observed consequence |
| --- | --- | --- |
| 1541 | supported_goal_prepared | Original loaded, fully supported platform goal [2939.5,64,-1674.5] retained. |
| 1543 | same_goal_entry_pad_recentering | Ordinary crouched movement toward that same goal, no replacement pad. |
| 1544 | actual_entry_pad_restored | Actual position [2939.4887788269593,64,-1674.5], held=true. |
| 1544 | actual_crouched_hold | Actual zero-forward/jump crouched hold, same actor/world/ticket/door. |
| 1580 | positive_same_vehicle_closure | Actual multiplier -1; held=true and closed=true. Neither fresh-window release nor standing release occurred. |

All five rows bind preparation 1, vehicle A=-3954317312335540787, car 0, model oak_boat_medium_two_level, original native door box [1.125,1,-1,1.5,1,0.75], and world target [2938.875,64.05,-1672.8125]. The actual hold preceded the recorded closing by 1.712762325 seconds in the same monotonic clock. That is an observed interval, not proof that ordinary walking plus the native packet delay would have completed within it.

The complete log has 212 boarding rows and 212 timetable rows. Every timetable row matches the corresponding full-report progress row's native time and server tick. All 212 report progress values have an empty riding_native_vehicle.

The material original samples are:

- Sample 19, line 2942: A is stopped at the matching origin/route with multiplier -1 and native_doors_open=false. The actor is still [2944.5,64,-1674.5], about five horizontal metres from the eventual supported goal. No native door-box/platform predicate was evaluated in this sampled closed branch; the existing source skips its door geometry when open is false.
- Samples 20–21, lines 2945 and 2951: A is fully eligible under the existing client selector. The actor reaches the actual supported goal and holds. The first retained context selection to the recorded closing is 3.545599724 seconds.
- Samples 22–23: multiplier is -1; native_doors_open remains true in sample 22 and later becomes false. This is a genuine door-target closure, not a side sign or an inference from motion.
- Samples 47–48: A opens on the wrong route. The original route gate correctly rejects it.
- Sample 105, line 3121: different boat B=4373146753300915184 is stopped/open and has one platform-valid, matching-itinerary doorway. Its target is about 10.78m from the held actor. The selected field remains none because the source retains prepared A.
- Samples 21–212 all retain the settled position [2939.475937771925,64,-1674.5], on ground. At the final samples A is still on its return route toward the origin, closed; no next eligible A origin opening is recorded.

The complete literal selection preserves these original timestamped rows, the complete report fields, and all five preparations. Prior console-only findings remain separately preserved in ed14dfdb04a984385e86fb2f914164f9f3b29532 and its handoff; this document adds the recovered complete report and protocol boundary.

## The frozen bound permits one fair rotation

NativeTimetableBound cd5f1e4a1c1cc9766ab30df8a62739d0c923ae31 explicitly calculates the residual circuit of an already-active vehicle plus one complete fair siding rotation. It does not reserve a turn or predict an unadmitted departure. NativeTimetableObservation 146847ae46ff09d739fa357ed28f76659174cc56 freezes entry facts once; residual_millis is an entry quantity, not a terminal countdown.

Both sidings were inactive at entry, so residual_millis=0:

| Component | Maximum departure gap | Circuit | Existing stop grace + quantum | Rotation contribution |
| --- | ---: | ---: | ---: | ---: |
| A | 133,334ms | 128,702ms | 10,050ms | 272,086ms |
| B | 83,334ms | 72,979ms | 10,050ms | 166,363ms |
| Total | | | | 438,449ms |

Rounding to the original 50ms quantum gives budget 438,450ms (8,769 ticks). Entry is 1,796,440,923,146 and deadline 1,796,441,361,596 in the native clock. The last retained progress has native time 1,796,441,359,646, leaving 1,950ms. It is a sampled pre-timeout state; the later watchdog records deadline expiry.

The source cannot treat A's first offered opening as preparation-only and expect the same A to finish another paid circuit and return inside that one-rotation budget. The observed wrong-route A stop and later eligible B stop do not create a new budget. Retaining A throughout that departure also prevents the currently offered B opening from being selected.

## What the complete native-call record does and does not show

The protocol explicitly identifies itself as current_retained_nonterminal_state, captured at nanos 1101875073409, snapshot_is_terminal=false and observation_closed=false. Its source fcf7087caa02dc143dee0aefa073ee182eb6638c copies retained scalar buffers on the existing report cadence. The watchdog copies the last completed report without post-timeout world queries. No common terminal capture nanos is exported, so an exact snapshot age is not invented.

Within that actual retained snapshot:

- One selected actor/ticket/A/car context; zero context drops and zero observer errors.
- 1,018 original scoped startRiding calls and 1,018 normal returns; no exceptional return.
- 1,018 original canMount returns, all true.
- 202 actual original boxContains returns, none true. The native instruction can execute zero or multiple times in one start call; the counts are not interchangeable.
- first_floor_match_call is not_observed. The retained first and latest calls both have native vehicle 0 before and after.
- Intermediate details for 1,016 calls are deliberately omitted; first/latest detail is retained. Counters cover observed returns, not unevaluated predicates.
- Packet-protocol calls_total=0, events_total=1 (controller context selection), no last events and no guide observations. calls_total=0 is not “no native calls”: the 1,018 local starts are separately counted.
- 7,482 already-zero native calls are explicitly omitted as no-op observations.

This episode therefore has no retained local floor match, native packet receipt, server admission rejection, Exit, or live-ID floor-clear event for selected A as of that snapshot. It is not evidence that all native activity at the terminal instant is absent. It also cannot be assigned the earlier D172 closed-target rejection cause. The full runtime progress independently remains unmounted; the source and complete preparation history directly explain the lack of controller release.

## Watchdog scope

The watchdog is native-schedule, total_elapsed_ms=891495, with unchanged total limit 2700000. At the sampled instant the server thread is in MinecraftServer.waitUntilNextTick through managedBlock/waitForTasks; the render thread is drawing terrain. This single stack snapshot is not a continuous performance profile or a new historical stall diagnosis. The native clock and server ticks advance through all 212 recorded samples.

step_elapsed_ms=14 is the watchdog's current tracked step snapshot, not evidence that the whole boarding attempt lasted 14ms. The complete report, native entry, progression and original log establish the actual longer wait. No GC, native-thread starvation, or cause from a prior AIR episode is imported.

## Source relationship and next decision

The current walkIntoVehicle creates doors only after the original complete open/stopped/native-door and paid-itinerary filters. guideFerryPreparation is reached only after that eligible selection. Once supported, it refuses release until held && closed; observePreparedFerryClosure refuses to record closure before held. The result is an order constraint: the first open window is used to approach and hold, its end records closure, and only a later opening can release.

The subsequent retained-door filter keeps A whenever its supported preparation is unreleased, including its departure and an unrelated eligible B opening. The finite native bound does not promise that additional A opportunity.

The companion proposal changes the visit/preparation sequence, not the native admission rule. It requires an actual observed closed-to-open transition, unchanged real support/posture checks, exact paid actor/door identity, and the complete current client opening selector at every release. It makes no promise that an unobserved earlier closed pose was platform-valid or that a future run will board. It preserves the original bound and can still correctly fail if the offered window cannot be used.
