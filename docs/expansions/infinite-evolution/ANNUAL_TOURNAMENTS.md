# Optional annual tournaments

An owner can attach one annual local date to an existing registered tournament venue. This schedules an original tournament registration through `TournamentService`; it does not award prizes, resolve fights, create Hunters, or replace the original standings season. The existing season remains 90 native Society cycles. A calendar year in the current calendar is 365 days with February 28 as its last February date.

## Owner controls

Enable a healthy Living Time clock and use the venue's **Annual date** action in the tournament directory or world settings. Enter a date and the original event rules, for example `06-15 national open B`. The corresponding commands are:

```text
/huntertournament annual set 6 15 national open B <registered venue>
/huntertournament annual disable <registered venue>
```

Omitting the venue from `annual set` selects the nearest registered venue in the player's dimension, as with the original manual event command. The existing integrated owner guard controls these tournament edits. Dates use the venue's original country and its configured local-time offset. Calendar notices are separate announcements and never authorize a tournament.

Configuration is prospective. The current annual date and previous occurrences are excluded when the owner configures or reconfigures the venue. A future date can become eligible even if midnight arrives before the next scheduler sample: the authorized configuration records an actual live clock observation for that venue.

## Admission throughout the local date

The server checks at the original 200-native-tick scheduling interval. Once a continuously observed future annual date begins, it remains eligible throughout that local date while the original gates are unavailable:

- The original venue must be loaded, intact, and free of another active event.
- A player must be near the actual venue.
- Its original country must remain available and unchanged.
- At least two existing physical Hunters must pass the original license, willingness, injury, assignment, rank, equipment, country, and event-format gates.
- The original tournament ledger must have capacity, a usable revision, and a valid native creation cycle.

The settings and venue cards explain the current refusal. Clearing a gate later on the same local date allows registration. An unadmitted date that ends is recorded as missed and is never replayed later. A pending annual venue is not taken by the ordinary interval scheduler.

The registration starts with zero prize money. The original funding action must debit a real `PlayerGuildFunds` wallet before escrow exists. Original physical bouts, contested outcomes, winnings, refunds, and history remain under their existing owners.

## Persistence and continuity

The original `TournamentState` owns both the event and its occurrence receipt. Opening the registration and consuming its annual occurrence share one state revision. Its deterministic occurrence identity binds the calendar epoch, registered venue, and year. The original issued-event set prevents reuse even when an old event is no longer retained in the bounded event list.

The receipt retains the actual calendar date and the original native event creation cycle. Disabling or changing the policy preserves that receipt and the consumed-year watermark. Reconfiguring another month in the same epoch cannot create a second occurrence for an already consumed venue/year.

An untouched tournament ledger retains inner JSON schema 1. Explicit annual configuration adopts bounded inner schema 2 inside the unchanged original SavedData envelope. The strict reader checks every field, original venue association, receipt identity, native event cycle, and issued-event ownership. Unknown or malformed native payloads keep the existing read-only quarantine behavior.

Reload, resumed observation after unavailable time, offset changes, clock discontinuities, and changed clock settings establish explicit prospective baselines. They do not backfill missed or already-current dates. A changed calendar epoch requires owner reconfiguration. Live continuity is checked against the saved clock's exact rational advance and actual elapsed game ticks; changing solar time does not manufacture elapsed Society cycles.

## Verification scope

The integrated local Java 21 build passed all 32 selected tournament unit cases and both native annual cases. The final live run observed no eligible entrants at original game tick 1,001 and opened the original event at tick 1,201 with exactly the same two existing Hunters after their disclosed willingness prerequisite changed. The previous failed capital fixtures remain retained. A fresh hosted gate must bind these results to the next committed source.

`AnnualTournamentScheduleTest` covers whole-date admission, missed dates, reload and offset baselines, epoch refusal, one occurrence per year, original event identity/cycle, escrow idempotence, strict parsing, and revision exhaustion. The existing `TournamentStateTest` exercises the original admission, bracket, outcome, escrow, and standings rules alongside it.

`NativeSocietyAnnualTournamentGameTests` declares its initial native dates explicitly. Its first case starts at native DayTime 17,999 before enabling the real clock, invokes the original owner command, crosses midnight through ordinary native level ticks, observes unwilling native Hunters keeping the date pending, and later admits those same actual Hunters. It uses the original funding action and native `DimensionDataStorage` disk reopen to check finite escrow and occurrence/refund idempotence. The second case checks an already-current date, actual native disk reload, and a declared epoch discontinuity without advancing native elapsed time or the Society counter by the solar jump.

The fixture surveys a real country interior away from original cities, world spawn, and existing native anchors. A real enclosed hall has its roof above the original admission query's vertical bounds. This is a declared physical venue prerequisite: the pinned native ambient-presence system chooses surface heights and continues to materialize original Hunters outdoors or on the roof. A real nonspectator witness keeps the two existing competitors materialized inside the hall. Assertions verify their original identities, loaded bodies, actual country positions, and unchanged original admission volume. The fixture does not suppress ambient population, remove competing native identities, relax eligibility, or accept an invented country. Earlier failed capital fixtures and their extra native entrant remain recorded as diagnostics.

The native cases restore the prior provider, daylight rule, settings, tournament owner, actors, and services on success, failure, or timeout. They are native server and disk tests, not multiple-process restart or rendered-client acceptance. Native execution results and source identity belong in the expansion's qualification evidence; compilation alone does not qualify those cases.
