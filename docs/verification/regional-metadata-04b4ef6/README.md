# Actual mall metadata diagnostic — no new eligible pair

Clean source `04b4ef6bdafc711b75fc1d99a669eee7041a55d7` completed the original
metadata-only dedicated profile and stopped normally. All **ten original
mall-eligibility calls returned false**. The planner selected the same cached
rank-0 parking pair as [873](../regional-metadata-873b462/README.md), with the
same survey hypothesis and both final directional candidates. This result
provides no new basis for retrying the blocked regional-10 physical scene.

Both original metadata receipts retain `passed=false`,
`acceptance_eligible=false`, and `acceptance_qualified=false`. The report has
`physical_approval=false`, stage 0, no regional scene or physical-query chunks,
zero physical cases, zero parking attempts, and no deliveries. Ordinary server
startup still generated and saved its normal world; those startup operations
are not regional physical approval. Launcher exit zero means diagnostic process
completion only. There is no normal fresh/reopen acceptance receipt in this run.

## Actual accounting and comparison

The shared total remains **839 of 1,024 observations**, now comprising 25
cached-site reads, 804 original lot reads, and ten charged mall-eligibility
reads. The survey stopped at its unchanged inclusive 768-query limit:
25 cached reads + 10 nomination reads + 733 lot reads. The selected-city phase
used another 71 lot reads. The preceding 873 diagnostic used 743 survey lot
reads and the same 71 selected-city reads.

Discovery took **20,876 ms** within the unchanged 120,000 ms deadline. The full
launcher took 230.446 seconds, including preparation, server startup, saving,
and normal shutdown. These are different clocks and scopes.

The unchanged six accepted cached sites and 25 map-center observations produced
the same eleven eligible survey maps. No rural map was admitted because none
of the ten nomination calls succeeded. The original metadata of every one of
the 804 common lot cells is unchanged after removing query sequence numbers.
There are zero new lot cells. The ten cells no longer sampled are listed in
[analysis.json](analysis.json); their older 873 observations remain retained.

| Cached city rank | Previous known lot cells | Current known lot cells | Parking, shop and road-fronting parking inventories |
| ---: | ---: | ---: | --- |
| 0 | 143 | 141 | Unchanged |
| 1 | 68 | 67 | Unchanged |
| 2 | 132 | 131 | Unchanged |
| 3 | 196 | 193 | Unchanged |
| 4 | 132 | 130 | Unchanged |
| 5 | 72 | 71 | Unchanged |

Only rank 0 still has two observed road-fronting parking lots, at chunks
`(166,-31)` and `(161,-32)`. Rank 5 retains parking at `(358,238)` and
`(358,239)`, with only `(358,238)` fronting an observed original road. No new
eligible source/destination pair was discovered.

The selected survey hypothesis remains source `(166,-31)`, destination
`(161,-32)`, and shop `(163,-34)`, with 895 known occupied and 7,591 unknown
Food-footprint columns. Final candidate identities, representative origins,
known occupied columns, and initial 45-chunk probes are identical to 873.
Neither this metadata nor the rural context names establish clear building
land. The [48 saved regional-10 rejection witnesses](../regional-native-d2771e8/scene-analysis/README.md)
remain applicable.

## Why the mall calls were negative

The retained original `level.dat` identifies the overworld generator as
`cityworld:city`, style `modern`, terrain `vanilla`, using
`huntersgates_regional_food_test:native_regional_food`. The exact source and
compiled [settings resource](runtime-inputs/native_regional_food.json) were
verified against the native manifest. It does not disable buildings or malls.
The pinned original `CityWorldSettingsData` codecs default
`features.includeBuildings` and `shops.malls` to true.

The pinned CityWorld JAR is `cityworld-7.3.1-mc1.21.1.jar`, SHA-256
`7997840cd9cd786730a665059cc59397d0f5a5d82aa486881d05fd5320cf2ada`, at source
revision `96353dc12247ed15cefcc4385f59e9b03e29149c`. Its
`Mall.couldStandNear` tests modern style, buildings, malls, and the deterministic
nominee of a four-by-four-platmap region. Nomination uses fresh original
`Odds`, seeded from `ShapeProvider`'s seed-plus-two simplex noise at the
region coordinate. The source/API evidence is detailed in the
[selector correction record](../regional-mall-context-discovery-20261209/README.md).

