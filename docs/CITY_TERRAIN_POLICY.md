# Bounded initial city terrain survey

Fresh worlds that explicitly enable physical cities now survey raw terrain before
publishing their country city plan. A site can retain its original position, move
to a nearby suitable position, or remain a logical country site without physical
city admission. This is an optional development addition to the Phase 4.1 adapter.
The terrain work does not activate the optional city runtime in the managed pack.
The separately released settings update and completed Hunter Society services are
preserved when this development branch incorporates main.

**Current verification:** Phase 4.1's unchanged terrain, generation-order and
shutdown gates passed at corrected source
`a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64` and identical-tree PR checkout
`5f300a96330d21af8e595a697c87c11575ddd065`. The
[Phase 4.1 acceptance record](PHASE4_CITY_ACCEPTANCE.md) binds the successful
head, PR and compatibility workflows and all six validated city artifacts to
that source. Seed 9 preserved its five sampled hashes without resurvey; seeds 3
and 23 each retained all 98 complete comparisons and 196 explicit FULL requests
per independent-world pair. Original-anchor support and both normal server
closures passed in every artifact. This closes the reopened shutdown acceptance
without changing the policy or its limits below.

The earlier complete pass at `f850c51b658d1b273120e8f1888d1b00a6d98e7c` and
the subsequent shutdown failures at `6f3c795f30bffc667a3f2e74a4423186fe95a596`
and its PR checkout remain separately recorded. Historical results below retain
their own source-specific conclusions. The optional default-off, new-world-only
integration remains development work; active `0.5.0-alpha.3` pins are unchanged.

## Placement policy

The policy is `sampled_native_grade_v1`, checkpoint policy version 1. It processes
countries and cities in stable ID order. For each site it tries the original
center, then eight neighboring centers one site radius away along the axes and
diagonals. Equal-distance candidates use Z then X order. The complete footprint
must remain within its country and avoid every other city footprint before any
terrain query is made. Previously accepted moves and not-yet-processed original
sites participate in those checks.

Each candidate samples its center, four corners and four edge midpoints. A shared
five-by-five lattice limits work to 25 coordinate pairs per site. Every accepted
candidate must satisfy all of these screening rules:

| Measurement | Bound |
| --- | --- |
| Raw water coverage | All nine sampled ocean-floor and surface heights agree |
| Sampled ground relief | At most 12 blocks |
| Estimated cut at a sampled point | At most 8 blocks |
| Estimated fill at a sampled point | At most 8 blocks |
| Estimated native city-level span | At most one level |

Native heights are first-free Y values; ground comparisons use the occupied block
one below. The grade estimate follows the pinned native thresholds 75, 83, 91,
99, 107, 115, 123 and 131, with ground 71 plus six blocks per level. The survey
does not override native elevation. New schema-3 worlds additionally use the
[coordinated construction policy](CITY_GENERATION_POLICY.md) after admission.

If no candidate passes, the original logical coordinates remain in the country
ledger and the site's physical city factor is zero. No unsuitable fallback is
silently admitted. The Countries screen reports the admitted and moved counts
and explains when planned sites remain unbuilt. This small search can reject a
site even when suitable land exists farther away; it is not a global search for
all habitable land in the country.

## Sampling and performance bounds

Production uses the current overworld `RandomState` and the exact native
`NoiseBasedChunkGenerator` implementation. It calls `getBaseHeight` with
`OCEAN_FLOOR_WG` and `WORLD_SURFACE_WG` against a detached height accessor.
It does not reconstruct a production seed state, request chunks, inspect native
city planning caches, or retain the world in a sampler. Unknown generators,
including unreviewed subclasses, receive persisted `UNSUPPORTED` decisions with
no samples or physical admission.

The maximum configuration has 32 countries with nine sites each. The fixed work
bound is 7,200 coordinate pairs and 14,400 native height calls. A session cache can
reduce actual calls when sites share coordinates. Diagnostics record requests,
unique pairs, actual height calls and elapsed time. Elapsed time never changes a
decision, and these limits are not a frame-rate or world-loading-time guarantee.

## Saved worlds and failure handling

Initial placement requires all of the following: an uninitialized world, a
newly-created country ledger with fresh-file provenance, an exact world-path and
owner handoff with physical cities enabled, and no existing physical-city
checkpoint. The country-state batch is validated in full before any site moves.
Applying it consumes the initial-placement opportunity even if no sites moved.
Restored country state is never eligible for this operation.

