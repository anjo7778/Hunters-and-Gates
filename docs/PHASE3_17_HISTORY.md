# Phase 3.17 — history development checkpoint

Status: **initial source component; not activated, not gameplay accepted.**
Base: main at 0ee7d04ae382e763f98d4ac86c9cdd319c1bb141.
The managed 0.5.0-alpha.5 pack pin remains unchanged.

## Implemented candidate

`WorldChronicle` is a dependency-free, server-thread, regional archive model.
It stores the frozen generation version, seed, initial native cycle, selected
era, existing-world migration flag, canonical region UUIDs, and bounded records.
A new-world initializer writes deterministic pre-start archive topics (zero
for First Awakening, one per region for Developing, two for Established, three
for Veteran). They have historical provenance, no live actor identities, no
native outcome or reward and no gameplay effect. The date offsets use provisional
365-cycle historical years; the native date presentation/calendar is still to
be calibrated. Legacy initialization requires an explicit confirmed era and
does not invent pre-start records.

A committed or rumor observation uses a stable UUID, native cycle, regional
scope, typed event, visibility, bounded subjects and causal references.
Observations with the same identity and payload are idempotent; changed payloads
are conflicts, not overwrites. Missing causal dependencies defer; future or
rumor-to-committed causal evidence is invalid. The caller must not treat a
returned failure as acknowledgement. No client endpoint accepts observations.

First regional public milestones project the earliest disclosed committed event
by cycle/UUID. Recognition can advance on a provisional event-based ladder:
awakening + guild + Association; academy + market; succession + recognized
legend + recovery. The initial era supplies the previous baseline. These are
historical recognition thresholds, not an authority to create organizations,
award a rank, grant assets or trigger physical world generation. Private events
and rumors cannot advance public recognition. A public archive page excludes
private events and strips their causal IDs; authenticated producers are
responsible for disclosing only already-public subject identities.

`ChronicleCodec` serializes the model into a bounded, versioned byte payload.
Restore reconstructs deduplication and milestones in causal insertion order;
unknown versions, truncation, malformed fields, duplicate IDs and trailing bytes
fail closed. The forthcoming native storage adapter must preserve the original
tag on any failed decode, never replace it with new history. The codec itself is independent of Minecraft; the native storage checkpoint below
adds the save/load hook.

Limits: 64 regions, 8,192 retained records, eight subject and eight causal IDs
per event, 128 records per public page, four MiB save payload. Capacity exhaustion
returns FULL without evicting evidence. Before live event ingestion is enabled,
implement a persisted producer outbox/retry and bounded archival compaction with
retained replay identities, milestone/causal evidence and explicit diagnostic
capacity handling. Do not silently drop events or run unbounded offscreen work.

## Phase 3.16 handoff (blocking live activation)

1. Reuse exactly one owner-authorized starting-era setting (First Awakening,
   Developing, Established, Veteran); do not add a second world-creation picker.
2. Freeze the selected era with the original roster's world seed, generation
   version, approved stable country/region identities and native committed cycle.
   Supply the chronology only after native initialization and country admission
   are complete. Never recreate existing native people, buildings or possessions.
3. Integrate with the authoritative Society service storage. On absent history
   in an existing save, require an explicit migration policy; preserve native
   history and progress. Quarantine malformed/future history payloads; do not
   reset the Society domains or select a new era. Dirty marking and source
   acknowledgement must be reconciled with native persistence.
4. Publish observations from committed native owners only. Use source-domain
   qualified stable IDs derived from an immutable operation or transaction ID,
   rather than a tick, entity-presence UUID, mutable rank, or display name.
   Retries must retain identical canonical payloads; corrections/disclosures
   need separate attributable records and appropriate public projections.
   No direct client submission, artificial NPC XP, money, items or raid outcomes.
5. Establish an approved region lifecycle (including admission/renaming) and
   server-thread budget before supporting new regions or widespread ingestion.

## Remaining work and acceptance

- 3.17.1–2: actual shared world setting, original initial state, verified native
  storage, original actor-linked seeded historical context, and
  existing-world migration. Current contextual topics are a limited foundation.
- 3.17.3: authenticated source adapters, source acknowledgements, milestone
  balancing, independently developing regions and rendered public views.
- 3.17.4–7: actual legacy, succession, diplomacy, story arcs and optional
  native objectives, with no mandatory player role or invented rewards.
- 3.17.8–10: authorized archive/news presentation, protected monuments and
  memorials, native crises/recovery and optional Monster Society outcome
  ingestion after those owners expose verified stable results.

`WorldChronicleTest` covers seeded presets, different seeds, public/private
and rumor separation, causal validation, independent recognition, round-trip
replay, capacity and malformed/future codec data. These are rule/codec tests,
not native GameTests or rendered gameplay. Require the existing hosted build
and regression jobs, plus new actual native save/rejoin, world-creation and
rendered archive tests before integration acceptance. Preserve the native
SLR System, Society progression, economy, roster and raid owners; leave
manifest, release version and pack pins untouched on this partial branch.

## Native save and public-report checkpoint

The independently registered `ChronicleSavedDataMixin` attaches the bounded
chronicle payload to the exact same Hunter Society native save as the existing
services. It uses its own tag (`huntersgates_world_chronicle`) and carrier, not
the Phase 3.16 founding metadata mixin. Missing metadata stays absent; unknown,
malformed or future metadata is quarantined in its original tag and re-saved
unchanged without disabling existing civic/commerce/life domains.

