# Phase 4.3 — persistent city and country road plan

The road planner automatically connects the saved city sites into one planning
graph when physical city generation is active. It includes city junctions and
entrances, regional and national corridors, shared national borders and
explicit intersections. The same graph is retained after saving and reopening.

**This phase implements topology and persistence. Every corridor is currently
unsurveyed.** Existing local Lost Cities streets still generate normally;
intercity pavement, opened city entrances, bridges, tunnels and driveable
crossings require Phase 4.4 construction and subsequent vehicle acceptance.
The planner does not load chunks, place blocks, move travelers or charge money.

## Player commands

All commands are read-only and available without operator permission. They
inspect the Overworld's existing plan; running a command does not create one.

| Command | Result |
| --- | --- |
| `/hunterroads` or `/hunterroads status` | Current plan identity, city-site admission and planned border-crossing count |
| `/hunterroads cities <country>` | The country's city names, numeric IDs and building-site status |
| `/hunterroads route <fromCountry> <fromCity> <toCountry> <toCity>` | A shortest planned connection and its unsurveyed corridor length |
| `/hunterroads help` | Command reference and current construction status |

Country and city IDs start at zero. City `0` is its country's capital. For a
world with at least two cities in country zero:

```text
/hunterroads cities 0
/hunterroads route 0 0 0 1
```

For a world with multiple countries, `/hunterroads route 0 0 1 0` queries the
planned capital-to-capital connection. The displayed distance follows compact
orthogonal corridors in blocks. It is not a measured journey time or a route
that a vehicle can currently follow.

Physical city generation must already be active through the existing creation
flow. Missing optional Lost Cities, disabled city generation, unreadable road
metadata or a binding mismatch leaves the road subsystem inactive with an
explanation. There is no command to rewrite an existing world's plan.

## Planning contract

`RoadNetworkPlan` consumes the saved country geometry, immutable
`CitySitePlan`, frozen city-terrain decisions and a bounded set of raw native
street hints. World seed and stable country/city IDs determine identity. Country
names, city names, public laws and diplomatic edits do not reroll it.

Each city has a planned junction and north/east/south/west entrances. Entrances
stay on that city's complete-chunk boundary. The optional adapter selects
nearby candidates from the pinned native hierarchical street planner; it
records a separate candidate flag for every anchor. When no suitable raw street
exists, the point is an explicit reserved connection. A raw native candidate
can still be removed by building or structure decisions during generation.

The planner connects each country's cities with a deterministic minimum
spanning backbone, with national edges touching the capital and regional edges
between other cities. Eligible countries receive one bounded additional
corridor when it contributes a geometrically distinct section to the existing
plan. Genuine adjacent countries have paired border anchors, one block
on each side of their shared boundary. Corner-only contact and gaps are not
treated as a crossing. Every current generated country layout has a connected
shared-boundary graph.

Country-internal corridors remain inside the owning country's half-open bounds
and avoid unrelated city footprints. They use compact axis-aligned waypoints;
no per-block or per-chunk route list is allocated. Crossings and overlapping
corridors become explicit shared planned junctions. Coincident anchor aliases
remain connected without inventing a travel distance.

The graph preserves every logical city, including sites rejected by the city
terrain survey. Their admission remains `UNSUITABLE` or `UNSUPPORTED`; legacy
worlds without a survey retain `LEGACY_UNVERIFIED`. A logical path through such
a site does not imply that the city exists physically or that travelers can
use it. `operationalRoute` remains unavailable for every pair in this schema.

City admission samples do not determine mainland or island membership. Every
edge remains `UNSURVEYED`; the graph makes no dry-land, bridge, tunnel or ferry
claim. Border policy affects future travel permission independently of the
physical topology and does not remove roads from the saved plan.

## Startup and persistence

`RoadNetworkServer` runs on the owning server thread at `LevelEvent.Load`
priority `LOW`, after the existing city publication at `NORMAL` and before
spawn preparation. It publishes an immutable graph for queries. There is no
tick scan, lazy creation from a command, or chunk callback that consults mutable
country state.

The separate `huntersgates_road_network` SavedData checkpoint records:

- Schema and planning policy, seed and Overworld dimension.
- Exact city geometry, frozen terrain and native street-settings fingerprints.
- The original junction and entrance decisions, including each candidate flag.
- All canonical nodes, edges, compact waypoints, admission and unsurveyed state.
- The canonical SHA-256 graph fingerprint and creation provenance.

Fresh city worlds receive `NEW_CITY_WORLD` provenance only when the genuine
uninitialized creation session also has the one-shot city survey diagnostics.
Existing city worlds with no road checkpoint receive
`EXISTING_WORLD_PLAN_ONLY`. Neither value authorizes physical construction in
this schema; the latter explicitly prevents treating missing legacy data as
permission to retrofit player-built chunks.

Restoration checks the current native settings, then validates the pinned graph
policy using the saved anchors. It does not rerun native hint discovery or
resample terrain. Canonical graph reconstruction is a validation step: altered
topology is rejected even when its digest has been recomputed. A valid reload
does not mark the checkpoint dirty.

Exact fields and NBT types are required. Unknown schemas, unknown states,
invalid flags, oversized collections, wrong identities, duplicate IDs,
missing endpoints and inconsistent geometry are refused. Malformed loaded
tags are preserved by value; an unreadable compressed file is not replaced by
a default. A refusal pauses road planning while leaving the city subsystem
and original road data intact. The immutable schema returns its original saved
tag after loading, including after a later binding failure.

The physical-city schemas, profile, generation domains, structure decisions,
terrain foundations and shutdown protocol are unchanged.

## Bounds

| Resource | Limit |
| --- | --- |
| Countries / cities per country | 32 / 9 |
| Logical city sites | 288 |
| Graph nodes / edges | 8,192 / 16,384 |
| Waypoints per edge | 64 |
| Identifier length | 96 characters |
| Native hint footprint side | 256 chunks |
| Distinct native hint queries per site / total | 1,536 / 442,368 |

The native helper samples the center row/column and four boundaries only. Its
query count describes pure native planner coordinates, not generated chunks or
terrain samples. The retained seed-9 fixture uses 90 such queries at creation
and zero on reopening. Queries against the published graph request no chunks.

## Verification contracts

Pure tests use independent graph reachability and geometric intersection
checks. They cover supported size extremes, negative coordinates, input-order
independence, renamed countries and changed laws, unavailable terrain,
coincident anchors, preserved bounds, obstacle avoidance and forged snapshots.

Native GameTests exercise real compressed NBT round trips, both provenance
values, malformed and future data, settings/world mismatches, the largest
supported graph and public command availability. Optional-only tests compare
the candidate hints with the actual pinned native planner and verify unchanged
native tickets, holders, profile and building-cache state.

The existing rendered seed-9 city fixture additionally observes publication
before spawn, queries the production commands as the actual connected player
at permission zero, captures received feedback and a `roads_status` screenshot,
then closes and reopens the world. It requires new runtime objects with exactly
the same checkpoint, graph, route and geometry, with no new
anchor queries. Existing city terrain, block-hash, profile, request-budget and
normal-shutdown checks remain mandatory.

The Python evidence validator independently hashes the complete canonical
graph, validates city/terrain binding, verifies the shortest route and exact
reopen equality, and rejects missing command feedback, screenshots or invented
physical/vehicle acceptance. Actual tested source, counts and workflow links
are recorded in the change's pull request.

## Following construction work

Phase 4.4 must survey corridors, select safe alignments, join actual effective
city streets, construct surfaces and handle bridges, tunnels, intersections and
border approaches. It must protect existing player builds and retain explicit
incomplete/closed states. Native street candidates do not establish that work.
Vehicle dimensions and handling require the exact-version engine evaluation
and representative driving tests in the later vehicle/transport gates.

Road access to gates and future physical Association offices, hospitals, guild
facilities and other services must attach through their actual reserved
entrances when those sites are available. The city graph does not fabricate
facility locations, staffing, building interiors, transport services or
operational access rights.

See [the exact native street/highway audit](PHASE4_ROAD_NATIVE_AUDIT.md),
[the accepted city-generation record](PHASE4_CITY_ACCEPTANCE.md) and
[the transportation roadmap](ROADMAP.md).
