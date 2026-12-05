# Living Time, offline progression, and world history

**Status: accepted expansion design; runtime integration and gameplay verification remain pending.**

This contract belongs to [Infinite Evolution and Living Time](../../INFINITE_EVOLUTION_EXPANSION.md).
The [selected defaults](defaults.json) record the user's numeric choices. The
[NPC and monster progression contract](NPC_AND_MONSTER_PROGRESSION.md) defines
what completed activities can earn; passing time is not itself proof of those
activities.

The selected cycle is **60 minutes daylight, 35 minutes night, 5 minutes sunrise,
and 5 minutes sunset: 105 minutes in total**. These are real-time targets at the
normal rate of 20 completed server ticks per second. Offline progression is
disabled by default. Manual time skipping is included in the intended expansion.
None of these declarations changes an installed world or proves that a runtime
adapter already exists.

## 1. Existing source and integration boundary

This audit reads source at `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`. It is a
source inspection, not a fresh execution of its native or rendered tests.

| Existing owner | Observed source behavior | Integration consequence |
| --- | --- | --- |
| [NativeTransportClock](../../../addon/src/main/java/com/huntersandgates/transport/service/NativeTransportClock.java) | Receives completed native simulation time, limits interpolation to one 50 ms quantum, and scopes observations to the current session | Retain this clock for physical motion; the sun's rate must not slow or advance vehicles |
| [TransportService](../../../addon/src/main/java/com/huntersandgates/transport/service/TransportService.java) | `clock()` returns overworld `getGameTime() / 20`; pruning also uses game time | Audit each caller before adding calendar departure windows; do not reinterpret existing elapsed deadlines as calendar hours |
| [WorkshopScheduler](../../../addon/src/main/java/com/huntersandgates/society/commerce/WorkshopScheduler.java) | Uses `getGameTime()` for scheduler cadence and receives the native Society cycle separately for transactions | Calendar shifts may control work eligibility; active work, native transfers, and settlement retain their original owners |
| [MonsterSocietyServer](../../../addon/src/main/java/com/huntersandgates/monster/MonsterSocietyServer.java) | Its `day()` is overworld `getGameTime() / 24_000L` | Introduce an explicit ecology-calendar adapter; leaving this unchanged would retain 20-minute ecology days |
| [MonsterGuardRuntime](../../../addon/src/main/java/com/huntersandgates/monster/MonsterGuardRuntime.java) | Dates territory observations using `getGameTime() / 24_000L` | Migrate these observations consistently with the ecology owner, without changing combat-duration ticks |
| [NativeGrowthState](../../../addon/src/main/java/com/huntersandgates/society/NativeGrowthState.java) | Consumes native training and raid outcomes with counters and a bounded outcome budget; does not award elapsed-time growth | Reuse authoritative completed activities; do not add XP by multiplying absence by a growth rate |
| [NativeChronicleRuntime](../../../addon/src/main/java/com/huntersandgates/history/NativeChronicleRuntime.java) | Observes committed native facts, uses Society simulation cycles, and bounds processing | Calendar integration must preserve original source identities and chronology |
| [WorldChronicle](../../../addon/src/main/java/com/huntersandgates/history/WorldChronicle.java) | `recognizedEra()` derives regional recognition from public event milestones; its contract rejects date-based promotion | A new date cannot manufacture an era transition, victory, institution, or historical achievement |
| [Phase 3.17 history contract](../../PHASE3_17_HISTORY.md) | Explicitly distinguishes monster days from Society cycles and dates imported observations at their first actual observation | Preserve source-clock units and distinguish occurrence time from observation time |

The current world history ladder is First Awakening, Developing, Established,
and Veteran. The discussion's later names, such as Age of Sovereigns or Beyond
Divinity, are future design concepts. They are not evidence that the current
era enum, campaign, or native encounter system implements them.

Earlier conversation claims about campaign completeness, voiced clip counts,
or native gameplay completion are not verification evidence for this branch.
This contract protects personal story state without claiming those chapters or
their replacement paths are already playable.

## 2. Clock domains and ownership

Use one authoritative calendar service for date and schedule conversion. Keep
elapsed simulation, calendar, and existing native chronology as typed domains.
A numeric value is not transferable between them without an explicit adapter.

