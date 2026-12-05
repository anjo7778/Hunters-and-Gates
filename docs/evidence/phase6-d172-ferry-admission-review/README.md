# D172 ferry: actual native entry, closed-target refusal and delivered exit

## Result and scope

The D172 first-leg ferry failure now has an actual-call explanation for the second observed boat attempt: the original native startRiding box predicate accepted the actor and set the local riding ID; the later original passenger packet reached the server's existing admission guard with door_multiplier = -1; that guard rejected it, dispatched disembark, and the delivered client Exit invoked native stopRiding and cleared the local ID. This is a recorded admission refusal followed by a recorded exit. It is not a demonstrated direct movePlayer floor-clear failure.

The first boat attempt is different. In its selected scope, 579 original startRiding calls returned normally, canMountOn returned true on all 579 calls, and the 64 original boxContains invocations all returned false. No successful local box match, packet admission or Exit is recorded for that context. The aggregate counts cover the observed calls; only the first/latest call details are retained. They do not reconstruct every intermediate position or the whole native floor resource.

The original run remains failed. The native process step exited successfully after recording the fixture failure, and the unchanged strict step rejected that failed report. No source correction, new runtime, verifier replay, original endpoint request or acceptance grant is part of this review.

## Exact original bindings

| Item | Immutable identity |
| --- | --- |
| Original source | d17238bbd54c6a75834b05249d135f6175f77d0e |
| Source tree / sole parent | 70f98a7b50db6543219a99447c195f5e8e400b89 / a6b42e2a63462857a99d275f15708bdb5a57675f |
| Original run / job / attempt | 47449385212 / 145446965519 / 1 |
| Original terminal metadata | 3e2b960baf72d64c8b4b389ee5db9d21d04b1276 |
| Original full job log | 4311e2f0a5a76f7d7868fabd293374bafd5485e3; 713,487 bytes; SHA256 4a5b80a3e4a6366fc8baf041d07f36b1e952cd8b05238bbe3f32cc4ef8e2feb5 |
| Whole original report | c58fa852e3ba6a8fbd7f38257a61ff06aac4f57e; 126,075 bytes; SHA256 3924aa2782b0d52ba7301c5929baebd050b9d0a308489d67a6529b6de6cec94b |
| Separate derived whole observer envelope | f356594bdf104c43a01e6fc6e583ef86ae51b3a3; 31,952 bytes |
| Root recovery proof | d1cff6b3ce0875e10d8349c03e8aa41023f99d64; three complete frames, no omissions, complete section equality |
| Original custody / reader custody | 292b301a53f4434cec58c60ce7c9e855fd0914fe / b3d4d7e1cb63bbda9eba0b583557c60f66b04a8a |

All of these original inputs were read through their already-preserved Git copies. The original artifact 15904020160 was acquired only by root's fixed reader; this review made no artifact or original Actions-log request.

The report was recorded at 2026-12-05T00:15:50.511754350Z, at “walk through the actual native open doors for coastal_ferry leg 1”, with “The disposable native passenger died during boarding”. It contains 47 checks and only creation and coastal_ferry_ticket screenshots. The journeys map is empty. The first-leg ticket was purchased for the original two-gold fare. No return-ferry leg, authenticated boarding capture or optional pause was reached.

## Complete captured scope

The whole native_rail_protocol_observation value is preserved as an exact literal JSON byte range in the companion selections file. It reports two contexts in one exact armed actor/session, 27 protocol events, zero dropped protocol events, zero observer errors and 12 complete begin/return pairs. The first and last event arrays together retain sequences 1 through 27. There are no dropped local-start contexts.

Both contexts bind player 2c6c04d7-358b-3034-a651-77d6014b06da and ticket dad94531-91a6-4484-9109-72cee45db3f6, journey coastal_ferry, leg 1, car 0, model oak_boat_medium_two_level. Their native vehicle IDs are distinct signed long strings:

