# Phase 4.1 city acceptance record

**Status: pending exact-source hosted verification.** This is the acceptance
record template for the implemented country-city terrain and construction policy.
It does not mark Phase 4.1 complete. Populate the source, run, artifact and observed
metric fields below from the same tested revision before changing that status.
Earlier results remain tied to their own sources in
[PHASE4_CITY_VERIFICATION.md](PHASE4_CITY_VERIFICATION.md) and
[CITY_TERRAIN_POLICY.md](CITY_TERRAIN_POLICY.md).

The implementation is described in
[CITY_GENERATION_POLICY.md](CITY_GENERATION_POLICY.md): new opt-in worlds use
schema 3 and `canonical_native_city_v1`, while the saved terrain survey remains
`sampled_native_grade_v1`. The reviewed runtime is Minecraft `1.21.1`, NeoForge
`21.1.259`, Java 21 and Lost Cities `1.21-8.4.8`, with the other dependencies and
overrides verified from the tested repository's lock file.

## Exact-source evidence ledger

| Record | Value |
| --- | --- |
| Full tested commit SHA | Pending |
| Workflow run URL and run ID | Pending |
| Workflow event and actual checked-out source | Pending |
| Test completion time, UTC | Pending |
| Pinned dependency/override verification | Pending |
| Python, Java unit and native test results | Pending; use final XML/reports, not an earlier local count |
| Production JAR identity and test-class exclusion | Pending |
| Acceptance decision and remaining items | Pending |

| Required evidence | Exact-source artifact name | Artifact ID, checksum and result |
| --- | --- | --- |
| Native city regressions, calibration and seed-9 save/rejoin | `huntersgates-rendered-cities-${sha}` | Pending |
| Seed-3 independent-world comparison | `huntersgates-city-order-3-${sha}` | Pending |
| Seed-23 independent-world comparison | `huntersgates-city-order-23-${sha}` | Pending |
| Core/native/optional-absence results | `huntersgates-test-results-${sha}` | Pending |
| Baseline rendered client | `huntersgates-rendered-client-${sha}` | Pending |
| First-party addon JAR | `huntersgates-${sha}` | Pending |

Record the complete SHA rather than a branch name. A pull-request merge source and
its branch tip are distinct sources. Retain the original result JSON, native XML,
PNG files and validator result for each artifact. A diagnostic summary or a
city-disabled order control cannot override a failed city acceptance gate.

## Requirement matrix

Every row is pending source-specific evidence until this record is completed.

| Requirement | Implemented evidence mechanism | Acceptance to record |
| --- | --- | --- |
| Country identity, occupancy and placement | Full-chunk country bounds; saved city identities; bounded native terrain sampling, admission and nearby relocation | Native sampling/calibration tests; reconstructed saved geography; actual seed-9 relocation; outside-footprint sample remains non-city |
| Modern native buildings and local streets | Owned profile, native parts/palettes, disabled decay and unintended extra routes/cities | Real capital/regional building and street block samples, native metadata, required screenshots and unchanged physical representative thresholds |
| Foundations over caves or fluids | Original CARVERS anchor masks, captured native bottom planes, downward support preflight and stone-brick gap filling | Native foundation regressions and complete final floor-to-anchor continuity throughout every selected protected footprint |
| Slopes and neighboring terrain | Actual native slope-part output; complete protected footprint plus one-chunk rim scan | Actual floor ranges, local and chunk-join steps, clearance, cut/fill and water metrics; describe only the generated cases present in the artifacts |
| Native structure conflicts | Centered SINGLE correction and immutable complete-footprint reference oracle; actual configured structure list | Native village/multi/configured mansion/outpost regressions; actual-world reference and exclusion rows where present; excluded chunks receive no foundation claim |
| Independent generation orders | Canonical native FEATURES writers with held publication and unchanged fixture request order | Both strict seed-3 and seed-23 pairs pass all 98 full-height comparisons and exactly 196 explicit FULL requests per pair |
| Save/rejoin and legacy isolation | Saved schema/policy/domain identity; no rejoin resurvey; schema-1/2 retain their policies | Seed-9 real save/close/reopen, unchanged saved/sample facts and four city support rereads; native legacy and malformed-data tests |
| Failure and shutdown behavior | Scoped propagation beyond native exception swallowing, held in-flight claims and persistent generation quarantine | Native failure/lifecycle/quarantine tests; normal client shutdown; no false FEATURES completion or reuse of failed partial CARVERS terrain |
| Optional runtime and pack boundaries | Exact-version adapter, default-off creation choice, new-world-only authorization and absent-runtime guards | Native city-enabled and city-absent runs, Society-absent run, baseline client, and production JAR exclusion of all test diagnostics |

