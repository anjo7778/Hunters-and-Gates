# Phase 4 runtime cost observations

Phase 4.8 requires measured generation, chunk, entity and transportation costs
alongside functional native and rendered evidence. Each measurement below has a
specific scope. The maximum road-plan calibration is not a measurement of
starting an entire maximum-size modern world.

## Existing construction and planning measurements

| Measurement | Actual operation observed | Bound and interpretation |
|---|---|---|
| `LostCitiesRoadConstructionGameTests.measuresOneThousandRawRoadTerrainPairsWithoutRequestingChunks` | The pinned native noise generator answers 2,000 base-height queries for 1,000 coordinates; elapsed monotonic time and unchanged loaded-chunk count are recorded in `road-evidence/terrain-cost.json` | Detached reviewed Overworld inputs; no populated world, rendered frames or full construction is timed |
| `LostCitiesRoadConstructionGameTests.boundedCoarseSurveyCalibratesDefaultAndMaximumPhysicalPlansOnActualNoise` | The real coarse road survey, registered native local streets, physical topology, accesses, signs and signals are planned over an admitted synthetic city survey; native query and total planning times are recorded in `road-evidence/coarse-survey-cost.json` | Default: 8 countries, side length 4,096, 3 regional sites per country. Maximum: 32 countries, side length 65,536, 8 regional sites per country. The synthetic city admission must remain explicit |
| `ModernGenerationOrderProbe` | Independent fresh modern worlds record native city/road sample counts and times, each actual ordered FULL-chunk request, retained physical scans and normal shutdown | At most 384 selected chunks, at most 8 explicit requests per batch. Each independent run declares its seed and configuration. Ticket release and block identity are checked separately from elapsed time |
| `TransportStateTest` | Persistent trip work lists preserve the requested bound, the hard limit of 32 and cursor fairness | Functional bounded-work tests, not CPU throughput measurements |

The earlier local `phase4-native-full-2` diagnostic recorded 406 native height
queries and 4.080 seconds of planning for its default road case. Its maximum
case recorded 4,030 native height queries, 111,307 physical vertices, 111,794
spans and 104.250 seconds of planning. These measurements describe that diagnostic
run and the scope above. They do not establish acceptance for a later source
commit or a full maximum-world startup. Final evidence must retain the exact
run's JSON, source identity and runtime settings.

The later exact-source [eeb523 CI checkpoint](evidence/phase4-ci-eeb523/checkpoint.json)
retains the original native planning log lines and independently checked modern
comparison records. Its full-profile observations are:

| Actual measured operation | Work observed | Elapsed observation |
|---|---|---|
| Default synthetic admission: 8 countries, side 4,096, 3 regionals | 32 admitted cities, 976 facilities, 5,681 physical vertices, 5,745 spans; 203 sampled coordinates / 406 native height calls | 0.960 seconds native sampling; 3.510 seconds complete plan |
| Maximum synthetic admission: 32 countries, side 65,536, 8 regionals | 288 admitted cities, 8,064 facilities, 111,307 vertices, 111,794 spans; 2,015 coordinates / 4,030 height calls | 9.427 seconds native sampling; 96.678 seconds complete plan |
| Detached native terrain calibration | 1,000 coordinates / 2,000 actual native height calls, unchanged loaded-chunk count | 4.962 seconds |
| Independent modern order seed 24 | Two fresh worlds; all 225 selected full-height chunks identical | Slowest individual FULL request: 84.144 seconds forward / 75.002 seconds reverse |
| Independent modern order seed 29 | Two fresh worlds; all 238 selected full-height chunks identical | Slowest individual FULL request: 59.619 seconds forward / 47.097 seconds reverse |