| Context | Native vehicle | Observed start returns | canMountOn true | boxContains returns / true | Retained detail |
| --- | --- | ---: | ---: | ---: | --- |
| 1 | -7450473435060971039 | 579 | 579 | 64 / 0 | First and latest; 577 intermediate call details omitted |
| 2 | -5758107649280769995 | 141 | 141 | 54 / 1 | First, latest and first match; 138 intermediate call details omitted |

No exceptional start return is recorded. The 720 start returns and predicate counters are distinct from the finite detailed-row retention. The report also explicitly reports 1,600 omitted already-zero native calls. Those omissions and the armed scope prevent global claims about all native activity before selection or after closure.

Context 1's first retained box test used local position [2.7608244480129542, 1, 2.756153349444503] against [1.125, 1, -1, 1.5, 1, 0.75] and returned false. Its latest call retained no evaluated box. These facts cannot identify which unretained intermediate positioning decision missed the first boat. In particular, the later two-second controller sample 19 is not the same instant as the first retained start call.

## Context 2: recorded causal sequence

The one successful original box test is start call 592. It used the original local position [-1.3917606393406459, 1, 0.4029809041758197] and box [-1.5, 1, -1, -1.125, 1, 0.75]. The original call returned normally. Before the call, the local native riding ID was zero; after it, the ID was -5758107649280769995 with siding 7382767331610387937. This is local native entry, not server authorization.

Times below are differences between passive System.nanoTime observations in this original process. They do not replace the native timetable or establish a universal dwell duration.

| Actual observation | Milliseconds after context-2 selection |
| --- | ---: |
| Observer context selected | 0 |
| First successful original box-test call returned | 2290.882872 |
| Original native update timer written | 2305.143575 |
| Original non-exit sendUpdate began | 3754.091688 |
| Actual server allowPacket began | 3838.247449 |
| Existing reject began | 3843.812210 |
| Actual server disembark began | 3843.971200 |
| Actual client Exit handler began | 4178.599480 |
| Native stopRiding returned with ID and siding zero | 4178.955637 |
| Actual negative-car exit packet admission began | 4221.974308 |

The first box-match return preceded actual server admission by 1547.364577 ms. The original timer write preceded the send by 1448.948113 ms. The timer is not an observer-invented delay: the pinned movePlayer bytecode calls System.currentTimeMillis and adds the long constant 1000 at offsets 201–208 before writing sendPositionUpdateTime. It is the existing native path. The observed durations also include scheduling and execution time; they are not a measurement of network-only latency.

The original scheduled packet, its actual byte-array consumer, and the actual server admission carry matching actor, signed vehicle, siding, car and local-position values. The consumer's scheduled_call links it to its scheduling call. No independent wire transaction identifier is present, so this review does not invent a transport bijection beyond those fields and their recorded order.

## What the actual guard decided

Call 4 returned false with operand capture available and zero operand omissions. Its recorded order was:

1. server_cycle 169;
2. origin stop and platform present;
3. destination stop and platform present;
4. route_available true;
5. departure_cycle 27;
6. origin_ready true;
7. distance_squared 45.004074236669936;
8. this_platform and required_origin_platform both 601982250976205915;
9. door_multiplier -1.

The exact original grouped guard is in MtrTicketGuard.java 2d7f455a567f906eb7713935c4848356e1dd1ef5, lines 58–62. The reached earlier terms permit continued evaluation; the actual door return fails its >0 requirement. Native destination-platform and current/next-route getters later in the short-circuit expression were not captured and remain unknown. Presence was resolved before the grouped expression, so a destination-presence entry does not imply its later group term was reached.

The pinned native getter body 7d7da592af8117de8e490af5cd80b6efe30b5fc6 reads doorTarget and returns +1 for true, -1 for false. openDoors and closeDoors write that boolean. The original extraction binding e7ba7e053d07351755125209b54ebd926d6cdda2 binds the exact MTR JAR and selected class/method bytes; native peer 8cea25ec2bd35688d429dfa0d492aff7332e0d33 independently confirms this interpretation.