Phase 3.16 PR #55 now exposes a candidate frozen SocietyGenerationSettings
contract (original/legacy mode, four eras, seed, version and population). When
both branches are ready, the authoritative world-creation and original-roster
bootstrap must initialize the chronology exactly once from that confirmed
contract. Do not derive a starting era from an old world's absent history tag,
current age, or country revision. The history storage hook alone does not
initialize gameplay history.

The new `CivicChronicleSource` derives stable regional UUIDs from the persisted
country seed and native integer country ID, and qualifies report UUIDs with a
civic-source namespace. Its supported kinds describe actual **publications**:
registration/reassessment, operation success/failure reports, rescue/discovery,
retirement, memorial, migration, leadership and competition reports. A report
is not an additional clear, awakening, invention, tournament result or award.
Unverified reports cannot advance milestones. All imported subject IDs, names
and free-form details are intentionally omitted at this initial privacy boundary;
legal topics are excluded. Actor-linked historical recognition needs a later
explicit disclosure and correction design.

`NativeChronicleAccess.importPublicReport` reads one known report from the
existing native civic ledger on the server thread, validates the region and
native cycle, and marks the same native save dirty only on a new event. It
returns explicit absence, conflict, capacity and health outcomes. There is no
network handler or automatic ingestion loop. This is a bounded import primitive,
not a durable publisher: the source news window can evict reports, so enable
continuous collection only after the retained producer-outbox/replay contract
and archival-capacity policy are in place. Both source and chronicle must remain
consistent when a world saves, reloads or encounters capacity exhaustion.

Four authored `NativeSocietyChronicleGameTests` exercise the actual native
save/load path with a civic achievement fixture and preserved identity/wallet,
duplicate report replay, unchanged bytes, absent metadata, independent
quarantine, and conservative report provenance. The fixture does not perform an
actual raid. These cases require hosted GameTest results, and actual world
creation/save/rejoin and rendered presentation remain pending. The initial
compatibility workflow result applies only to the earlier source, not this
checkpoint.

## Durable inbox and historical legacy checkpoint

The version-two chronology payload persists up to 1,024 queued events together
with the 8,192 archived records, using the same native save tag. Schema-one
records load with an empty inbox. Identical queued and already archived events
are acknowledged separately; conflicting payloads and exhausted capacity are
explicitly rejected. At most 32 attempts per drain rotate missing or invalid
causal dependencies to the back without deleting them or starving independent
records. A full archive stops draining and retains the pending records. Direct
imports cannot overwrite a queued event. Native queue and drain methods mark
the owning data dirty and never initialize a world by themselves.

This is the **consumer inbox**, not proof of a durable producer. A native
publisher must still preserve unacknowledged source observations (including
FULL and CONFLICT) and reconcile acknowledgement with its committed transaction.
No continuous producer or server tick registration is active. Archive compaction,
retained replay evidence beyond the current capacity and diagnostics for
blocked dependencies remain integration gates.

`HistoricalLegacy` is a bounded read-only projection for an explicitly
disclosable Hunter identity. Only committed public, individually attributed
HUNTER_ACHIEVEMENT records count; rank assessments, group or anonymous reports,
rumors and private evidence do not. LEGEND_RECOGNIZED is valid as a public
milestone only when it directly cites a public committed achievement belonging
to the same individual. This also protects the regional Veteran transition
against unsupported legend claims. A legacy view records an acknowledged
recognition and the latest evidenced retirement or death; retirement cannot
overwrite a recorded death. Recognition is issued by the authoritative owner,
not an automatic rank or reward grant. Recent evidence is capped at 32 IDs
while the total reflects all retained eligible events. The caller must provide
the current disclosure policy; no client endpoint or automatic legend issuer
is present. Actor-linked source hooks, correction/disclosure lifecycle,
succession, competitive surpassing and actual reputation gameplay remain pending.

Six new inbox unit tests and four legacy unit tests cover durable replay,
fairness, invalid dependencies, capacity, schema-one upgrade, individually
attributed evidence, current disclosure and lasting careers. A fifth native
GameTest fixture exercises pending-event save/load and post-drain replay.
The original era test now requires a supported legend milestone. All new
tests are authored, not yet verified on the exact candidate source. No active
pack, release or main modification.

## Historical relationships, causal story arcs and completed competitions

The relationship projection now reads explicit committed, disclosed alliance,
rivalry, neutral-policy, conflict-start and conflict-end records for an exact
unordered pair in a region. A completed voluntary competition contributes
competition evidence, never automatically hostility or friendship. Conflicting
same-cycle transitions without an ordering cause are unresolved rather than
arbitrarily sorted into a fictional political outcome. Succession records
use the explicit ordered subject contract [organization, outgoing leader,
incoming leader]. They are historical evidence, not a second guild authority.

HistoricalArcs derives bounded regional incident/response/recovery stories
from the archived causal DAG. Gate disasters, failed raids and monster threats
are roots; investigation, response and recorded succession can become chapters
only through an explicit earlier same-region causal link. Recovery requires a
response/recovery link, and resolution requires a recovery chapter. A chapter
linked to distinct known incidents is ambiguous and is not included; rumors,
private/undisclosed events and unrelated records cannot resolve an incident.
Monster conflict/recovery chapters require a monster-threat root. No synthetic
crisis, victory, quest, invasion, NPC action or reward is generated. These are
read-only bounded projections over the retained archive, not yet a continuous
story scheduler or rendered player interface.

