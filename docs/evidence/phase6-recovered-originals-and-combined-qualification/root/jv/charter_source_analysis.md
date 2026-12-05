# ED600 private-charter source-order audit

## Finding and decision

**The exact ED600 fixture order is consistent with the production charter API. No purchase-before-availability correction is supported.** The fixture waits for an existing eligible aircraft, refreshes the actual terminal, then buys its charter. The production purchase method repeats the same availability query before creating the reservation and paid ticket. An earlier purchase cannot create or summon an aircraft through this API.

This is a source audit of ed600a3db3aa4094b83d755060bef2c96b2bcdf4, tree c81d0623d471cf68404e5cababeb5fb76612e10e, sole parent 286959d27d47b25adcb912190cd5af2ab163de9c. It uses actual Transit 11acf67e99fc799ce3a67b1ddc10859eefd2dac5 and WorldSmoke 32691ce2c487a3d8863e2427fa7ea91bdb2c398a. It does not substitute the later Ferry controller or future combined-source inputs.

Root has preserved the complete ED600 original job log as b2220f06cdd30bb0c5f2de8ead424d7d6d5af2f7, with custody 9662fd576c2500cf44bedb23cb29b131064e4df8. Root reports an actual total-deadline marker at the charter availability step, after passenger_flight completion. This audit did not retrieve or parse that original log. The complete JR2 report and watchdog remain uninspected here. Their actual state must be assessed before attributing this episode to a specific availability, scheduling or progress failure.

No behavior, fixture ordering, deadline, actor, ticket, native scheduling or instrumentation change is proposed or authorized by this record. Modern529b remains a separate diagnosis hold with both failures preserved.

## Exact fixture sequence

Transit lines 234–235 append passenger_flight and then private_charter with the flight as its reverse reference. The reverse reference contributes only the prior destination/origin facility pair. select() obtains an actual quote and constructs new Leg objects for the charter, including its own original native platform and route identities. The charter therefore does not reuse the flight's native observer, pending reading or wait entry.

The ordered append() sequence is:

1. Select the generated origin/destination pair and quoted route.
2. Explore only the existing endpoint footprints and verify both endpoints.
3. Open the actual travel terminal and select the CHARTER filter.
4. Wait for a real empty charter aircraft with open doors.
5. Refresh the actual private-aircraft offer.
6. Record the native wallet and existing tickets.
7. Use the displayed charter_buy action for the selected destination.
8. Verify exactly one matching paid player ticket and its chartered aircraft.
9. Approach the origin and undertake the original authenticated boarding and journey checks.

The availability step precedes wallet-baseline capture and charter purchase. It is the current gate, not an observation of a purchase already attempted.

The complete charterOffer() method calls nativeWait() first. Until an original AIR timetable reading has completed and been consumed, it returns false without submitting the offer query. Once that prerequisite exists, it submits PrivateAirService.offer() on the original server thread for the exact fixture player and endpoints. A completed unavailable result is discarded; another original offer may be submitted. Only an available result stores its aircraft ID and completes this wait.

Consequently, entering the named step alone does not prove that the first native read or any original offer call completed. A pending first read, pending offer future and repeatedly unavailable offer are distinct possibilities until actual recovered evidence separates them.

## Production availability and purchase contract

The production implementation is PrivateAirService 21119d11d1f64d3eb1102fec710239353daefe9e.

offer() requires the transport state, both airport facilities, native readiness and completed origin. It selects a direct registered public FLIGHT route whose service remains available, checks completed destination and cross-border policy, then resolves the original native airport platforms and route. It examines the existing public fleet; no reservation, ticket, debit, spawn or departure call occurs in this method.

An aircraft is eligible only when all of these source predicates hold:

- Its current platform is the requested origin, its next platform is the requested destination, and its current or next route matches the original native route.
- Its native door multiplier is positive. The method does not separately call getDoorsOpen() or isMoving(), so this audit does not substitute those predicates.
- Its actual native on-vehicle rider count is zero.
- The transport state's passenger collection for that native vehicle record is empty.
- No current nonterminal player charter reserves that aircraft.
- The existing vehicle record or registry capacity permits the offer.

A route quote or timetable opportunity does not establish these occupancy and reservation predicates. TransportService.quote() supplies a route itinerary; the stricter offer contract supplies a currently eligible exclusive aircraft.

CityTerminalPortal de102cc7463781fcccebc472f522f6e152f04f8e calls this same offer() while displaying CHARTER rows. It exposes charter_buy only for an available offer and embeds the actual aircraft ID and fare. The action dispatches to reserve(), which checks the real departure-terminal proximity, calls offer() again, rejects changed aircraft or fare, checks travel access and actor booking eligibility, then performs the existing route, wallet and ticket transaction. It does not reserve an unavailable aircraft and wait for that purchase to cause a departure.