| Domain | Owns | Advance rule |
| --- | --- | --- |
| Elapsed simulation | Combat, cooldowns, movement, mana regeneration, physical vehicles, active native jobs, execution deadlines | Actual completed simulation ticks; unchanged by phase durations |
| World calendar | Date, solar phase, opening hours, classes, scheduled departures, billing periods, aging, seasons | Saved phase-duration policy, advancing only with admitted time progression |
| Society chronology | Existing native Society cycles, activity and transaction sequencing | Existing authoritative owner until a reviewed integration explicitly maps its scheduling |
| Dimension calendar | Approved time-distorted environments | Explicit relation to the world calendar, with a defined scope |
| Offline interval | Optional proposed catch-up after a stopped world reopens | Wall-time observation becomes an authorized simulation request, never a completed activity |

Never globally replace `getGameTime()`, stretch the native 50 ms vehicle
quantum, or advance a native tick counter by millions of ticks to imitate a
time skip. Such changes would expire unrelated effects and imply physical
execution that did not happen.

At reduced TPS, a full cycle takes more than 105 wall-clock minutes. At a
paused integrated server it does not advance. A client may interpolate the
display within a bounded authoritative sample; it cannot advance schedule
eligibility, resource settlement, or the calendar owner.

## 3. Exact durations and proposed phase mapping

The following mapping preserves a 24,000-unit solar dial while assigning the
selected real durations to its four phases. The user selected the durations;
the dial boundaries below are an explicit implementation proposal to verify.

| Phase | Solar interval, start inclusive and end exclusive | Civil clock interval | Real minutes | Completed simulation ticks |
| --- | --- | --- | ---: | ---: |
| Daylight | 0 to 12,000 | 06:00 to 18:00 | 60 | 72,000 |
| Sunset | 12,000 to 13,000 | 18:00 to 19:00 | 5 | 6,000 |
| Night | 13,000 to 23,000 | 19:00 to 05:00 | 35 | 42,000 |
| Sunrise | 23,000 to 24,000 | 05:00 to 06:00 | 5 | 6,000 |
| **Complete cycle** | **24,000 units** | **24 calendar hours** | **105** | **126,000** |

This is 5.25 times a 24,000-tick cycle at the same simulation rate. The native
sky, sleep rules, light sensors, spawning checks, and weather consumers need
actual verification against the selected mapping; this table does not prove
that their phase thresholds are identical.

### Calendar-hour rates

The full-day average is `105 / 24 = 4.375` real minutes, or **4 minutes 22.5
seconds per calendar hour**. It is not the rate of every individual hour.

| Interval | Real time for one calendar hour |
| --- | ---: |
| Daylight | 5 minutes |
| Sunset | 5 minutes |
| Night | 3 minutes 30 seconds |
| Sunrise | 5 minutes |

A daytime 09:00 to 17:00 shift therefore spans 40 real minutes under this
proposal. Partial-day conversions must integrate the phase intervals, not
multiply by the daily average.

| Calendar interval | Real time at normal simulation rate |
| --- | --- |
| 1 complete day | 1 hour 45 minutes |
| 7 complete days | 12 hours 15 minutes |
| 30 complete days | 52 hours 30 minutes |
| 365 complete days | 638 hours 45 minutes |

The 30-day row is an interval conversion, not a decision that every calendar
month has 30 days. A calendar layout and its year/month rules must be frozen
and versioned before seasons, birthdays, or monthly billing depend on them.

### Date boundary and arithmetic

Keep solar position separate from civil date. In this proposal solar zero is
06:00. Civil midnight is solar position 18,000, not the wrap at 24,000. A
defined civil offset equivalent to 6,000 solar units converts the solar dial
to the civil clock; the saved epoch determines its displayed date.

Use exact integer or rational accumulation, with checked arithmetic and a
persisted remainder. Rounding each tick independently would cause drift or
lose progress. Large advances must process phase and date boundaries exactly
once, with work bounded independently of the number of simulated ticks.

Validate every configured duration as a supported positive finite value.
Zero-length phases and unsupported numerical ranges fail before any saved
state changes. A finite representation limit is a technical validation
boundary, not permission to wrap the date or silently reset it.

## 4. Saved state and configuration changes

