# City terminal recovery and indoor directions

Development increment based on `af5534bf96bd89c2461829de194758cd72cfb610`.
This record does not accept the complete city overhaul.

## Player behavior

The existing terminal used to disable every service and Refresh button while
waiting for a reply. The server silently discarded requests after counter access
was lost, and its existing rate/replay guard can also discard a request. Either
case could leave the menu permanently displaying `Updating services...`.

The registered server handler now returns a matching, bounded, generic response
when a request passes the original rate/replay guard but loses physical access.
It returns no facility details, actions or account balance and never calls the
service or payment owner on that path. The wire schema and original rate/replay
rules are unchanged.

The client accepts only the exact outstanding request for its current facility.
After twelve real seconds without a reply, Refresh becomes available. The
previous action is never resent automatically: a timeout cannot establish
whether a purchase completed. Other actions remain disabled until an explicit
read receives a new authoritative snapshot. Old, duplicate, mismatched and late
replies cannot unlock an uncertain transaction. This is a client UI wait only;
world clocks, native travel, payments and acceptance-test budgets are unchanged.

Indoor directions now use the same physical access policy as the terminal.
An original south-facing hospital counter is roughly forty blocks from its
outdoor terminal. The old outdoor-only 24-block navigation check rejected that
otherwise admitted counter. Navigation still uses the existing road graph,
closures and route owner and never moves the player or loads destination chunks.

## Verification scope

Local checks executed with this increment:

- Full repository Python discovery: **1,054 passed**.
- Independent Java 21/JUnit subset: **31 passed**, comprising seven new terminal
  request-lifecycle cases and the 24 existing city directory/state cases.
- Source review caught and corrected the new hospital fixture's entrance
  alignment before publication; its saved road spans remain orthogonal.

The independent Java run uses the actual production/test sources, JUnit Platform
1.11.4/Jupiter 5.11.4 and Gson 2.10.1 declared by the build. It is not a full
Minecraft compile or native runtime pass. The isolated local Gradle 9.2.1
distribution matched the repository's checksum, but project configuration could
not resolve the pinned NeoForge ModDev plugin through this environment. No pin,
repository or network control was changed to bypass that failure.

New native component cases require exact-source execution:

- `terminalAccessLossRepliesWithoutSettlementAndReturningRefreshCannotReplayPurchase`:
  the actual registered handler decision path, original reply codec, denied
  stock/wallet mutation, explicit return/read, real four-item purchase, duplicate
  denial and missing-construction rejection.
- `indoorHospitalDirectionsUseTheSamePhysicalAccessAndRetainRoadAuthority`:
  original indoor counter geometry, canonical access, directions, missing-counter
  denial and unchanged road-closure authority, without moving the player or
  loading route chunks.

These component tests explicitly position disposable players and establish
bounded fixture facilities. They do not certify natural generation, walked
arrival or a complete connected city. The added rendered supermarket sequence
uses the real terminal widgets and packet path for loss of access, return and
read-only refresh; it retains the original paid purchase afterward. Its actual
source-specific rendered result is recorded below. The dropped-reply timeout is covered by the
deterministic lifecycle tests, not an invented native packet-loss receipt.

Run the unchanged pinned provider-present/absent native profiles, rendered
modern-client tests and complete city acceptance. Preserve original failures,
source identities and all normal bounds. A successful Gradle exit alone is not
native acceptance.

The existing dedicated city workflow also runs for code/tool/test PRs targeting
`feature/modern-city-overhaul`. Its previous push-only trigger omitted isolated
review branches and their optional `cityProviderTest` source set. The added PR
trigger runs the same jobs, profiles, readers and bounds with its own PR
concurrency group; the city branch's active run is preserved. Documentation-only
PRs do not trigger these expensive native jobs.

## Source-specific rendered result and pending fixture recovery

PR237 artifact `16000452012`, retained locally as
`ci-review/pr237-modern-journeys-e5bcbdf`, records runtime source
`03a11a27390e1a080ed275a53c6b1368ad7231ec`. Its actual supermarket widgets and
registered packet handlers completed access-loss rejection, return and explicit
read-only recovery. The rejected page had zero rows; the restored page had five.
The customer's balance stayed at 930,000 gold and bread count stayed at zero
through that recovery. The original subsequent purchase delivered one bread
for four gold. Hospital treatment and the training sequence also completed.
These are source-specific completed components, not a passing whole journey.

