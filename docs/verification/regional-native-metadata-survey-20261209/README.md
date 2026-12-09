# Bounded actual metadata survey for regional scene selection

This directory retains the original CityWorld sources used to replace a
fixed cached-city rank with an actual lot survey. It is source and design
evidence, not a native commissioning, movement, delivery or restart pass.
The ordinary generated world still has to satisfy every original physical
qualification after this observer chooses a city.

## Why the fixed context rank was insufficient

The retained `regional-07` native report selected cached distance rank 1
and returned zero parking lots. The later rank-3 run also reported zero
parking lots, but its raw scratch evidence was lost during a workspace
reset before publication; that later result is not supplied as a retained
artifact here. A generic highrise, midrise or lowrise context is insufficient
to establish a parking lot. Original `UrbanContext.populateMap` first
places schematics and a subway, then chooses parks, unfinished buildings
and backfill with its original random stream. `getBuilding` can choose
parking only with modern style, the car-park setting, actual road frontage
and a separate successful original probability decision. Flood-filled
parking copies can have no immediate road frontage themselves.

The retained `regional-06` metadata report contains seven `ParkingLot`
chunks, of which only two had immediate original road frontage. Its western
parking could not provide a receiving service within 24 blocks of the
observed store: the retained saved-block diagnostic found the closest
clear matching material at squared distance 577, exceeding 576. The
opposite direction places the normal Food plan over protected native
facilities. The existing negative records remain unchanged.

## Exact original API semantics

The compressed Java files are copied from original revision
`96353dc12247ed15cefcc4385f59e9b03e29149c`, already pinned by the vendored
CityWorld source record. `source-manifest.json` binds their raw bytes and
Git blob IDs, the installed original CityWorld JAR, and the preceding
negative reports. The original GPL license is retained in
`docs/modern-city-overhaul/vendor/cityworld/LICENSE`.

`CityWorldAPI.lotAt` calls the original generator's plan lookup and returns
`LotInfo`; it does not read or generate level blocks. A cold plan can be
expensive, so this observer remains on the existing worker thread.
`LotInfo.isRoad` accepts original `ROAD` or `ROUNDABOUT` styles; a road-grid
coordinate alone is never road evidence. `knownVerdictAt` reads only a
previously judged city cell. The observer never calls `verdictAt`,
`siteAt`, `reserveSite`, a new city search, or a chunk-loading API.

## One shared query allowance

The existing 1,024 additional metadata observations remain the complete
allowance. Cached city-cell reads, the new lot survey, and the selected
city's road and full-district observations all use the same counter.
Survey reads stop when that counter reaches 768. The remaining 256 are
reserved for the selected city's original footprint work. A cache hit
does not repeat an API call; an omitted or failed query is not clear land.

Only accepted sites already cached by the original nearest-city search
within its unchanged 4,096-block circle are eligible. Their original
distance order remains the stable tie-break. Map centers are limited to
the original 1.15-radius urban envelope and 512 blocks, and a surveyed map
must lie entirely within its already accepted original city cell. One
actual `LotInfo` establishes each map's context and original road count.
Only actual highrise, midrise and lowrise contexts with roads receive the
partial cell survey. This is a bounded search heuristic, not an exhaustive
assertion that other contexts or unread cells contain no parking.

Sites and their maps are visited round robin. Cells beside the original
road grid come first, followed by remaining cells. Every observed parking
also schedules its four original neighbor observations within the same
768 cut. A possible scene requires two distinct observed parking lots
with actual observed road neighbors and an observed original store with a
24-block horizontal lower bound. At most 64 source-side hypotheses are
considered. A representative normal Food footprint must avoid the
candidate parking and shop chunks. Remaining hypotheses are ordered by
known occupied footprint columns, then explicitly unknown columns, walk
lower bound and original city distance. These are search hints only.

The selected city still receives exactly the original single 512-block,
16-parking query and the original single 512-block, 16-store query centered
on the parking medoid. Every subsequent actual parking, door, connector,
road, full 19-site preflight, construction, employee, delivery and restart
gate remains in force. The 144-chunk scene, 64 physical parking attempts,
4,000 journey observations and 20-minute process limit are unchanged.

The metadata phase also has a single 120-second deadline, beginning at
`discover()` entry. The nearest-city call, cached reads, survey, both find
calls and selected-city footprint share it. Each actual API invocation
checks remaining time before spending and checks for overrun after return.
The two find calls receive the lesser of their original 60-second limit
and the remaining shared time. This adds a stricter overall metadata
limit without extending any existing discovery or whole-process limit.
An original API overrun is recorded as failure, never credited as a pass.

The receipt records every actual `lotAt` call, its shared-counter value,
coordinate, returned context/type and role flags. It also records map
selection, per-site observed parking/road/store inventories, candidate
rejections, unread columns and the chosen cached rank. Exhaustion without
a valid metadata hypothesis is an explicit failure before physical scene
construction; no new city or substitute facility is invented.
