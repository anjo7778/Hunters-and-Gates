# Public passenger booking windows

This LT-01 increment lets the existing world owner select local opening hours
and annual holiday closures for **new public passenger tickets**. It reads the
saved Living Time calendar and the original departure facility's country. It
does not own transit time, vehicles, fares or an already purchased itinerary.

## Behavior and original authorities

| Boundary | Behavior |
| --- | --- |
| No selected public transport hours or holiday | Original public admission remains unchanged, including when Living Time is disabled. Reading does not adopt a calendar setting. |
| Selected hours or holiday | A healthy, enabled, unpaused original Living Time clock is required. Weekday, overnight and holiday decisions use the departure country's existing offset and local date. |
| Missing departure facility, unreadable calendar/country policy, disabled or paused required clock | New public admission is deferred with a reason. No fare or ticket is committed. |
| Funded itinerary accepted while open | Its first departure and all purchased transfer legs retain their original boarding, elapsed travel, interruption, cancellation and refund rules after closing. |
| Private NPC car | The original `NpcVehicleTrips.tryRequest` gets its existing opportunity before the public admission check. Walking and owned-car-only itineraries remain outside this setting. |
| Private aircraft charter, emergency/medical response, freight | Their existing separate authorities continue. A route-name prefix cannot exempt an ordinary shared public passenger request. |
| Physical or native transit | `RoadTrafficServer`, Automobility, MTR and the existing ticket owner retain all movement and completion authority. No calendar read changes their clocks or progress. |

`TransportCalendar` is read-only. Its mode set covers ordinary taxi, bus, metro,
regional rail, intercity rail, international rail, ferry and public flight.
`TransportService.quoteRegisteredPassenger` rechecks the exact phone itinerary;
`requestRegisteredPassengerTrip` uses that same result immediately before the
original wallet debit. The shared `request` path checks after the original private
car fallback and valid itinerary selection, before its original spend/book pair.

The general `TransportService.quote` remains an unrestricted route planner because
the original private-car and freight owners also use it. Public terminal previews
use `quotePublicPassenger`. The phone's existing active tickets and boarding/refund
actions appear before at most two nearby-country calendar status rows. New offers
still use the exact registered-route quote and the existing consent lease.

No check is added to `TransportState`, `RoadTrafficServer`, `MtrJourneyServer`,
`NativeTransportClock`, cancellation, refund collection, existing transfer
boarding, vehicle registration or a physical arrival callback. Travel retains
`minecraft_game_seconds_v1`, based on original elapsed game ticks.

## Owner controls

In **Society → Policies → Calendar settings**, each original country has a
separate **Public ticket hours** card. It uses the existing revisioned hours form
and permission check, with three text lines and one action. For example:

```text
09:00-17:00 weekdays
22:00-02:00 Fri,Sat
off
```

The existing commands expose the appended service without a new command owner:

```text
/hunterclock calendar hours 0 public_transport 09:00-17:00 weekdays
/hunterclock calendar holiday 0 transit-holiday 07-15 public_transport Founding Day
/hunterclock calendar hours 0 public_transport off
```

Use the original country ID shown in Countries. Removing hours does not remove a
separately authored holiday; the existing notice removal action owns that change.
Dedicated command permission remains the existing level-four operator rule, and
the integrated owner UI retains its existing exact owner identity rule.

## Optional format and compatibility

`PUBLIC_TRANSPORT` is appended at ordinal 4, holiday bit 16. The four existing
service ordinals and bits retain their meanings. Original three-service files
continue to encode canonical schema 1. Files using only the existing workshop
extension continue to encode canonical schema 2. Schema 3 is emitted only while
an explicit public transport opening or holiday closure exists. Removing that
last transport setting returns to the appropriate lower canonical form, with
the normal revision change and every unrelated preference retained.

The strict loader rejects a transport setting mislabeled as schema 1 or 2, old
content mislabeled as schema 3, unknown service bits, wrong numeric types,
duplicates, unknown fields and unsupported versions. Its existing raw quarantine
preserves the entire unreadable preference record. This does not migrate ticket,
country, clock, native vehicle or Society formats.

The new model controls use literal original schema-1 and schema-2 NBT fixtures and
compare exact uncompressed bytes after read/save. They also cover exact local
boundaries, overnight weekdays, national holidays, absence/disabled/paused clocks,
all original mode/purpose combinations and original ticket/refund persistence.
The pre-existing unknown-holiday-bit control moves from 16 to the now-unsupported
bit 32; the new tests separately require explicit bit 16 to use schema 3.

## Native acceptance fixture

Both actual native cases now pass under the separate required profile,
`pack-cities-transport-society-no-tacz`, with the pinned Lost Cities, Automobility,
MTR, Simple Planes and Society dependencies. Their unchanged original files also
pass the corrected independent reader. A no-transport native checkpoint cannot
qualify this journey; the local result and later reader reread are distinguished
below.

The two cases run in separate batches so they cannot replace each other's live
fixture caches:

1. `actualPublicTicketSurvivesCalendarClosingAndNativeReopenUntilPhysicalArrival`
2. `closedCalendarRejectsFreshPublicBookingsAndPreservesExactNativeRefunds`

