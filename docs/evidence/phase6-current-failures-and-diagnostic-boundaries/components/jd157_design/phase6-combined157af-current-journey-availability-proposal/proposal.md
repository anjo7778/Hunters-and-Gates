# Current Journey: budget decision and passive availability proposal

## Source-backed decision

No behavior correction is supported by the current recovered report. The separate factual review is frozen at `8d8bc090f62920774bbc950b7f4dabcb17da2888`, with source/literal proof `b971b208cea0d900dfa5953d366af45156751547`.

The additional exact-source review resolves the budget question:

- Current `NativeTimetableBound.java` is `cd5f1e4a1c1cc9766ab30df8a62739d0c923ae31`, under `addon/src/testSupport/java/com/huntersandgates/test/`. Its exact-e364 directory receipt is `28b1c59463b6f010a9c85ba07da5ca6eacba8a49`.
- The formula adds, for every retained siding, its maximum cyclic departure gap and its circuit plus 10,050 ms. It adds the active siding's full circuit-plus-grace allowance, then rounds the sum upward to 50 ms. The resulting deadline is original entry native time plus that budget.
- All six current recorded rotations, residuals, budgets and deadlines reconstruct exactly. The charter rotation is 1,742,527 ms; active-circuit allowance is 584,814 ms; rounded budget is 2,327,350 ms. Its recorded last read still precedes that deadline by 2,307,200 ms.
- This is a per-entry native allowance. It does not reserve a native turn, predict an unadmitted departure, extend the fixture total, or prove that every required leg fits within the remaining global wall time.
- The 167-check static source/arithmetic proof is `6eced33ca8223a3f4234492029d3590a3a187f5e`; checker `97029b0348bbd4aa0dc5b80921b96f2200d2b662`; complete source selections and recorded operands `43042118a219b59b7b18368a8c11027dcb7b6baa`. No Java/native scheduling simulation was run.

The exact current fixture calls `append(charter, flight)`. Its reverse branch supplies one candidate using the completed public flight's destination and origin. Selection calls the existing `TransportService.quote` once for that candidate and accepts its original available/one-leg/bounded-distance result. The retained charter origin/destination/native route agree with the reverse pair in the reported native route definitions.

There is a source distinction worth measuring, not patching speculatively: `TransportState.itinerary` ranks by earliest arrival, then fare and route IDs; `PrivateAirService.offer` chooses a direct public route by fare then route ID before testing the real fleet. The current report does not retain the fixture's Quote return or the original Offer return/internal selected route. The different ranking rules alone do not prove an actual mismatch. No current source or record supports changing either ranking, the native timetable, the selected airports, the booking order, or any deadline.

Additional complete sources: `TransportService.java` `c681aea7bfafe7a831542920ef127a9958396632`; `TransportState.java` `b376f083beac7e0ae854833910c9247dadfb500c`; `PrivateAirService.java` `21119d11d1f64d3eb1102fec710239353daefe9e`. All are bound to actual e364 metadata in `de48ad3c5e6d4d5053087b42072a4620b8ac9411`.

## Recommended next observation

Prepare one opt-in, test-only availability witness. Its purpose is to distinguish:

1. A normal returned unavailable Offer.
2. A returned available Offer that has or has not yet been consumed by the existing client callback.
3. A submitted request whose original server body has not begun or has not completed.
4. An original server call or existing client join that completed abruptly.
5. A recent completed timetable probe from an older last-published report.

It must not turn a result into authorization, invoke Offer again, refresh a menu, reserve an aircraft, add a future callback, poll a future again, or replace any actor or result.

### Exact existing capture points

**Selected quote.** In current Transit `select` lines 420–449, retain the already-returned original Quote and the selected original candidate context for the private-charter Ride only. Record its scalar available/message/fare/departure/arrival and selected route IDs/endpoints/modes, plus the original selection sequence. Use the already-returned immutable route values. Do not run the planner or quote again, alter candidate iteration, widen its 128-candidate or distance bound, or change the original available/leg-count/distance short-circuit. Failed selection is an observation, never a fallback selection.

**Offer submission and server body.** At current `charterOffer` lines 1574–1584, assign a diagnostic call ID around the existing single submit. Retain its original player UUID, exact Ride/context, origin/destination and the existing server/lookup identity relation. Inside that same existing server lambda, observe the result of the original fresh player lookup, then call the original `PrivateAirService.offer` exactly once with exactly its existing arguments. On normal return retain the original immutable Offer fields and a monotonic completion timestamp. On abrupt return retain only the exception class and completion state, then propagate the same exception. Do not retain Throwable objects or messages.

**Existing client consumption.** In the existing isDone/join branch, record the actual normal or abrupt join outcome and consumption timestamp. Preserve one existing isDone and one existing join, the original pending-handle clear, original available branch and original aircraft assignment. The witness must label server completion and client consumption separately. It must not infer one from the other.