The same original result remains FAILED at `start native road directions to the
selected bus destination`: its 240-second step watchdog expired. The final
snapshot still showed the prior bus-filter page at offset zero. The fixture's
action search waited only for snapshot replacement, while the new production
timeout deliberately retains the prior snapshot and enables Refresh. The log
also records a 53.7-second server delay in that window. The old artifact does not
identify the pending packet or prove a navigation-access denial; no lost-packet
or completed-navigation claim is inferred from it.

The next fixture candidate distinguishes pending previous/next-page reads,
explicit refresh reads and the wanted action. When the actual Refresh widget
becomes enabled while its pending snapshot is unchanged, it may click that
widget at most twice per action search for a read-only request. It requires a
new authoritative snapshot before continuing through the same original widgets.
An ambiguous wanted-action reply fails explicitly and is never resent. Bounded
logs record the pending click kind, verb, target, prior offset, enabled Refresh
state, elapsed wait and recovery count. No production timeout, late-reply rule,
access check or transaction owner changes. The original 240-second step limit,
75-minute whole-fixture limit, page budget, UI click interval and all native
route/payment/reopen assertions remain. New source-specific native execution is
required to establish whether this bounded read recovery succeeds.

The successor `e0f7037e4fbddfe017b6ebfa13955d162b8c60c3`, tested as merge
`47b65d51f748bcd48a71d4f6f6648326854b5b7e`, passed all 1,013 unit tests and
1,022 native System cases in the original XML, including both new regressions.
Its separate God/NPC receipt gates still failed. Its actual rendered artifact
`16001473431` again passed the focused counter recovery and subsequent paid
purchase, but the whole journey failed earlier: `bus departure requested section
ready` exhausted the unchanged 240-second step while retaining Overview. The
original log records a 102.2-second server delay; packet IDs and exact reply
arrival are not retained, so a particular dropped/late packet is not established.
The pagination helper was never reached in this execution. Both original
failures remain failed and their complete readers reject them.

The next fixture follow-up shares pending-request observation across tab,
previous/next-page and Refresh reads. It retains the original action and wait
step names, including Directory and the return to Travel after directions. After an expired
tab read, it must receive a new acknowledged snapshot of the old section before
clicking the desired real tab again; Refresh alone does not select that tab.
Wanted actions still fail on ambiguous acknowledgement without resending.

Before each of at most two recovery Refresh clicks, the fixture queues one
read-only integrated-server task to observe its existing tick count. This is
polled without blocking inside the same original wait step and consumes that
step's remaining deadline. It avoids spending both read recoveries while the
observed server cannot process tasks. It does not prove continuous server
responsiveness, acknowledge any packet, cancel requests, change time or world
state, or confer access. The captured screen/server/facility must remain the
same, exceptional task completion propagates, the real Refresh widget must be
active, and a subsequent accepted snapshot is still required. No additional
step, deadline reset, fixed sleep or added time budget is introduced. This
follow-up needs its own native compilation and complete journey execution.

## Narrow rendered travel-filter recovery

PR239 head `0cdd4679e773895650ffe4ef2341d0f18dada383`, tested as merge
`c009bde19cc2ac0b55c94fc89963a3478f15cd60`, has a separate original journey
failure. Artifact `16006570475` contains 185 completed checks and 15 native
captures. The initial Travel tab received an accepted reply after 398 ms. The
next actual Bus filter click entered pending, then expired after 12,013 ms with
the previous All services snapshot still displayed. The fixture classified
`travel_mode` as a wanted action and failed without resending it. The original
complete reader rejects this run; no paid passenger journey or reopen is
qualified by it. The receipt does not identify why its response was not accepted.

The prepared fixture change distinguishes only a bound `travel_mode` action in
the real Travel section. It preserves the original first widget click. An
expired selection may use the existing nonblocking server-tick observation and
at most two actual Refresh clicks, sharing the same recovery counter with all
pagination reads in that action search. An accepted Refresh is required before
any selection retry; the production screen's `refreshRequired` state is never
bypassed. Every purchase, booking, navigation and other unreviewed action keeps
the existing explicit ambiguity failure and is not resent.

Completion requires a new accepted snapshot from the same screen and facility,
still in Travel, with a visible active native widget whose exact verb, target
and value match the originally requested filter and whose native label marks
it `Selected`. A generic fresh response or an All services page cannot confirm
Bus. If the requested selector is outside the current page, the fixture uses
the real Previous/Next widgets to find it; absence from a page proves neither
selection nor a different choice. Only an accepted recovery read, followed by
visible proof that the exact requested selector is unselected, permits another
real click on that same selector. Each such click requires a new accepted
selection proof. Page and recovery counters are never reset by confirmation or
retries. Diagnostic records include the requested value and distinguish filter
confirmation from a repeated selection click.

