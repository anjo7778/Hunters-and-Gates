# Current canonical Journey: total-deadline episode

## Decision

The recovered current run proves exhaustion of the unchanged 75-minute fixture total while the fixture awaited a private-charter offer. It does not identify a failing original `PrivateAirService.offer` predicate or prove a timetable/selection mismatch. No gameplay, boarding, actor, pacing, clock, or deadline correction is justified by these records alone.

This is run **47501304718**, job **145615714970**, on PR event head `157af49f3f8073843c6bb5a89d70df3dc34ec2a5`, executed test merge `e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f`. The strict Journey verifier was skipped after the native step failed. Reported completed earlier itineraries are partial evidence within that failed run, not a qualifying pass.

The full original report is `b82e18e0264134183dc032c0ffa3aa0257d36a34` (1,509,423 bytes; SHA-256 `9b42b88f2ff9f543df5007696d78c8266b117746d376d50e6b2d2f7b20d0f278`). The watchdog is `a72cd0b8d571dcec719bd8e83d48a34c7b32e68b`. Each was fetched once from its saved Git copy and completely rehashed. The original endpoint was not used again.

## 1. Terminal fact and snapshot age

The report says:

- `reason=total`, `total_elapsed_ms=4500046`, `total_limit_ms=4500000`.
- Step sequence 993: **wait for a real empty charter aircraft with open doors**.
- `step_elapsed_ms=3939`, `step_limit_ms=240000`.
- Outer report time: **2026-12-05T10:18:11.509340508Z**.
- Thread snapshot time: **2026-12-05T10:18:11.525609191Z**.

The original log starts that wait at **10:17:37.0107494Z** and prints the watchdog failure at **10:18:12.2078502Z**, a difference of **35.1971008 seconds between those log timestamps**. That interval is not the same quantity as the 3,939 ms watchdog progress age.

The exact watchdog source retains one immutable `totalStart`. For this native-clock step, a strictly advanced original native reading moves the step-progress reference to the reading's original `observedAt`. It does not move totalStart or the native deadline. Timeout arbitration checks total expiry first, then native-schedule expiry, then step/native-clock stall. The terminal reason therefore identifies the guard that fired; it is not evidence that the current per-leg budget also expired.

The exact WorldSmoke source publishes a running report every 15 seconds, before that tick's `step.done` callback, and also at step boundaries. On timeout the independent watchdog parses the last completed published report and replaces only the outer terminal fields. It expressly makes **no post-timeout world queries**. The remaining nested values are the previous completed snapshots, not fresh observations at the new outer timestamp.

The last retained memory sample has fixture elapsed_seconds 4490, versus total_elapsed_ms 4,500,046 at timeout. Their shared original start and integer flooring place that memory sample roughly 9–10 seconds before expiry; this is not an exact timestamp for report serialization or every nested probe. The five charter readings end earlier within that retained report. Neither the outer timestamp nor the word `final` refreshes those values.

Source: WorldSmoke lines 75–99, 116–135, 530–606; Watchdog lines 85–149 and 235–310. Exact source identities and byte slices are in the binding/literal bundle below.

## 2. What all six retained timetable records establish

Every retained progress row was checked: **1,177 rows across six waits**. They are monotonic, preserve the original 50 ms native-clock/server-tick relation, remain under the 4,096-row cap, and are at or before their respective frozen native deadline. Each completed leg's last retained riding ID equals its reported boarded vehicle.

