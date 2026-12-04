# Calendar presentation and prospective service admission

This implements the first calendar consumers from LT01 on the isolated Infinite Evolution branch. The existing `LivingTimeSavedData` remains the only clock owner. Calendar preferences project its position and admit selected new actions; they do not advance simulation, pay wages, refill stock, complete courses, create history, or rescale an existing journey.

## Existing phone and owner commands

Society **Overview** shows the current local date and time, its offset from the world clock, the northern seasonal reference, and up to three upcoming owner-authored annual notices. **Policies → Clock** exposes the current activation state, exact phase durations, custom durations, and individually reviewed presets. **Policies → Calendar** exposes each original country's offset, optional service hours, annual notices and explicit national holiday closures.

The calendar remains a 365-day version-1 projection: year 1, January 1 is Monday; there is no February 29. A February 29 notice is rejected, including in years that a different calendar would call leap years. A westward offset before the first calendar day is displayed as **Before the calendar epoch**. It cannot invent year zero, a weekday or an admission day.

Country offsets are whole minutes from −840 through +840 relative to the saved world clock. Zero removes the stored offset. Renaming a country does not move its settings to another country: the persisted original country ID is authoritative. Country-specific notices follow that country's local date. Worldwide notices recur on each viewer region's local date and are announcements only.

These commands share the phone's server validation:

```text
/hunterclock calendar
/hunterclock calendar at <country-id>
/hunterclock calendar offset <country-id> <minutes>
/hunterclock calendar notice <country-id-or--1> <notice-id> <MM-DD> <title>
/hunterclock calendar holiday <country-id> <notice-id> <MM-DD> <services> <title>
/hunterclock calendar remove_notice <country-id-or--1> <notice-id>
/hunterclock calendar hours <country-id> <service> <HH:MM-HH:MM> <days>
/hunterclock calendar hours <country-id> <service> off
/hunterclock preset <total-minutes>
```

Country `-1` selects the world reference or a worldwide announcement. `service` is `shops`, `restaurants` or `academy`. Holiday `services` is a comma-separated selection of those names, or `none` to keep only the announcement. `days` is `daily`, `weekdays`, `weekends`, or an explicit comma-separated set such as `Mon,Wed,Fri`. Opening is inclusive and closing is exclusive. Overnight hours belong to the day on which the window opened; Friday 22:00–02:00 includes early Saturday. Equal opening and closing times are rejected. `off` removes the hourly restriction; a separately selected holiday can still close that service.

An annual notice ID is 1–32 lowercase letters, digits, underscores or hyphens. Its title is plain text of up to 80 characters, subject to the existing phone's 128-character action input. Reusing the same country and notice ID replaces that notice's date, title and selected closures. The ordinary `notice` action replaces any selected closure mask with none. No canonical national holiday names or dates are installed automatically.

| Total minutes per solar day | Daylight | Night | Sunrise | Sunset |
| --- | ---: | ---: | ---: | ---: |
| 20 | 11 | 7 | 1 | 1 |
| 40 | 23 | 13 | 2 | 2 |
| 60 | 34 | 20 | 3 | 3 |
| 105, the existing selected durations | 60 | 35 | 5 | 5 |
| 120 | 68 | 40 | 6 | 6 |
| 240 | 136 | 80 | 12 | 12 |
| 1440 | 822 | 480 | 69 | 69 |

Selecting a preset invokes `LivingTimeServer.apply` with its actual settings revision. It preserves the current enable/disable state, calendar epoch and normalized current solar position. A preset does not implicitly activate Living Time. These are completed native simulation durations at 20 TPS; a pause or stall does not advance them.

## Admission boundaries

All opening schedules and holiday closures are absent by default. They may be selected only while Living Time is healthy and active. A configured service defers new admissions when the clock is disabled, paused or unavailable, because its current local date cannot then be trusted for that policy. An unconfigured service retains its original admission rules, including when the clock is disabled. Unreadable preferences fail closed and remain read-only.

| Preference | Prospective native actions checked | Preserved original owner behavior |
| --- | --- | --- |
| Shops | Ordinary city shop/supermarket stock offers and purchases; original consigned printed-item sales | Original finite stock, item components, native wallet, seller proceeds, staffing, wages and property access |
| Restaurants | Original restaurant stock offers and purchases | Original ingredients/stock, wallet, business cash and wages |
| Academy | Existing player course enrollment and practical examination | Existing local instructor checks, verified native clear evidence, course identity and certificate rules; withdrawal remains available |

A holiday closes only its explicitly selected services, in its original country, on the matching local annual date. It grants no paid leave, prize, money, experience, relationship change or historical fact. The same date in another country does not inherit the closure. Ongoing work, withdrawals, escrow, travel, elapsed native timers and payroll do not pass through these admission checks.

An existing phone shop quote is revalidated through the original stock-offer path, so a quote cannot bypass a closing window. The eventual native transaction also checks the current window before moving gold or stock. Physical counters show the current opening notice.

## Persistence and recovery

Preferences are stored in the ordinary native `data/huntersgates_calendar_preferences.dat` SavedData file. Merely viewing the phone or calendar does not create that file. The first accepted owner edit creates it. This is a separate policy record; no field or schema in the exact clock, offline journal or batch binding changes.

Schema 1 contains `world_seed`, `revision`, `calendar_version`, sorted bounded country offsets, annual notices, and opening windows. It permits at most 32 country offsets, 64 annual notices, and one window per supported service per country. `closed_services` is an optional nonzero integer on a country notice: shops = 1, restaurants = 2, academy = 4. Its absence is the canonical default of no closure. Worldwide notices cannot carry closure bits.

Loading verifies exact keys, scalar types, bounds, ordering, uniqueness, calendar version and canonical re-encoding. Unsupported or malformed payloads are preserved as loaded and cannot be replaced by a fresh default. Foreign world seeds and unavailable original country identities prevent editing a saved policy. An edit needs the exact prior preferences object and one checked revision increase. Phone row identities carry that revision independently of the existing Society policy revision, so a stale calendar review cannot overwrite a newer owner edit.

The offline gameplay protection owner already fingerprints nonparticipant SavedData files. Consequently, preferences are included in the existing protection proof without joining the batch's clock or ecology owner roster. They cannot be changed between departure and resume without invalidating that original protected snapshot.

## Verification and remaining consumers

The focused unit suite contains 24 cases covering exact date and local-offset boundaries, the pre-epoch case, annual recurrence, weekday and overnight windows, explicit holiday scope, stale revisions, finite capacities, defensive copies, corrupted/future payload preservation and explicit preset arithmetic. Two native test holders provide four acceptance cases: native disk reopen, unknown-payload preservation, real phone/owner-command actions and wire encoding, and original shop settlement with closed-window and holiday rejection controls. Native execution evidence is recorded by the qualification run, separately from compilation and unit results.

This scope does not convert transport departures, autonomous NPC payroll/training, workshop starts, rent/billing, police shifts, hospitals, native gate deadlines or historical timestamps to new calendar ownership. Those require their own original-owner admission and settlement proofs. Existing tournament seasons remain their original Society-cycle policy; an annual tournament adapter needs a durable original occurrence receipt and native budget handling before calendar dates may schedule real contests.