The proposed saved record must identify:

- Schema and calendar-policy versions, world identity, and owner revision.
- Calendar epoch, civil date, solar phase, and fractional phase position.
- Source-clock anchor and the original units of each migration anchor.
- Offline policy, its activation boundary, and its explicit catch-up cap.
- Completed or pending skip operations, committed cursor, and replay identity.
- Per-consumer settlement watermarks and any preserved unsupported payload.

Changing durations in an existing world must preserve the current date and
phase position. Apply the new rate prospectively. Keep already settled periods
and elapsed timers intact, and update only schedules whose owner explicitly
uses the calendar. Do not rescale an active transport journey or bill a rent
period twice because the phase duration changed.

An old save cannot be migrated by dividing all historic `gameTime` values by
126,000. That would invent a different age and relabel historical events.
Establish a saved mapping at one known native boundary instead. Earlier
events keep their original timestamps, source domains, provenance, and actor
identities. If an accurate old civil date cannot be recovered, display that
limitation rather than fabricate a precise date.

An absent new calendar record is not consent for retroactive offline growth.
Preserve existing saved settings on load. Unsupported future schemas or
malformed records remain available for recovery and are read-only; do not
replace them with a fresh calendar or reroll history.

## 5. Consumer integration contracts

| Consumer | Calendar responsibility | Existing authority retained |
| --- | --- | --- |
| Shops and academies | Opening windows, classes, examinations | Actual presence, admission, attendance, payment, and earned completion |
| Public transport | Published departure windows and service days | Native physical motion, boarding, arrival, paid tickets, ownership, and refunds |
| Guilds | Scheduled raids, briefings, meetings, and recruitment appointments | Real participants, Gate access, supplies, travel, and committed raid results |
| Restaurants | Breakfast, lunch, dinner, and other service windows | Existing ingredient supply, staffing, prepared stock, orders, and payment |
| Police and crime | Staff shifts, patrol windows, and time-dependent criminal opportunities | Actual officers/offenders, jurisdiction, evidence, finite resources, and committed actions |
| News | Scheduled broadcasts and immediate emergency alerts | Verified source events, public-disclosure rules, and existing communications delivery |
| NPC routines | Eligibility for work, training, rest, travel | Actor identity, availability, resources, health, and completed outcomes |
| Workshops | Work shifts and permitted start windows | Active machining, material use, stock, native transfers, and settlement |
| Economy | Wage, rent, insurance, and billing period boundaries | Existing wallets, debts, item custody, lots, and transaction IDs |
| Monster ecology | Calendar-day scheduling through an explicit adapter | Persistent monster identity, finite resources, incidents, and original outcomes |
| Gates | A clearly declared calendar deadline where designed | Native entry/exit, active combat, permissions, and elapsed countdowns where retained |
| Hospitals | Appointments and approved recovery scheduling | Current treatment, staff, beds, supplies, payment, and medically modeled game rules |
| Aging and seasons | Defined calendar intervals | Individual lifecycle and environmental owners |
| World history | Date projection of supported committed facts | Original source identity, source cycle, privacy, cause, and observation provenance |
| Personal story | Scheduling an available encounter | Required player participation, authored objective completion, rewards, and dependencies |

Calendar scope also includes seasonal events, national holidays and annual
Hunter tournaments, with optional country time zones. A timezone changes a
local schedule/display mapping, not the world's underlying event order. An
annual tournament date does not automatically produce entrants, a winner or
prizes; the existing competition and funding owners must execute it. Changing
season lengths or timezone rules requires a defined schedule migration.

Retain optional preset templates for 20-, 40-, 60-, 120-, 240- and 1,440-minute
cycles alongside the user's custom 105-minute selection. Presets are editable
starting values, not additional simultaneous clocks. Their phase ratios and
names are UI design values; selecting one prospectively updates the same four
independent settings under the migration rules above. The active selected
design stays 60/35/5/5 unless the user chooses a different configuration.

Each timer declares its domain and unit. For example, a short combat effect
remains an elapsed duration, while a rent due date may be a civil calendar
deadline. Gate breaks require a deliberate choice per existing timer; the
phrase "three hours" cannot silently change meaning when this feature lands.

