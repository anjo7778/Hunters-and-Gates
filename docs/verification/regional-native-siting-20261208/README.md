# Regional native scene siting: preserved failures

These six runs reached actual dedicated CityWorld servers with the original
pinned runtime. All failed before the normal Food district was commissioned.
These records are failure evidence. They do not qualify freight loading,
vehicle delivery, receiving-employee handoff, settlement or cold reopening.

| Run | Exact execution source | Native result |
| --- | --- | --- |
| `regional-02` | `3890e6f7f6050767c4383b5b5fba4367d8ec1bee` | Eight unique district origins rejected by original physical preflight; 32 rejection entries included repeated pair variants |
| `regional-03` | `d39e8a49eea4a9d5265d1245f40e7f0d1acf7137` | Eight unique origins rejected after balanced pair traversal and metadata ranking; eight deduplicated rejection entries |
| `regional-04` | `ec54241f802ad9176b8985188749e217da23dc66` | Metadata selection rejected every receiving pair before any delivery-scene chunk was loaded; zero physical endpoint observations and zero district preflights |
| `regional-05` | `01dbad8a2703f3dfea8673b41056dafb1cc4aedc` | Parking-medoid query found nearer stores, but conservative fixed-rectangle allocation rejected metadata cases before any physical endpoint observation or district preflight |
| `regional-06` | `854adce44bc3e0972a466435549ed466aa014413` | Two-stage probing observed seven parking endpoints and four storefronts, but all tested receiving combinations exceeded 24 blocks; no full-district preflight or scene-budget rejection occurred |
| `regional-07` | `cf2b5357e1be9dfb4fdf5b03dd0d458024346433` | The next already accepted native city returned zero parking lots and four storefront lots within the original bounded queries; failed metadata selection before loading a physical scene |

All used seed 9 and retained the original 19-site Food layout, original
commissioning preflight, 24-block external walk limit, 144-chunk maximum and
64 physical parking observation maximum. No run cleared generated city blocks.
Runs 02 and 03 queried the native city nearest `(0, 0, 0)`, explicitly loaded
144 scene chunks and attempted 12 physical parking observations each. Run 04
queried the native city nearest `(4096, 0, 0)` and stopped at metadata selection
with zero explicit scene chunks. Run 05 used the same eastern city and also
stopped before an explicit scene load.
Run 06 used the same eastern city and explicitly loaded 45 initial probe
chunks; its read-only physical observation hook charged 48 distinct queried
chunks to the unchanged 144-chunk maximum. Queried chunks outside the initial
probe were not silently counted as loaded.
Run 07 kept the same eastern discovery anchor and selected rank 1 from the
accepted sites already cached by that original discovery. It stopped before
any delivery-scene chunk was explicitly loaded.

## Original physical observations from runs 02 and 03

Run 03's bounded 512-block metadata search returned four original
`ParkingLot` chunks: `(-37,48)`, `(-37,49)`, `(-36,49)` and `(-35,49)`.
They formed one connected coastal parking complex. The scene yielded 11
successful endpoint observations from 12 attempts and checked 56 eligible
ordered endpoint pairs. Existing native blocks rejected all eight distinct
full-district origins that reached the original physical preflight.

The complete normal footprint contains 8,486 columns. The best metadata-ranked
candidate intersected 5,846 columns classified as original roads, shops or
other non-nature lots, with 2,640 columns in `VanillaNatureLot`.
Metadata was used only to rank candidates. The actual original preflight then
rejected existing blocks, including the original streetlight area around
`(-558, 72, 754)`.

`siting-analysis.json` also compares ten hypothetical exits on the original
front/service lanes. Each keeps a 20-block horizontal external transfer and
the full 19-site layout. Changing the left exit from row 1 to rows 0 or 2 still
intersects 6,400 or 5,532 known non-nature columns. Northern and western
alternatives extend partly beyond the observed metadata and are marked
unknown there. Each sampled floor-at-Y71 placement also has a definite solid
block in the already observed part of the stopped native world. Those samples
are additional read-only diagnostics, not newly executed preflight results.
They do not establish that every possible alternative native neighborhood is
unusable or that selecting another lane exit could never help elsewhere.

## Navigation allocation finding

The original pedestrian adapters check a 40-block region around the current
body and eight blocks around the target. A body can remain up to 24 blocks
from its short-walk target, so a 64-block envelope covers every permitted
position at which that guard can run. The original district driver's internal
waypoints also need their surrounding search area.

For representative actually observed endpoints from run 03, the full
district and these search regions require 124 distinct chunks inside a
12-by-11 rectangle: X `-41..-30`, Z `44..54`. This fits within the fixed
144-chunk limit. Run 03 instead loaded X `-39..-28`, Z `44..55`,
leaving part of the western search envelope outside its declared scene. It
failed construction before movement, so this allocation issue did not cause
the recorded preflight rejection. The subsequent fixture correction allocates
the same 144 chunks around the required regions and checks the exact observed
endpoints again before commissioning.

The original Food builder creates its walking floors. It does not require a
new foundation down to natural ground or the seabed. No such requirement is
introduced by this analysis, and no foundation or demolition was performed.

