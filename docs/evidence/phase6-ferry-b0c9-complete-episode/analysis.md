# Actual b0c9 Ferry preparation and native-schedule failure

## Outcome and exact evidence

The original b0c9 run47461937434/job145489336418 failed outbound coastal_ferry leg1 at the native-schedule watchdog. The complete saved report is `701d29e1d95ef8092914d21ac61d72f54be2bea2` (148,208 B), watchdog `5300a2c6f8f607423f76927d5ded6d16307e8b0d` (17,841 B), and full original native job log `14ccb7306268c1a21e1c93136d23fbe969aa113c` (975,601 B). All three were independently rehashed from saved bytes. Root recovery `4224c19c60fad5c94effa9f203d8467698752318` preserves the once-acquired archive; no original endpoint was called here. The complete derived protocol `875b39cd8fd8ef029e9c669d07bdc7ca0eab8d96` was rehashed and its entire section compared with the raw report.

The actual source is controller `80ffc0f45a90187ec178e5febd05187f184dc074`. Raw report source_commit binds b0c9d0e12c1b2c04067f71e6339641b45fa64a17. All exact original report field slices, first-eight native log rows and joined transition values are preserved in the accompanying literal selection. The full reported native_wait and protocol are retained, not filtered to favorable events.

## Complete retained transition episode

The report retains LAST8 with events_total=11 and events_omitted=3. The original log contains FIRST8. Five overlapping rows agree semantically in every field, producing exactly all eleven transitions counted by the retained report. This closes that snapshot's three-row omission; it does not manufacture post-snapshot observations.

| Preparation | Vehicle | Supported goal | Actual crouch | Positive closure | Subsequent transition |
| --- | --- | ---: | ---: | ---: | --- |
| 1 | -1541324691034685594 | client2004 | 2006 | 2042, multiplier-1 | reset4100, selected_door_or_context_changed |
| 2 | 2363642810692157641 | client4155 | 4157 | 4179, multiplier-1 | reset7305, selected_door_or_context_changed |
| 3 | -1541324691034685594 | client7349 | 7351 | 7377, multiplier-1 | no later transition in the retained total |

Every row belongs to the same original player/actor, world, paid ticket43b0fd2a-9286-4ab0-a156-1a3cb558aad5 and first coastal_ferry leg. Both reset rows retain prepared support and actual crouch/shift, with positive closure already observed. Source hold validation precedes selector/guide in each callback; the row's retained support fields themselves are not an additional collision or support query. All eleven rows have fresh_window_released=false and actual_standing_release=false.

The first and third preparations bind the same exact A vehicle, car0, oak_boat_medium_two_level model, doorway [1.125,1,-1,1.5,1,0.75] and transformed target [2938.875,64.05,-1672.8125]. Preparation2 binds the different B vehicle/door/target. The original full-log eligible samples show A at samples32/33, B at84/85 and A again at163/164. These are native selector observations at their own times; server fleet rows are separately sampled and must not be treated as simultaneous client door operands.

## Source-supported failure mechanism

Controller lines537–580 build the original eligible doors only after native origin/destination/booked-route, positive multiplier, stopped/open capability, actual model/doorway/platform, distance and height checks. Line585 always picks the nearest eligible candidate. At740–745, guideFerryPreparation discards its current preparation if that new candidate is not the same exact vehicle/car/model/box/world target.

This connects the actual two reset transitions to A→B→A reselection. Preparation1 had already reached full authored support and positively observed A close; the appearance of eligible B discarded it before A's later return. Preparation2 was similarly discarded when A appeared again. The third preparation reached its supported hold and closure, but the retained episode never reached a fresh release before the original schedule failure. This is an observed controller selection/reset problem. It is not a recurrence of D172's measured closed-door admission rejection: this episode has no captured admission call or accepted local floor match.

The narrow correction route is to keep a current, already-supported, unreleased FERRY preparation bound to its exact door. Selection must still come exclusively from the original fully eligible current doors list; if its door is absent, use the existing no-door/hold path. Original nearest choice remains for an unprepared leg. Existing actor/world/paid-context validation, support invalidation, actual crouch, positive closure, standing release, native authority, planner geometry and finite deadline remain mandatory. This is a proposal supported by the observed reset episode, not runtime proof.

## Protocol and native-wait coverage

Protocol snapshot kind is current_retained_nonterminal_state, observation_closed=false and snapshot_is_terminal=false, captured at961372934492nanos. It has three retained contexts and three controller-selection events, zero context/event drops, zero observer errors and calls_total=0. It separately counts9,736 local startRiding calls and9,736 normal returns. The three contexts record1,595 original boxContains returns with zero true, no first-floor-match, and9,730 intermediate call details omitted. Only first/latest summaries remain;14,786 already-zero native calls were outside the recorded protocol-call detail. These scoped counts do not describe every world/native call or a terminal observer closure.

All211 retained authoritative native_wait progress rows have an empty requested riding ID. Source NativeTimetableObservation `146847ae46ff09d739fa357ed28f76659174cc56` line136 asks the real simulator about the requested selected vehicle; this is not an exhaustive rider search. The frozen entry is server564/native1796434629393. The last report row is server9275/native1796435064943; every progress delta matches50ms per server tick. It advanced8,711ticks/435,550native ms in427,106 observed wall ms. That progression and the watchdog's server waitUntilNextTick stack do not support a sustained server-starvation explanation for this episode.

The frozen original budget is438,450ms/8,769ticks, deadline1796435067843. The report's residual_millis=0 is copied once from the calculated bound into entry facts at NativeTimetableObservation124–134; it is not a final remaining-time measurement. Last retained report progress is2,900ms before the deadline; the later original-log sample is900ms before it. The independent watchdog reports native-schedule with total726,492/2,700,000ms and step38/240,000ms. The whole fixture total limit did not expire. No new observation is inferred after timeout from the serialized last report.

Runtime counters are likewise their recorded scope:9,303 completed server ticks, max1,316,726,048ns,149,006,353,844ns summed;9,206 transport passes,max6,044,748ns,205,006,925ns summed,zero budget violations. The watchdog's server thread is in waitUntilNextTick/managedBlock, not a movement getChunk stack. These facts do not identify a new native performance cause.

## Separate unexecuted release-distance risk

The first A goal [2939.5,64,-1674.5] has horizontal squared distance3.23828125 from the original target, just inside the unchanged3.24 entry bound. Its later held/reset actor [2939.5301547924855,64,-1674.5] has horizontal squared distance3.2768840521167428. Actual preparation had initially been accepted at the closer [2939.430415904297,64,-1674.5]; the actor settled after the ordinary stop request.

No release or entry-pad refusal was executed in the retained b0c9 episode. Source728–738 shows the conditional future behavior: a fresh release first releases crouch, waits genuine standing, then checks the original pad; a failing pad explicitly resets preparation and returns false. It does not remain permanently held. A later eligible callback could replan, but another prepare/close/open cycle may not fit the unchanged frozen budget. Retention alone therefore cannot be promised sufficient. The independent native review is considering only existing ordinary supported movement/readiness options; no widened distance, new pose operation, native timer, deadline, door gate or source change is included in this analysis.

## Limits

Report/observer sampling is periodic and nonterminal. The FIRST8+LAST8 union covers the reported eleven transitions, not unrecorded future work. There is no new native execution, original artifact/log request, ref action, ownership rewrite, admission override, or accepted runtime result. The original failure remains failure and qualification remains pending.
