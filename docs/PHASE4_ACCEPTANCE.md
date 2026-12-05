# Phase 4 completion and acceptance ledger

This ledger follows every accepted Phase 4.1–4.18 row in `ROADMAP.md`. It is a
completion checklist, not a release declaration. A source file, enum, synthetic
test report or model declaration does not count as a completed gameplay feature.
The final source commit and retained native/rendered artifacts must be recorded
before any row is marked accepted for release.

## Scope matrix

| Phase | Implemented ownership and integration | Evidence required for completion |
|---|---|---|
| 4.1 | Country-bound Lost Cities placement, frozen terrain decisions and first-generation protection | Existing city acceptance plus the combined infrastructure generation-order runs; save/reopen must not resurvey or rebuild |
| 4.2 | Scoped gate owner, civic and solo entry rights around native reservations/payments | Native entry/party/revocation tests and unchanged return travel; physical Association access must reuse these authorities |
| 4.3 | Persistent regional, national and international road topology | All admitted mainland cities reachable in the surveyed physical graph; raw logical edges alone do not pass |
| 4.4 | Graded roads, bridges, tunnels, junctions, facility spurs and border furniture | Generated continuous surfaces and representative actual vehicles, including turning footprints and national-border journeys |
| 4.5 | Pinned Automobility, native registration/components/cargo, dealerships, rental, used/guild ownership, repairs and recovery | Acquisition, keys/revocation, storage/recollection, actual native motion and exact identities/cargo across reload; optional engines absent must still boot |
| 4.6 | GPS and directory use the frozen road/closure graph | Physical terminal navigation and rerouting; JourneyMap is optional and its source/API review is not a runtime claim |
| 4.7 | Civilian/Hunter journeys, visible native vehicles, bounded distant trips and emergency dispatch | Existing-body walking/boarding, native rail passengers, final approach, interruptions, duplicate prevention and disabled-traffic behavior |
| 4.8 | Independent native, rendered, construction-order and performance gates | Every applicable gate passes for the exact source and pinned artifacts; a high native test pass count cannot substitute for this row |
| 4.9 | Original furnished templates, facility/entrance reservations, provenance manifest and bounded construction | Actual interior/foundation/access scans across capital, regional, airport and admitted coastal sites; all functional institutions connected to their service owners |
| 4.10 | Frozen elevated native rail curves, station/depot approaches, road separation and access stairs | Complete generated native connectivity, physical clearance and forward/reverse chunk-order equality; no silently omitted required links |
| 4.11 | Native MTR registration, depots, routes, timetables and fleet save owner | Real train operation, return/depot path, idempotent reopen and one 50 ms native quantum per Minecraft tick |
| 4.12 | Road buses/taxis, train/metro, ferry/flight adapters and private plane/helicopter integration | Separate paid bus/taxi/train/metro/ferry/flight journeys; real private takeoff/landing, fuel/cargo and owned aircraft reopen; unavailable geography must not be relabeled ferry proof |
| 4.13 | Shared native gold, ticket escrow/refunds, itineraries, transfers, terminal UI and native boarding guards | Actual paid journeys through generated terminals, exact mode/vehicle/ticket identity, transfers, alighting, disruption and reload |
| 4.14 | Civilian identities, households, finite employer wages, needs/stock, routines and businesses | Independent native identities, real work/commerce attendance and visible body preservation; no invented Hunter profiles or duplicate money |
| 4.15 | Furnished listings, deeds, rentals/hotels, permissions, storage and professional installations | Purchase/sale/rental and physical entry/exit/revocation; exact belongings and deed reload; conditional clinic/island/luxury placement must match its advertised geometry |
| 4.16 | Shared training service, native abilities/targets, grade containment, equipment and emergency cleanup | Real practice and native learned-ability experiments, finite rewards/recovery, possession protection, safe exit and persistence |
| 4.17 | Native gate event ownership, city consequences, evacuation, care, closures and reconstruction | Natural/native deadline/break/red-gate observations; explicit mistaken-rank and non-puzzle hidden-chamber implementation/proof; property-safe emergency response without player setup |
| 4.18 | Saved addresses, signals/signs, route closures, exact-item freight and roadside recovery | Actual signal right-of-way, delivery escrow/claim/reload, physical recovery and preservation of native cargo; mode-specific freight claims must match supported services |