Every economic period has a stable identity. Moving the clock forward,
reopening the save, changing the rate, or retrying an interrupted batch cannot
settle it again. More available calendar time also cannot create stock,
equipment, wages, or training opportunities without their underlying inputs.

## 6. Manual time skips

Sleeping, waiting, extended training, recovery, authorized travel, and long
seclusion can request time progression. Each request records a start, target,
operation ID, selected policy, and participating actors or domains.

| Activity | Additional prerequisite |
| --- | --- |
| Sleep | Valid sleeping conditions and a defined wake-up boundary |
| Wait | A permitted location/state and a finite target interval |
| Training | A real training plan, compatible facilities or mentor where needed, and sufficient resources |
| Hospital recovery | Admitted treatment and the supplies/staff required by its owner |
| Travel | Authorized journey and a compatible travel adapter; date advancement alone cannot prove native arrival |
| Long seclusion | A supported long-duration simulation policy and protected campaign dependencies |

Evaluate events in chronological order. Emergencies may interrupt a skip
before its target. A partial completion reports the actual reached date and
the reason it stopped. The interface must not claim "100 years passed" if
simulation stopped after three days.

An unsupported required native operation is a stopping condition. It is not
permission to mark a raid, reconstruction, journey, or workshop complete.
Physical encounters and loaded-world work cannot be replaced with fictitious
native receipts. Abstract outcomes, where supported, carry explicit abstract
simulation provenance and pass through reviewed domain adapters.

Combat, active journeys, unresolved transfers, and other sensitive live
states must be considered by skip eligibility. Define their treatment in the
owning subsystem rather than altering global time underneath them.

## 7. Offline progression policy

**Disabled is the selected default.** With that setting, a stopped singleplayer
world reopened a year later receives no absence-based NPC training, monster
growth, revenue, aging, war resolution, or story advancement. Off-screen
simulation while the server is actively running is a separate feature.

| Proposed mode | Permitted domain scope |
| --- | --- |
| Disabled | No stopped-world catch-up |
| Passive | Explicitly supported passive activities with actual eligibility and finite resources; no major autonomous disasters |
| Limited | Owner-selected autonomous domains, subject to a finite calendar cap |
| Full | All enabled autonomous domains, still subject to a finite calendar cap, bounded processing, and campaign protection |

The selected defaults leave the offline catch-up cap **null/unselected**. That
does not mean unlimited. A non-disabled mode cannot start catch-up until the
owner chooses an explicit positive finite cap. There is no silently invented
cap or permission to simulate an entire year's absence. Computational work
budgets are separate from the maximum permitted calendar interval.

The saved policy at departure governs its interval. Enabling offline
progression establishes a fresh activation timestamp and does not backfill
time spent with it disabled. Changing a policy on return cannot reinterpret
the same past interval into a larger reward stream.

### Interval accounting

- Measure each stopped-world interval once and assign a durable operation ID.
- Reject negative, non-finite, invalid, or unsupported wall-clock intervals.
- Apply the configured calendar cap and save the complete admitted interval.
- Record any excluded duration as excluded, not as credit waiting for a later
  login. Otherwise repeatedly reopening could consume the same over-cap
  absence in pieces.
- A pending admitted interval has one cursor. Reopening resumes that cursor;
  it does not create a second interval starting from the old logout time.
- A later genuine stopped-world interval remains separately identified and
  cannot overlap time already admitted, excluded, or committed.
- Store which policy and phase-duration version produced the interval. Do
  not recompute old pending time using newly selected faster settings.

For an entire uninterrupted cycle, 105 minutes is the conversion denominator.
Partial intervals must follow the saved phase position and each phase's rate.
The earlier conversational two-hour-cycle examples are superseded by the
selected durations. A nominal real year is approximately 5,005.7 complete
105-minute day equivalents, but this arithmetic neither authorizes nor proves
that much catch-up.

A running dedicated server already advances its world. One player's login
must not generate a second simulation for the same elapsed period. Server
shutdown/restart catch-up is a server policy; it is not a per-player reward.
Wall-clock corrections and suspiciously large gaps are handled by the
bounded interval policy rather than by assuming perfectly reliable host time.

## 8. Personal campaign and autonomous world history

Keep distinct records for player campaign objectives, autonomous incidents,
public historical observations, private character progression, and initial
backstory. A matching name is not a matching objective identity.

