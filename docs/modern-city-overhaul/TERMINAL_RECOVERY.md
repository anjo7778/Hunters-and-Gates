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
rendered result remains required. The dropped-reply timeout is covered by the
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