The fixtures disclose a controlled original road/facility generation kernel and
two ready public endpoints inside the actual existing country 0. They retain the
actual country and Chronicle configuration. They install the original generated
blocks, completed construction data, signals and road owner in a bounded footprint
of at most 96 chunks. This is a service/vehicle integration prerequisite, not proof
of naturally generated modern-world adoption or an independent road survey.

The controlled terrain includes a solid stone substrate from the lesser of Y64
and one block below both actual facility minima through Y70, bounded to sixteen
layers. The road-only shared test helper supplies just Y70; that layer alone is
above a facility's underground reservation and cannot support its foundation.
The fixture supplies this terrain before calling the unchanged road and facility
writers. It checks every facility column's real anchor, the original generation
proof, and the placed public floor and terminal, and logs the actual minima,
substrate bounds and placement results. Booking and movement start afterward.

The first full city/transport gate compiled all source sets and passed 1,009 unit
tests in 123 suites. Both native cases then correctly failed this missing fixture
foundation prerequisite before any ticket, clock or travel measurement. Its
original XML, logs and world remain in
`build-support/transport-calendar-integrated-first-native-world-originals` and the
matching archive. The isolated terrain correction was then compiled and exercised
in a fresh native process, with both cases passing and normal shutdown. The earlier
unit result remains separate from this transport journey.

Both travelers use actual `ServerPlayer` login and native connection ticking;
only teleport packets actually sent by the native listener are acknowledged. The
second traveler uses the existing unique-name awakened helper; class is not a
booking requirement. Each native wallet is set to 1,000 gold before measurement.
A bounded collision survey chooses their initial waiting positions before a
ticket or vehicle exists.

The live journey checks closed registered/shared requests without any debit,
foreign owner and stale-revision denial, a bounded Settings packet, and refusal
under a detached future-format calendar loader result. That temporary negative
control does not overwrite the real calendar file. It then opens the actual current
local minute, buys one original funded taxi ticket, saves it through normal native
files and installs services reopened by the original `HunterSocietySavedData`
factory. The calendar factory independently reads and compares its original file;
its live owner is not replaced.

Only real native ticks cross closing time. A new ticket is refused while the
already paid ticket remains waiting and refundable. The original boarding service
creates the automobile. The fixture observes its same registration, physical UUID,
passenger, motion, native terminal arrival and local destination dismount. It never
calls a transport advance/arrival function, creates the car, sets its position or
velocity, writes route progress, supplies a completion receipt, or changes the
calendar after the paid opening. Original file reopen and repeated board/refund
requests retain the terminal state and exact fare outcome.

The second case buys another unused original ticket while open, observes native
closing, then disables Living Time through the original owner operation. The
original cancellation/refund authority returns the exact unused fare despite both
restrictions. File reopen and repeated cancellation cannot pay twice.

These are same-process original file-factory reopens. They do not establish a cold
JVM restart, crash atomicity, a rendered phone screen, each mode's complete physical
route, future calendar availability at each transfer, or transit fleet timetable
retiming. Existing country protection, route construction, passport, capacity,
physical safety and driver rules may still refuse a trip.

## Independent original-file reader

`tools/verify_transport_calendar.py` requires both actual native XML successes and
the complete 12-phase directory. Every copied original file has a SHA-256. The
reader independently decodes relevant numeric/UUID/list wire types in:

- original `level.dat`, clock, calendar preferences and country files;
- original Society transport routes, funded ticket, fleet identity, refunds and
  earned fare revenue;
- both actual original player files and their exact native gold capability;
- vanilla's saved `RootVehicle` in the boarded/moving player's normal file,
  matched to the native public registration and an observed original body save.

The original `RoadVehicleRoute.Path.fingerprint()` is a composite identifier:
the first 32 hexadecimal characters of the saved construction-plan fingerprint,
a hyphen, and Java's name UUID of the ordered `Point[x=..., z=...]` list. It is
not itself a SHA-256. The reader reconstructs that exact list from the original
ordered point references, requires each corner in the original saved plan's
`TAG_INT_ARRAY` vertices, recomputes sorted native floor-divided road cells and
Manhattan segment distance, and binds the first and last points to the two saved
facility entrances. Original geometry and every phase file retain their SHA-256
checks; correcting the composite format does not relax those file checks.

The reader also recomputes the pinned native taxi fare, duration and UUID derivations,
the rational local clock and the exact elapsed native progression through closing.
The displayed minute has two explicit original sources. While Living Time is
enabled, `LivingTimeServer.status` exposes its saved rational position. When it is
disabled, that same original method exposes `CalendarPosition.fromNativeDayTime`
of the overworld's integer `DayTime`. The reader independently follows that branch
using the saved enabled flag and original `level.dat` `TAG_LONG`. It requires the
exact supported nonnegative native date and exact reported day/minute, with no
tolerance. The inactive rational checkpoint remains independently validated and
continues to supply its original elapsed-progress evidence; it is not overwritten
or reinterpreted as the disabled display.
It compares all immutable ticket fields and native wallet/escrow/revenue conservation
through file reopen. Saved physical positions and bounded native motion observations
must agree with the reached destination and original local dismount. Corruption
controls cannot pass by merely changing a self-reported success flag or rehashing a
changed file. The enclosing native runner must independently bind frozen source,
compiled classes and pinned provider inputs; the reader does not invent that bind.