Therefore the actual admission saw a closed target. A negative return is not a side sign or permission to use abs(). The complete selected native startUp method 4529e8ac090e1f4fe6ef06049adfa8cd32d99867 calls closeDoors before returning for a nonzero door cooldown, so target closure can precede movement. This does not identify the exact operation that closed this particular door or the closing instant. The saved full getDoorsOpen/isMoving bodies are unavailable; their semantics are not invented.

The refusal reason was the original “Wait at your departure platform for the booked service's open doors.” Call 5 invoked the existing rejection; call 6 recorded server disembark. Calls 7 and 8 then recorded the delivered matching client Exit and native stopRiding. The latter's before-state has the selected native ID and its after-state has vehicle and siding zero. No direct movePlayer-clear event occurs in the complete 27-event retained protocol sequence. The negative-car packet subsequently returned true because it is a dismount request; that result does not authorize boarding.

reject() has an additional conditional platform-relocation branch and performs its own door getter read. That separate internal read and exit() outcome are not directly captured here. This review preserves that source rule without manufacturing a runtime value for it.

## Controller and sampled world chronology

Current controller b8d399dc173ea37414ffce3f4c9c44796b6d6e2a requires a positive multiplier, stationary native vehicle, and original native door eligibility before selecting a candidate. It then uses ordinary direct forward/jump input for FERRY. It does not run the rail supported-path/fresh-opening preparation. Once the local native ID is nonzero, its FERRY branch stops walking and awaits server materialization and native passenger acknowledgement before the selector runs again. That ordering explains why an earlier eligible client selection does not guarantee the server will still see an open target when the native timer sends the first packet.

The original full log contains 84 boarding JSON samples. Exact selected original rows are preserved with byte and line bounds:

- Sample 19 selects the first vehicle near its current door, at squared target distance 0.013539025295243812, after an earlier sample had positive target state but failed the other native door-eligibility check.
- Sample 20 has multiplier -1 while the boat is still stationary and checkCanOpenDoors is still true. It is not evidence that negative means an eligible side.
- Sample 70 selects the second vehicle from squared target distance 81.91469278500632, approximately 9.05 m. The actor remains on the dry generated platform, while the selected target's below-block is air.
- Sample 71 records multiplier -1 while stationary and the actor at Y 63.5 over water. Sample 72 is lower; later rows descend to Y 50. Those samples do not identify the exact open-to-closed transition or substitute for the captured admission call.
- The first-leg death follows. No return-boarding frame exists in this run.

All 78 retained native-wait progress rows have an empty authenticated riding vehicle. At the final progress row, native time is 1796429504619 and the unchanged deadline is 1796429922919, leaving 418300 ms. The failure was death, not expiration of that timetable. The fixture's 45-minute total limit is unchanged.

The optional 24-second native-clock pause is scheduled only for returnFerry after authenticated boarding, a boarded capture, and at least eight metres of observed native motion (controller lines 323–340). It was not reached and cannot explain this first-leg refusal.

## Supported correction boundary

The evidence supports preparing the fixture on an actual supported dock position and requiring a positively observed closure followed by a fresh opening of the same actor/ticket/vehicle/car/model/door before ordinary entry. This addresses the demonstrated late ordinary entry relative to the existing native timer and server open-target requirement. Root has assigned a separate FERRY-only candidate to the client agent for exact source and lifecycle review.

This review does not establish that such a candidate already works, that it solves every first-boat positioning failure, or that any particular dwell duration is guaranteed. It does not authorize changing the production admission guard, native packet timer, native authority, route/ticket, actor health, movement geometry, pause, deadlines or acceptance gates. A complete unchanged nine-step ferry job remains the behavioral qualification gate.

## Verification and limits

The companion checker was executed only against the saved actual bytes. Its 28 checks bind all original/source identities, whole-section equality, complete event pairs, context/session fields, scoped start counts, the exact reached operands, the delivered exit sequence and native-wait arithmetic. It is not a JVM test or a synthetic behavior model.

Original source selections include complete guard and relevant controller/helper/mixin spans, the exact native getter/startup texts, and the native start/timer bytecode. Full original report and full log remain separately immutable. No original retrieval, mutation, native execution, ref change or launch occurred.