CompetitionChronicleSource is an initial native-owned actor-linked source.
It matches an actual FINISHED/DRAW civic challenge with the exact corresponding
verified, nonanonymous competition publication, requires both registrations
to be currently public, and namespaces the immutable challenge ID. The resulting
COMPETITION_COMPLETED record preserves the participants and cycle only; it does
not repeat the native winner count or manufacture a rivalry. The server-only
queue bridge remains explicit, not automatically invoked by native producers.
Challenge and publication retention are still finite, so producer-side durable
acknowledgement and capacity handling remain required before continuous ingestion.

Public archive pages now default to anonymous subjects; an explicit current
disclosure predicate is needed to show actor IDs. Links to private or currently
undisclosed actor-linked causes are withheld. This is a projection policy, not
a guarantee that historically already-disclosed information can be withdrawn
from a viewer's memory. No raw internal snapshot should be sent to a client.

Six new story/relationship unit tests cover distinct incidents, same-cycle
ambiguity, succession, competition, causal recovery, reload and redaction.
The sixth native GameTest fixture uses the existing competition ledger and
verified publication with supplied counters, then checks native save/reload,
exactly-once archival and concealment. It does not execute physical raids.
Legend recognition, diplomacy, succession, crisis, and Monster Society
authoritative event producers and optional native objectives still need real
gameplay wiring and verification. No test result is asserted for this head.

## Opt-in runtime and native publication capture checkpoint

An initialized existing singleplayer world can now explicitly opt into
history through the owner-only development command
`/hunterhistory enable_existing <baseline>` (first_awakening, developing,
established, veteran). This is a migration baseline, not a new-world era
selector or a rewrite of native world age, people, properties or past
events. It requires initialized native Society and healthy country and
service data; existing configured or quarantined history cannot be
replaced. The shared Phase 3.16 new-world founding handoff is still needed.

The existing SocietyServices state accessor binds a runtime-only observer
to its native civic ledger when history is configured. Actual new civic
publications are copied into the same native save at append, before future
rolling news eviction; deserializing old news does not publish it again.
Completed public raid challenges are captured at the existing competition
publication boundary. The observer never alters native activity, receipts,
progression, rewards or diplomacy. The existing SocietyServices tick drains
at most eight records per 20 server ticks, not a separate simulation clock.
Absent or quarantined history is not automatically initialized.

The public command `/hunterhistory status` reports archive and inbox capacity
and capture warnings; `/hunterhistory archive [page]` lists up to eight
anonymous public records with cycle and provenance. There is no arbitrary
event insertion command and no private subject identity, source text or
internal snapshot exposed by this command. The command registration checks
the optional Society dependency. The graphical archive and smartphone
integration remain future work.

Schema three retains capture-gap diagnostics and reads schemas one and two.
A full inbox may use remaining direct archive capacity for independent
records. If both are full, an eligible publication cannot be durably retained:
the native transaction still completes, and the history retains a failure
count and first source/cycle diagnostic instead of silently claiming complete
coverage. These are failed capture attempts, not a proven count of lost events.
This is explicitly a bounded experimental opt-in; lossless long-term
producer outbox/archival compaction, reconciliation, and capacity acceptance
remain necessary before default enablement. The rolling source ledger may
eventually evict a publication that could not be captured.

Two additional pure-model tests exercise schema-two migration, direct
overflow and persisted gaps. A seventh native GameTest fixture exercises the
actual CivicState append callback, with 513 distinct test publications (past
the rolling 512-news window), native save/reload, and subsequent inbox drain.
This fixture binds the capture primitive to fixture data; actual owner command,
integrated scheduler, game-produced event and rendered archive acceptance
still require a real game run. No production release or managed pack
activation has been made.

## Native individual achievements and historical recognition checkpoint

The native civic transaction now emits a separate runtime-only typed history
fact for an accepted, disclosed individual successful raid, rescue or discovery,
and for published registered rank changes, retirement and death observations.
This does not treat an anonymous or generic news item, a failed operation,
initial NPC enrollment or a rank assignment as a successful individual
achievement or a new awakening. A concealed or unregistered identity emits no
actor-linked fact. Replay remains governed by the native civic receipt. Both
native facts and anonymous publication records are stored in their distinct
source namespaces.

A provisional historical distinction is issued on an exact committed civic
counter crossing: 100 disclosed successful raids, 20 rescues or 10 verified
discoveries. It references the typed individual achievement, is unique per
Hunter and achievement category, and is accepted only after that achievement
enters the retained history. These are initial balancing candidates, not final
legend eligibility or a separate strength, rank, reward or XP system. Existing
civic totals may contribute to reaching the threshold, but no already crossed
threshold is awarded retrospectively on loading or enabling history. Concealed
crossings do not grant actor-linked recognition. Current public disclosure
still controls access to historical legacy. `/hunterhistory legacy [public Hunter
name]` reads the currently disclosed record; duplicate names do not select an
arbitrary Hunter. The command with no name selects the viewing player.

Two new unit tests cover the source identities and exact recognition thresholds.
The eighth native GameTest fixture uses the existing civic receipt, achievement
and status transitions with supplied native civic inputs; it verifies duplicate
denial, no history for failed/private/anonymous individual events, one recognition,
native save/reload, preserved counters and current disclosure. It is not a
physical raid or rescue playtest. The lightweight read-only Java 21 history
rules workflow compiles the independent models and exercises representative
replay, save, privacy and causal story behavior without fetching native mods.
Both it and the full addon workflow require actual passing results before
acceptance. No exact-head test success is asserted here.