Representative native test names, grouped by purpose:

- Sampling and placement: `nativePairedHeightsAreRepeatableWithoutChunkRequests`,
  `liveFactoryAndUnknownSubclassNeverInventSupportedGeneration`,
  `recordsFixedSeedTerrainCalibrationWithoutGeneratingWorldChunks`,
  `compressedSurveyRetainsMovedReadyAndRejectedSitesWithoutResampling`.
- Original-ground support: `cavityAndFloodedUndersidesGainSupportWithoutFillingTheBasement`,
  `nativePadsAndIncomingFeatureRocksCannotMasqueradeAsOriginalTerrain`,
  `missingAnchorFailsBeforeAnyIsolatedPadCanBeWritten`,
  `actualSlopedStreetPlanesAndTheirAnchorsStayProtected`,
  `buildHeightAndBlockEntitiesBoundTheSupportPrimitive`.
- Structure rules: `singleChunkUsesCenteredReferencesOnlyForSurveyedWorlds`,
  `wholeNativeFootprintWaitsForCompleteFactsAndSurvivesCompressedReload`,
  `configuredMansionAndOutpostUseActualListAndRejectChangedConfiguration`,
  `configuredStructureAdjacencyAndFlatteningKeepNativeRules`.
- Lifecycle and failures: `outsideApproachOrdersBothDomainsHoldsPublicationAndDrainsOrCancelsSafely`,
  `caughtNativeConstructionFailureCannotCompleteFeatures`,
  `nestedSelectorsCannotSwallowOrReplaceTheFirstOwnedConstructionFailure`,
  `firstWriterStillAtCarversIsBlockedAfterCompressedRejoin`,
  `malformedAndFutureQuarantineRemainExactAndCannotBeCleared`.
- Legacy and activation: `loadingLegacyWorldsNeverSelectsTheNewGenerationPolicy`,
  `legacyOutsideAndNestedInvocationsCannotAcquireFoundationOwnership`,
  `existingWorldRejectsBindingWithoutChangingNativeOrCountryState`,
  `creationReadinessAndCancellationNeverChangeNativeSelections`.

These names identify evidence to inspect; their presence in source is not a pass.

## Unchanged rendered acceptance gates

### Seed 9: actual creation, generation, save and rejoin

The smoke creates a normal-noise world with one 1,024-block country and one
regional site. The fixed seed is 9. It must retain the actual creation-UI choice,
naturally admitted capital/regional sites, building and clear paved-street
representatives, the outside-footprint check, and all four original screenshots.
No test geometry is placed to manufacture those examples.

The fixture must save and close the real integrated server, reopen the same world,
and preserve its native profile, country geometry, terrain decisions, generation
policy and existing sampled block hashes. Rejoin must not resurvey terrain. The
four already-existing city FULL rereads also repeat the floor-to-anchor support
proof; the outside reread does not acquire city support. Physical auditing adds
no FULL request or ticket. Record the actual request count against the unchanged
104-request bound, not as a target count to be filled.

### Seeds 3 and 23: genuinely independent world pairs

Each audit uses one 8,192-block country with eight logical regional sites and
selects the lowest two naturally admitted regional IDs. The required seeds remain
3 and 23. Each world requests the same fixed two seven-by-seven regional manifests:
98 explicit FULL requests per world, 196 per pair. The reverse world reverses
every request, and native events must independently show reversed regional
discovery. The player stays away until generation and scans finish. Targets must
be cold; worlds, save folders and native provider identities must be distinct.

All 98 complete build-height block-registry-ID hashes, block-count maps and native
metadata must agree. Mutable block-state properties are outside that existing
hash definition. Physical building/street representatives, exact request counts,
native event coverage, six bound screenshots, ticket release and old-world
cleanup remain required. No removed chunk, substituted seed, reordered test
request list or approximate comparison may turn a failed pair into acceptance.

The physical audit adds complete selected protected domains, including merged
peers, and their one-chunk writer rim. It does not enlarge the fixed 98-chunk FULL
request manifest. Production prerequisite generation is separate work and is
reported by coordinator counters.

## Original-anchor and physical-output evidence