## Mandatory evidence lanes

1. **Source and artifact identity:** exact commit/tree, Java 21, Minecraft 1.21.1,
   NeoForge 21.1.259 and the committed dependency hashes. The active release pins
   remain separate from a development checkpoint.
2. **Ordinary compatibility:** full existing pack without city/transport, city
   without transport, full optional runtime, and Hunter Society absent. Do not
   leave excluded test holders in another profile's compiled output.
3. **Native operation:** complete fresh native suite, unit tests and evidence
   validators, followed by absence runs. Record counts and failures by suite.
4. **Rendered passenger operation:** actual generated terminals, native paid
   tickets, sampled passenger and vehicle identities, original model captures,
   arrival and actual save/close/reopen. No manually constructed service,
   teleporting passenger or explicitly preloaded route corridor can pass.
5. **Independent modern generation:** seeds 24 and 29, independently created
   forward/reverse worlds, cold target manifests, full-height block ID scans,
   frozen physical identities, released tickets and normal shutdown.
6. **Bounded costs:** terrain query counts, construction request/tick costs,
   native entity/chunk budgets, offscreen trip work and configured maximum-world
   planning. Report measured settings and limits with the evidence.

The corresponding workflow is `.github/workflows/modern-world.yml`. Its
rendered and order jobs are independent from the existing city-only fixture.
`verify_modern_smoke.py` validates facilities and civic/reload evidence;
`verify_modern_journeys.py` must additionally validate every required journey;
`verify_modern_ferry.py` requires the independent natural coastal return trip;
`compare_modern_generation_order.py` compares the independent physical results.

The coastal fixture uses seed **70**, **8 countries**, country size **4096** and
**3 regional sites per country**. The bounded native noise diagnostic, using the
production ordinary-road admission and offshore survey sequence, found a
114-metre port/island link within the unchanged native water
column contract. That diagnostic establishes a reproducible candidate only.
The separate `rendered-coastal-ferry` job must create the world normally, generate
its real docks, buy both native tickets, board the original ferry, observe both
arrivals and reopen the same world. Absent coastal service fails the gate.

## Runtime holder isolation

GameTest compilation now uses a distinct output directory for each pack/city/
transport/Society combination. `verifyGameTestRuntimeIsolation` compares selected
source classes to compiled output and reflectively resolves every holder's
declared methods using only that profile's runtime classpath. It is a prerequisite
of `check` and `runGameTestServer`.

The real civilian bus regression resides in
`NativeTransportCityLifeGameTests`, preserving its native assertions while the
nontransport `NativeSocietyCityLifeGameTests` continue to run without Automobility.
The modern workflow switches from full transport to city-only and back after an
absence run, so stale optional classes cannot be mistaken for an isolated run.

Initial local reflection checks passed for 46 ordinary-pack holders, 69 full
city/transport holders, 57 city-only holders after full compilation, and 42
city/transport holders without Society. These are **linkage checks only**, before
the continuing implementation and complete native/rendered acceptance reruns.

## Coverage distinctions that must remain explicit

- The six original road bodies are city car, taxi, bus, ambulance, delivery van
  and freight truck. The roadmap's wider vehicle list is an aim conditional on
  reviewed support; six bodies must not be presented as motorcycles, luxury
  vehicles, police/fire models or every other aspirational type.
- Native MTR supplies the selected train, ferry and A320 models. Simple Planes
  supplies the selected pilotable private plane and helicopter. Their existence
  does not prove generated-world boarding, flight or landing.
- A facility label/asset entry does not establish placement. Clinic and island
  estate admission, the penthouse's actual upper-floor residence, and physical
  specialist service binding require explicit implementation and verification.
- Hospital paid healing, contained laboratory experiments and bounded arena
  replay already have concrete gameplay code. International tournament rules
  remain Phase 5; all bosses and fusion progression are not implied by this
  Phase 4 training integration.