Actual new-world awakening provenance, guild succession and international
policy hooks, native crises/monster event producers, archival compaction and
rendered UI remain outstanding. The native awakening-family assignment hook is
not used as proof of a first awakening: it can adopt a pre-existing awakened
player. Main and the managed pack remain unchanged.

## Native diplomacy and professional succession checkpoint

The existing country policy owner now retains up to 2,048 dated, committed
diplomatic transitions. Owner policy edits use the initialized native clock;
native emergency-aid cooperation uses its observed operation cycle. Rejected,
unchanged and undated legacy changes do not invent history. A closed policy
is not a war. The country checkpoint retains both the source journal and
overflow counter and reads older checkpoints without creating prior events.

History schema four retains the exact country revision at existing-world
opt-in. This excludes pre-migration diplomatic changes even in the same
native cycle, while admitting later changes in that cycle. Old migrated
history without an exact revision uses a conservative exclusive initial-cycle
boundary. The native history tick replays at most eight source entries
per invocation, with deterministic country-seed/revision event IDs. A
transient cursor resets on reload and sources remain retained for replay;
full/conflicting history or unsupported geography stops that import rather
than acknowledging the source. The country and native Society files remain
separate saves: this is not a cross-file atomic commit or an unlimited
lossless archive. Source exhaustion does not stop diplomacy, and its
overflow count is exposed in `/hunterhistory status`.

Successful native professional succession also emits a distinct public
history event when both existing Hunter registrations are disclosed. It
does not transfer guild leadership, create an heir, or grant progression.
Missing or concealed identities do not emit an actor-linked event. This
hook follows the actual LifeState succession decision, not a retrospective
scan of biographies.

Four new diplomacy unit tests cover exact migration boundaries, same-cycle
changes, bounded replay, successful aid, older country checkpoints and
source capacity. The history codec regression now also covers schema-three
migration and continues checking schemas one and two. These tests have been
authored, not verified on this exact head. A dedicated native succession
fixture, rendered history, actual guild leadership, crises and monster
events, Phase 3.16 founding integration, archival compaction and acceptance
remain pending. No release or main/managed-pack changes.

## Native monster crisis observation checkpoint

Configured history now polls the already-existing, healthy Monster Society
save through its existing read accessor. The bounded importer examines up
to four incident entries per history tick using a round-robin cursor. It
does not create monster data, spawn entities, change ecology, dispatch
Hunters, clear crises, or award anything.

Only detected incidents enter the archive. Regional affiliation is resolved
from the incident anchor against existing country geography; unmapped
incidents are not given invented countries. The public phase comes from
the native ledger's reportedPhase projection, not concealed monster
population, territories or internal phase. Native recovery and resolution
observations additionally require actual native clearance and the ledger's
canResolve check. Reclamation without native clearance is not resolution.

Each public observation is keyed to the persistent incident UUID, native
civil episode and observed milestone. The initial episode may record the
existence of native responder records; they are cumulative at the source,
so later episodes do not infer a fresh deployment from them. A reopened
civil episode gets a separate root. Records contain country affiliation,
milestone, public provenance and causal references only; no coordinates,
creature IDs, Hunter IDs or undiscovered territory information are emitted.

Monster world days are not Hunter Society simulation cycles. The importer
dates a record at its first actual observation in the configured native
chronology and never fabricates the original occurrence date. Already
retained or queued identical source identities retain their dates across
reload. A previously resolved incident first observed after opt-in can
therefore have a root and a resolution observation in the same cycle,
without fictitious intervening combat or recovery. The public story
projection permits these explicitly typed native observations to reference
their exact root directly; ordinary generic crisis claims still require
their original causal progression.

This is a bounded snapshot/milestone importer, not a complete lossless
native event journal. It can miss transient phases between observations;
its stage is the highest recorded milestone of an episode, not live danger
or proof of city reconstruction. Capacity, geography or incompatible
replay can block a capture. The runtime logs a session warning and exposes
it through `/hunterhistory status`; the native crisis owner continues.
`/hunterhistory crises <country index> [page]` reads anonymous historical
episodes and explicitly labels the highest recorded milestone.

Four focused JUnit fixtures exercise the actual MonsterDisasters and
MonsterSocietyState model: undisclosed incident exclusion, native response
and verified recovery, save/reload replay and first-observation dates,
reopened episodes, late observation without fictional chapters, bounded
polling and unmapped geography. They are authored, not yet demonstrated
passing in the latest source. An actual game-world breach, evacuation,
native response, recovery, rendered archive, and long-run retention
acceptance remain necessary. Phase 3.16 founding handoff, actual awakening
and guild-leadership event producers, broader story objectives and
archival compaction also remain pending. Main, releases and managed pack
are unchanged.

## Graphical public history archive checkpoint

The existing history command now supports `/hunterhistory open`, which opens
a dedicated read-only graphical archive on compatible clients. The screen
uses a responsive dark/cyan panel, category switching, previous/next pages,
within-page scrolling, refresh, bounded loading state and provenance labels.
It does not pause the world or create history. Future Hunter Tablet and
smartphone integrations can call the same server-side open entry point;
neither interface is modified by this checkpoint.