`CityFoundations.prepare` captures dry, full, sturdy anchor **positions** from
actual CARVERS chunks before every FEATURES operation. The masks retain no chunk
or world references. Native cellar bottom heights come from the original getter
call; slope planes come from the actual selected and rotated native part.

A later solid pad, rock or log cannot masquerade as original terrain. Support
preserves such solids and fills intervening non-bearing gaps until a surviving
original anchor is reached. Natural cave roofs can be anchors; a continuous
bedrock connection is not required. Floors and intended cellar space above them
remain intact. Missing anchors and non-bearing block entities reject the complete
preflight before support writes begin.

For each protected chunk, `physical_city_output` must retain all 256 native floor
and original anchor heights, with matching absence masks, valid build bounds and
correct support counts. The anchor's registry identity is captured at native
construction completion; this is distinct from its older CARVERS position
provenance. The final scan checks the actual floor, every intervening support
block and that retained anchor identity after all selected writer batches finish.
Later native, natural or structure writes cannot be hidden by the initial fill's
success. Rejoin repeats that predicate using plain retained metadata and the
existing FULL results.

The independent Python validator reconstructs protected and rim coordinates from
validated saved geography/admission, checks all column masks and ranges, and
recomputes support totals and grade accounting. The in-game predicate establishes
the block-shape/fluid checks; Python does not load a Minecraft world. Executable
negative controls share the final/rejoin predicate and reject hidden air/fluid
gaps, removed floors, changed anchors and invalid bounds.

### Reading the terrain and rim metrics

The baseline is actual pre-FEATURES CARVERS terrain, not the nine sampled survey
heights. Final surface metrics use the highest dry full sturdy block excluding
leaves/logs and report fluid above it. Within a building chunk, the highest solid
surface can be its roof. `maximum_raise` there is therefore not a landscaping fill
volume. An aggregate city-floor/exterior step can compare a building's lowest
cellar floor with exterior ground; it is not automatically an above-ground cliff.
Street-floor ranges and street-to-street joins are reported separately.

Retain the actual min/max grade, clearance, cut/raise, rim and water measurements.
Parks, stairs, structures and city boundaries do not share one universal flatness
threshold. These observations do not establish a connected road graph or vehicle
driveability. Record the coordinates and images of the cases used in the final
acceptance explanation rather than interpreting every nonzero step as a defect.

| Observed metric/case | Seed 9 | Seed 3 pair | Seed 23 pair |
| --- | --- | --- | --- |
| Protected/rim chunks and supported columns | Pending | Pending | Pending |
| New foundation blocks and replaced fluids | Pending | Pending | Pending |
| Original CARVERS surface-water columns, separated into city/rim | Pending | Pending | Pending |
| Actual street grades and join ranges | Pending | Pending | Pending |
| Native structure references/excluded construction | Pending | Pending | Pending |
| Named representative coordinates and screenshots | Pending | Pending | Pending |

## Coast and river contract

The placement policy handles sampled open water conservatively: all nine sampled
ocean-floor and surface heights must agree. A sampled wet candidate is rejected
or moved to the first valid nearby candidate; no unsuitable fallback is admitted.
If all bounded candidates fail, the site remains in country records with physical
city generation off. The policy does not promise an admitted coastal or river city,
or a broader search for every suitable location in a country.

The nine-point screen can miss narrow unsampled water or underground cavities.
Actual native construction then uses the original-anchor support contract, with
real-block fluid/cavity regressions and final physical scans checking its output.
Native neighboring-terrain changes and water at the rim are measured explicitly.
This is the implemented contract for Phase 4.1; bridge/tunnel routing and road
crossings remain later transportation work.

Do not call final wet-surface counts a coastline or river: native park fountains
can produce them. Original CARVERS wet columns distinguish preexisting surface
water, but still do not name its geographical type. After the hosted runs, record
whether an actual narrow-water/shoreline case occurred and identify its coordinates
before making that narrower claim. A dry result may validate conservative
admission and foundation mechanisms without establishing an admitted waterfront
showcase. Add a bounded representative case only if a claimed physical condition
is absent from the required evidence; retain the strict seed-3/23 fixtures.

## Legacy, activation, failure and pack boundaries

Physical cities default to Off and require an exact new-world path/owner handoff
with the supported optional runtime. Existing worlds have no retrofit switch.
Schema-1 worlds retain their original activation/geometry behavior; schema-2
worlds retain their survey and generation behavior. They do not silently select
the new coordinator or foundations. Unknown generators remain unsupported and
unadmitted. Foreign dimensions/profiles and distant terrain retain their native
paths.

