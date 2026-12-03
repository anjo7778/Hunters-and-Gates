# Phase 4.3 native street and highway audit

This records the exact native contracts used by the road-graph implementation.
It separates a saved route plan and raw native street candidates from generated
road surfaces. Phase 4.4 owns physical connections, bridges, tunnels and border
crossings; Phase 4.5 owns representative vehicle trials. No entry in this audit
certifies that a proposed corridor is driveable.

## Reviewed runtime

| Property | Exact value |
| --- | --- |
| Minecraft / loader | 1.21.1 / NeoForge 21.1.259 |
| Lost Cities | `1.21-8.4.8` |
| Filename | `lostcities-1.21-8.4.8.jar` |
| SHA-256 | `b7de5c873f1b78612c862a711a3ce19c44d057bf9da4b81b5506c84fbe627b5b` |
| Published size | 1,433,676 bytes |
| Reviewed upstream revision | `f51134688e33157c59ac5e8bf534c85c73ffb80d` |
| Adapter profile | `huntersgates_modern_v1` |
| Road hint policy | `lostcities_1_21_8_4_8_anchor_hints_v1` |

The implementation was checked against the local published JAR's classes and
decompiled bytecode. Distribution and source references are in
[the existing adapter audit](LOST_CITIES_ADAPTER.md). The version-checked common
facade remains responsible for loading optional native classes.

## Existing city behavior remains authoritative

The private profile selects `HIERARCHICAL_GRID_V1` streets and explicitly uses
`LEGACY` highways with distance mask `0`. Bridges, underground corridors,
railways and scattered structures remain disabled. The native legacy highway
branch returns no occupancy when the mask is zero.

Road planning does not change that profile, city factor, city admission,
structure avoidance, terrain correction or existing generation domains. It
does not modify schema 1, 2 or 3 of the physical-city checkpoint. The accepted
`canonical_native_city_v1` behavior remains frozen for existing worlds.

## Pure native street hints

The actual `DefaultDimensionInfo` constructor creates its street planner from:

```java
new HierarchicalStreetPlanner(
    world.getSeed(),
    world.getLevel().dimension().location().toString(),
    StreetPlannerSettings.fromProfile(profile));
```

`HierarchicalStreetPlanner.getStreetInfo(chunkX, chunkZ)` uses seed, dimension,
settings and integer coordinates. Its result includes the raw road class,
north/south/east/west continuation flags, primary block bounds, secondary road
positions and optional tertiary segment. It does not access chunks, native
dimension information, building caches, mutable country records or SavedData.

`LostCitiesRoadCandidates` uses the same constructor with the actual registered
owned profile. The caller supplies the already verified selected profile name.
The helper rejects another profile, another dimension, another street mode,
invalid native settings and disagreement between the saved geometry and survey.

For each admitted site it selects five geometry hints:

- A junction: the nearest raw native street among the city center's chunk row
  and column. If neither line contains a connected raw street, reserve the
  center chunk's center with `nativeStreetCandidate=false`.
- North, east, south and west entrances: inspect the corresponding boundary's
  complete city chunks. Prefer a raw road with continuation both inward and
  outward along that boundary's axis. Choose the candidate nearest the city
  center; distance ties prefer the stronger native road class, then Z/X order.
  If none qualifies, reserve a center-aligned boundary point with a false flag.

Entrances lie on the outer block boundary of the corresponding full-chunk
footprint. The transverse coordinate is the selected chunk's center. Junctions
also use chunk centers. Every point stays inside the approved complete-chunk
rectangle; no hint expands the city's generation footprint.

Rejected survey sites receive no native hints. The logical graph can still
represent those country records with reserved points. A null survey represents
the historical all-site city admission policy and is not evidence that terrain
has been inspected.

### Identity and bounds

The saved hint fingerprint hashes the helper policy, exact Lost Cities version,
profile name, Overworld dimension, hierarchical street mode and all 13 actual
`StreetPlannerSettings` fields. Floating settings use their exact Java float
bits. Restoring the fingerprint reads settings only; it does not sample or
reroll anchors.