The server projects only public records into a fixed eight-row response,
sorted newest recorded cycle first. Private records are excluded from both
rows and pagination counts. The display includes a country label, event-kind
label, cycle, and recorded/observed/backstory/unverified provenance, not actor
UUIDs, source identities, coordinates, causal IDs or raw save data. Category
filters cover Hunters, Society, diplomacy, crises, earlier eras, and unverified
reports. Pagination holds a public append-prefix ceiling, so new records do
not shift pages until refresh. Labels reflect current country names, not an
invented historical name. Missing geography uses a neutral unavailable label.
The independent protocol validates enum values, row counts, bounds and labels;
requests are authenticated, server-thread-only, read-only and rate-limited.
Responses match the current screen's request UUID and stale replies are ignored.

The locally executed Java 21 standalone archive paging smoke passed. The
committed HistoryArchiveView.java and HistoryArchiveSmoke.java blob IDs match
the tested local files (f3a19fa8e889b821d53ff433c8dd15339842e039 and
d7cf7efc9a7ad8ab7058361d746e5397fc47bec6). The independent workflow now runs
this smoke in addition to its existing chronology checks. Two new JUnit
projection fixtures cover public-only paging and provenance; full addon
compilation, native GameTests, packet roundtrip and rendered-client
verification remain pending. The screen is source-level integration,
not a tested live GUI.

Long-term lossless retention remains unfinished. This UI pages the existing
bounded 8,192-event archive, and warns of known incompleteness rather than
pretending the archive contains every historical event. Paging is not
compaction; no records are evicted to simulate unlimited capacity.

## Expanded lossless archive and sealed-block checkpoint

The archive retention ceiling is now 32,768 exact events (four times the
previous 8,192), plus the unchanged 1,024 pending records. Schema five
stores archived and pending records in independently framed batches of up
to 1,024 events. Each block has a validated raw/stored length, compression
mode and CRC32. A block uses raw storage when compression is not smaller;
a compressed block cannot expand beyond its declared size or 512 KiB.
The entire codec retains a conservative hard byte bound derived from the
maximum number of blocks. Corrupt, truncated, oversized or trailing
payloads are rejected, never silently replaced. The existing native save
carrier and quarantine policy remain the owner; no second archive file
or cross-file commit is introduced.

Completed archive blocks are immutable and cached per live chronicle with
weak keys. Subsequent checkpoints reuse their encoded bytes and encode the
partial tail and pending queue; the cache is disposable and does not own
any history. All event identities, causal references, privacy flags,
ordering and replay checks remain intact. There is no deletion or
aggregation of existing facts. Schemas one through four remain readable
with their original bounds and migrate on the next write. Public archive
and command pagination follow the expanded capacity.

### Executed local Java 21 verification

The standalone block, full-capacity, migration, and existing archive
paging smoke programs all passed. The full-capacity fixture retained
32,768 archived events with eight distinct random subjects and up to
eight causal references per event, plus 1,024 queued events. It exercised
references across blocks, exact replay rejection, complete save/reload,
cache reuse and block-boundary checkpoints. Its encoded payload was
5,166,097 bytes. This is one synthetic workload, not a prediction of
every world's disk footprint. The migration fixture independently
constructs flat schemas one through four and verifies metadata, queue,
causal replay and truncated-input rejection. The local tested Java source
blob hashes match the committed files:

- WorldChronicle.java: eeb1dd9b58308a8cf658a6abf735b704788b2f3a
- ChronicleCodec.java: d31c4e0b30352c6040dca9c5ca2e240d531c67ae
- ChronicleBlockCodec.java: d263fdb12f658ef5dc2924474eb7a608ed1d0434
- HistoryArchiveView.java: 90c241d69dd05d12cc4a9da81213f876c7976c92
- ChronicleBlockSmoke.java: bbc7125c6b9b0d6ea51a23df53a4ccd0155f5fde
- ChronicleCapacitySmoke.java: 45eb80069962bc83a70efb6719af84d388e52e3c
- ChronicleMigrationSmoke.java: 5a9f5649a3a4f992cd0406b23531b9c0dcf05bc6
- HistoryArchiveSmoke.java: d7cf7efc9a7ad8ab7058361d746e5397fc47bec6

The independent workflow now runs these programs. The full addon
build, native NBT save/rejoin at expanded capacity, UI performance,
long-running simulation and rendered acceptance remain unverified.
The hard archive and producer journal caps still exist; this is lossless
storage expansion and checkpoint optimization, not unlimited historical
retention or semantic compaction. A future long-lived archive must address
bounded hot indexes and durable overflow without losing provenance.
New-world founding, actual awakening/guild leadership hooks, optional
story objectives and Tablet/phone integration remain separate unfinished
work. Main, release version and active pack are unchanged.

## Optional story participation: native crisis defense

The first playable objective implementation is an optional, player-owned
defense assignment for an existing publicly detected Monster Society civil
episode. It is offered only after the episode has a retained public
history root and an original native-tracked escaped monster. Acceptance
requires an awakened, active registered Hunter, healthy native data,
existing regional citizenship and the current emergency authorization.
Creative/spectator players are excluded. Acceptance, abandonment and
completion are private causal records in the existing native history
save; no second quest progression, XP, money, items, clearance or civic
achievement is granted. One acceptance per player and episode is allowed.
A reopened native episode gets its own root; stale offers cannot accept
or abandon a different episode.