- Fire/road-accident enum values do not prove automatic fire suppression or a
  complete accident system. The connected gate-break producer and any newly
  implemented producers must be described separately.
- A native story/statue puzzle is not the accepted ordinary non-puzzle hidden
  double-dungeon variation. A surprise red gate does not by itself establish a
  persisted wrong public rank assessment.

## Completion work now implemented

The following changes close concrete implementation gaps identified during the
scope audit. They still require the final combined evidence runs above.

- **Physical institution counters:** completed nearby academies/universities,
  guild offices, Association/public offices, workshops/laboratories, auction
  houses, banks, shops, insurance offices and newsrooms expose their applicable
  existing Society services. The server rechecks facility readiness, proximity,
  life state, page/action authorization and native revision for every request.
  Workshop/laboratory specialist lists derive stable workplaces from original
  native identities, profession and residence in the frozen facility plan.
  Concealed identities remain hidden. Quotes bind to the issuing counter and
  revalidate staff assignment before acceptance; auctions, claims, insurance,
  materials, wallets and contracts continue through their original service
  owners. Two actual native transaction regressions passed in the first combined
  diagnostic; this does not make that incomplete diagnostic a suite pass.
- **Private property geometry:** clinics are requested in each admitted city's
  normal facility portfolio. Penthouse deeds cover the two furnished upper
  floors of a ten-floor tower; its lower lobby/staircase remains shared access
  and is outside the private alteration permission. Native geometry tests count
  and reach actual inhabited rooms rather than assuming every floor is private.
- **Optional offshore estates:** a bounded raw-terrain survey admits a rare
  64-by-64 wet coastal reservation, preferentially near an actual harbor. The
  original template constructs its residence, actual surrounding water, a
  stepped dock connection and a clear helicopter apron. It never receives a
  mainland driveway. Aircraft purchase/storage uses the original native deed,
  keys and registration services. Saved schema 2 retains all nine exact water
  observations and construction receipts; reload reconstructs the same plan
  without resampling. Unsuitable geography remains an explicit optional coastal
  omission. Ferry availability additionally needs the independent native water
  route proof; an island label alone does not grant it. The public counter,
  bounded east-side path and south pier remain accessible after purchase, while
  the home and helicopter apron retain the original deed permissions. Neither
  visitors nor the deed owner may remove that public connection. Native ferry
  curves try compact harbor turns before wide detours, always retaining the
  original minimum radius, exact hull clearance and fixed survey budget.
- **Road/rail coexistence:** admission tests each native curve's actual deck and
  beam footprint against frozen road crests before publishing the rail plan.
  Pier legs are suppressed within paved roads, corner aprons and shoulders;
  overhead beams retain the full vehicle and roadside guard clearance. The
  construction writer also rejects inconsistent clearance. Native composition
  regressions compare actual blocks in both writer orders and require crossing,
  apron, graded-crest and retained foundation-pier coverage.
- **Journey acceptance:** the verifier expects the real `INTERNATIONAL_RAIL`
  transport mode for both cross-border train journeys. It also requires all
  three personally purchased native aircraft, both private property payments,
  the two real piloted flights, native fuel/health/control/continuity samples,
  decoded aircraft captures and exact native records on reopen/recollection.
  Synthetic negative tests exercise rejection paths; they remain separate from
  gameplay evidence.

## Final completion record

Pending: final tested source, all required test results and artifact locations,
remaining limitations, merge status and active-pack promotion. No completion or
release claim is granted by this ledger while those fields are pending.

### Verified corrections before the final combined run

The [retained native preparation record](evidence/phase4-native-retreat-preparation.json)
contains the complete focused 12-case and full 559-case native reports for
`a8aaeb1428faa3bb6767b2390af3d62b901a3bad`. All passed. The retreat fixture now
waits for its complete real entity-ticking lane before the native test clock
starts, with a finite 30-second preparation failure guard. Its actual combat
decision method and in-test timing/assertions are unchanged.