The owned profile uses native modern building/style assets and local streets,
with decay, unwanted random city occupancy, highways and railways disabled. The
structure oracle reads the actual configured avoidance list despite the pinned
native cache defect, without repairing that global cache for legacy worlds.

A failed native writer can leave changed blocks while its status is still
CARVERS. Its first failure is therefore recorded before native claims/tickets
are released. The persistent quarantine guard refuses schema-3 world loading
before normal FEATURES can reinterpret such partial terrain as a fresh baseline.
Malformed, unknown or unreadable quarantine data is preserved and blocks reuse.
There is no automatic retry, clearing or repair path. Region files and separate
SavedData files do not form an atomic crash-recovery transaction; this policy does
not claim otherwise.

Watchdogs and physical-recording diagnostics exist only in the explicit disposable
client fixture. Their thread diagnostics are bounded, and timeout results remain
failed. Neither their classes nor process termination belong in the production
addon JAR.

The active managed pack is `0.5.0-alpha.3`, including the separately verified civic
UI release. Those activation and release pins are preserved. This city work remains
optional development: this acceptance does not activate Lost Cities in that pack,
publish a city release or certify later roads, vehicles, furniture, facilities,
railway or public-transport subphases. Those actions and scopes retain their own
authorization and acceptance gates.

## Reproduction

Use a clean checkout of the recorded source, Java 21, the repository Gradle wrapper
and a Linux rendering environment with Xvfb/software OpenGL. The canonical hosted
commands live in [city-client.yml](../.github/workflows/city-client.yml) and
[powers.yml](../.github/workflows/powers.yml). Dependency preparation verifies the
pinned files; it does not authorize bypassing a restricted environment's network
or display permissions.

From the repository root, bind local evidence to the checked-out commit:

```bash
git status --short
CITY_ACCEPTANCE_SOURCE="$(git rev-parse HEAD)"
export GITHUB_SHA="$CITY_ACCEPTANCE_SOURCE"
export LIBGL_ALWAYS_SOFTWARE=true
export ALSOFT_DRIVERS=null
python tools/fetch_addon_dependencies.py --full-pack
python -m unittest discover -s tests -v
```

Run unit, native, watchdog and final-column predicate checks:

```bash
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true test verifyCityFixtureWatchdog verifyCitySupportColumns jar runGameTestServer
cd ..
```

Retain `addon/build/test-results/test/`,
`addon/build/gametest-world/gametest-results.xml` and
`addon/build/gametest-world/terrain-evidence/terrain-calibration.json` before
another native run replaces the disposable directory. The optional-absence runs
use the same pinned dependency preparation but omit `cityRuntime`:

```bash
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer
cd ..
```

Retain each run's XML/log separately. Render seed 9 and apply its independent gate:

```bash
cd addon
timeout --signal=TERM --kill-after=30s 25m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true runCityClientSmoke
cd ..
python tools/verify_city_smoke.py --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

Run each independent seed in a separate clean checkout, as the CI matrix does, or
retain its complete evidence directory before launching the next seed. The audit
preparation task recreates `addon/build/city-audit-world` on every invocation.

```bash
cd addon
timeout --signal=TERM --kill-after=30s 30m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PcityAuditSeed=3 runCityTerrainAudit
cd ..
python tools/verify_city_terrain_audit.py --expected-seed 3 --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

```bash
cd addon
timeout --signal=TERM --kill-after=30s 30m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PcityAuditSeed=23 runCityTerrainAudit
cd ..
python tools/verify_city_terrain_audit.py --expected-seed 23 --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

For downloaded artifacts, use the verifier from their recorded source:

```bash
python tools/verify_city_smoke.py --evidence /absolute/path/to/seed9-artifact --expected-source FULL_TESTED_COMMIT_SHA
python tools/verify_city_terrain_audit.py --evidence /absolute/path/to/seed3-artifact --expected-seed 3 --expected-source FULL_TESTED_COMMIT_SHA
python tools/verify_city_terrain_audit.py --evidence /absolute/path/to/seed23-artifact --expected-seed 23 --expected-source FULL_TESTED_COMMIT_SHA
```

`--collect-only` retains diagnostics without granting acceptance. Preserve a failed
JSON and any `diagnostic-watchdog*.txt`; do not replace them with a later partial
or running result. Original screenshots support recorded generated examples, not
a claim of human physical-input playtesting or final visual approval.