New opt-in worlds save schema 3 of `huntersgates_physical_cities`. Its terrain
fields preserve the schema-2 format and bind the
world seed, policy version, complete decisions and selected sample points to a
canonical SHA-256 fingerprint. The country geometry has its own independent
fingerprint. Rejoin restores and validates these decisions without any terrain
sampler. Names and policies do not participate in placement fingerprints.

Schema 1 worlds retain their existing activation and geometry behavior; they
are not surveyed or relocated. Schema-2 worlds retain their original survey and
generation behavior. Only new worlds select the schema-3 generation policy and
dependency fingerprint. Missing or disabled old-world checkpoints do not
authorize a retrofit. Unknown fields, future schema/policy versions, malformed
records and mixed legacy/terrain fields are quarantined and preserved by value.
Unreadable files are never overwritten. A mismatched country/city checkpoint
pauses new physical generation and leaves existing blocks intact.

Minecraft normally saves the country and physical-city ledgers as separate files.
They do not form an atomic two-file transaction. A partial save therefore fails
closed on the next load; it never triggers an automatic resurvey or repair.

## Verification boundaries

Pure tests exercise deterministic relocation, borders, overlap, exact sample
accounting, maximum workload, native-grade thresholds, fingerprints and immutable
restore. Native GameTests exercise the real noise implementation, unsupported
generators, cache accounting, unchanged native chunk holders/tickets, compressed
NBT roundtrips, malformed records, split ledgers and legacy compatibility.

The rendered save/rejoin fixture uses seed 9 with one 1,024-block country and one
regional site. Native calibration selected this case because its capital moves
from `(1, -7)` to `(-95, 89)` and its regional site stays at `(-357, -327)` under the
unchanged policy. The earlier showcase seed `4781901` remains a wet-ground rejection
case; its historical screenshots do not demonstrate the new terrain policy.

The local exploration recorded all 197 fixed cases rather than discarding
rejections: the original showcase case, the original six large-country seeds,
and seeds 0–63 in the three configurations below, with duplicates removed.

| Country side / regional sites | Cases | No admitted sites | One | Two | Three |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1,024 / 1 | 65 | 56 | 8 | 1 | 0 |
| 8,192 / 2 | 68 | 61 | 7 | 0 | 0 |
| 8,192 / 8 | 64 | 34 | 24 | 4 | 2 |

Counts include the capital. Six eight-regional-site seeds admitted at least two
regional sites: 3, 19, 23, 32, 41 and 50. Seed 3 selects city IDs 5 and 7; seed 19
selects IDs 1 and 3 while also admitting ID 8; seed 23 selects IDs 4 and 5. The
policy is deliberately conservative: these results do not
support a claim that most planned sites become physical cities. A broader land
search is outside the accepted bounded placement policy. Actual admitted terrain
construction is now covered by the coordinated policy and its acceptance record.

Normal CI retains eleven native calibration cases: the original seven plus
seeds 9, 3, 19 and 23 in their rendered configurations. The complete fixed exploration is repeatable
with `-PcityTerrainExplore=true`; it is test-only and never rerolls a real world.

A separate rendered audit creates two genuinely fresh worlds for each explicitly
pinned seed, 3 and 23. It selects the lowest two admitted regional IDs from a country with
eight logical regional sites and compares fixed seven-by-seven chunk manifests.
The player remains at spawn until generation and comparison scans finish. The
second world reverses every explicit FULL request, while native generation events
independently establish the reversed regional discovery order. The audit requires
98 complete build-height block-ID hashes, counts and native metadata to agree,
with exactly 196 explicit FULL requests per pair. Native dependency, spawn and
client loading remain additional work.

Retaining a completed chunk happens only after its ordered FULL request returns;
the test never pre-tickets its entire manifest. It requires cold targets before
the first request, distinct save folders/native providers, removal of the old
world's plan, and release of every test ticket. Six native UI/city screenshots
per pair bind the actual selected city IDs and measured physical samples.

These checks cover two reversed regional discovery/request orders, not every
possible internal scheduler order. Hashes include block registry IDs and exclude
mutable block-state properties. Automated spectator captures are not human
physical-input playtests or final visual approval.