At most 288 sites are accepted. Both footprint sides must be at most 256 chunks.
The two center lines and four boundary lines require at most 1,536 distinct
coordinate queries per site, with duplicates cached locally. The global bound
is 442,368 native planner queries. Native settings retain the reviewed public
profile limits, including primary spacing at most 128, force interval at most
16 and road-count limits at most 128. The helper does not retain any native
planner or mutable cache after returning its immutable results.

## Why a native candidate is not a completed street

`BuildingInfo.computeChunkCharacteristics` first determines actual city
occupancy, multibuilding placement and structure avoidance. Its effective street
resolver can remove the raw street for a non-city chunk, an absent connected
city neighbor, a predefined building/street override or a multibuilding. The
default `OVERRIDE_MINOR` multibuilding policy protects primary roads while
allowing some minor-road overrides.

In hierarchical mode, `BuildingInfo.doesRoadExtendTo()` requires an actual city
chunk, no building, and either an effective planned road or a predefined street.
`isStreetOrParkSection()` is broader and also includes parks/open lots; it must
not be used as proof of a road.

For cardinal neighbors, `BuildingInfo.hasRoadConnection(first, second)` requires
both road predicates and either the same city level or an actual selected native
slope joining them. Slope selection requires compatible approach/departure and
road classes and rejects conflicting side junctions. Adjacent raw candidates
can therefore have no effective road connection.

Native street rendering selects isolated, end, bend, straight, T and four-way
parts from these effective connections. A city-edge street generally receives
an end part when the adjacent outside chunk is not a street. An external graph
edge does not itself open that endpoint. Physical construction must later join
the actual selected native surface and preserve its foundations and clearance.

Relevant native classes are
[`BuildingInfo`](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/worldgen/lost/BuildingInfo.java)
and
[`LostCityTerrainFeature`](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/worldgen/LostCityTerrainFeature.java).

## Native intercity mode does not establish our network

`Highway.computeHighwayInfo` dispatches `INTERCITY_NETWORK_V1` through a different
path from the legacy distance-mask branch. Its native hub source is
`ApproximateCityPotential`, constructed from the native profile; it does not
consume the authoritative country `City.getCityFactor` hook. Our private
profile deliberately has `CITY_CHANCE=0`.

`IntercityHighwayPlanner` also admits an edge only when each hub selects the
other within a limited neighborhood and connection budget. That does not
guarantee connectivity across all country cities. Native route geometry is a
straight line or one of two L-shaped alternatives, selected with city penalties
and railway avoidance. It does not establish terrain clearance, safe gradients,
bridge approaches or vehicle handling.

The road graph therefore owns country/city topology. Reusing native highway
parts during physical construction remains possible, with separate acceptance.
Simply enabling the native highway switch would not satisfy this roadmap.
See the exact
[`Highway`](https://github.com/McJtyMods/LostCities/blob/f51134688e33157c59ac5e8bf534c85c73ffb80d/src/main/java/mcjty/lostcities/worldgen/lost/Highway.java)
dispatch implementation.

## Physical observation and validation boundaries

`PostGenCityChunkEvent` occurs before street decorations/highways and before
`ChunkDriver.actuallyGenerate`. It cannot certify a completed physical surface.
The successful return of the existing wrapped
`LostCityTerrainFeature.generate(WorldGenRegion, ChunkAccess)` commits native
driver writes; the adapter then completes foundations. Any later physical road
audit must respect complete FEATURES publication and existing write-protection
and dependency budgets, or inspect already loaded chunks without requesting
new ones.

The native hint cases verify exact-JAR road/direction matches, full-footprint
boundary placement, deterministic ordering, maximum site/edge budgets,
explicit empty-road fallbacks, rejected-site omission and settings binding.
They also inspect the actual server's tickets, visible chunk holders, native
profile state and cache revision to verify that hint construction does not
generate or alter the world. Actual run results belong in the phase verification
record; the presence of these tests is not itself a passing result.

Mainland/island classification is also outside these hints. The city terrain
survey's nine points describe local suitability and do not establish the land
or water along a proposed intercity route. Proposed corridors must remain
unverified until physical routing and construction provide that evidence.
