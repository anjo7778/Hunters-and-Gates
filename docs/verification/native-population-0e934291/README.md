# Native population metadata failure — 0e934291

The native fresh process on exact clean source
`0e934291e9de7c0a4a9c7f86079fb8ddf8c3641d` **failed qualification**.
It completed normal native shutdown; Gradle exit zero is not a population pass.
The source, original reports and logs are retained without editing their bytes.
No reopen was attempted because fresh did not qualify.

The first command stopped at original `compileJava` with `No space left on
device`; it did not launch the native server or create a qualification world.
That original failed command and log remain separate. After reproducible build
cache cleanup, the same frozen source ran under the new label
`native-population-02-retry` with the original pinned dependencies, seed 9 and
unchanged gates. Native world startup took 87.549 seconds. The original metadata
search then completed in 4.052 seconds, not by exhausting its 90-second budget.

## What the native process established

The original cached verdicts contained eight accepted city centers inside the
4,096-block discovery bound. The forecast selected one original map at chunk
origin `(70, -50)` for accepted site `(1296, -784)`. The actual planned map
independently reported `MunicipalContext`, so the forecast was not substituted
for native authority. The original local query returned 70 matching lots:
26 HouseLot, 13 GovernmentBuildingLot, and 31 StoreBuildingLot. Nine government
lots had eligible `City hall` or `Courthouse` interiors; four were `School`.
The complete original metadata inventory, site refusals, macro draws, context
and timing are in `population-fresh.json`.

The fixture's then-current five-chunk center prefilter found no neighborhood.
It declared and loaded **zero scene chunks**, admitted no premises, created no
household or employee, and proved no commute, wage, accident, police response
or tow. The original CityLife report retains empty property, household,
civilian and business collections with zero initial capital.

## Exact failure analysis and narrow follow-up

The read-only analysis in `exact-lot-bounds.json` is bound to the original
fresh report's SHA-256. It uses only the 70 returned lot records. For each axis,
the minimum distance between two original inclusive 16-by-16 lot footprints
is `max(0, 16 * abs(chunk difference) - 15)`. The sum of squared axis distances
is a lower bound, not an observed doorway or route.

The original home `(79, -52)` is sqrt(26) chunks, about 81.58 blocks center to
center, from both civic `(78, -47)` and store `(80, -47)`. The five-chunk
prefilter rejected both despite the unchanged actual 96-block limit. Their
inclusive-lot lower bound squared is 4,226 for each pair; their declared padded
scene fits 108 chunks.

Another original triple is home `(76, -51)`, civic `(74, -50)` and store
`(80, -47)`. Its center distances are about 35.78 and 90.51 blocks; its minimum
lot distances squared are 290 and 4,802. The original three-chunk scene margins
produce rectangle `(71, -54)` through `(83, -44)`, exactly 143 chunks. The
analysis identifies 66 triples whose conservative bounds and original
196-chunk limit permit subsequent physical inspection.

The following fixture-only correction replaces that nonconservative metadata
filter with the exact lot lower bound and checks the unchanged rectangle cap
before selection. It retains the original provider identities, same-city
requirement, complete actual furniture, loaded world checks and actual
three-dimensional doorway distance at most 96 blocks. The corrected fixture
has compiled against the actual native classes; this failed process does not
claim to execute or pass that later correction.

All reports are native source-bound evidence. They are not a substitute for a
future physical founding, hiring, walking and funded wage qualification.