The [native client-clock record](PHASE4_NATIVE_CLIENT_CLOCK.md) documents the
observed wall-clock/server-tick mismatch and the production correction. Native
vehicle snapshots carry their completed simulation timestamp, and each rendered
body consumes only time not already represented in its snapshot. This retains
the original native vehicle, timetable, physics and server clock. Pure cursor
regressions, the actual native serializer/update/copy path, and the independently
retained rendered coastal pause replay are distinct evidence lanes.

The final GPS correction keeps the construction-plan fingerprint separate from
the path identity, reads the existing source-owned closure set, and reroutes
only when a new closure affects the remaining road route. Its native regression
uses a bounded synthetic frozen road graph through the actual terminal and
player-tick owners; it does not claim naturally generated roads. The independent
rendered normal-world gate starts and ends directions through the real terminal,
observes guidance over actual server/player ticks, and retains an original
frame. Neither path moves the traveler, charges a fare, clears a closure or
loads a remote road to manufacture a route.

The normal journey observer now binds newly purchased tickets to the actual
player and records the authenticated terminal reply, exact mode/target, wallet
and other actors' separate trip IDs. Earlier failures did not retain enough
information to establish their precise cause. Private hangar/helipad discovery
now explores the admitted real footprint before awaiting normal native property
registration; it never manufactures a listing or commissions a building itself.

The [native gate lifecycle evidence](evidence/phase4-native-gate-lifecycle.json)
executes actual saved-age expiry, break spawning and a complete native red-gate
entry/hold/completion/return sequence. The subsequent
[portal identity correction](PHASE4_NATIVE_PORTAL_IDENTITY.md) excludes native
portal-tag entities from both initial and persisted monster discovery, while
retaining the genuine escaped mobs and leaving old portal data intact. The
[fresh full native run](evidence/phase4-native-full-1150c5e.json) passed all
564 cases with unchanged source inputs, including these cases and the GPS/clock
corrections. Its exact source precedes the separate camp protection change.

Native camp writes now use existing deed/lease authority and retain occupied or
unknown block entities and changed recorded block states before native undo can
clear or replace them. The controlled native regression exercises original
build/undo operations, actual campfire items and cauldron fluid, real property
payments, and the existing camp reward selector/drop fallback. Native camp
planning, combat outcomes, timing, loot and cleanup remain authoritative. The
guard does not invent ownership for an identical empty replacement on unclaimed
land or rewrite ambiguous historical monster-ledger entries.


## Final candidate fixture corrections

The first `49ba6d9` combined CI cohort retained two failed gates. The coastal
client completed 180 checks and nine captures, but its independent verifier
correctly rejected the extra `air_pose_math` journey entry. The unchanged
54-case geometry comparison now publishes through the existing read-only
`native_journey_observations` channel. The ferry verifier still requires exactly
two actual journeys and their reload; a regression rejects geometry entries in
that journey set.

The native-modern suite executed 588 cases with two aircraft identity failures.
The new registry-denial fixture was retiring a network while original MTR
registration operations could still be queued. It now observes the original
network becoming ready before exercising denial and closing its exact owner.
It verifies removal from both native depot storage and indexes, the original
route, and owned sidings immediately and two real ticks later. Cleanup must not
advance native time or alter the prior network. The fixture has a bounded
2,000-tick allowance for native registration; production schedules, flight
physics, passenger predicates and all approved client wait limits are unchanged.
These corrections require new native and rendered CI receipts; the original
failed cohort remains a failed cohort, and neither change declares Phase 4
complete.


The follow-up `69c6629` cohort passed the independent coastal-ferry gate,
confirming the diagnostic classification correction. Its native suite retained
one failure among 588 cases. The roundtrip fixture checked only the display
platform ID at the final A stop. Pinned MTR clears those display IDs while the
completed platform section still has its genuine open-door dwell; the original
`NativePlatformArrival` predicate already validates that exact completed native
path section for both paid player and NPC arrivals. The fixture now uses that
same read-only predicate at every observed stop. It still requires the same
original body to reach three actual open-door stops, the original altitude and
distance, two completed circuits per siding and at most one active aircraft.
No depot-return shortcut, retired-body inference, route/timetable change,
capacity reduction or altered physics is used. Earlier physical-return
prototypes remain source-specific diagnostics rather than this gate's evidence.
Actual paid boarding and alighting remain mandatory in the full client.


