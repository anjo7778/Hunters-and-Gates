# Native population lifecycle qualification

`runCityPopulationNative` and `runCityPopulationNativeReopen` are independent,
opt-in dedicated-server profiles. They use the existing storefront test mod
and the same pinned original runtime; they do not change the existing
two-shop or workshop acceptance profiles.

The fixture performs a bounded original CityWorld metadata search for a real
`HouseLot`, an eligible `GovernmentBuildingLot` (`City hall` or `Courthouse`),
and a `StoreBuildingLot` within the normal local employment radius. The
unchanged original nearest-city query has a 4,096-block discovery radius and
120-second budget. The fixture then reads only the original accepted site
verdicts already cached by that query, retaining only centers inside the
discovery radius. Reading those verdicts does not judge another site or load
world chunks.

With this preset, the nearest accepted city can legitimately have no municipal
district. The fixture uses the actual accepted site's radius and the original
vanilla selector's macro odds to forecast municipal map origins. This forecast
only chooses an original metadata query: the original planned map must report
`MunicipalContext`, and the original lot API must independently return the
eligible buildings. All local queries share one 90-second budget, a
1,536-block local radius and a total cap of 512 retained unique matching lots.
Reports preserve cached verdicts, forecast draws, actual planned contexts and
query timing, including failures. No forecast admits a property or employee.

The fixture loads only its declared rectangle, capped at 196 chunks. Absence
of a suitable native neighborhood fails qualification; it does not reclassify
another lot, widen the 96-block commute radius or replace generated terrain.
Metadata rejects a pair only when the minimum distance between its original
inclusive 16-by-16 lot footprints exceeds 96 blocks. The former five-chunk
center filter rejected original pairs whose centers were about 82 or 91 blocks
apart. This conservative query correction admits no physical route: loaded
original provider identities, same-city premises, complete furniture and the
actual three-dimensional doorway distance must still pass independently.
Reports retain both the metadata lower bounds and any actual observed doors.

Declared fixture furniture consists of two complete beds, a lectern, a bell,
and the three workshop stations, placed only in existing empty supported
ground-floor cells. The production observers must independently qualify the
actual premises. The fixture creates no wall, floor, roof, road, lot,
household, employee, worker body, stock or money. Public permission-four
registration commands invoke the original property and household owners.
The original household's two adults must both be employable for this bounded
two-worker scene; a generated student is never changed into an employee.

Normal original Society ticks must hire a police officer and an engineer,
publish their original CityLife views at home, and physically navigate toward
their actual employers. The fixture neither calls `employ` or `payWork` nor
changes a resident's position, job, routine, destination, paid cycle or body
pose. Real Survival observer players use the ordinary login path; only these
observers are positioned by the fixture. A declared morning solar scene and
disabled new mob spawning isolate ordinary commuting without changing game
time, movement, payment cycles or arrival authority.

The fresh process stops only after both original residents have physically
walked, with at least one still more than six blocks from its employer on an
original pending commute. The stop retains exact original people, jobs,
destination and last observed actual positions. The second process reads the
same original Society state before observing the scene. Once the declared
chunks are loaded and observers log in, original CityLife alone must publish
the same civilian UUID at its saved actual position, resume real navigation,
reach the employer and earn the original funded wage. A saved location or
an absent body cannot earn a new wage.

CityLife body views are intentionally transient and are not serialized as
another person owner. A diagnostic body tag verifies continuity within each
process; it is not required to survive restart and grants no runtime
authority. The cold proof checks the original biography, saved actual
position, first republication and renewed navigation. It never asks runtime
code to change its transient-view policy for the test.

The reports retain exact source/class/runtime hashes, declared metadata and
furniture, movement samples, original employer wage evidence, money
conservation and original stopped-owner hashes. The reopen preparer rejects
changed source, compiled classes, dependencies or original stopped owners.
Use a new run label for each fresh trial and preserve failed scenes.

```text
GITHUB_SHA=<exact clean source commit>
-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true
-PcityProviderPreview=true -PcityPreviewRun=<new isolated label>
runCityPopulationNative
runCityPopulationNativeReopen
```

Successful compilation of these profiles is not an executed population
qualification. Actual result reports, source identity and limitations must be
retained separately. This scene also does not establish a native vehicle
accident, police dispatch to that accident or funded towing.