Neither offline progression nor a manual skip can complete the player's
Double Dungeon, Architect encounters, Job Change, God qualification, Authority
trials, or Ascension. An NPC's own milestone is a separate achievement and
cannot satisfy the player's requirement.

Protect **campaign availability** as well as completion flags. A killed quest
giver, destroyed location, expired invitation, or changed guild must not
silently make a required chapter impossible. Every dependency needs a reviewed
policy: protected availability while required, an authored replacement path,
or an explicit recoverable failure/continuation route. If a necessary policy
is not implemented, the skip stops before the incompatible change.

Player decisions and scenes that require participation remain pending. World
conditions may change around them only through supported, authored adaptation.
Missing a broadcast can produce an archive entry; it cannot stand in for
watching or completing a required encounter.

World eras remain event-driven. Passing one century without the required
events does not create an era transition. Committed institutions, discoveries,
crises, recovery, succession, or exceptional achievements may establish the
required evidence. The history owner observes those events; it does not grant
their rewards or generate their causes.

Do not turn uncertain or later-observed incidents into a precise invented
timeline. Retain occurrence time only where the source actually knows it;
otherwise keep observation time and the original source-clock domain. Public
history must continue to respect hidden identities, concealed ranks, private
campaign events, and undiscovered territories.

## 9. Persistent batches, bounded work, and capacity

A large skip uses a durable operation journal and a bounded event queue.
Ordering must be deterministic for the same saved state and admitted request.
Stable identities and replay guards bind each activity, resource transfer,
growth award, and historical publication to its one operation.

Each batch has a prepared intent, verified preconditions, original owner
revisions, proposed resource debits/credits, and a committed cursor. The
implementation must choose and prove an actual durable commit protocol:
either an atomic shared-owner snapshot or recoverable journaled transactions
with idempotent per-owner application. "Atomic" is not established by several
unrelated `setDirty()` calls or by assuming every domain saves together.

On restart, reconcile the journal before admitting later dependent batches.
An interrupted batch cannot charge twice, duplicate an item, lose a committed
death, grant the same XP again, or publish a second copy of its historical
event. A failed batch preserves its diagnostic state and last fully committed
boundary. Never expose a future date whose required domain changes have not
committed.

### Work and memory limits

Processing has explicit per-update event, actor, and memory budgets. Do not
force-load distant chunks or loop through every skipped native tick. Aggregate
only operations whose resource accounting and eligibility are equivalent to
the supported detailed model. A performance shortcut cannot manufacture wins,
loot, immigration, reconstruction, or a new population.

Long skips can exhaust actor, incident, history, escrow, unique-item, and
deduplication capacity even when CPU processing is bounded. Define each
domain's limits and reservation needs before admitting a batch. If capacity
is insufficient, pause before the next uncommitted change and report the
blocking domain. Do not drop old records or overwrite living identities to
make room.

Any archival or compaction policy needs separate verification. It must retain
live ownership, causal dependencies needed by the campaign and era rules,
unique-item claims, replay tombstones or equivalent durable watermarks, and
the distinction between a detailed record and a summary. Lossy summaries
must be labeled. They cannot be presented as a complete witnessed timeline.
Advancing the committed date while silently abandoning required backlog is
not a successful skip.

### Progress and recovery presentation

Show the starting date, requested target, admitted capped target, last
committed date, pending work, and any interruption or capacity reason. Report
elapsed processing separately from simulated time. An estimated completion
time is optional and must not be presented as certain.

The user can cancel further advancement after the last committed batch. That
does not roll back outcomes already committed. Resuming uses the same journal
and original policy; it cannot credit the processed interval again. A
completion receipt distinguishes fully completed, interrupted, cancelled,
blocked, and invalid requests.

## 10. Multiplayer and dimension time

The calendar is server-owned. Client requests carry expected revisions and
are validated by the world/server owner policy; a client cannot select its
own global time rate or author a catch-up interval.

Global skips use a defined eligibility rule for all active players, including
combat, journeys, and transactions. Sleeping one player cannot unexpectedly
advance another player's dangerous encounter by a year. Dedicated-server
administration, sleeping thresholds, and empty-server behavior need explicit
settings and actual multiplayer verification.