The first merged-interface cohort executed 600 native cases; its aircraft and
physical-counter regressions passed, while an older BOAT check used the same
raw display-platform comparison. That check now uses the unchanged shared
`NativePlatformArrival` predicate too. Its original path, native clock, mode,
return requirement and timeout stay unchanged.

The cold landmark case also exhausted 2,300 fixture ticks in under one wall
second before asynchronous FULL chunks could settle. The fixture now lets
Minecraft's existing managed task loop service only the original held ticket's
pending chunk work, in slices of at most five seconds and a 100-second wall
bound inside the original nominal 115-second observation allowance. The
2,400/2,300-tick caps stay unchanged. It adds no tickets/requests, forces no
chunks, invokes no extra native builder/tick, changes no world clock and grants
no synthetic completion. The original task/ticket must remain present; the
original builder still must run exactly once with all FULL chunks and its
native ticket, create real geometry, settle the save codec, and release its
own ticket. These corrections still require fresh complete native evidence.


## First complete native travel run and bounded evidence correction

The isolated original `35a8fef` client completed all travel, owned-aircraft,
actual same-world reopen and final native shutdown in approximately 65 minutes:
1,376 action checks and 58 original framebuffers. It used the supported 8 GiB
client resource setting, the original 20 TPS target and the approved 75/78-minute
fixture/process budgets. All tracked source and resolved launch inputs remained
unchanged. This is **not full acceptance**: its original independent verifier
rejected two report/fixture conditions.

The common report envelope still capped this expanded complete fixture at 1,000
actions. The declared `modern_complete` fixture now has a finite 1,536-action
envelope and must retain exactly the approved 4,500,000 ms budget. Ordinary
reports retain their original 1,000-action bound; the separate coastal verifier
is unchanged. Negative controls reject overflow, missing native prerequisites,
and absent, mistyped or changed fixture budgets. Pixel, source, native payment,
identity, movement, fuel, arrival and reopen predicates remain in force.

The original road gallery also reported 29 explicit endpoint requests but only
23 distinct chunks. The fixture now skips a footprint request already issued by
that fixture. The strict equality check is unchanged; a fresh actual run must
prove unique endpoint requests without route-corridor preloading. No original
report, native value or image is relabeled or edited to manufacture a pass.

The separate ordinary red-gate return failure retains its exact success
conditions and limits, with bounded field values added to its assertion for
future diagnosis. The original 505-case ordinary failure and 600/399 passing
modern native profiles remain separate receipts. Fresh combined-source gates,
release publication and installed-pack activation are still pending.


The original `35a8fef` hosted full journey also remained a failure: its
75-minute total deadline expired during public-flight checkpoint 5,632 m. Its
unaltered original artifact and watchdog report are retained separately from
the local native completion. The two hosted rendered modern fixtures now use
the existing supported 8 GiB client property, matching that local resource
selection, with a 1.5 GiB Gradle heap and two Gradle workers. This public repository
uses standard 16 GiB Ubuntu runners ([official runner specification](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)).
No paid larger runner is selected. Native simulation clocks, routes, payments,
20 TPS target, step/stall deadlines, whole-fixture and process/job limits are
unchanged. This resource selection is a candidate to verify, not a claim that
hosted performance or the coastal timeout is fixed.


## Native visibility-loss combat cleanup regression

The fresh local `54429bd` journey crashed at 656 checks during train movement,
with unchanged source and launch inputs. The retained native exception is a
`ConcurrentModificationException` in `PersistentEntitySectionManager.updateChunkStatus`
while a section stops tracking entities. This is a failed full run.

Two focused native regressions reproduce the same exception using a genuinely
paid Hunter cast and its actual owned combat bodies in the disappearing section.
The previous production implementation fails both unchanged tests. The corrected
implementation passes both: tracking loss immediately invalidates that actor's
combat session and further admission, then retires the existing owned state from
`ServerTickEvent.Post`, after the native section iterator has returned. Native
re-tracking cannot restore the retired session; cleanup preserves unrelated bodies
and an independently established newer session. No native iterator, world clock,
resource pool or test deadline changes. The ordinary cleanup APIs remain immediate.