The existing native gate bridge captures a transient claim at the actual
lethal event only when an authenticated ServerPlayer is the damage source,
is in the same overworld level and already accepted that exact episode's
objective. The existing pending-death processor still checks final
cancellation and actual death before invoking the native recorder.
The story callback then requires both the exact committed MonsterDisasters
loss receipt and the original member's DEAD status in the same episode.
Transfer, unload, unrelated monsters, cancelled deaths, prior kills,
other players' kills and duplicate callbacks do not qualify. First-party
colony projections and indirect unattributed deaths are intentionally
not included in this first objective. This observer does not modify
monster population, spawn encounters or override native combat.

The player can use `/hunterstory list`, `/hunterstory accept <incident> <episode>`,
`/hunterstory abandon <incident> <episode>` and `/hunterstory journal`.
The existing Society News page also offers Accept defense / Abandon defense
actions and the viewer's private journal. All mutations revalidate the
episode and player on the server. The personal journal reads up to eight
recent accepted assignments, distinguishes verified completion from lack
of a current eligible target, and does not expose creature or actor UUIDs
to other players. The public archive excludes private quest rows and
their counts. The save event constructor rejects malformed/public
personal-story kinds, and no completion command exists.

### Verification and limits

Local Java 21 StoryDefenseSmoke passed using exact committed source blobs:
WorldChronicle.java 7142f112c04d5df154855352df66eda4a10c865a,
StoryDefense.java 895aa77e1bad1945c24a27664c7401a35b888937,
StoryDefenseSmoke.java 02348aae2c3ecb2d0e5bd5dc330cfeb425879827.
It exercises pending root rejection, no pre-acceptance credit, player
isolation, completion replay, save/reload, abandonment, episode separation
and malformed public record rejection. Block, capacity (32,768 archived /
1,024 pending), legacy migration and archive paging smokes were rerun
successfully with the updated event validation. The independent workflow
now includes StoryDefenseSmoke. Two additional JUnit fixtures cover real
native model casualty receipts, transferred escapes and reopened episodes;
they remain unexecuted on the current candidate.

Live native event ordering, civic authorization, UI layout/action dispatch,
optional-dependency compatibility and game-world save/rejoin have not been
verified. The transient claim is deliberately not replayed after a server
crash; the monster and Society saves are distinct owners, so this does
not claim cross-file atomicity or complete durable attribution. A missed
or unsupported kill does not create fake credit. The finite archive and
source caps remain; if the history cannot retain completion the runtime
reports a capture gap. Broader investigation/reconstruction objectives,
guild leadership and awakening provenance, monuments, the shared
Phase 3.16 founding handoff and smartphone history integration remain
unfinished. Keep the PR draft; main and managed-pack activation unchanged.

## Completion audit: authoritative milestones and cross-lane integration

This checkpoint connects guild succession to the existing committed organization
reconciliation, not initial appointment or player/native ownership changes.
A genuine change between distinct guild masters is archived with ordered guild,
outgoing and incoming identities only when both registrations are disclosed.
Concealed or absent registrations yield an anonymous leadership report.
The source identity is stable across replay. No guild membership, rank,
treasury or power is changed by history.

The player awakening observer requires 40 uninterrupted valid native
unawakened ticks followed by the native awakened state. Already-awakened
login, an interrupted/missing baseline and addon family assignment are
not awakening evidence. The witness is private; an actual successful
public license registration may publish an anonymous awakening milestone
citing it. This proves an observed transition, not that a player was the
first Hunter in the world or had never awakened before installation.
The observer may miss an awakening that occurs without its continuous
baseline. NPC founding/replacement provenance remains owned by Phase 3.16.

The regional era recognition now accepts actual observed functioning
guilds, successful Association staff assignments, active registered
instructors and funded auction settlements, in addition to the original
explicit founding event kinds. These are observations of operating
institutions, not claims about their original creation date. Each regional
observation has a stable once-per-kind source identity. Veteran recognition
requires verified legend and succession evidence plus recorded crisis
recovery or native monster resolution citing its exact public incident
root. No calendar forces a transition and no regional recognition awards
rank, power, infrastructure or resources. `/hunterhistory eras` displays
the independently recognized regional stages.

The existing Society News page now includes an Open archive action. The
dedicated client history screen retains its calling addon screen and
returns to it on close. The phone lane can reuse
HistoryArchiveNetwork.open(ServerPlayer); its own screen/network action
still needs integration after the phone candidate is available.

The shared founding bridge is prepared for the single Phase 3.16 owner
transaction. It requires a local server, healthy country state, absent
chronicle, uninitialized native age and empty native profile collection.
It prepares immutable-context history before the roster is created, using
the actual society seed for pre-world topic IDs and the country seed for
region identity. Phase 3.16 must call prepare with its already authorized
generation version, seed and era, then installPrepared inside its successful
pre-bootstrap transaction. Do not call from a generic missing-data/rejoin
path and do not consume the new-geography flag independently. The upstream
original founding option remains explicitly disabled; this bridge is
not proof of a playable First Awakening or other preset.

### Executed local verification

