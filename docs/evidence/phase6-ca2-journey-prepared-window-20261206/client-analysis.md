# CA2 Journey: native-schedule expiry and discarded held preparation

## Finding

The preserved CA2 Journey failed the existing native-schedule deadline while boarding `international_train` leg 1. It did not exhaust the 75-minute total, and it did not fail the 240-second native-clock-stall guard. The retained ordinary preparation events and tested source support a fixture lifecycle correction: a completed, safely held support window is discarded when the current stopped native visit disappears. The active visit should retire, while an independently validated held-and-closed support window may continue waiting for its exact doorway to reopen.

This is a source-supported explanation of the discarded preparation. The exact reset invocation, tick and in-memory owner reference were not recorded. The proposed correction does not establish that a later qualification will pass.

## Original evidence and tested source

The test used head `e210d901071405b682af9888d9efe6c5acc4f430`, checkout/test merge `4249c1af89252c315faf63b328c1b3ab01365184`, Powers run `47613277149`, Journey job `145967599163`. The exact tested Transit body is `09240dc4eed5e9c862ffe8adacd934ecbe4aa81b`.

The once-acquired complete original log is `a8bb23695b3ed5bc366a2c606b631b62a632f409`, 4,057,832 bytes. It was fully verified through 17 contiguous parts before interpretation; this analysis uses the bounded raw projection `6b31422fecc4aa14aa0dc4f001f83837f2113381` and does not fetch the whole saved log or repeat its original endpoint. Log custody is `4abe20f93061100a431bc2d4041e0475f6669a12`.

Root's separate original artifact acquisition supplied the complete result `52d1143b4969f58074c160207a68c93e8a194647` and watchdog `14a73a85603bc02cfbcc9c569e503d3bf9f437bd`, after all 31 unique archive members and CRCs were verified. Inventory is `28d03b65d6813ba70405770e5129092206ecac18`; text custody is `d2c0e26c68c8cd92304511e71eb914a9944ef56e`. There is no `source.json` member in that complete inventory. Source binding comes from the registered job/checkout and the report's actual `source_commit`.

Exact report value substrings, source spans, byte/UTF-16 offsets and hashes are retained in `report-source-literals.json`. The earlier bounded log projection and deadline-source binding remain unchanged inputs.

## Keep the clocks separate

| Observation | Exact value | Meaning |
|---|---:|---|
| Watchdog reason | `native-schedule` | The original native deadline expired. |
| Total elapsed | 3,481,375 ms | Below the unchanged 4,500,000 ms total limit. |
| Step elapsed | 53 ms | Age since the last accepted native progress reset of the stall origin. |
| Active native entry | 1,796,536,177,336 ms | `native_waits.international_train.entry_native_millis`. |
| Active native deadline | 1,796,538,384,436 ms | The fixed deadline for this wait. |
| Native budget | 2,207,100 ms / 44,142 ticks | Existing finite timetable bound. |
| Last retained report reading | 1,796,538,374,286 ms, server tick 62,296 | Older than the last original-log sample. |
| Last original-log timetable | 1,796,538,384,436 ms, server tick 62,499 | Equals the deadline; it is not the later exact Reading which triggered strict expiry. |

The tested watchdog's native comparison is `current > limit`, not `>=`. Its `nativeProgress` method advances the stall origin when the original native clock advances. The 53 ms value is therefore not the boarding-step duration. The separate read-only boarding component froze its diagnostic entry and deadline 50 ms earlier than the active native wait; these records must not be combined into a single clock identity.

The two fixed schedules give residual `593584 + 10050 = 603634` ms and rotation `(600000 + 593584 + 10050) + (200000 + 189780 + 10050) = 1603464` ms. Their sum is rounded to the existing 50 ms quantum, producing 2,207,100 ms. The report retains 1,085 progress records and normalized schedule revalidations. Their riding strings are empty; this does not prove 1,085 evaluated negative authority queries because requested vehicle zero omits that query in the original source.

These facts are bound to watchdog source `7c7c20b5fed1e9090b28d07274c3136cbc04e648`, timetable reader `146847ae46ff09d739fa357ed28f76659174cc56`, and finite bound `cd5f1e4a1c1cc9766ab30df8a62739d0c923ae31`. No change to any of them is proposed.

## Eligible visits and the retained phase sequences

The complete log has 1,091 boarding decisions: 1,083 selected `none`; eight selected an eligible doorway. The eight samples cover four visits, alternating between two native bodies:

| Samples | Client ticks | Selected native body |
|---|---|---|
| 22–23 | 19,207–19,248 | `-4982992940804945966` |
| 355–356 | 32,704–32,745 | `87296267509468984` |
| 614–615 | 43,211–43,252 | `-4982992940804945966` |
| 947–948 | 56,702–56,742 | `87296267509468984` |

All eight retained eligible samples have counts `[1,1,1,1,3,3]`: matching itinerary, stopped/open fleet and three platform-valid native boxes. This is original eligible selection, not proof of native attachment or admission. Matching later visits preserve the same body, model, car, native box and world target at their respective platform flank. The other body cannot authorize release of a retained same-door window.

The log preserves only the first eight preparation transitions. The report preserves exactly the contiguous last eight of 22 transitions, with 14 omitted from that report. Together they expose 16 distinct events; events 9–14 remain unavailable. Two contiguous pairs are decisive:

- The first-eight log has preparation 3 held at tick 19,210, its same-vehicle closure at 19,282, then preparation 4 created at 32,698. There is no intervening preparation event.
- The final report suffix has preparation 7 held at tick 43,232, its same-vehicle closure at 43,283, then preparation 8 created at 56,699. There is no intervening preparation event.

Both closure records show a crouched, grounded actor at its retained collision top, with zero horizontal velocity, no forward/jump request and a nonpositive native multiplier. The report also captures an ordinary preparation 8 support/centering invalidation, followed by preparation 9's held and closed state. Those invalidations must remain effective.

## Source mechanism and correction boundary

In tested Transit lines 1290–1303, current-visit reconciliation resets an owner when its matching visit disappears or changes. `resetClosedRailApproach` also clears `leg.railPreparedWindow` when it is the same object as `owner.prepared`. That clear has no preparation event. By contrast, the existing held-support invalidation at lines 1458–1477 and same-door fresh release at lines 787–796 both record their phase before clearing the window. Failure cleanup is a separate terminal boundary.

Thus the actual contiguous phase pairs, together with the exact clearing sites, support silent loss of completed prepared support at the current-visit lifecycle boundary. They do not reveal the precise reset tick or which context predicate was evaluated in that invocation. A completed support wait has a different lifetime from a stationary visit: the original fresh-opening rule itself requires the passenger to remain safe while the old visit closes and a matching door later reopens.

The proposed correction retains only the exact prepared object which is still held, positively closed and context-valid after this callback's unchanged support validator. It detaches that object from the active visit owner, then runs the original owner/path/input reset. The retained window separately pins player, client level, paid ticket, journey and leg, and is cleared on context or screen invalidation. Unsafe, unheld or unclosed preparations continue to clear on visit loss. The existing legacy-window guard prevents another body from taking a new approach owner while the retained wait exists.

The original support checks, exact same-door fresh-open release, positive native entry permission, ordinary physical input, native admission and original clocks/limits remain mandatory. No schedule rotation, actor, route, mount, position, arbitrary delay or different-body release is changed. Validation requires the fresh mandatory qualification on the selected concrete source; the saved analysis and static source checks do not substitute for it.