## Eastern metadata selection in run 04

The original API selected native city center `(2656, 75, -576)`. It returned
seven parking lots and 16 storefront lots, and the planner made 89 additional
metadata queries within its unchanged 1,024-query maximum. This was not a
missing-city or missing-parking result. The selected cases list was empty;
no source-side rejection counts were retained by this version.

`metadata-analysis-regional-04.json` preserves an independent geometric audit
of those exact original lot coordinates. The old chunk-Manhattan last-mile
filter admitted zero pairs. As a conservative filter it is unsound: parking
lot `(161,-32)` and store `(163,-34)` have a horizontal lot-box lower bound of
22.63 blocks, despite their chunk-Manhattan distance of four. An original
storefront entrance can stand one block beyond its lot boundary. The
corrected prefilter uses that exact lower bound and retains the actual native
endpoint checks and measured three-dimensional 24-block limit.

This theoretical lot-box pair is not a qualified physical pair. Even allowing
all four hypothetical road sides, the unchanged declared service offsets
`7, 8, 4, 11` have a minimum horizontal distance of 26.25 blocks to that store's
expanded box. The retained 16 city-centered stores therefore do not establish
any feasible receiving pair for those service candidates. A conservative
whole-lot navigation envelope can also exceed the fixed 12-by-12 scene where
an actual doorway envelope might fit; that distinction cannot be resolved by
the old empty candidate list.

The fixture correction spends the same single 16-store original API query
around the deterministic medoid of the observed parking lots: chunk
`(163,-31)`, block anchor `(2616,75,-488)`. It adds no city search, lot result
budget, physical observation budget or scene chunks. The next native report
will retain bounded per-source distance, protected-footprint and scene-union
rejection counts. These changes improve candidate discovery and diagnosis;
no additional storefront has yet been observed by this audit.

## Parking-medoid selection in run 05

The same original eastern city returned seven parking lots and 16 stores in
87 additional metadata queries. Centering the store query on the original
parking medoid now found stores at `(163,-32)` and `(164,-32)`. This confirms
that query placement affected the retained candidates; it does not establish
that either store has a qualified doorway within 24 blocks of actual parking.

The 28 source-side observations contain only two original road-adjacent sides.
The east side at parking `(166,-31)` borders road `(167,-31)`. Its complete
normal footprint intersects 2,551 non-nature columns, including 1,191 house
columns. Of 96 candidate metadata pairs, 85 fail the lower-bound distance
filter and 11 fail fixed-scene allocation. The smallest retained rejected
rectangle is 14 by 11 chunks, bounds X 160..173 and Z -36..-26. The other native
road side, parking `(161,-32)` beside road `(161,-33)`, rejects 86 pairs by
distance and 10 by protected footprint intersection.

Run 05 therefore proves no feasible physical pair. Simply changing a rectangle
to a nonsquare union cannot qualify intermediate parking lots that lack an
original native road side. The next correction first charges an explicit
physical probe to the unchanged 144-chunk budget, measures actual endpoints,
and then freezes their full district/navigation union. Failed and unavailable
native chunk queries remain charged too. The original 40-block body search,
eight-block target search, 24-block external walk and full 19-site physical
preflight remain mandatory. No movement-stage loading or building clearing is
permitted. `metadata-analysis-regional-05.json` retains the exact counts and
this distinction between metadata diagnosis and physical qualification.

## Actual endpoints and doors in run 06

The two-stage fixture reached original physical observations. Eight parking
attempts yielded seven endpoint variants across two actual native lots. Four
storefronts passed the original observer. The append-only query ledger
recorded 26,436 synchronous chunk-query callbacks and 48 distinct chunk
coordinates, including the 45 explicitly loaded probe chunks. It did not
exhaust its budget or freeze a final movement scene.

All 24 directed pairs between the two parking lots were considered. Exactly
four pairs have an axis-aligned berth-distance lower bound of 130 or 131
blocks, which already exceeds the fixture's unchanged 128-block road bound.
The original report combines missing and out-of-range native paths in its
four road rejections; it does not retain each rejected path or native failure
reason. The remaining 20 pairs reached all four storefront-distance checks,
producing 80 last-mile rejections.

The nearest observed service point `(2587,75,-511)` is 27.037 blocks from the
actual entrance `(2614,76,-512)`. The other western service variants are
30.033, 31.032 and 34.029 blocks from that entrance. The three eastern service
variants are at least 34.029 blocks from their nearest observed entrance.
No measured case reached full-district preflight, protected-footprint rejection
or final scene-union allocation. The generic original failure string mentions
the 144-chunk scene budget, but its retained counters identify measured road
and last-mile geometry as the actual earlier rejection.

A read-only scan of the already stopped region examined every original door
cell in the two nearest storefront lots over the observer's exact Y75..82
range. Lot `(163,-32)` has two lower bamboo doors, both on the north/south
axis, at `(2614,76,-511)` and `(2617,76,-498)`. Neither direction from either
door comes within 24 blocks of any observed service point. Lot `(164,-32)`
has one lower bamboo door at `(2638,76,-506)` on the east/west axis; both
directions remain more than 34 blocks away. No closer west-facing doorway
was assumed or added. These saved-block observations diagnose geometry;
they are not new live admission receipts.

