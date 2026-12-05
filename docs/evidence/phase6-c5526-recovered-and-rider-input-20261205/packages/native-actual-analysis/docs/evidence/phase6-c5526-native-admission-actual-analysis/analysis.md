# c5526 actual native admission, authority and local-clear interpretation

## Decision

The recovered report establishes the original admission condition that rejected the metro boarding attempt, followed by actual exit and local-clear operations. It does **not** justify relaxing production admission, changing a native timer, forcing boarding, or removing the platform-height safety assertion. The remaining controller timing/state question is separate; its new component contains no captured contexts.

The actual source is `c5526fa75a0f7e34846b0f512a47be13b93b1da6`. The completely saved original report is `c10a599bf4ac7f2e117463e99beceb2f9af0cfbf`, 881,236 bytes, SHA-256 `f8baf9a1fb77a4c4a90ccff888d5d242fce5e101c967eef00547065ee9dbc102`. It explicitly says **failed**, at “walk through the actual native open doors for metro_transfer leg 1”, with the validated waiting-platform-height exception. Its 786 recorded checks are preceding checks, not fixture acceptance.

This analysis uses that full saved report, custody `3127005084b11d86481c762946eb0bea16b00ca1`, and the already-produced decoded result `3567746561743b69ac169ca64e49a0c2a5a4b9b4`. The reviewed parser was not invoked again. Static verification reconstructs each of the 29 retained encoded native rows from the existing decoded fields and compares the resulting string with the original report value.

## The original guard identifies a particular failed operand

The relevant current context is context **3**, session **1**, journey **metro_transfer**, leg **1**, ticket `6e06d009-dca6-4ccd-b139-c6f1a932e07c`, player `2c6c04d7-358b-3034-a651-77d6014b06da`, selected vehicle `5763343161344690827`, car **0**. Exact player, session, ticket, journey, leg, vehicle and car metadata agrees with the parent protocol context. The other retained child context is return_train; it is not merged with metro merely because it selected the same vehicle.

Native row **2678**, parent original call **26**, is simultaneously `admission_first` and `admission_first_false`. These roles alias one actual row. The original call returns normally with Boolean **false**, one recorded original rejection and the reason:

> Wait at your departure platform for the booked service's open doors.

Its original-returned operand capture is available, untruncated and has **zero operand omissions**:

| Original operand | Actual captured value | Meaning at the original guard |
|---|---|---|
| Packet isOnVehicle | true | Packet car is nonnegative; this is not a Simulator authority query |
| Route available | true | Availability check passes |
| Server / departure cycle | 2107 / 1854 | Original departure comparison passes |
| Origin stop and platform | both present | Original references exist |
| Origin readiness | true | Original readiness check passes |
| Distance squared | 15.684391282503167 | Below the original 64 × 64 threshold |
| Actual / required origin platform | both `-8871092428451730219` | Original platform equality passes |
| Door multiplier | **−1** | Satisfies the original **<= 0** refusal condition |

Exact production source `2d7f455a567f906eb7713935c4848356e1dd1ef5`, lines 58–62, evaluates these conditions in this order. The door operand therefore identifies the demonstrated short circuit, rather than relying only on the generic refusal message. Later next-platform and route operands are not invoked/captured in this call. The destination objects were already observed while their original references were constructed; that does not turn the later short-circuited comparisons into executed checks.

The precise native value here is a nonpositive door multiplier. This analysis does not invent an additional native door-animation state from that integer or supply a new implementation attestation for its getter.

## Local attachment, exit delivery and native map removal are separate facts

The source-backed sequence is:

| Retained boundary | Actual observation |
|---|---|
| Start row **2599** | Normal native start changes local vehicle ID from zero to the selected ID/car. The original canMount call returns true; three original box tests return, with exactly one true. |
| Parent event **50** | The original movement method has written its existing send-position-update deadline; the observer reads that field immediately afterward. |
| Non-exit send row **2674** | Original sendUpdate(false) returns normally; its existing deadline becomes zero. Scheduling row **2675** and segment row **2676** return normally. |
| Admission row **2678**, call **26** | Original non-exit guard returns false at the captured nonpositive door multiplier. |
| Server disembark row **2679**, call **28** | The selected vehicle argument and an existing connection are observed; this original call returns inside the admission interval. |
| Client Exit row **2680**, call **29** | Original exit handler runs for that vehicle. |
| Local stop row **2681**, call **30** | Inside the client Exit interval, original stopRiding calls its original exit update and changes local vehicle/siding/depot IDs to zero. |
| Exit admission row **2684**, call **34** | Packet car is −1; original isOnVehicle returns false and the guard returns true via the existing early exit path. |
| Native mutation row **2685** | Original Simulator.stopRiding(UUID) returns normally on the exact already-bound receiver and armed player UUID. |

The retained native code makes the distinctions concrete. VehicleRidingEntity.isOnVehicle tests `ridingCar >= 0`; VehicleRidingMovement.isRiding(long) compares its argument directly with the static local ridingVehicleId. Neither is a query of the persistent Simulator map.

