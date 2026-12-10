# Native provider road component acceptance

The `cityRoadTest` source set runs a normal dedicated server twice. Its new
`huntersgates_city_road_test:native_roads` preset uses the original CityWorld
generator in the **Overworld**, with the same furnished development settings as
the existing preview. `CityProviderServer` owns admission and its original
SavedData checkpoint. The fixture never installs a binding, changes a production
cache, or builds synthetic pavement.

This acceptance is separate from the unchanged provider component, layered-road
handling, full native gameplay, optional-mod absence, rendered travel and release
checks. Successful road evidence does not commission a facility, admit a paid
route, settle a ticket, or prove rail, aircraft or ferry integration.

## Exact source and process sequence

Commit the complete reviewed candidate and use its full checkout SHA as
`GITHUB_SHA`. The preparation script rejects a dirty source tree, missing actual
compiled classes/resources, changed provider binaries and reuse of a prior
disposable world. Choose a fresh `cityPreviewRun` label; retain failed saves and
receipts rather than overwriting them.

From `addon`, run these in separate Gradle invocations with the same source,
runtime flags and label:

```sh
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true -PcityProviderPreview=true -PcityPreviewRun=street-proof :runCityRoadNative
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true -PcityProviderPreview=true -PcityPreviewRun=street-proof :runCityRoadNativeReopen
```

Then, from the repository root:

```sh
python tools/verify_native_street_navigation.py --directory addon/build/city-road-native-street-proof --expected-source "$GITHUB_SHA"
```

The first process must complete and reach the real `ServerStoppedEvent`, with
both `level.dat` and the provider owner's checkpoint written. The second
preparation requires the same source tree, original runtime hashes and compiled
output bytes. Reopen must use another JVM process and session, restore the
provider through the actual save owner, and reconstruct exactly the original
route references and all retained lane samples from current native blocks.

## Physical checks

The fixture plans metadata through CityWorld's public API and explicitly loads
at most 49 native chunks during bounded setup. Its cold-query check requires
production route discovery to leave loaded-chunk and forced-ticket inventories
unchanged. It searches at most 96 endpoint pairs for an actual generated road
at least 48 blocks long, using the existing seven-column corridor limit. Missing
or unsuitable generated streets fail the component; no replacement road is built.

The fixture also reads original generated quartz crosswalk markings and stone
slab sidewalks within those same loaded road lots. The exact bound provider must
accept a physically clear marking, while the unbound asphalt-only reader still
rejects it. Original sidewalks must fail both the provider material predicate
and the bound physical road query. No marking or sidewalk is constructed for
these controls, and their positions and observations must survive the restart.

On an original asphalt column from the measured route, the fixture separately
reads CityWorld's unshifted lot level, the already cached native terrain-site
verdict and its actual nonzero shift. The provider hint must equal the native
lot level plus that shift. The receipt also preserves the native context level,
site level, center and reach. This check never calls a site planner to manufacture
the missing cache entry. It measures the original asphalt collision shape and
requires its physical top to equal both the production column observation and
the shared route height. The provider hint remains the anchor of the unchanged
four-block search window; it is not treated as the physical top. These original
metadata and physical measurements must remain identical after real restart.

The original Roads asphalt must support the shared `RoadVehicleRoute.Path` and
current native vehicle clearance. An actual chest above the road, removed
asphalt and a changed off-center sixteenth-height layer must each invalidate the
appropriate live query or exact restore. Only restoration of the original
block states can recover the original route identity. A mismatched provider
reference is rejected.

One original Automobility taxi then traverses the generated route using the
existing steering, projection and look-ahead functions. Its UUID, normal gravity,
per-tick motion, total travel and final braking are checked. After its initial
fixture placement, no actor relocation substitutes for driving. The existing
1,750-tick handling bound and less-than-two-block per-tick discontinuity check
are retained for this component. The fixture's vehicle and only its own temporary
chunk tickets are removed before normal shutdown.

The route references live in the **test receipt**, not in a new production ledger.
The proof establishes reconstruction of the existing path-reference format and
the original saved generator binding across a genuine process restart. Paid
passenger/freight recovery, authoritative endpoint permissions and actual service
dispatch require their own existing-owner acceptance.

## Retained evidence

Archive `city-road-*.json`, `city-road-native.marker` and bounded native logs from
the selected output directory. The whole disposable world remains locally
available for investigation. The verifier requires complete successful fresh and
reopen checks, matching source/world/binding/path identity, distinct processes,
actual stop checkpoints and completed continuous native movement. Unit tests for
the verifier are negative controls only and do not constitute native gameplay
evidence.