The original failed travel world, crash, logs and negative-control reports remain
separate from this focused passing proof. Complete combined-source native/client
gates, publication and installed-pack delivery still require fresh acceptance.


The `fd7fe36` hosted full runtime passes 602 native cases. Its separate
Society-absent profile retains a failed arrival-preview case: only one original
siding yielded a usable read at hardcoded airport A within the unchanged
64,000-tick bound. Public service is A–B–A, with separate home connectors; final
return to A is not another departure. The preview regression now selects each
original siding's exact native home hub and requires an actual onward public
stop there. Both original sidings, same-vehicle forecasts, native A320/bogie
identity, sub-0.25 m position error, exact no-mutation/clock checks, no route
chunk loading and the original bound remain mandatory. Production code, client
guidance, native routes/schedules and paid boarding are unchanged. This test-only
correction still requires compilation and fresh actual native validation.


The first home-hub native audition (`17fd78f`) correctly rejects a 29.999 m
forecast mismatch rather than weakening the sub-0.25 m threshold. Pinned MTR
`Vehicle.simulateStopped` toggles consist orientation at opposite-rail boundaries
after intermediate dwells. The read-only preview previously retained the current
orientation for a later stop. Its candidate now computes reversal parity from
the original immutable path through the requested stop, excluding that stop's
own later departure. It calls no simulation, setter or cursor-advancing stop
method. A new actual-arrival orientation assertion and bounded native stop/progress
values accompany the unchanged per-bogie error check. This test-guidance-only
correction still needs native and full rendered proof; production gameplay and
the currently running `fd7fe36` local world are untouched.


The `2bc4f8a` native run validates the reversed forecast at the actual open stop
with the unchanged position tolerance, then rejects the remaining home-hub
coverage requirement. The route-start siding's initial A approach was excluded by the guide's
shared first/last-platform ID check. The fixture now tracks bounded
(siding, platform) pairs and requires coverage of **both original sidings and
both airports**, each at a genuine onward public stop. It retains same-vehicle
forecasts, exact original depot binding, arrival orientation/model/bogie checks,
JSON and native-clock immutability, both unloaded airport checks and the
64,000-tick bound. This replaces an unsuitable observation target with broader
actual coverage; it still requires fresh native validation.


The candidate also distinguishes that first A pickup with the original native
previous/next route context while preserving connector guidance. The sustained
A–B–A case now asserts that an actual proved final return remains ineligible
for another outbound pickup and must observe that counter before completing.
Both-siding/both-airport forecast coverage and the original movement, geometry,
clock, capacity and time bounds remain required; no native route is changed.


The focused native candidate passes both original aircraft tests: both siding
and airport forecast coverage, same native bodies and bogies, sub-0.25 m error,
immutable native state/clock, and actual final-return rejection. This is a
focused two-test result, not the combined native or rendered acceptance gate.

The unchanged `fd7fe36` local full journey completes in approximately 61 minutes
with 1,376 checks and 58 original captures, including all flights and save/reopen.
Its original wrapper receipt remains rejected: the independent validator
incorrectly excludes `CountryState.countryAt`'s exact `-1` neutral-space sentinel.
The validator correction permits only unique typed integers in {-1, 0, 1} for
this two-country fixture and still requires both actual endpoint countries.
Negative controls reject unknown countries, booleans, strings, duplicates and
neutral-only or missing-endpoint observations. Original reports, frames and
failed receipts are not edited. Separate revalidation must identify both the
original runtime and corrected validator source; new-head acceptance remains
subject to the complete current-source gates.


The next independent review correctly reaches the charter's original pre-purchase
AIR entry. The previously approved fixture begins observation at the real empty,
open-door offer and retains the same deadline/history through purchase and boarding;
the old verifier incorrectly required that entry to occur after ticketing. The
corrected charter-only validation requires entry no later than the actual purchase,
and preserves the original fleet/schedules, native clock, actual boarding and single
45-minute wall cap. Public flights retain post-purchase entry. Negative controls
reject a reset after purchase or a modified original deadline. No native evidence
or runtime timer is rewritten. The first neutral-country review remains rejected
and preserved separately; this combined verifier correction needs fresh review.