The saved native parking boundary at X2591 would be geometrically closer to
the western store, but it contains original grass and snow instead of admitted
parking pavement with clear headroom. Nearby X2589 and X2590 cells contain
original decorative-car blocks. No block was changed. The fixture sampled
the declared road-near offsets `7, 8, 4, 11`, so this result does not exhaust
all possible interior service points or every other accepted native city.

The original process stopped normally in 186.060 seconds and retained an
actual failed-stop receipt, 11 original owner-file hashes and two original
checkpoint copies. The read-only sampler recorded 187 observations, native
resident high-water memory of 1,770,292 KiB and minimum available system
memory of 2,960,936 KiB. It observed no nonzero native exit or signal. These
are observations in the launch PID namespace, not an inferred hard memory
limit; cgroup memory fields were unavailable. The original native heap stayed
at 4 GiB. The launch explicitly retained the preceding 512 MiB Gradle heap
cap instead of the repository's 2 GiB Gradle default.

`physical-analysis-regional-06.json` preserves the measured endpoint
arithmetic, road lower bounds, saved boundary blocks and resource summary.
`regional-06-saved-doors.json` retains the complete narrow door diagnostic.
The original launcher, sampler and artifact-init files are archived as launch
inputs; they are not alternate acceptance scripts.

## Next cached accepted city in run 07

The unchanged original discovery at `(4096,0,0)`, radius 4,096 and budget
120 seconds retained six accepted city centers inside that circle. The
fixture read 25 original cached cell verdicts using only `knownVerdictAt`;
it did not judge a new site or choose a new seed. Those 25 lookups consumed
the same 1,024-query counter used for subsequent additional lot observations.
All known, rejected and absent verdict results are retained in the original
report, including accepted sites outside the circle that were not candidates.

The deterministic distance/X/Z ordering selected zero-based rank 1,
`(4496,71,-2608)`. Rank 0 was the previously tested nearest city at
`(2656,75,-576)`. The selected site's single original parking query, with
radius 512 and at most 16 results, returned no `ParkingLot`. Its single
storefront query retained four chunks: `(274,-164)`, `(274,-163)`,
`(273,-164)` and `(273,-163)`. No fallback city received another lot query.

This is a missing-parking metadata result. It is not a rejection by physical
road observation, last-mile distance, the 144-chunk union, or the normal
Food preflight. The run made zero additional `lotAt` queries, zero physical
parking observations and zero explicit delivery-scene chunk loads. The
other five accepted centers remain metadata candidates only. Their presence
does not establish that any has a physically usable regional scene.

Both the original fresh report and actual stopped receipt say `failed`.
The launcher stopped normally in 163.762 seconds. The sampler retained 165
observations, native resident high-water memory of 2,054,100 KiB and minimum
available system memory of 2,189,292 KiB. It recorded no native nonzero exit
or signal, and its final visible Java process list was empty. The original
4 GiB native heap and explicitly declared 512 MiB Gradle cap remained
unchanged. The same PID-namespace and unavailable-cgroup measurement limits
apply as in run 06.

`metadata-analysis-regional-07.json` identifies the precise failure boundary,
the six accepted in-circle centers, query accounting and resource summary.
The complete original cached-verdict trace remains in `regional-07-report.json`.

## Retained original outputs

The six `*-report.json` files are byte-for-byte original native reports.
The compressed `*-source.json.gz` and `*-runtime.log.gz` files retain the exact
source/compiled/runtime input inventories and complete original command logs.
`summary.json` records the SHA-256 of their uncompressed original bytes.
`checksums.json` identifies every retained payload in this directory.

`regional-03-stopped.json`, `regional-04-stopped.json`,
`regional-05-stopped.json`, `regional-06-stopped.json` and
`regional-07-stopped.json` are actual native failed-stop receipts.
They bind their original reports, nine/seven/seven/11/seven
original owner files respectively,
and two original checkpoint copies each.
The infrastructure owner is explicitly absent because commissioning was never
reached. The native Food/Society checkpoint copies and all complete original
stopped worlds remain in their original run directories shown in `summary.json`.

Run 02 has no stopped receipt: its original writer incorrectly required
the infrastructure owner that had not yet been created. The log preserves that
secondary reporting failure. No receipt is reconstructed or invented for it.
`original-region-digests.json` contains independent post-stop diagnostic
hashes for region bytes inspected in the geometry analysis; those hashes do
not substitute for the missing native receipt.

Runs 06 and 07 additionally retain their exact original launch manifests and
compressed one-second memory observations. Each source manifest identifies 3,048 original
source inputs. Every archived compressed payload was checked against its
uncompressed original bytes, and the run 06 and 07 owner/checkpoint/level hashes were
checked against the stopped original world before archival.

All six Gradle tasks printed `BUILD SUCCESSFUL` after the server stopped.
Their native reports explicitly say `failed`. A successful launcher exit is
not a native acceptance result.