Seven Java 21 standalone regression programs were executed successfully
after the final regional milestone change: HistoryIntegrationSmoke,
RegionalEraSmoke, ChronicleBlockSmoke, ChronicleCapacitySmoke,
ChronicleMigrationSmoke, HistoryArchiveSmoke and StoryDefenseSmoke.
The 32,768-record fixture again retained 1,024 pending events and produced
5,166,097 encoded bytes. Exact tested blob hashes:
WorldChronicle.java b0888c68bfb9af19ea5478ae6ec5ed350bb78ba5,
AwakeningHistorySource.java f200d116ddaca6dd39fd33581cbec1ff94041c70,
GuildHistorySource.java e0028b18077ab60635de8759ada2432fb637399b,
HistoryIntegrationSmoke.java 106e8939b4d6042c50df68c64cb3afcd0948783d,
RegionalEraSmoke.java e61ad668cb61aa4211d1611380181e06cbae6613.
Existing codec, story and paging blobs are unchanged from their preceding
tested checkpoints. The smoke workflow includes both new programs.

### Closure ledger (not acceptance)

| Subphase | Source status | Remaining acceptance/dependency |
|---|---|---|
| 3.17.1 | Shared founding preparation and seed separation | Phase 3.16 original activation, actual preset/UI and native population checks |
| 3.17.2 | Deterministic contextual history and exact save | Native multi-generation retention and richer founding context |
| 3.17.3 | Native institutional observation and milestone rules | Actual native awakening/organization progression across all eras |
| 3.17.4 | Committed civic achievements and native succession observer | Native GameTests, NPC recognition and succession gameplay |
| 3.17.5 | Native competitions, diplomatic policy journal and relationship projections | Autonomous explicit guild rivalry/alliance/conflict producer integration |
| 3.17.6 | Private optional defense objective and causal stories | Live casualty attribution and broader context objectives |
| 3.17.7 | Public legacy and private player participation | Native progression/privacy and save/rejoin verification |
| 3.17.8 | Graphical archive, Society News link and native memorial reports | Rendered checks, physical monuments under Phase 4 property/placement ownership, Phase 7 phone link |
| 3.17.9 | Causal crisis/recovery and native observations | Actual reconstruction and enduring physical consequences via Phase 4 |
| 3.17.10 | Bounded detected monster crisis import | Live breach, response, recovery and absent-dependency tests |

No full addon build, exact-head hosted GameTest or rendered-client result
has been returned for the current candidate. No promotion is authorized
by standalone model success. Phase 3.16, Phase 4 and Phase 7 remain
unmerged development lanes, with overlapping source paths requiring a
reviewed combined integration. Do not activate original-world generation,
place monuments in player builds, or replace a published addon version to
make this draft appear complete. Keep the current verified pack pin and
follow RELEASING.md once the combined source passes all acceptance gates.

## Remaining independent Phase 3.17 work: guild politics and contextual objectives

### Autonomous guild relations (3.17.5)

NPC guild politics now consume committed native evidence: cross-guild successful
shared raids require both members' actual raid and win counters to increase;
funded NPC-to-NPC auction settlement supplies trade cooperation; verified
completed civic raid challenges with actual clears and two committed funded
regional offices competing for the same eligible recruit supply nonviolent
contest evidence. The adapter requires current native guild membership,
existing guild profiles/organizations and active NPC guild leadership; player
ownership and concealed individual competition/trade participants are excluded.
No participant name, recruit identity, private power or personal contract
amount is placed into a public guild signal.

Provisional balance: within a rolling 28 native-cycle window, at least three
distinct cooperation or contest cycles and a lead of at least two observations
can establish an alliance or rivalry. One aggregate signal of each type per
pair/cycle avoids amplification by repeated callbacks. Opposing evidence can
neutralize or reverse an existing relationship. All transitions cite retained
causal evidence and the previous decision. A deterministic pair identity uses
the region of the ordered first guild's home. The append-only chronology is
the durable owner; an incremental weak-key index rebuilds from the archive on
reload. There is no forced warfare, attack, diplomatic treaty or additional
economy. Existing national crossing and closure policy remains authoritative.

A currently lawful alliance has a concrete effect: the autonomous funded
regional-office recruitment path skips a candidate with an actual open funded
offer from an allied NPC guild. It chooses another eligible candidate using
its existing native contract and funding logic. Other guilds can still compete;
player contracts, emergency response, native combat, prices, payment and
settlement are not overridden. The News page displays recorded public guild
relations with the current operational eligibility; historical alliances that
are no longer lawful cannot affect recruitment. Four peer guilds per candidate
and eight guild pairs per shared activity are the initial bounded work limits.
These are first-pass balancing decisions, not a claim of comprehensive
international politics or measured long-run native simulation performance.

### Additional contextual story objectives (3.17.6)

In addition to the existing optional defense objective, there are three
distinct player-owned optional objectives:

- Reconnaissance: accept a recorded public incident episode and use Survey
  after observing a real living original native-tracked escapee within 32
  blocks and verified line of sight in the overworld. No client-supplied
  monster ID, projected body, unrelated entity or pre-acceptance completion.
- Recovery survey: accept a recorded incident and physically visit the loaded
  actual breach origin within 32 blocks after native clearance and recovery
  or resolution. Completion requires the exact archived public recovery event
  as a causal link. A visit is not a claim of reconstruction or repaired
  buildings.
- Investigation sponsorship: explicitly track an existing private case that
  the authenticated player is authorized to fund. Then use the existing
  Association Fund investigation action. The existing committed escrow funding
  callback binds the exact bounty to the objective; only native payment for
  actual investigator work completes it. A refund abandons tracking; the
  outcome/verdict is not the objective. No extra debit or reward is created.