### Retained local qualification

The corrected-foundation run compiled in 16.94 seconds and completed its actual
two-case native process in 69.39 seconds. Source manifest
`4f4a87a363def815c0ce296ef64b8184f0dd30743df07c36caa45caeb16c4065`
binds that run; source, compiled classes, processed resources and native provider
JARs did not change. The original reader then rejected the composite route proof
as an invalid SHA-256. That failure is retained separately from the two successful
native results.

The completed world is preserved as
`build-support/transport-calendar-foundation-second-native-world.tar.gz`, SHA-256
`61a60c0cd7e4dbc4111a60baf2c9961ca6d9213226d8d70e857a6546b062a93d`.
The corrected reader re-read those same archive members in memory, checked their
original index hashes and both actual XML successes, and passed all 12 phases
and 88 original phase files. No original file was rewritten and no additional
native run is claimed by this reread.

| Actual case | Independently decoded result |
| --- | --- |
| Physical journey | Original 250-block route, fare 2, 1,029 native ticks after booking, native `ARRIVED`, matching physical public automobile in the ordinary player save, final wallet 998 and earned route revenue 2. |
| Closed refund | Original 168-block route, fare 2, native `CANCELLED`, final wallet 1,000, no duplicate refund or revenue after original file-factory reopen. |

The source-only reread receipt is
`build-support/transport-calendar-reader-proof-baseline/original-readback.json`.
The reader's 37 focused controls include the original negative-coordinate route
fingerprint, strict vertex wire type, missing/reordered points and road cells,
wrong plan prefix, and coherently rewritten route identity/distance values. These
synthetic controls exercise rejection; the preserved original files establish
the measured native outcomes.

### Hosted disabled-display reader correction

Source `35e41652b872d5c9d663a65ec17efd9e8c245fd7`, run `47512348510`,
job `145650261093` passed both actual native cases and the unchanged-input check.
The independent reader then rejected only the refund case's last two phase
observations. After the original owner disabled Living Time, the saved rational
checkpoint was daylight `1/180` (66⅔ solar units, civil minute 364), while original
`level.dat.DayTime` was integer 66. Production status therefore correctly reported
civil minute 363. The reader had incorrectly required the inactive checkpoint's
minute instead. The other ten phases agreed.

The original hosted ZIP is retained under
`build-support/hosted-35e4165-transport/transport-calendar-35e4165.zip`, SHA-256
`14343fcecdbe3f41b0ca95bc7d496a68ba2a21620530015504d63e780e8e10df`.
Its source manifest SHA-256 is
`ae106dc8c3cb047af6103e440ac35403388a77703169dfbd0a4dfa9f76de1ea7`;
the unchanged-input receipt SHA-256 is
`42e65d1af7834f5c4836dc87851f183ba696fd58951dac12ad5fa6133c3e1ce9`.
The correction changes only the reader's disabled display source, its controls,
and this explanation. No production clock, fixture observation, booking condition,
native result or original file is changed.

The focused reader gate now has 44 controls. New cases distinguish active
fractional minutes from disabled integral minutes, cover the exact civil-midnight
and supported-date bounds, and reject altered reported minutes, missing/wrong-type
native `DayTime`, changed native day, malformed retained fractions and changed
epochs. The same hosted ZIP and the earlier local archive both pass all 12 phases
and 88 original phase files when reread in memory with all original hashes retained.
The exact readback outcomes are saved separately
in `build-support/transport-disabled-display-baseline/original-readback.json`.
This does not rerun native gameplay or turn the original failed hosted job into a
successful job.

```sh
./gradlew :addon:compileGameTestJava :addon:runGameTestServer \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PfreshGameTestWorld=true \
  '-PgameTestFilter=actualPublicTicketSurvivesCalendarClosingAndNativeReopenUntilPhysicalArrival|closedCalendarRejectsFreshPublicBookingsAndPreservesExactNativeRefunds'

python3 tools/verify_transport_calendar.py \
  --evidence addon/build/gametest-world/world/transport-calendar-evidence \
  --native-xml addon/build/gametest-world/gametest-results.xml \
  --output build-support/transport-calendar-native-verified.json
```

Use the repository's coordinated single Java/native slot, appropriate heap budget,
source/class manifests and original-world archive procedure. All four additional
city/transport jars are already pinned and cached in the reviewed workspace; no new
dependency or version is introduced. The separate profile creates another native
test class output (the existing no-transport output is approximately 8.1 MB).

## Remaining LT-01 consumers

This increment concerns purchase admission. The original train/ferry/aircraft
departures still use their existing native timetables. Calendar-owned public fleet
hours, service-specific NPC staff rosters, rent/wage/tax due dates, school terms,
hospital staffing, scheduled political meetings and calendar-driven environmental
seasons remain separate owner work. No closure claims those behaviors indirectly.
