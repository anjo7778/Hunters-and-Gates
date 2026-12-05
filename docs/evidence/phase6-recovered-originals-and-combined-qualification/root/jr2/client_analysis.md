# ED600 recovered Journey: timing and vehicle-witness peer

## Decision

**The recovered vehicle and timing evidence supports no additional behavior correction.** ED600 exhausted the original 75-minute total while waiting for a real empty private-charter aircraft. Its earlier border-taxi journey completed. The retained vehicle witness describes that completed road journey; it does not observe the later charter aircraft or explain why an original charter offer was unavailable.

This is an independent complementary interpretation of the actual ED600 originals, not a qualification result for the subsequently composed source. Native's separate analysis owns the charter Offer/timetable causal decision. No clock, pacing, deadline, actor, ticket, geometry, native predicate, source or diagnostic change is proposed here.

## Original identities and preservation

- Source: ed600a3db3aa4094b83d755060bef2c96b2bcdf4; original run/job 47490471534 / 145581813559.
- Complete original report: 6b4fd4e9cbeeb78589b7c910c4a3b43d35e1c02f, 1,536,975 bytes, SHA-256 81b56c6775a489783dceb0f41ed4ad7c21693851396f4e6447c44951b0e704f9.
- Original watchdog: 84ff4731010678a53e4a253f0b867055f676ef00, 18,018 bytes.
- Complete derived movement wrapper: f7a447d197998ce196d5b68db60fd6f341394bf5, 30,453 bytes. This is separately labeled derived JSON, not an original archive member.
- Root recovery: dfb7c5dde45275b8bb3e34c1ccff3685da30577c; inspection ed3f015bdbd98ff8c9204c9beda83560f94a3362.

Each of these five saved Git bodies was fetched once and independently rehashed in full. No original log or ZIP endpoint was requested. Root's recovery records all four exports, no aggregate omissions, strict original JSON parsing and whole-section equality. The supplemental ordinary JSON view used here agrees on the whole movement value; the saved raw report and literal number text remain unchanged.

The exact source/literal binding is de91d64b4135ea35a7942dc2ba904e01ec128220. It preserves forty original-report slices, two watchdog slices and twenty-one source spans from ten complete ED600 source bodies totaling 278,073 bytes. The static proof is 49959ae7d9c939c1ad739474c354cde87685e184; checker 0d538776c2f3c46b7179fced90187558bc1f9e44 passes 138 checks.

## The 5,049 ms value is a stall age

The original watchdog records sequence 993, total elapsed 4,500,017 ms, step elapsed 5,049 ms, total limit 4,500,000 ms and step/stall limit 240,000 ms. Its report timestamp is 08:01:29.589066014 UTC; the separate thread-dump timestamp is 08:01:29.609715063 UTC.

CI's exact saved-log timeline establishes that the charter availability step began at 07:54:46.0265457 and the failure marker appeared at 08:01:30.4264386, an interval of 6 minutes 44.3998929 seconds. This peer read and rehashed that timeline, 75e4c7370d10c749f25405b7ada1193209493aff, rather than retrieving the 4.8 MB original log again.

Those intervals describe different clocks. CityFixtureWatchdog 9f454889 lines 263–282 refreshes the current native step's stepStart to the observation time only after a strictly advancing native clock for the same step token and unchanged entry/deadline. Equal observations do not refresh it. The original totalStart is unchanged. Lines 300–309 test total expiry first, then native-schedule expiry, then step/native-clock-stall.

Consequently, 5,049 ms is the age of the refreshed stall reference, not the full charter wait, a restarted total deadline, or evidence that only five seconds were spent seeking a charter. The TOTAL label has precedence; it does not alone prove the other timeout predicates were false at termination.

The last retained charter row is also bounded evidence:

| Field | Original retained value |
|---|---:|
| Progress rows / schedule revalidations | 78 / 78 |
| Entry server tick | 65,143 |
| Last retained server tick | 72,908 |
| Native elapsed since entry | 388,250 ms |
| Last retained wall elapsed | 388,279 ms |
| Frozen native budget | 2,050,250 ms |
| Native deadline minus last retained native clock | 1,662,000 ms |
| Frozen entry residual component | 307,712 ms |