### Historical first rendered results and unresolved acceptance

The first run tested merge `79e5952ee65f46b978418dd3ccd30df3e40ec9c6`
([workflow 46678874392](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46678874392)).
Seed 9 passed all 50 save/rejoin checks, with four original client PNGs and 15 of
104 allowed explicit FULL requests. The five sampled block hashes, selected
profile, country geometry and persisted terrain decisions survived rejoin, and
no terrain sampler ran on rejoin. This proves the recorded samples and lifecycle;
it does not certify every generated shoreline, foundation or street.

Seed 3 completed both fresh worlds and all 196 explicit FULL requests and scans.
Both city plans, terrain decisions and native building metadata matched, and the
actual first regional generation order reversed. However, all 98 full-height
block-ID hashes/count maps differed; 55 above-ground count maps differed. Some
street-clearance and manufactured-block measurements also differed. The exact
block-comparison gate failed and remains unchanged while this cause is investigated.
The evidence does not establish order-independent final world blocks.

Seed 19 completed its forward world's 98 requests and scans but failed the
physical-street representative requirement before creating a reverse world.
Its second sampled region contained native buildings and paved streets; 7,268
above-ground snow blocks in the street chunks prevented every street from
passing the existing three-air-block/full-line clearance rule. This is a
post-decoration clearance failure, not evidence that streets are absent or that
vehicle behavior was tested. Seed 19 stays in native calibration and this failed
result is retained. Seed 23 replaces only that positive rendered fixture; its
rendered acceptance is pending, and seed 3 is not replaced.

A separate diagnostic uses ordinary dedicated-server worlds with seed 3 and
city generation disabled, the same pinned production mods, the exact same 98 coordinates,
and opposite explicit FULL request orders. It hashes every block only after all
requests finish and keeps chunks retained without pregenerating the manifest.
This control is intended to separate base game/mod feature-order effects from
the country-city adapter. Its results are diagnostic and cannot turn a failed
city block-comparison result into a pass.

The first local control pair on source `fde6c6ff12c667186f64d8d6c248887c6ff85330`
completed both normal server lifecycles, 196 total FULL requests/scans, and actual
world saves. Both began with no FULL target chunks, no target load events, no
players, and no city profile/plan; both released all 98 retention tickets. The
same 98 raw-noise center samples and ordered public biome/feature definitions
matched, but 96 of 98 final block hashes and count maps differed. Differences
spanned 62 block IDs, including ores, stone variants, vegetation and some
mineshaft materials. This establishes block differences in this pinned runtime
without the country-city adapter being active. It does not assign every city
building-material difference to one cause or prove that explicit request order
is the only scheduling difference between fresh runs.

The control is reproducible without a display:

```bash
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true \
  -PcityOrderControlSource=EXACT_SOURCE_SHA runCityOrderControlForward
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true \
  -PcityOrderControlSource=EXACT_SOURCE_SHA runCityOrderControlReverse
cd ..
python tools/compare_city_order_control.py --expected-source EXACT_SOURCE_SHA \
  --output addon/build/city-order-control-comparison.json
```

The comparator validates evidence completeness and reports equality or
differences. Its successful exit means the diagnostic was captured and compared;
it never grants city-audit acceptance. Hosted control evidence is collected
separately from the unchanged strict rendered city gate.

### Repeated hosted evidence and native metadata context

[Run 46686454428](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46686454428)
tested merge `71338bea43bfa19f9dc47cb76d978729184a58c2`, with the same source tree
as head `4a5b0f506a9833772617f9b8271acd398ee63eca`. Source/native regression,
seed-9 save/rejoin and ordinary rendered gameplay passed. The repaired projectile
fixture preserved its real render gates and proved target damage for all 25
projectile gallery cases; the complete client run recorded 2,204 checks and 276
original screenshots. The separate active-pack compatibility run passed against
the released alpha.2 artifact. These are distinct from the failed city-order gates.

Seed 3 again completed both worlds and all 196 FULL requests/scans. City plans,
native identities/grades/floors and all four initial/final public feature records
matched, but every full-height hash/count map differed. Differences reached real
building materials, including glass/vegetation and terracotta/rooted-dirt count
changes. The separate hosted city-disabled control also differed in 97 of 98
chunks, with 61 differing block IDs and matching raw height/feature inputs. This
control remains diagnostic evidence.