**Existing native timetable completion.** At the existing AIR observer read return, retain only already-returned scalar metadata: call/step identity, server tick, native time, original observedAtNanos, original entry/deadline, and original riding ID. At the existing client consumption retain its consume time and exact original observation-step identity. Preserve the original Reading, original observer, nativeWait return behavior, original requested-vehicle value, 5-second request cadence and all deadline/progress calls. No extra read, join, isDone, callback, clock advance or world query is permitted. The existing full native_wait contents and 4,096-row limit remain unchanged.

All new monotonic timestamps are observational. They must never replace the original submitted-at value, Reading.observedAtNanos, watchdog progress reference, native entry/deadline, fixture start, or any scheduling argument. Encode nanoseconds and native long identities as exact decimal strings where required for lossless downstream interpretation.

### Fresh frozen publication

The current watchdog consumes the last published report, which can predate the most recent completed request. Merely adding fields to the existing 15-second report would preserve that ambiguity.

Maintain a bounded immutable frozen witness value after each original state transition. The independent timeout reporter may copy that already-frozen value; it must not call any world/native API, inspect a future, wait for a callback, or run a new probe after expiry. Label the supplement with its own last-transition and completed-probe timestamps, step/context IDs, closed status, and explicit scope. Keep the older native_wait/report timestamps and data unchanged.

A narrow implementation can use **three existing client-test files and one new helper**:

| File | Intended diagnostic-only change |
| --- | --- |
| `RenderedModernTransitJourneys.java` (current 9c032…) | Passive bridges at the original quote, Offer submit/return/consume, and AIR reading return/consume sites. |
| New `JourneyCharterAvailabilityObservation.java` | Opt-in scope, bounded state/records, exact normal/abrupt/unobserved states, frozen serialization and cleanup. |
| `RenderedModernWorldSmoke.java` (current 32691…) | Bind the actual fixture owner, expose the same frozen supplement in normal reports, and close it at existing terminal/cleanup points. |
| `CityFixtureWatchdog.java` (current 9f454…) | One bounded frozen-JSON publication slot and timeout copy, with no dependency on native/MTR types and no new scheduled work. Existing deadline logic stays byte-identical. |

The watchdog publication API should accept an already-completed bounded value, not a Supplier that could perform a query at timeout. Its publication must not acquire the report file lock on an original world call or force more frequent full-report writes. Preserve the standalone watchdog's source/test compatibility by avoiding a direct native-helper dependency. The supplemental scope must clearly state that the original report remains the last completed report plus this separately timestamped frozen diagnostic.

### Ownership, lifetime and bounds

Arm only for the current private-charter Ride in the actual fixture. Bind the exact fixture/server/player/context and original selection, then compare the already-returned lookup reference with that held actor. Do not use another entity lookup to verify the comparison. Each original callback carries its submission context so a completion from an older step is labeled stale and cannot become the current step's latest probe.

Use a fixed amount of memory: first/latest selected-quote records, first/latest Offer records, first available and first abrupt observations, one latest completed timetable scalar record, and bounded active-call state. Maintain total/overwritten/stale/observer-error counters without an unbounded history. Suggested initial serialized supplement cap is **8,192 bytes / 512 lines**, independent of and without changing any existing report, helper, archive or transport limit. The exact complete serialized projection must be checked before a source freeze; escaped/non-ASCII data still needs the runtime bound and an explicit refusal record. If that cap does not fit the proposed fields, reduce optional diagnostic fields rather than widen existing bounds or silently drop the required call/result/freshness state.

Represent uninvoked, in-progress, returned-normal, returned-abrupt and client-consumed states explicitly. A predicate or getter that the original short-circuit never reached must remain unobserved. Do not fabricate false or zero values for an uninvoked operation. Do not infer a recipient, selected aircraft, successful booking or actual native permission from an observer state.

No new source may retain native bodies, Reading/future objects or Throwable instances after close. Keep only immutable scalar/record snapshots needed by the frozen output. Existing in-flight original callbacks must finish unchanged; close only suppresses future observation and clears observation-owned references. Handle observer registration/publication/cleanup failures inside the observer, without changing original returns, exceptions or finally flow. Disabled and unscoped calls should avoid observer allocations.

### Interpretation limits of the proposed minimum

An Offer `available=false` with the final generic message would prove that original returned result at that call. It still would not identify which candidate aircraft gate failed. Likewise, unavailable Offer returns carry an empty route; they cannot reveal the production method's internal chosen route. The already-returned fixture Quote and native Reading may be compared by context/time, but are not asserted simultaneous with Offer.

Consequently this minimum is sufficient to distinguish normal unavailability from a stalled, exceptional, stale or unconsumed original request. It is not a promise to recover every internal gate cause. If root requires the internal fare-ranked route or per-aircraft rejection predicate in the same diagnostic, that needs a separately explicit scope at those existing original return sites; it must not be simulated by another Offer/fleet read. No such larger instrumentation is authorized or implemented by this proposal.

## Implementation/launch status

This is a concrete **proposal only**. No source, ref, workflow, artifact budget or runtime changed. Before any launch, the exact source must preserve all original call sites/arguments/returns/exceptions and protected actor/ticket/clock/geometry paths, carry complete indexed and unified reversals, satisfy the whole supplemental serialization bound, and receive root/independent review. Native efficacy and any future behavior correction remain unproved.