All 78 native-clock rows are nonregressing, preserve the original 50 ms per-server-tick relation and record an empty riding-native-vehicle ID. The 1,662,000 ms value is a remainder at the last retained read; it is not a terminal measurement. The residual field is a frozen entry-budget component, not remaining outer time.

The nested AIR diagnostic's 2,700,000 ms field and boarding wall limit are the original separate 45-minute per-wait bounds. They do not replace the enclosing 4,500,000 ms total. An unused native timetable budget cannot authorize extending the whole fixture.

## Outer failure time does not refresh nested evidence

CityFixtureWatchdog lines 118–136 parses its last published report and rewrites outer status, recorded_at, current_step, error and watchdog metadata. It performs no new world query and does not run the ordinary fixture's terminal observer publication. WorldSmoke 32691ce2 lines 530–539 and 584–605 supplies the normal report cadence; JourneyMovementChunkObservation 78508af7 lines 557–575 supplies its own timestamp and bounded snapshot.

The recovered movement parent and vehicle subsection both remain current_retained_nonterminal_state, with closed_nanos zero at the watch level. The whole parent snapshot and observation cutoff are 4,693,204,893,418 ns. The latest memory sample still records elapsed_seconds 4,486. These are retained observations, not refreshed terminal data.

The vehicle subsection receives the current published step string from its parent. Its last_published_fixture_step therefore says the private-charter wait even though its retained subject is an earlier closed road vehicle. Each subject's own bound, held-observation and closed timestamps are the relevant clocks. A new subsection snapshot or manager observation does not turn an old vehicle sample into a charter sample.

At the watchdog dump's sampled instant, the server thread is in Thread.yield → BlockableEventLoop.waitForTasks → MinecraftServer.waitUntilNextTick. It is not the earlier 286 processUnloads stack or the older 0dba movement/getChunk stack. This is one bounded thread snapshot, not proof of the entire preceding wait's execution. The file records 26 observed and 26 selected threads under its unchanged frame and character bounds.

## The retained vehicle is the completed border taxi

The subject's exact ticket, logical vehicle and entity UUIDs match the original border_taxi_road report:

- Ticket ec646e5f-1b35-44af-ab77-4c05e5af1391.
- Logical vehicle 4292a07b-6616-3bb8-a1c2-835f72cfe8f1.
- Native entity a5268e4d-2a10-313b-a56d-d284cfd85898.

It is subject ordinal 2, state closed, with reason original_road_completion_checks_passed. Its close time is 942,553,065,180 ns: **3,750.651828238 seconds before the later movement-section snapshot**. Its last held sample is 3,756.557052976 seconds older than that snapshot. Those differences are within the same recorded nanoTime domain, not conversions to an invented UTC capture time.

RenderedModernRoadJourneys 9522db41 lines 198–230 binds the observer after original boarding/model/ticket identity assertions and closes it after original arrival, actual alighting, distance, cross-border and wallet checks. The report contains the completed alighting assertion. Only the last of two road subjects is retained; the preceding subject's per-site history is explicitly unavailable.

There are 2,542 held observations and zero held_reference_changes. The last held reference is the original boarded reference. This is actual reference equality at observed original fixture calls, not a conclusion based on identity-hash uniqueness.

The source resolves the stale-object question narrowly. Each active road observe call re-reads p.getVehicle(), verifies its UUID and the ticket's logical vehicle, and passes that actual local to the witness. RoadTrafficServer 33be2c87 diagnostics separately performs a fresh level.getEntity(registration.entityId()) and reads position/tickCount from that returned native automobile. The witness wraps that first original lookup; it does not replace it or adopt a different returned object.

All 54 scoped diagnostic lookups returned nonnull. **No lookup result row survives the shared first/latest/longest retention**, however. Per-result same-boarded-reference, same-held-reference, UUID and world fields exist only in those individual rows. Therefore this episode cannot establish equality for all 54 lookup results. It also cannot establish a stale replacement or reloaded alternate object. The fresh-lookup source path, retained held-reference equality and missing result-level evidence remain distinct facts.

## Native eligibility and lifecycle scope

For this one retained road subject:

| Original site | Observed result |
|---|---|
| Subject isRemoved | 8,888 normal false returns |
| Discard policy | 4,444 normal false returns |
| Entity frozen | 4,444 normal false returns |
| Entity ticking range | 4,444 normal true returns |
| tickNonPassenger | 4,444 normal returns |
| Original Entity.tick | 4,444 normal returns |
| Manager startTicking | 7 entries, 7 observed normal returns |
| Manager stopTicking | 8 entries, 1 observed normal return, 0 observed abrupt returns |

The source-bound native predicates are original invocations for the exact boarded/latest-held entity under the held ServerLevel/thread owner scope. The original manager receiver was observed 70,955 times with zero different-receiver observations. These are actual-call observations, not independent requests to test eligibility.

There are seven active-scope refusals. Source 949faf4d lines 221–224 increments a site's entry count before refusing allocation at the original two-active-call limit. Across the subsection, 31,177 site entries minus 31,170 completed calls equals those seven refusals; the entry/return discrepancy is in stopTicking. **The unrecorded returns are not seven failed or abrupt native operations.** Their outcomes were not captured.

The lifecycle wrappers db62b4a2 observe whole original PersistentEntitySectionManager.startTicking/stopTicking methods. They are not direct callback acknowledgements and do not establish initial entity-manager membership. Per-site counters concern the boarded and verified held references during the subject's retained lifetime; they do not claim uninterrupted ticking between every observation. Here held_reference_changes is zero.

Only five completed rows survive; 31,165 completed calls are explicitly not retained. Observer errors, owner-scope refusals and general scope refusals are zero, but zero errors does not erase deliberate retention limits, pre-binding/post-close exclusions or the seven active-call refusals. The original 65,536-byte / 2,048-line parent bound remains unchanged and did not produce a fallback-only record here.

These observations do not reproduce the older 286 taxi STEP failure. They also provide no charter-aircraft eligibility or native rider/occupancy verdict.

## Movement requests returned; elapsed intervals do not identify their internal cause

The movement parent records 8,440 observed movement calls and 5,407 observed chunk-source requests, all with normal returns and no recorded abrupt unwind. There are no active movements or requests at this retained snapshot. Five completed request rows remain and 5,402 are omitted. The scope is the original player's handleMovePlayer → position → Level/ServerChunkCache path, not all native fleet work.

The longest retained request, 3963, occurred during passenger_flight's 512 m checkpoint. Its original request elapsed interval is 50.573591345 seconds. The observed managedBlock interval is only 0.000168110 seconds; the next recorded join begins 50.572660777 seconds after that recorded return. Request 4795 has an overall 28.501632435-second interval, a 0.055545575-second managedBlock interval and a 28.445880192-second gap to the recorded join.

Both rows preserve true factory/scheduled-future, wait-local and join-receiver reference comparisons within the same request. Those comparisons identify the references actually observed; they do not label the unmeasured intervening interval as future blocking, a specific worker, chunk-generation work, GC or scheduler delay. They also do not justify changing the original movement or timing.

The last retained requests, 5406 and 5407, are normal cache returns during passenger-flight destination alighting. They are not charter-wait requests. The 54,677,200 masked nested scopes and cumulative request elapsed sums likewise cannot be turned into an exclusive whole-run cost attribution or a causal claim about another thread.

Runtime-cost data remains similarly scoped: 72,948 active server ticks totaling about 585.765 seconds, zero active tick/pass contexts at publication, no observer errors and no reopen samples. Sampled whole-JVM heap and cumulative GC values are diagnostic observations, not an addon-only allocation profile or evidence that memory caused the charter failure.

## Supported next decision

This complementary evidence does not support replacing the original vehicle, altering entity ticking, changing a movement guard, preloading chunks, changing a timetable or offer order, or adjusting any deadline/cadence.

Native's separately saved source-order audit 27d2e805fdc3cc7a52f3a3fbf128388d31dc3db3 establishes that the production reservation path repeats availability before booking. The original fixture's unavailable Offer results are not retained. A terminal screen message and timetable fleet snapshot cannot supply the unrecorded original offer's occupancy, reservation, platform/route, door or capacity decision.

The correct interpretation remains the actual ED600 TOTAL failure with bounded progressing native-read evidence and completed earlier road/flight stages. Its missing original Offer result remains a causal limit, not authority for a speculative repair. Fresh combined-source qualification is a separate episode.