This exception is based on the actual server dispatch. `travel_mode` overwrites
the player's in-memory filter choice; it does not charge, book, board or cancel
a trip. Its complete rendering path is not wholly side-effect-free: ordinary
Travel reads also register missing facility state, mark service data dirty, and
provision or refresh bounded deterministic road-service records and quotation
caches. The selection uses those same owners and does not construct blocks or
change native time. No production request, transaction or network-budget rule
changes here.

The original 300 ms UI interval, cumulative 256-next-page limit, 240-second step
deadline, 75-minute whole-fixture deadline, step names and all native
route/payment/reopen assertions remain. This prepared source needs independent
review, client-test compilation and its own original complete native journey;
the earlier failed receipt remains unchanged.

## Bounded filter observations retained with the result

Executed head `195ba56b087acba56025dc1e171a0b88df1b4315` logs filter
confirmation, reselection and accepted pending replies, but retains no structured
per-filter receipt. Its `checks` list holds completed step names, and
`terminal_snapshot` holds only the current page. The unchanged diagnostic
collector keeps the last 256 KiB of the client log. A completed step can establish
that its exact-selected guard returned true; it cannot establish that recovery
was exercised, and an absent log-tail event cannot establish that it was not.

The prepared observation-only follow-up uses the existing replaceable
`native_journey_observations.terminal_filter_observations` receipt. It retains up
to 16 actual bound filter selectors, each with its first 32 events, the latest
event for each fixed event/pending-kind pair, and event counts. Omitted filters
and omitted prefix events have explicit counts and truncation flags. Latest
events supplement the ordered prefix; they are not represented as a complete
history. The existing complete fixture binds seven filters, and the isolated
ferry binds two. This aggregate occupies one existing diagnostic-map key; it
does not change that map's 32-key limit.

Each filter identifies its logical step, exact bound verb/target/value and
facility. Observation begins when that real `travel_mode` widget is bound;
already-consumed page and recovery counts are recorded separately. Subsequent
events distinguish an actual widget click, a newly accepted same-screen/facility
snapshot, a queued server-progress task, its observed tick, visible exact
selection confirmation, and an actual same-value reselection click. In
particular, a progress observation before Refresh is not labelled a click or
acknowledgement. A recovery click and its accepted response carry the same
fixture-local click index and `READ_REFRESH` kind. The stored snapshot revision
is the native snapshot's revision, not a network request ID; the held snapshot
does not expose that ID. No packet ID, arrival time or server state is invented.

The receipt copies only already-held values into immutable snapshots. It adds
no UI/server reads, input, retries, new report cadence, deadline resets or success
conditions. All original logs, first clicks, acknowledgement checks, original
300 ms UI interval, cumulative 256-next-page limit, two recovery Refresh clicks,
240-second step limit and 75-minute total limit remain. Paid and unreviewed
actions retain their existing ambiguity failure. Ordinary report writes retain
the aggregate across later steps and failures; abrupt process death before the
next existing report write can still omit the newest observations.

This change is based on separately published admission correction
`6b96c47dd0ef35f5136a7851700cdc97c895aa61`. It does not modify or replay the
executing `195ba56` run or reinterpret its original evidence. The new receipt
format still needs exact-source client compilation and native execution. Its
presence, a completed filter, or a successful later journey is not itself a
claim that an expired-read recovery or reselection occurred; those claims require
the corresponding actual retained events and accepted-response sequence.

## Boundaries and remaining city failures

PR218 integration, PR234 shopping arrival, the food/Credits lane, other power
families, Dev006, existing player saves and active pack pins remain separately
owned. This increment does not commission schematic rooms or supply missing
city construction, goods, transport or population authority.

The current baseline's market preview repeats the same 120 rejected street
camera candidates as `397b8b4`. Its original footage does not locate each first
obstruction; bounded failure-only geometry diagnostics preserve all original
selection and acceptance rules. The earlier construction preview had all 385
required chunks loaded but never satisfied its native render-completion gate
before the original deadline. Neither failure is accepted or hidden by these
service-menu fixes.

No main merge, production publication or managed activation is authorized by
this increment. Final source/dependency reconciliation and combined acceptance
remain required.