Seed 23 generated all 98 forward targets, then stopped at scan 68: its recorded
city-generation event disagreed with later native metadata at `(1,-167)`.
The failing snapshot was not stored, and no reverse world started. The native
public information object retains a provider whose fallback world is updated by
generation calls. Reusing that object directly after generation can therefore
read against an old `WorldGenRegion`; native structure avoidance is sensitive to
the supplied world and available references. The first report does not establish
that this caused the mismatch.

The subsequent fixture correction reacquires information through
`getLostInfo(actualServerLevel)` for each post-FULL metadata query, verifies the
same information/provider identity, and checks the actual ServerLevel before and
after the complete metadata extraction. An immutable result prevents later lazy
metadata access outside those checks. A bounded per-target readback record is
published before the event assertion, including a failing target. These checks
detect observed context changes; they do not make the native provider atomic or
reconstruct unavailable structure decisions. The event, physical-block and exact
cross-world comparisons remain unchanged. Reproduction on the same seed is
required before treating the query correction as resolving its earlier failure.

### Reproduction after rebinding and bounded call-site diagnostics

[Run 46690986702](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46690986702)
tested merge `b5b7de19095e3b8e42444b4f6a8d364c4dedc988` for head
`50e4cf84f50404410f9dd4b4db0b470658949473`. The build, ordinary rendered client,
seed-9 rendered city/save-rejoin fixture and city-disabled control jobs completed
successfully. Both strict independent-city jobs still failed. The control job's
success means that its diagnostic evidence was captured, not that its blocks
matched.

Seed 23 again stopped at forward scan 68, coordinate `(1,-167)`, after all 98
ordered requests. Its retained diagnostic now proves that the same information
and provider objects were reacquired and that the actual `ServerLevel` remained
bound throughout metadata extraction. The recorded native event says city while
the final native query says non-city. A stale fallback world alone therefore
does not explain this reproduction. The existing record does not identify the
exact `BuildingInfo` object originally used for generation, so it cannot yet
distinguish a changed cached object from a different planning result.

Seed 3 again completed both worlds. Its report contains a specific building
material lead: `library10` at `(-166,-7)` has 46 fewer above-ground light gray
terracotta blocks and 46 more rooted-dirt blocks in reverse order. `building8`
at `(-172,-4)` has five fewer light blue glass panes and seven more red mushroom
blocks. The recorded pipeline runs Lost Cities in decoration step 0 and rooted
azalea in step 9. Pinned vanilla root placement can replace tagged terracotta;
large mushroom caps can replace nonsolid-rendering blocks. These count changes
and source paths suggest later vegetation writes, but they are not yet a
successful-write trace proving the writer of each changed block.

The audit now includes two strictly test-only observers, enabled only by its
explicit `cityAudit` run flag and the exact reviewed Lost Cities version:

- The native observer wraps the single original `getBuildingInfo` call in native
  generation, returns that same object unchanged, and records its immutable
  fields. It retains at most 98 references for direct `==` comparison with later
  queries. It never makes a second planner query. Existing 3x3 structure
  references are read with `create=false`, bounded to 32 structure types per
  chunk and 128 start coordinates per type, with explicit truncation errors.
- The feature observer wraps the original `ChunkAccess.setBlockState` invocation
  inside `WorldGenRegion.setBlock`. After that write returns, it records actual
  changes over manufactured-looking block IDs in the fixed 98 target chunks,
  including the active feature identity and generating-region center. It keeps
  512 individual samples and 256 aggregate transitions, with omitted-write
  accounting. It makes no additional block read or chunk request. It does not
  observe direct section writes such as vanilla ore placement, and it does not
  infer that every matching source block came from a city.

The original calls execute exactly once. Diagnostic errors are collected rather
than thrown into generation; validation rejects incomplete native observations
and observer errors afterward. Instrumentation can affect thread timing, so a
traced run is not evidence of every scheduler order. Object identity hashes are
labels only; object sameness is recorded from retained references. All observers
are excluded from the production addon JAR and disabled in the ordinary client
and rendered-city fixtures.

