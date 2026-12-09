# Regional native scene siting: preserved failures

These four runs reached actual dedicated CityWorld servers with the original
pinned runtime. All failed before the normal Food district was commissioned.
These records are failure evidence. They do not qualify freight loading,
vehicle delivery, receiving-employee handoff, settlement or cold reopening.

| Run | Exact execution source | Native result |
| --- | --- | --- |
| `regional-02` | `3890e6f7f6050767c4383b5b5fba4367d8ec1bee` | Eight unique district origins rejected by original physical preflight; 32 rejection entries included repeated pair variants |
| `regional-03` | `d39e8a49eea4a9d5265d1245f40e7f0d1acf7137` | Eight unique origins rejected after balanced pair traversal and metadata ranking; eight deduplicated rejection entries |
| `regional-04` | `ec54241f802ad9176b8985188749e217da23dc66` | Metadata selection rejected every receiving pair before any delivery-scene chunk was loaded; zero physical endpoint observations and zero district preflights |
| `regional-05` | `01dbad8a2703f3dfea8673b41056dafb1cc4aedc` | Parking-medoid query found nearer stores, but conservative fixed-rectangle allocation rejected metadata cases before any physical endpoint observation or district preflight |

All used seed 9 and retained the original 19-site Food layout, original
commissioning preflight, 24-block external walk limit, 144-chunk maximum and
64 physical parking observation maximum. No run cleared generated city blocks.
Runs 02 and 03 queried the native city nearest `(0, 0, 0)`, explicitly loaded
144 scene chunks and attempted 12 physical parking observations each. Run 04
queried the native city nearest `(4096, 0, 0)` and stopped at metadata selection
with zero explicit scene chunks. Run 05 used the same eastern city and also
stopped before an explicit scene load.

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

## Retained original outputs

The four `*-report.json` files are byte-for-byte original native reports.
The compressed `*-source.json.gz` and `*-runtime.log.gz` files retain the exact
source/compiled/runtime input inventories and complete original command logs.
`summary.json` records the SHA-256 of their uncompressed original bytes.
`checksums.json` identifies every retained payload in this directory.

`regional-03-stopped.json`, `regional-04-stopped.json` and
`regional-05-stopped.json` are actual native failed-stop receipts. They bind
their original reports, nine/seven/seven original owner files respectively,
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

All four Gradle tasks printed `BUILD SUCCESSFUL` after the server stopped.
Their native reports explicitly say `failed`. A successful launcher exit is
not a native acceptance result.