The separate Society-absence maximum plan measured 8.181 seconds of native
sampling and 93.084 seconds total. These times belong to those specific CI runs;
the maximum planning case does not populate or render 288 real cities. The
independent normal-noise worlds demonstrate substantial cold-generation stalls,
so passing deterministic construction is not a smooth-frame-rate claim. Their
snapshot accounting records native NBT size estimates, not a measured heap
allocation: seed 24 captures 6,952 original terrain views / 214,573,088 estimated
attachment bytes per direction; seed 29 captures 7,537 / 239,674,842 forward and
7,429 / 236,542,364 reverse. All required target hashes still match, and each
completed scan has zero retained feature claims/tickets.

Final modern native CI also retains the original `terrain-cost.json` and
`coarse-survey-cost.json` from both profiles alongside its exact-source XML.
The complete rendered journey/reopen distribution must come from its own
successful final report; none is inferred from this planning checkpoint.

## Actual server and transportation observations

`ModernRuntimeCostProbe` adds observations to the disposable `clientTest`
fixture. The production addon JAR does not include the class, mixins, configuration
or state. Its mixin plugin requires both the explicit `huntersgates.modernSmoke`
test property and the native Hunter Society runtime. Ordinary clients and
optional-runtime absence profiles do not activate the observer.

The observer uses the following native boundaries:

| Recorded value | Observation point | Meaning |
|---|---|---|
| `server_ticks` | HEAD and RETURN of `MinecraftServer.tickServer(BooleanSupplier)` | Active logical server work, including the native mods, network handling and saves inside that call. Scheduler sleep and paused integrated-server loops are outside the sample. The integrated override is not instrumented a second time |
| `transport_passes` | HEAD and RETURN of the real `TransportService.advance` call within an observed tick | Elapsed time for the existing transportation service, including its real selection and processing. No extra call is made |
| `transport_work_lists` and `transport_returned_work_items` | RETURN of the original `TransportState.work` for the exact saved state used by that observed service call | Number of returned lists and IDs. The original list is neither replaced nor consumed by the observer. An ID in a work list is not a claim of completed travel |
| `loaded_chunk_holders_high_water` | `ServerChunkCache.getLoadedChunksCount()` | Sampled maximum of the visible chunk-holder map sizes, summed across loaded levels; it is not an exact count of FULL or actively ticking chunks |
| `visible_entities_high_water` | `PersistentEntitySectionManager.count()` through a test-only accessor | Sampled maximum of visible tracked native entities across loaded levels; it excludes persisted offscreen civilian records and abstract native fleet records |

Resource counts are sampled once per 20 active server ticks and on the first
tick of each observation window. Both size queries are constant-time; the probe
does not enumerate entities or holders, request chunks, add tickets, block on a
future, spawn actors or drive simulation. Resource sampling starts after the
native tick's end timestamp, and its own elapsed cost is reported separately as
`resource_observation_nanos`. The remaining timing hooks and accounting have a
small observation cost inside the measured call; these are diagnostic samples,
not an uninstrumented benchmark.

The fixed windows are **setup**, **journeys** and **reopen**. They begin at the
actual fixture transitions and record their observed game-tick ranges. Initial
generation before the server tick loop is covered by the separate planning and
construction observations, not silently added to server-tick timing. The final
report follows normal shutdown, so there must be no active timing context left.

At most four server sessions are retained. Weak server keys and numeric session
snapshots avoid retaining closed worlds. Each of the total and three window
records has fixed 64-bin logarithmic histograms. They contain exact sample
counts, sums, minima and maxima, plus mean and histogram-derived p50/p95/p99
upper bounds. The percentile fields are bounds from the containing bins, not
exact quantiles. Integer sums saturate defensively; a saturated sum is rejected
by the evidence validator.

## Runtime settings and validation