The native Simulator methods have separate bodies: ride(UUID,long) writes its map; stopRiding(UUID) removes from that map. The only captured metro authority mutation is the normal **stopRiding** removal. Its first/latest mutation roles alias the same row. Its `binding_original_admission_call=26` identifies where the receiver reference was learned, **not** which packet caused the removal. Its `original_call=0` supplies no direct parent-call correlation. It has no vehicle argument; zero must not be substituted for that absence.

The same receiver was returned by both metro admission calls; no null or different-reference return was recorded. Before the first scoped receiver binding, native mutation coverage remains limited. Thus “no captured metro ride put” is not a claim about every native map mutation before or outside that scope.

The parent records directly observe the reject/disembark path, the later client Exit and the nested original local stop. The native bodies explain how the observed calls operate. Matching scalar packet summaries and chronological proximity do not provide a unique end-to-end network packet identity, and no such identity is claimed.

Both alternative captured movePlayer clear-site totals—gangway clear and empty-clamp clear—are zero for this selected context. The actual local stop clear is recorded. These are scoped observations, not a global claim that no other native movement or clear ever occurred.

## What the measured intervals establish

All following differences use already-recorded monotonic observation instants within this JVM. They are not epoch time, native schedule time, instruction-level timing or a latency decomposition.

- First attached start completion → original timer-write observation: **4.792887496 seconds**.
- Timer-write observation → non-exit send entry: **1.018583075 seconds**.
- First attached completion → non-exit send entry: **5.811470571 seconds**.
- Admission completion → client Exit entry: **56.282871 milliseconds**.
- Client Exit entry → nested local stop completion: **0.309224 milliseconds**.
- Local stop completion → native map-remove completion: **2.879497 milliseconds**.
- Local stop completion → terminal native component snapshot: **263.856453 milliseconds**.

Retained native startRiding code assigns the local ID and only takes its immediate sendUpdate(false) branch when that assigned ID is zero. The recorded successful local assignment uses a nonzero vehicle. The original movePlayer code arms its existing currentTimeMillis + 1000 ms timer only when the original computed local X/Z movement is nonzero and no deadline is already armed. The original tick method polls that deadline; sendUpdate resets it.

This supports an observation: local attachment and the later native non-exit admission are distinct boundaries, with a measured interval between them. It does not establish why a particular controller callback or original movement operand was delayed, nor does it authorize shortening that timer or injecting an update.

The exact retained isRiding(long) body has no cooldown/shift filter. However, the selected native disassembly does not include the body of getRidingVehicleCarNumberAndOffset. A later controller getter or guard must not be inferred solely from the earlier local-ID assignment. Client's separate source/guide review owns that remaining controller path.

## Capture quality and remaining limits

The native component is a normal, present, closed component, not a cap-refusal fallback. It retains two of three selected contexts. Global counts record zero observer errors, capture refusals, pending captures, unobserved completions, late completions and unavailable receiver bindings. The parent protocol retains all 74 events with zero event drops and zero errors.

Metro has **110 created captures, 14 distinct retained rows, and 96 captures without a retained role**. Its 99 original start calls all have recorded normal completion counts, but only three distinct start rows survive first/latest/first-attached retention. Intermediate operand values remain unavailable. There are two completed admissions, one mutation, one local stop, one non-exit send, two scheduling calls, two segment calls, one server disembark and one client Exit, with no captured abrupt completions or refusals.

The global `unmatched_completion_rows=3` is consistent with the three parent exit=true send-update calls: the child deliberately excludes those at begin, while its return handler counts a return without a matching token. All three corresponding original returns are present and normal. It is not evidence of three native exceptions.

The controller component is present but has **zero contexts/rows** and `wrong_thread=51030`, with its other recorded error/refusal counters zero. It supplies no missing path/preparation/getter values. CI owns the source diagnosis of that observation gap. The absent controller rows must not be treated as proof that no controller work occurred.

All retained native rows and exact source spans are bound in the literal receipt. Native disassembly is the previously preserved pinned evidence; this analysis adds no fresh installed-JAR equivalence claim. Source semantics, scalar observation points, packet association and persistent authority remain separate.

## Supported next decision

**No production or fixture behavior correction is cleared by this native analysis alone.** The original guard demonstrably applied its existing protected admission rule, and actual local clearing is accounted for by the recorded exit path. Keep original admission thresholds, actors, tickets, item/fund custody, timers, schedule bounds and platform safety assertions.

The remaining useful discriminator is the original controller's already-held state and original getter/query results at the first actual local-riding branch: current path/release/preparation state, which guard returned, and whether a valid ordinary approach still existed. That is the precise gap in the empty controller witness and the companion controller review. It should be resolved before deciding whether an ordinary-input/controller correction is supported. This is not a proposal for a new broad worker observer or a blind rerun.

## Reproducible evidence package

The static proof passes **440 checks**, including all 29 original encoded native rows, exact role aliases and parent context joins, the 23 selected original values, 26 literal source spans and the original rejection/clear operands.

- Complete literal/source selections: `b379c81f17284431c08bf0db61b1ab8201087d5d`
- Static proof: `bae612cea223617b3e50cd32ea6e03f54b0751ae`
- Checker: `0da7026a0072a9b3067c7682474280119bb14a50`
- Fourteen complete replay inputs: `99c8aef5067076f82a76a570414ccef5f961d335`

No source or runtime mutation, original endpoint acquisition, or parser-factory invocation occurred.