The retained [read-only analysis](analyze_metadata.py) reproduces that
arithmetic without a JVM. It predicts a different nominee for each tested map
and matches all ten original false results:

| Cached city rank | Tested map origin, chunks | Original result | Offline predicted nominee map origin |
| ---: | --- | --- | --- |
| 0 | `(160,-50)` | false | `(190,-50)` |
| 0 | `(170,-40)` | false | `(180,-40)` |
| 1 | `(280,-160)` | false | `(310,-150)` |
| 5 | `(360,230)` | false | `(390,210)` |
| 1 | `(270,-160)` | false | `(250,-130)` |
| 2 | `(70,-60)` | false | `(50,-50)` |
| 3 | `(80,60)` | false | `(80,40)` |
| 4 | `(430,-70)` | false | `(430,-50)` |
| 5 | `(360,220)` | false | `(390,210)` |
| 0 | `(160,-30)` | false | `(180,-40)` |

Only the tested maps' false results are native observations. The other
coordinates are an explanation derived from the pinned source; no new native
lot, mall, road, parking, or terrain observation was made there. Nomination
alone would not establish a fitting mall, completed parking, road frontage,
nearby original shop, or a clear normal Food plan.

## Retained original evidence and verification

The folder retains the original report and normal-stop receipt, deterministically
compressed complete source manifest, Gradle log and one-second resource
observations, original launch receipt, and the actual three runtime wrapper
files. Each wrapper's bytes match `launch_input_sha256`. The original launch
was:

```text
python3 /workspace/scratch/9d34ff152c3f/native-runtime/run_regional_gradle.py
  -I /workspace/scratch/9d34ff152c3f/native-runtime/declared-artifacts.init.gradle
  -Dorg.gradle.jvmargs=-Xmx512m
  -PcityPreviewRun=regional12-mall-metadata
  -PcityRegionalMetadataOnly=true
  runCityRegionalFoodNative
```

This is a record of the completed invocation, not a recommendation to repeat
it. Native heaps, discovery deadlines and admission limits were unchanged.

Both original checkpoint primary copies are retained. `stopped-native-files`
also retains every available owner named in the normal-stop receipt and the
exact stopped `level.dat`: Society, Food, City provider, and the four named
startup entity-region files. Their hashes match the original receipt. One
region was an original zero-byte file and is preserved exactly. The original
infrastructure primary was absent as reported; no replacement was created.

An independent read-only check matched all **3,052 source files, 5,063 compiled
classes/resources, and 18 runtime artifacts** against the original source
manifest in the frozen execution checkout. [captured-inputs.json](captured-inputs.json)
records every retained original input path, byte size, and uncompressed hash.
Compressed files use gzip timestamp zero and preserve the exact input bytes.

The original 04b4ef6 acceptance checker rejected the missing normal fresh
receipt and explicitly rejected the metadata-only prepared manifest. The
actual rejection reasons are retained in
[acceptance-rejections.json](acceptance-rejections.json). No new synthetic
test result or physical acceptance is claimed by this evidence folder.

Reproduce the retained comparison from the repository root:

```sh
python docs/verification/regional-metadata-04b4ef6/analyze_metadata.py > /tmp/regional-metadata-04b4ef6-analysis.json
cmp docs/verification/regional-metadata-04b4ef6/analysis.json /tmp/regional-metadata-04b4ef6-analysis.json
cd docs/verification/regional-metadata-04b4ef6
sha256sum -c SHA256SUMS
```

`SHA256SUMS` binds every retained file except itself. Raw log names are not
used: logs and resource samples end in `.gz`, so normal repository ignore
rules do not silently omit checksum-listed evidence. The complete normal
19-site plan, 24-block external walk, 144 charged chunks, 64 cases/origins,
1,024 shared queries, 4,096 discovery radius, seed 9 and 120-second discovery
deadline remain unchanged.