Acceptance, evidence and completion are private causal records in the same
native history carrier. Each player/episode/type is separate and cannot be
completed twice; a private investigation context is scoped to that player.
The News page supplies field offers and a private contextual journal with
abandonment, even for an older recorded episode; the Association page supplies
case tracking. Native commands are `/hunterstory field accept|survey|abandon
<scout|recovery> <incident> <episode>`, `/hunterstory case accept|abandon
<case>`, `/hunterstory list` and `/hunterstory journal`. The original defense
commands remain compatible. Actual civilian rescue/physical repair objectives
require the corresponding native Phase 4 source evidence; a recovery survey
does not substitute for that integration.

### Executed evidence and remaining verification

All eight local Java 21 standalone regression programs passed after the
new causal recovery validation. LastTwoSmoke exercises distinct-cycle
cooperation, competition reversal, blocked diplomacy, replay, save/reload,
scouting eligibility boundary, private actor isolation, causal recovery
(including rejection before the public recovery evidence is archived),
exact investigation escrow identity, no duplicate completion, and no
private story rows in the public archive. The other seven regression programs
were rerun, including the 32,768-record/1,024-pending full-capacity fixture.
The exact local tested files match these committed Git blob identities:

- WorldChronicle.java: 6ff1484e80168f79659628b4a724a7c80f9a055d
- GuildPolitics.java: b287da2b1140a39700da54966a02dfb7dbdcd078
- StoryObjectives.java: 48a38af260db969cb5a08db824a9c1cc8816ca79
- LastTwoSmoke.java: 6a02082773f0ceff032583cf097b2039c92d5657

The independent workflow includes this smoke. A new native carrier fixture
checks guild decision and private story persistence through the real saved-data
carrier with supplied fixture inputs; it has been authored but not executed.
Actual guild trade/office/raid hooks, physical scouting and recovery,
Association payment callbacks, UI and optional dependency behavior require
native compilation and real Minecraft testing. No exact-head full addon CI
result has been returned and the local container cannot resolve github.com
to obtain a complete checkout/dependencies. Source-level independent
implementations of 3.17.5 and the expanded 3.17.6 are now present; this does
not close their native acceptance gates or the dependent 3.16, 4 and 7
integration gates. Do not merge or publish before combined verification.

## Hosted verification and focused rendered history gate (December 2, 2026)

The previous independent implementation checkpoint
`c4eacd7f790dbdc47ec3fe6e2ed43faf96001042` now has completed hosted
verification. The Actions checkout is PR merge commit
`59de925c1c209f8f83ab696e2e026e5c2f026205`. The GitHub compare endpoint
reports an ahead-by-one merge commit with **zero changed files** relative to
the checkpoint. The run logs confirm both exact commit identities.

| Verified run | Actual result |
|---|---|
| [History rules 46937793309](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46937793309) | All nine Java 21 smoke programs passed, including expanded capacity (32,768 archived and 1,024 pending, 5,166,097 encoded bytes), original chronology rules, guild politics and contextual objectives. |
| [Addon 46937792890](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46937792890) | Build succeeded; 351 Java unit tests, 442 full native required GameTests, 281 required GameTests with optional Hunter Society absent; zero skips in the packaging report. All city regression and rendered-client jobs passed. |
| [Compatibility 46937792704](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46937792704) | Boot/tick/save/shutdown and pack verification passed for the existing pinned distribution, not an installed Phase 3.17 release. |

The addon rendered-client log reports 2,462 checks and 309 screenshots.
Those captures cover the existing rendered client suite; the old suite
did not require a populated World History screen or actual scout
completion. The retained addon and test-results artifacts are bound to
the PR merge checkout. They are development artifacts only: the source
still carries the existing alpha.5 version and must not replace the
published alpha.5 bytes. No publication job ran.

### Focused verification candidate

The archive screen now exposes its read-only view and calling screen.
A Society reply addressed to that calling screen is delivered even while
the archive is open, avoiding a lost acknowledgement and stale/pending
News page after returning.

The disposable rendered-client plan now checks that an ordinary world
starts without history, runs the actual owner-only opt-in command, and
publishes eighteen explicitly labeled fixture reports through the civic
ledger. The fixture proves those reports were archived by the live
observer and that a private record does not enter the public count.
These are test-only publications, not eighteen simulated gameplay
victories. It reuses the existing actual native escaped-goblin fixture,
waits for the real public incident and eligible scout objective, and
runs the actual accepted reconnaissance and survey commands while the
loaded escapee is alive. The story record must survive the suite's
actual singleplayer world closure/reopen.

The rendered plan opens history through the actual Society News widget,
tests a populated first page, next page with frozen prefix, Hunter
filter, return to the acknowledged parent News page, and command-opened
archive after actual reconnect. The new independent verifier
`tools/verify_history_client.py` requires the four exact archive
framebuffer paths and their recorded SHA-256 values, spatial contrast,
page/filter/count metadata, same-source successful result, and native
scout/private-record/rejoin receipts. The existing general verifier and
all existing gameplay acceptance assertions remain intact.

These focused checks are **authored and wired into CI, not yet verified
on the new source head**. The previous green run is preserved as evidence
only for its identical source tree. Live guild alliance/recruitment
behavior, defense casualty attribution, recovery surveys, investigation
escrow completion and long-run retention still require targeted
acceptance. The upstream Phase 3.16, Phase 4 and Phase 7 branches remain
unmerged. No new release, merged main change, or Test Studio activation.
