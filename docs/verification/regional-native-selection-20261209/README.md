# Regional native scene selection: retained diagnostics

These records explain the bounded scene-selection changes after the failed
`regional-06` and `regional-07` native runs. They contain a pure context
forecast, saved-block diagnostics and protected-footprint arithmetic. None
is a new native parking admission, Food commissioning or freight delivery
pass. The original failed runs, source inventories, reports and stopped
receipts remain in `../regional-native-siting-20261208/`.

## Already accepted native sites

The actual `regional-07` report came from exact source
`cf2b5357e1be9dfb4fdf5b03dd0d458024346433`, seed 9. Its unchanged original
nearest-city call used anchor `(4096,0,0)`, discovery radius 4096 and the
120-second discovery budget. The read-only cache observer retained six
already accepted sites in that circle. It made 25 cached-cell lookups;
these were charged to the same 1024 metadata-observation budget used by
subsequent lot observations. It did not judge another site.

The run selected zero-based distance rank 1, center `(4496,71,-2608)`. Its
single original 512-block parking query returned no parking lots. Its single
bounded store query returned four storefront lots. The server stopped
normally with a failed qualification before loading any delivery-scene
chunks. That result remains a legitimate native refusal.

## Original-selector forecast

`CachedCityContextForecast.java` uses the pinned CityWorld JAR's original
`SimplexNoiseGenerator` and `Odds` classes to reproduce the inspected pure
macro-context selection expressions. It never constructs a server, generator
or `CitySites`, invokes a lot API, reads terrain, creates a world or judges
another site. Its only site input is `accepted-original-sites.tsv`, copied
from the already retained native report. `manifest.json` binds the input
report, source, pinned JAR, commands, source/class bytes and outputs by hash.
The execution used a 64 MiB JVM; all three recorded commands exited zero.

The forecast assumes the inspected original default settings enable farms,
municipalities and industrial sectors. The retained `javap` output includes
those constructor defaults and the relevant original selector bytecode. It
computes original map-center distance and noise for the six retained sites.
`forecast.tsv` retains the complete predicted map rows; `summary.json`
summarizes map centers inside 1.15 times each original site radius.

| Original distance rank | Retained center | Predicted generic urban maps | Contexts inside 1.15 radii |
| --- | --- | --- | --- |
| 0 | `(2656,75,-576)` | 2 | Highrise, lowrise, three neighborhood maps |
| 1 | `(4496,71,-2608)` | 0 | Park, construction, farm, neighborhood |
| 2 | `(1296,65,-784)` | 1 | Highrise, municipal, construction, neighborhood |
| 3 | `(1232,72,1152)` | 3 | Highrise, midrise, lowrise, neighborhood |
| 4 | `(7104,69,-1136)` | 3 | Highrise, midrise, lowrise, neighborhood |
| 5 | `(5712,77,3712)` | 1 | Highrise, municipal, two neighborhood maps |

"Generic urban" here counts highrise, midrise and lowrise contexts, whose
inspected original classes inherit `UrbanContext` building selection.
Construction has a separate unfinished-building decision and is retained
separately in the machine-readable summary. Industrial has a different
building override. These distinctions matter because a context forecast
cannot establish an original parking lot: actual road frontage, modern
style, the car-park setting and separate original random decisions still
control parking. Nor can a context establish a nearby eligible store or a
clear full Food district.

The next fixture constant selects cached rank 3: ranks 3 and 4 tie at three
generic urban maps, and original discovery distance breaks the tie. There
is no online forecast dependency or cross-city fallback query. That next
world must independently rediscover an actual cached rank-3 accepted site,
then perform the same one parking and one storefront query within the
original limits. The forecast only makes this deterministic choice less
arbitrary; it supplies no physical acceptance evidence.

## Saved eastern parking geometry

`regional06-interior-parking-diagnostic.json` reads the already stopped
`regional-06` region and records its region-file hash. The eastern original
parking lot is chunk `(166,-31)`. At `(2656,75,-495)`, the saved blocks have
white concrete at Y74, supporting dirt at Y73 and air at Y75 and Y76. Its
distance to the actually observed original store entrance `(2639,76,-506)`
is the square root of 411, approximately 20.273 blocks. Another saved cyan
terracotta point at `(2659,75,-495)` has squared distance 522.

Those cells were not among the old observer's fixed road-near service
samples, which used X2670. They are hypotheses for the unchanged native
observer, not approved service points. The saved material scan also finds
some isolated white car-roof columns; matching a material and distance
alone does not qualify a terminal. The western parking lot supplies no
saved known clear matching-pavement point within 24 blocks of its closest
observed store. Its nearest such cell is already at squared distance 577;
grass and snow at the closer lot boundary remain inadmissible.

`regional06-interior-connectors-diagnostic.json` follows the inspected
original connector search order over only known saved full-block material
columns. It retains all 45 combinations: 15 paths found, 12 exhausted the
search without a path and 18 reached the 207-column connector-read cap.
For example, the proposed service `(2656,-495)` has a 29-vertex path to
previously observed berth `(2679,-492)` in 145 simulated reads. Unknown
material omissions can change this search. This offline calculation does
not run `NativeParkingObservation`, prove its exact shape/fingerprint or
prove actual walking.

The implemented test-only correction therefore gives receiving candidates
a small deterministic stencil toward an already observed actual doorway.
It keeps at most 32 source and 32 receiving observations, the original
256-column/33-connector native checks, 16 retained endpoints and the shared
144 distinct scene chunks. Only results actually admitted from source-role
candidates may anchor the normal Food district. Every actual attempt,
including rejection or success beyond the retention cap, is recorded.
The separate storefront observer keeps its original behavior: it can inspect
every eligible original storefront lot in the already charged initial scene
and retains at most 16 successes. That is a retained-door limit, not a claim
of at most 16 physical storefront observations.

## Why the old city is still unsuitable for this fixture

`same-city-protected-overlap.json` applies the exact original 17-column site
size, 23-column spacing and normal full-plan offsets to the four actually
observed western source services. Their resulting original agricultural
center floor intersects the protected eastern destination parking in 36,
48, 52 and 64 columns respectively. The original protection test uses
horizontal columns, so either declared district height has the same
conflict. The file binds the original plan source and the actual run-06
fixture source hashes.

This is exact footprint arithmetic, not another executed native preflight.
It is sufficient to reject those specific protected placements. Moving the
receiving service into the interior of the same destination parking would
not remove that overlap. No generated road, store, house or parking was
cleared, and no natural foundation below the whole district was assumed.
The normal builder supplies its own floors; the original preflight and
all protected native volumes remain mandatory in the next scene.

## Integrity and scope

`checksums.json` binds every retained payload in this directory except
itself. Compressed bytecode text and the compiled forecast class decompress
to the hashes recorded by the original forecast manifest. The saved-world
diagnostics are separately labelled and remain distinct from actual native
admission receipts. There is still no completed regional native delivery,
recurring industrial intake or police-funded tow qualification in this
archive.