The `runtime_cost` object in the modern rendered `result.json` records the
JVM-visible processor count, actual maximum heap, Java/VM version, OS and
architecture. It retains only explicit `-Xmx`, `-Xms` and
`-XX:ActiveProcessorCount` input options. The processor count may be capped and
must not be described as the host's physical core count. The existing fixture
uses its 30 FPS cap and five-chunk view/simulation settings; the existing bounded
memory samples separately record heap usage, collections and GC time. Resource
observations additionally retain used/committed heap high-water samples for each
of the three windows through `MemoryMXBean`. These cover the complete rendered
client/server JVM, can miss peaks between samples, exclude nonheap/native memory,
and do not request garbage collection. The validator reconciles these maxima
across windows and checks that use does not exceed commitment or the actual JVM
heap limit.

`verify_modern_smoke.py` calls `verify_modern_costs.validate` for successful full
modern evidence. It requires real positive native tick observations and
resource samples in all three windows, actual timed transportation calls and
nonempty returned work, visible entities, and initial/reopened server sessions.
It also rejects inconsistent histogram counts, sums, extrema, means or percentile
bounds; mismatched aggregate/window/session accounting; a returned list above
the real requested budget or hard limit of 32; dropped sessions, observer errors,
unfinished contexts or unbounded metadata. Failed or still-running diagnostic
reports may retain incomplete windows and active contexts; they cannot be
passed off as successful full-modern evidence.

`tests/test_modern_costs.py` and `tests/test_modern_evidence.py` check this contract
using explicitly synthetic metadata and negative controls. Those tests validate
the verifier; they are not native cost measurements. There is no universal
millisecond or FPS threshold in the validator. The exact measured distributions,
high-water counts, configuration and source must be reviewed with the matching
functional and construction results.

The observer also appears in separate ferry and generation-order diagnostic
reports. Generation-order runs use only their actual setup window and are not
substitutes for the full three-window gameplay/reopen gate.

## Execution status

The initial cost accounting and negative controls passed all 22 then-present
modern Python tests. A later screenshot-kind binding control passed all seven
tests in `test_modern_evidence.py`; it does not change the cost observer or its
acceptance requirements.
The coordinated `phase4-native-full-3` invocation compiled production,
`clientTestClasses` (including the observation mixins) and native GameTests;
its 273 unit tests passed. The later `phase4-native-focused-11` invocation also
compiled all three source sets, passed all 285 unit tests, and passed its five
selected native tests. That later run used base commit
`970a396e8e18e5f6aaf06cd51d2b451203f14b7b` plus the retained exact 42-path dirty
snapshot. Its source manifest, patch, source archive, compiled-file hashes,
XML and complete log distinguish it from an unmodified committed build.

Focused-11's five native tests cover three isolated native terrain-view and
attachment checks, the physical NPC train round trip, and two native ferry
depots sharing their real route. The mixed terrain fixture reports 24 actual
native sections, one saved chest, a 1,186-byte block-entity NBT estimate and a
14,844-byte complete attachment estimate. These are the native
`Tag.sizeInBytes` estimates for that detached fixture, not measured heap, encoded
on-disk file sizes, or a distribution from generated worlds. They do not time
full modern-world construction or native decoration ordering.

Focused-12 compiled the added snapshot-size and sampled-heap observations and
passed all three native baseline regressions. Its six-case diagnostic passed
five cases and reproduced the separate ferry-timetable deadline failure; it is
not full native acceptance. Sixteen affected Python cost/order/journey/ferry
contract tests passed, including new rejection cases for missing or inconsistent
heap and terrain-snapshot measurements. The coordinator's new capture totals
and size/time maxima are described in
[PHASE4_MODERN_GENERATION_POLICY.md](PHASE4_MODERN_GENERATION_POLICY.md).

These runs establish compile, accounting and focused functional results. The
native server suite does not load the separate client-test cost observer. A
successful full rendered run on the final integrated source, with all three
observation windows and a passing strict validator, is still pending. Partial
or failed rendered diagnostics are not completion evidence. No accepted
server-tick distribution, transportation-call distribution, resource high-water
count or universal FPS claim is inferred from the unit or native GameTests.
Final Phase 4 acceptance must retain the exact source, `runtime_cost` report,
captures and verifier outcome from that actual rendered run.