The latest hosted coastal failure again expires the unchanged ordinary 240-second
endpoint-preparation step, before any ferry purchase or boarding. Its original
archive and native thread dump are retained. The client fixture now requests the
same bounded endpoint footprints through at most four original native FULL chunk
futures, yielding between observations instead of synchronously monopolizing a
server tick in getChunk. Every future must complete successfully before endpoint
readiness and actual paid travel. There are no corridor requests, new ticket
owners, force-loads, generation substitutions, changed routes or expanded limits.
This is an unaccepted fixture scheduling candidate until compilation and actual
coastal/full native-rendered checks pass. The unrelated immutable-palette cache
prototype remains outside this change and unmerged.


The fresh local `deca510` full run fails at 296 checks: the taxi's 512 m
checkpoint expires while real Hunters move around the junction. The original
failed world, report and native per-phase pedestrian positions are retained.
The signal currently reserves every road pedestrian in a 25 by 25 m square,
including unrelated arms outside the vehicle's path and marked crossing.

The scoped candidate keeps the original conservative API for unknown body
geometry. Actual road traffic supplies its original native hitboxes: every marked
crosswalk across all lanes still holds green, and any pedestrian intersecting the
projected native body path also holds it. Ordinary red/physical-head/clearance/
collision checks, native actors/AI, schedules and all test budgets remain intact.
Two actual bus regressions add an unrelated live bystander, preserve center-body
protection, and require an off-lane person on real generated crosswalk stripes to
hold green. The same-world legacy query must demonstrate the false hold; the
native bus must then pass without harming the bystander. This candidate is not
accepted until compilation, native proof and fresh complete gates pass.


The focused three-case signal candidate passes. The original complete signal
implementation with signature-only adapters makes exactly the two new cases
fail; its original center-pedestrian case still passes. The fixed source was
restored byte-for-byte and all three cases plus 512 fresh JVM cases pass again.

An additional independent native test finds a real protection gap in the
unchanged driver without signal assistance: the moving native bus reduces the
living subject from 10 HP to 4.4677978 HP at speed 0.5532202. The original report,
actual native body coordinates and unchanged-driver source hashes are retained.
The existing swept-body driver now also brakes for actual living bodies, excluding
spectators and passengers, through its original braking input and sweep function.
It adds no replacement physics, movement, damage suppression or actor mutation.
The native regression requires real approach, a sustained stop before body contact,
unchanged subject health, and ordinary progress after clearance. Full current-source
native/rendered/delivery acceptance remains required.

The first living-body guard prevents the injury/contact but fails its sustained
stop-and-clearance observation; the failed four-case native receipt remains
preserved. The revised living-body sweep retains the existing normal maximum
commanded braking horizon while decelerating, rather than shrinking and clearing
the hold as speed drops. Vehicle speed targets, native braking physics and the
existing vehicle-to-vehicle sweep remain unchanged. Fresh actual proof is pending.

The revised candidate passes all four actual native bus cases after normal server
shutdown: original red/center-body hold; safe progress with an unrelated road-arm
bystander; full marked-crosswalk protection outside the vehicle lane; and real
approach, sustained pre-contact braking, unchanged HP and progress after clearance
without traffic-signal assistance. All four source sets/JAR and 512 fresh JVM
cases pass. Full combined-source native profiles, rendered journeys and release/
activation remain pending; the previous failed receipts are not relabeled.


## Dynamic native shrine reservation follow-up

The complete local `101069c` run passes the earlier signal junction but fails at
taxi checkpoint 1792 m. The driver correctly refuses an actual obstruction. The
original saved native shrine ledger identifies a Sealed shrine at (379,72,-56),
created at native tick 7800; nine of its saved layout cells exactly match the
blocked road cells in the original region data. The failed report, world and
launch-input hashes remain preserved. This is a dynamic shrine placement issue,
not a new traffic-signal failure or permission to drive through blocks.