NativeTrainDispatch 5510725b64e4b31749847316a89b938581f4a566 makes its original native departure decision from the component, siding, actual vehicle and fleet snapshot. That method contains no charter-purchase prerequisite. MtrJourneyServer 8fb4f459f381f68b8b5a2b63ea5316f01f6f61a2 separately observes original boarding/arrival and advances or retires already-created charter reservations. The source therefore shows no circular contract requiring the fixture to buy a charter before an aircraft can satisfy offer().

Refreshing and purchasing after a positive offer remain subject to the original fresh revalidation. There can be an ordinary changed-offer race, but this terminal episode ended while still waiting for availability; this audit does not assign a later purchase race as its cause.

## Native timetable budget and outer deadlines

The charter's NativeAirTimetableObservation is constructed from its exact original origin, destination and native route. It freezes the existing connected AIR component, finite non-real-time siding schedules and model/topology/capacity definitions. Subsequent readings must preserve those definitions. Actual native IDs can change only within the existing bounded native pool/ownership rules.

NativeTimetableBound cd5f1e4a1c1cc9766ab30df8a62739d0c923ae31 computes:

- A complete rotation consisting of each siding's maximum original departure gap plus its circuit and 10,050 milliseconds of grace/quantum.
- One additional residual circuit plus grace for the currently active vehicle, if any.
- The sum rounded upward to the original 50-millisecond quantum, with a maximum budget of 2,700,000 milliseconds.
- A fixed native deadline equal to the original entry time plus that computed budget.

This is a bound on native timetable opportunities. Its source does not guarantee that a public aircraft will be empty and unreserved at every opportunity.

Transit retains this charter's own observer, entry, deadline, wall start and history through the subsequent menu/ticket/boarding stages. A step-name change drops only the stale pending read handle and requests a fresh timestamp for the new exact watchdog step. It does not reset the computed timetable deadline. The AIR observation is requested at the existing five-second interval after its first reading, and the original 4,096-progress-record bound remains.

There are three separate timing controls:

| Control | Exact source behavior |
|---|---|
| Ordinary complete Journey run | WorldSmoke sets a 75-minute total and a 240-second step/stall limit. |
| Charter AIR wait | Transit preserves a separate 45-minute wall maximum from its first native-wait invocation, plus the fixed computed native timetable deadline. |
| Independent watchdog | expire() checks total elapsed first, then native-schedule expiry, then step or native-clock-stall. Progress refreshes only the current step's stall baseline; it never resets the total start. |

The AIR entry metadata also contains a 2,700,000-millisecond field named fixture_total_limit_millis. That nested diagnostic label is not the enclosing ordinary WorldSmoke run's 75-minute enforcement. The source distinction must be preserved when reading the report.

The root-reported total-deadline marker therefore does not by itself establish that the charter exhausted its native deadline, violated the 45-minute AIR wall limit, or stopped advancing its native clock. Total is the first selected reason if multiple limits have expired. Nor does a separate 45-minute allowance promise 45 minutes of remaining whole-run time when a late itinerary begins.

## Exact remaining discriminator

The complete original report/watchdog should first establish the charter's actual entry, retained native progress, final fleet and schedules, snapshot time and terminal runtime state. Those original bytes may distinguish a progressing legitimate schedule wait from a pending or stalled native read. They must be read before proposing another observation.

The specific offer decision is not recorded by the current charter wait. charterOffer() consumes unavailable Offer values but stores neither their message nor a per-call result. The retained AIR timetable fleet includes current/next platform and route, door multiplier, on-route state and positions. It does not include the actual native rider count, transport passenger set, existing charter reservation or the capacity predicate evaluated by offer(). A terminal screen snapshot may expose a displayed message, but it is a separately timed UI query and is not automatically the latest original offer result.

The decisive missing fact, if the recovered report cannot supply it, is **whether the original exact-endpoint offer returned, and which actual availability predicate prevented an eligible empty aircraft at that time**. Coordinate-only fleet matching, a progressing timetable or a route quote cannot substitute for that original decision. This record describes the gap; it does not authorize another diagnostic.

## Evidence and verification

All 15 read source bodies, totaling 440,984 bytes, were independently rehashed and bound to actual ED600 narrow directory tuples. Thirty complete source selections retain the relevant method/control-flow ranges. The 258-check pure V8 proof verifies their exact hashes, literal source order, original deadline/offer guards and actual source-role binding. These are static checks, not runtime or acceptance tests.

- Full source/literal binding: 6385a8295b49217b4f1a5b9ff2c946d0c6ecc7a2.
- Static proof: 5d0e72701f6004a43e04c44174c708717a1792ea.
- Reproducible checker: e36da69e0b80febc3d50793ebf6d83c55b856a9d.

No original endpoint, archive, native process, JVM, future poll, callback, source edit or ref operation was performed. The actual ED600 failure remains distinct from the earlier 286 taxi step timeout and from Modern529b.