A time-distorted dimension declares its calendar ratio and which systems it
affects. Local narrative time or training schedules do not automatically
accelerate attacks, movement, healing, mana regeneration, or native vehicles.
Costs, completed activities, aging, and outside-world elapsed time must be
reconciled through its approved adapter without duplicate awards on entry,
exit, reconnect, or repeated portal use. Unsupported distortion pauses the
affected operation rather than inventing an outside-world history.

## 11. Required verification before activation

These are acceptance requirements, not tests claimed as executed by this
design branch.

| Case | Required observation |
| --- | --- |
| Exact duration | 72,000/42,000/6,000/6,000 completed ticks produce the selected phase durations; long sequences have no rounding drift |
| Boundaries | Civil midnight, solar wrap, each phase transition, overnight schedules, and a save exactly at a boundary each settle once |
| Rate change | A mid-phase setting change preserves date, normalized position, active timers, and settled periods |
| Pause and lag | Paused/stalled simulation does not advance calendar, vehicles, training, or payroll; lower TPS extends wall duration |
| Combat independence | Identical completed ticks produce identical cooldown, mana, movement, and physical vehicle progress under different day lengths |
| Migration | Existing identities, ages, source timestamps, deadlines, inventories, and historical provenance survive without retroactive awards |
| Disabled offline mode | A synthetic one-year gap leaves gameplay state unchanged apart from appropriate non-gameplay bookkeeping |
| Missing cap | Selecting any enabled offline mode with a null, invalid, or unbounded cap cannot start catch-up |
| Cap and replay | Repeated reopen cannot turn excluded over-cap time into later credit; interrupted admitted work resumes once |
| Policy changes | Disabled-to-enabled mode does not backfill; a pending interval retains its saved policy and phase durations |
| Resource conservation | Growth, wages, stock, workshops, auctions, and travel consume original finite inputs and settle through original owners |
| Crash boundaries | Abrupt stop before/within/after each durable batch boundary cannot duplicate, lose, or partially expose committed outcomes |
| Campaign availability | A skip cannot complete the player's objective or silently remove its last valid completion path |
| Era causality | Many years without qualifying facts do not advance recognition; verified qualifying events can |
| Capacity | Exhausted history, actor, item, or journal capacity stops before mutation, reports the cause, and resumes without lost backlog |
| Large interval | A century request remains bounded per update, cancellable, and resumable without force-loading remote regions |
| Privacy | Public history excludes concealed/private facts and labels observation time or summarized provenance accurately |
| Native presentation | Real client captures and server observations verify sky phase, sleep, clock display, shop hours, boards, and client/server agreement |
| Transport preservation | Native boarding/arrival, tickets, active vehicles, payment, and save/reopen remain correct under new scheduling |
| Multiplayer | Login cannot duplicate an already-running server's progress; unauthorized clients cannot change time or skip other players |
| Dimension transitions | Entry, exit, reconnect, and portal retries reconcile their defined calendar effects once without accelerating combat |

Successful arithmetic or JSON validation establishes only that the design
package is internally consistent. Native save/reopen, installed-modpack
integration, rendered behavior, and playable acceptance remain separate gates.

## 12. Scoped calendar consumer implementation

The first presentation and prospective service adapters are documented in
[Calendar preferences](CALENDAR_PREFERENCES.md). They use the existing saved
clock, version-1 no-leap civil calendar, original country identities, explicit
owner-selected local offsets, annual notices and optional national holiday
closures. The initial admission hooks cover native shop and restaurant
purchases plus player academy enrollment/examination. The document lists the
remaining original-owner consumers and keeps their qualification separate.

## 13. Scoped native sleep and recovery rest

[Native sleep and recovery rest](NATIVE_SLEEP_AND_RECOVERY.md) extends the
existing bounded manual-wait controller with actual bed admission and
original FoodData recovery. It documents precise native wake provenance,
food costs, conserved observed prefixes, schema-1 WAIT compatibility,
interruptions, save/reopen and generation-scoped burst feedback. Hospital
courses, training, travel and long seclusion still require their own actual
owner prerequisites and completion proofs; this scoped adapter does not
manufacture those outcomes. Its local unit evidence and pending native/
rendered acceptance are reported separately.