Native shrine candidate selection now rejects complete layout bounds overlapping
the existing frozen road, first-party facility or rail reservations. The native
forced-position entry point checks the same bounds before selecting a dungeon,
advancing its ID, writing blocks or spawning its core. It performs no chunk
requests and does not reconstruct roads, remove existing shrines, change native
layouts/rewards/cadence, or affect worlds with modern construction disabled.

Three actual native cases cover all six shrine kinds at an off-centre road or
facility overlap, unchanged saved IDs/blocks/core UUIDs on denial, and an actual
unreserved shrine's original layout, core and cleanup. With the exact original
mixin registration, precisely the two forced-admission cases fail and the
unreserved positive passes. Restoring the fixed registration passes all three,
all four source sets/JAR and 512 fresh JVM cases. Earlier fixture setup, assertion
reporting and test compilation failures remain separate unsuccessful receipts.
Fresh whole-source native, rendered full journey and release/delivery acceptance
are still required.

## Native AIR pool identity and the final save checkpoint

The original `407ecd3` local journey executes all 1,376 checks and 58 captures,
including public flight, charter, owned plane/helicopter and same-world reopen.
Its original wrapper remains failed: the independent checker incorrectly required
an earlier public-flight aircraft to exist in the final saved fleet, after later
charter and private-aircraft journeys had completed.

Pinned MTR's actual `Siding.simulateVehicles` removes excess off-route bodies and
can create replacement native bodies within the original finite max-two pool.
The original AIR observations show the earlier boarded body disappearing before
the later charter boarding snapshot. The final saved and reopened fleets match
exactly; no original result, screenshot, saved world or failed receipt was edited.

The AIR checker now authenticates the boarded identity against the complete actual
boarding fleet and original siding, model, adjacent platforms, route, immutable
schedule, native clock and destination alighting. All original paid movement,
cruise-altitude, 240-second stall, single 45-minute wait and 75-minute complete
journey bounds remain. Train/ferry saved-identity checks remain unchanged. The
foundation still requires exact final-save/reopen fleet equality, and original
arrived tickets and owned private-aircraft identities must still survive reload.
Synthetic controls reject missing/foreign AIR boarding bodies and any relaxed
train persistence. A separate review of the unchanged local evidence and fresh
combined source CI are required; this is not a Phase 4 release declaration.

## Native gate completion handoff

Three original-production 508-case trials reproduce exactly one required failure:
the original native consumer removes the completion token while the entered
player is still returning, so native durable clear credit stays at zero. The
other 507 cases pass. The bounded fix defers that original consumer only while
its gate is natively occupied by an actually entered online player session.
The existing native raid/career owner awards credit and clears the session;
then the original consumer retires the source/token normally. No reward, token,
counter, timer, refund or competing lifecycle owner is introduced. Its mixin
configuration is loaded only when the actual optional Hunter Society mod exists.

The identical required tests pass in all three fixed 508-case trials: native
publication once, actual durable credit +1, source/token cleanup once and stable
state over 20 real ticks. Fresh combined and Society-absent gates remain required.

The current `407ecd3` GitHub full journey separately fails during public-flight
boarding; its original report and archive remain failed. The disposable observer
had been standing on the stair-top native boarding pad, and was displaced far
from the airport before any required door/boarding witness. The new test setup
waits at an existing supported ground-level stair foot and then uses the same
ordinary walking, native geometry and actual open-door admission. It also records
bounded client health/velocity and actual native rider IDs. This is a fixture
correction to be verified, not a claim that the earlier death is accepted or that
fresh combined flight/Phase4 release gates already pass.


## Final old-base acceptance and current-main reconciliation

PR52 head `27b62e8` passed all eleven required source gates, including the full
1,376-check/58-capture journey at tested merge `4ef3e846`. Main then gained the
completed Sans source and published alpha.1. That earlier reconciliation targeted
alpha.2. Main subsequently advanced to `86bfb683`, and the independent Phase 6
release branch owns alpha.2. Phase 4 now targets **0.6.0-alpha.3** and preserves
that independent work. Its exact combined-source gates, public release and
installed-pack activation remain pending. See
[the integration history and current boundary](PHASE4_MAIN_AFC_INTEGRATION.md).