A failing event/metadata assertion now retains its full-height block snapshot
before throwing. The assertion itself, physical building/street requirements,
98-chunk manifest, opposite discovery orders, exact full-height equality and
196-request budget remain intact. `tools/summarize_city_generation_failures.py`
summarizes retained reports without granting city acceptance; CI uploads that
summary alongside the original report and screenshots. Missing reverse worlds,
partial scans and omitted diagnostic samples remain explicit.

### Confirmed single-chunk footprint defect and feature replacements

[Diagnostic run 46696943274](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46696943274)
tested head `95eea0bc578173f9eb63873bc32236704379cb7a`. Build/native tests,
ordinary rendered gameplay, seed-9 save/rejoin and the city-disabled diagnostic
completed successfully. Both strict order audits failed again. Every generated
target had a complete native call capture, and the write observers reported no
errors. Seed 23 now retains the failing chunk's actual block snapshot.

At seed 23's `(1,-167)`, the native generator received a city `BuildingInfo` with
selected building `building8` and four floors. Its retained reference remained
unchanged. Readback returned a different object, with `isCity=false`, selected
building `building7` and five floors, after 18.705 seconds; the configured cache
lifetime was 300 seconds. All 32 scanned multi-chunk building objects retained
their identity, while all 36 scanned single-chunk objects were replaced. Only
the failing single-chunk object's recorded metadata changed.

The pinned source and the actual shipped 8.4.8 bytecode both define
`MultiPos.SINGLE` as `(-1,-1,1,1)`. Native structure avoidance subtracts the two
sentinel offsets before distinguishing single and multi footprints. For a
single chunk this incorrectly moves the footprint one chunk east and south.
The resulting adjacent-area query extends two chunks from its own generation
center, outside the guaranteed reference area, and returns `UNKNOWN`. Native
planning deliberately does not cache that provisional result.

The correct 3x3 neighborhood of `(1,-167)` had no structure references. The
shifted neighborhood includes village references at `(3,-166)` and `(3,-165)`,
visible in the later capture centered on `(2,-166)`. A query from that later
region can resolve the shifted footprint and cache a non-city classification.
The exact subsequent planner caller is not recorded, so that call sequence is
an inference; the sentinel arithmetic, available references, unchanged original
object and single-only replacement pattern are directly observed.

The compatibility correction normalizes only the two sentinel offsets used by
that native method. It keeps the original `MultiPos` object and single/multi
classification, the configured avoidance rules and all reference availability
checks. It applies only to the reviewed native version in an active surveyed
country-city overworld. Schema-1 worlds, disabled city worlds and unrelated
native profiles retain their existing behavior. It requests no additional
chunks, makes no native planning queries and adds no random draws. Correcting
the footprint does not itself establish cross-order block equality.

Native regressions call the transformed classifier with isolated, bounded
structure-reference chunks. They require correct west/north adjacency, direct
avoidance and empty-neighborhood results, preserve unknown results for missing
references, and cover the unchanged legacy and shared multi-building paths.
The local optional-runtime suite passed all 366 native tests with this correction;
the same rendered seeds must still be rerun before claiming their failures fixed.

Seed 3's two worlds completed all 196 requests and 196 scans with equal native
snapshot metadata, but the full-height comparison still failed. The reverse
world's successful-write trace records 154 light gray terracotta replacements
by `minecraft:rooted_azalea_tree` inside `library10` at `(-166,-7)`, and five
light blue glass pane replacements by red mushroom blocks during
`minecraft:dark_forest_vegetation` inside `building8` at `(-172,-4)`. The
forward world has neither transition. Seed 23 also records forest rocks
replacing 18 cyan terracotta blocks at Y=75–108 in `shopping10` at `(-2,-167)`;
its native ground is Y=71. All three building chunks had empty existing
structure references throughout their captured 3x3 neighborhoods. These
observations confirm actual biome-feature writes over construction materials
inside native buildings. The observer also sees ordinary
structure construction, so its complete write count is not a city-damage count.
Protecting city materials from later decoration and the separate city-disabled
ore/order differences remain unresolved; neither is waived by this correction.

Nine sampled points can miss narrow rivers, ridges and caves. Raw-noise cut/fill
estimates do not measure actual earthwork volumes. Complete foundation support,
shorelines, slopes, native structure conflicts and adjacent terrain smoothing
still need broader generated-terrain acceptance. Intercity roads, transport,
furniture and civilian facilities remain later roadmap work.