| Wait | Retained reads | Native budget (ms) | Retained native elapsed (ms) | Retained wall elapsed (ms) | Native budget remaining at last read (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| International train | 119 | 2,207,100 | 239,400 | 239,358 | 1,967,700 |
| Return train | 260 | 1,803,300 | 525,250 | 525,214 | 1,278,050 |
| Metro leg 1 | 714 | 2,207,100 | 1,446,800 | 1,446,827 | 760,300 |
| Metro leg 2 | 38 | 2,207,100 | 75,150 | 75,162 | 2,131,950 |
| Passenger flight | 41 | 1,742,550 | 201,250 | 201,188 | 1,541,300 |
| Current private charter | 5 | 2,327,350 | 20,150 | 20,157 | 2,307,200 |

The five completed boarding waits sum to **2,487,749 ms**, about **41 minutes 28 seconds**, or 55.28% of the fixture's total limit. This is a sum of the emitted first-to-last completed reading intervals, not all elapsed time in their steps, CPU time, a guarantee of complete scheduler coverage, or a diagnosis of delay.

The current charter entry was server tick 71,400 / native time 1,796,465,077,486 ms. Its immutable native deadline is 1,796,467,404,836 ms. Its fifth retained read is tick 71,803 / native time 1,796,465,097,636 ms. The entry `residual_millis=584814` and `rotation_millis=1742527` are bound-construction facts; residual is not a terminal countdown. The recorded 2,307,200 ms remainder is calculated only at the fifth retained read.

For AIR the nested `fixture_total_limit_millis=2700000` and `boarding_wall_limit_millis=2700000` belong to the approved AIR observer/per-leg wall guard. They do not replace the enclosing modern-complete fixture's 4,500,000 ms total. At the retained snapshot the charter AIR wall elapsed is only 20,158 ms, including its initial observation delay.

The source constructs a leg's bound once, retains its entry/deadline/history through menu transitions, and compares later schedule definitions with the frozen definitions. The first authoritative riding read closes that wait. On itinerary completion the current top-level wait is removed, while the completed leg keeps its entire native_wait receipt. That explains why top-level native_waits contains only private_charter; it does not discard the five earlier receipts from this analysis.

Source: Transit lines 302–365, 1567–1650, 1918–1937; NativeAirTimetableObservation lines 10–125; NativeTimetableObservation lines 75–158.

## 3. Earlier progress and whole elapsed budget

The report retains completed bus and border-taxi journey records, followed by paid international train, return train, two-leg Metro, and passenger-flight records. The four paid transit transaction records retain their exact tickets, actor-bound transaction data and wallet debits. The final reported wallet is 908,308. There is no private-charter transaction or completed private-charter journey. Reload remains an empty object and the same-world reopen phase was not reached.

The log and source-bound receipt locations agree on the ordering:

| Stage | Selection log time (UTC) | Completed-itinerary verification log time (UTC) |
| --- | --- | --- |
| International train | 09:18:49.1078593 | 09:24:06.5082677 |
| Return train | 09:24:06.5085110 | 09:34:08.4079190 |
| Metro transfer | 09:34:08.5079174 | 10:00:42.7079476 |
| Passenger flight | 10:00:42.9090443 | 10:17:14.2107910 |
| Private-charter selection | 10:17:14.3108838 | Not reached |

These are log milestones, not a profiling decomposition. In particular, public-flight selection to completed-itinerary verification spans more wall time than its retained native boarding wait. The full log also contains movement-checkpoint intervals of approximately 122.700 seconds at 6,656 m and 89.099 seconds at 512 m, each followed by the next verification step. Those intervals do not identify a blocked original call or prove a scheduling defect.

The previously preserved 994-line verification timeline includes the separately logged beta-warning display message. It should be described as **994 Modern verification log messages**, not 994 watchdog step starts. The current report's watchdog sequence is 993; its checks list also includes the special beta-warning acknowledgement. This precision change does not alter the episode outcome or any original bytes.

## 4. Current charter selection: compatibility established, cause still unmeasured

The last completed passenger flight reports aircraft `7187504796414480500`, origin platform `8867832515351551287`, destination platform `3443099749344520154`, and native route `-6821857069838878450`.

The charter asks the reverse platform pair on the same route. Both retained AIR siding schedule definitions explicitly serve the requested adjacent pair in the actual three-platform route list. The same public aircraft is present in the charter fleet. Thus these recorded values do **not** prove a route, destination or selected-platform mismatch.

In the retained charter reads that aircraft is on-route, with the requested current/next platform IDs, and the retained fleet samples have door_multiplier -1. Its head advances between the entry and fifth retained fleet snapshots. The other two retained aircraft are not on-route. These are actual timetable snapshot values. They are not synchronized original Offer operands, do not enumerate every Offer evaluation, and do not prove why the fixture's latest completed Offer was unavailable.

The terminal UI snapshot says: “Wait for an empty aircraft at this airport with open doors for the selected destination.” Its private-flight row has no action. That is retained menu evidence; the fixture's separate asynchronous availability checks are not recorded by that menu snapshot.

The exact production Offer checks facilities and readiness, a registered direct public route, fare bounds, simulator/endpoint presence, then each candidate's original platform/route/door/rider/passenger/reservation/capacity conditions. The returned Offer contains available/message/fare/aircraft/route. The fixture's existing server submit performs one fresh player lookup and one original Offer call. On client completion it reads the returned Offer, clears the future and advances only if available. No existing report field retains that call's result, normal/abrupt completion, call/consume timestamps, or pending state.

The production reserve path also re-runs the real Offer before making the booking; the source does not support moving a booking ahead of availability or changing native authority. The complete current source has been read, but source control flow cannot invent the missing runtime operands.

Source: Transit 1567–1586; PrivateAirService 19–92 and 187–197. The narrow actual-e364 directory response binds PrivateAirService to `21119d11d1f64d3eb1102fec710239353daefe9e`.

## 5. Runtime, memory and stack limits

The retained runtime-cost snapshot covers **71,896 completed active server tick calls**, with summed duration **691,292,535,828 ns** (about 691.293 s), and 71,799 observed transport passes totaling 3,425,906,607 ns. Observer errors, unbalanced contexts, active tick/pass counters and transport-budget violations are zero in this snapshot. The active counters are instantaneous observer state, not absence of earlier work.

The source explicitly excludes scheduler sleep and paused integrated-server loops from that active-call duration. It is not CPU time and cannot be subtracted from fixture wall time to label the remainder as starvation, deliberate pacing or one particular native wait.

The retained rolling memory history contains 180 samples, from elapsed 1,800 s through 4,490 s. The final GC counter is 42,329 ms / 1,173 collections and final sampled heap use is 5,890,899,968 bytes. Runtime high-water sampled heap use is 8,151,875,912 bytes under the 8 GiB maximum. These are whole-JVM samples, not addon allocation attribution; they can miss peaks and do not by themselves diagnose the timeout.

The watchdog captured 34 of 34 observed threads. The server was TIMED_WAITING in waitForTasks / waitUntilNextTick, and the render thread was RUNNABLE in the GLFW swap path. This instantaneous sample is different from earlier Journey chunk-wait snapshots; it neither proves uninterrupted responsiveness nor supports importing their cause.

The canonical job does not set the movement-observer opt-in. The exact source returns an empty observation map when disabled, and the recovered whole derived wrapper explicitly reports the parent section absent. No movement, chunk-request, vehicle-ticking or eligibility-call absence is inferred from that absence. Earlier ED600's observer counts and failures are not this episode's evidence.

## 6. Preserved evidence and next discriminator

The factual review is frozen before any proposed source change:

- Literal bundle `9aac882761ef6f426cbcde23e342d6753856d022`: 205 complete selected JSON values, all six whole native-wait containers, every one of their 1,177 retained rows, the complete watchdog, 22 whole log lines and 21 exact source slices.
- Static checker `60fda5e7d21d01f04f5f98bee265c439b829ec27` and lexical indexer `b2c37a926cb2e9b9e3ad9fd7c0ef5de310abeda7`.
- Proof `b971b208cea0d900dfa5953d366af45156751547`: **5,811 checks pass**, with original UTF-8 offsets, Git/SHA-256 identities and raw numeric lexemes preserved.
- Source binding `d4df8c5db33b79688e9834cd5fe09e82b67b57d5`; reproducible input manifest `75d9473b1c23c77862a337cb2d09b3881697123e`.
- Earlier complete log chronology `ebf4b5aa2be619be243646ddb45844d7ab2c8b76` and literal timeline `301e254c1e570cfafcc104e01531f2ef0d7bd1fd` remain unchanged, subject to the verification-message wording precision above.

The remaining discriminator is the fixture's already-returned original Offer and the freshness of the latest completed timetable probe, rather than another observation of the last published report. A separate source-supported proposal may retain those exact original call/completion values and timestamps, with explicit pending/normal/abrupt states, without adding a world query or scheduled probe. This document does not authorize or implement that diagnostic. It supports no widening of total/leg bounds, change to actors or tickets, forced boarding/pose, preloading, altered native work, or arbitrary pacing.
