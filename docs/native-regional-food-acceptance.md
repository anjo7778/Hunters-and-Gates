# Original-owner regional Food acceptance

This opt-in profile observes the original native regional route in an ordinary
dedicated CityWorld server. It is separate from the existing local Food,
parking, storefront, packaged parking and GameTest acceptance profiles.

## Qualification scope

The fixture requests one bounded 144-chunk scene from the original CityWorld
generator and observes at most 64 native parking candidates. It commissions
two actual parking endpoints and one actual retail endpoint through their
original commissioning APIs. The original Food command must then construct
and commission all 19 normal district sites, including their real equipment,
counters, employees and finite production inputs. A failed placement
preflight is a failed qualification; the fixture does not clear the city or
replace the district with a warehouse-only NBT record.

Scene selection first reads at most 16 original parking lots and 16 original
storefront lots within the existing 512-block native metadata search. At most
64 source-side cases and one shared 1,024-query allowance for cached city-site
reads and additional original lot lookups rank complete normal district
footprints, preferring native nature lots over occupied lots. The
report retains these scores and the selected scene. Metadata grants no
construction or transport approval. A small, declared physical endpoint and
road probe is loaded first; every probed chunk remains charged to the same
144-chunk ledger. The measured endpoints then determine the complete scene,
and the unchanged original physical preflight remains mandatory. Source and
destination pairs are visited diagonally so the fixed case budget reaches
each source before additional variants of an earlier pair. No generated
building, road or terrain is cleared by this search.

The current search uses seed 9 and the fixed anchor `(4096, 0, 0)`, with the
same 4,096-block nearest-city radius and 120-second discovery budget. After
that one original discovery call returns, the fixture reads only its already
cached `CitySites.knownVerdictAt` results. Unknown and refused cells remain
unknown and refused; this step never judges another site or loads a chunk.
Actual accepted centers inside the same discovery circle are ordered by
squared distance from the anchor, then X and Z. The next scene uses zero-based
rank 1. If no second cached accepted center exists, the fixture records that
failure without another discovery call. Its Y coordinate is the original
site level plus one, matching the original nearest-city API.

The report preserves every cache read, including misses and original refusal
reasons, the ordered accepted sites, selected rank and center, and the
original nearest center. Both cached reads and later `lotAt` calls consume
the same 1,024-query allowance. Only one original 16-result parking query
within 512 blocks and one original 16-result storefront query around that
parking cluster are then made. The seed, anchor, physical scene bounds and
original generated blocks remain unchanged.

The same 144 chunks must also contain the original navigation search regions.
Both short-walk adapters require 40 blocks around the actual body and eight
around its actual target; the external walk remains limited to 24 blocks.
After observing the real service points, storefront doorway and native road,
allocation includes the complete normal district and the original driver's
waypoint corridors, plus the measured first and last mile. Their exact chunk
union may be nonsquare. An unknown 24-block detour is not added to every side
before any endpoint has been measured.

Every initial probe remains in this union. A scoped read-only observation of
original chunk queries also charges failed searches and already loaded neighbor
chunks, including queries that return unavailable. Required chunks and deterministic
spare chunks are added to the ledger until it contains exactly 144 distinct
chunks, then the ledger is frozen before commissioning or delivery. A candidate
whose retained union exceeds 144 is rejected. The observer checks the actual
body, current native target and remaining native path against the frozen scene
on each delivery tick; an uncovered path fails instead of requesting another
chunk. The report records the charged probes, required union, frozen state and
unchanged 40/8 radii. Native road footprint accounting uses only actually
measured surface columns, without inventing longitudinal endpoint caps. The
same frozen union also includes the original vehicle's four-block loaded-ahead
search, and each carrier tick checks its actual body and original look-ahead
target against that scene. The cold process reloads the same declared chunks.

A read-only test observation records the original full-layout approval before
bootstrap, while the original placement cursor is complete and all original
businesses are still absent. It never changes the approval. After opening,
the observer requires all 19 original businesses and their physical equipment.
Legitimate crop founders are therefore not mistaken for precommission damage.

The receiving employee is an explicitly declared original CityLife household
and employment fixture. Original CityLife creates the living employee body,
processes its work and pays its wage before enrollment. This profile does not
qualify automatic city population generation or conversion of CityWorld's
own shopkeepers into CityLife employees.

Each delivery must retain the original Food shipment, its original warehouse
driver, the original destination employee, one canonical paid business
freight ticket and the actual original Automobility carrier. The observer
requires the driver's physical first mile and return, measured truck travel,
the receiver's physical parking visit and store return, the original City
receipt, the Food acknowledgement and durable ticket retirement. It never
advances shipment phases or supplies a Boolean arrival result.

Additional read-only observations at the actual successful loading and arrival
callbacks record the original body, ticket, vehicle, native saved generation,
horizontal speed and measured distance to the original berth. The same
generation must survive both callbacks, and each handoff requires speed below
0.08 and a berth distance no greater than four blocks.

Two completed deliveries are followed by a third actual truck departure.
Placing one chest in the destination's previously empty service headroom
closes the real endpoint. The stopped original ticket, fare, cargo, elapsed
time and vehicle identity must remain stable for 40 native ticks. The server
then stops normally with its original world and owners intact. A distinct
dedicated process verifies the stopped owner bytes before loading, observes
the same physical closure for another 40 ticks, restores the exact original
air block and waits for the same ticket to finish and retire. This closure
scenario does not claim to qualify accident towing or a replacement carrier.

The source driver must have physically returned and settled at its dock before
the stopped closure checkpoint. CityLife's original transient employee view
is separately observed at the actual `createView` return after reopening. Its
UUID and publication point must match the original saved integer cell, and
only one such body may exist. The native cell-center publication earns no
movement credit; subsequent motion keeps the same strict per-tick bound.
The receiver must then complete the actual parking and storefront walk. The
fixture waits at most 400 loaded ticks for the original runtime to publish
the body, without creating or relocating one itself.

Construction can declare a three-block pedestrian step in clear, supported
space outside the native parking/store volumes. The exact positions and
before/after block identities are recorded. Runtime navigation cannot build
or repair that connection. Native parking, road and storefront volumes remain
owned by the original generator.

## Run

Prepare the repository's exact managed dependencies and original CityWorld
provider dependencies using the existing fetch tools. Use JDK 21 and the
pinned Gradle wrapper. Commit the source before recording native evidence.

```bash
python3 tools/fetch_addon_dependencies.py --full-pack
python3 tools/fetch_city_provider_dependencies.py
export GITHUB_SHA="$(git rev-parse HEAD)"
export CI=true
cd addon
./gradlew --no-daemon --console=plain \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PcityProviderPreview=true -PcityPreviewRun=regional-01 \
  runCityRegionalFoodNative
./gradlew --no-daemon --console=plain \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PcityProviderPreview=true -PcityPreviewRun=regional-01 \
  runCityRegionalFoodNativeReopen
cd ..
python3 tools/verify_native_regional_food.py \
  --directory addon/build/city-regional-food-native-regional-01 \
  --expected-source "$GITHUB_SHA"
```

`CI=true` selects the pinned ModDevGradle plugin's original binary-patched
Minecraft build path, as it does in GitHub Actions. It changes no dependency
pin or runtime acceptance condition. Each native process retains the existing
20-minute bound; each observed shipment has a 4,000-tick movement bound.
Choose a new `cityPreviewRun` for another fresh scene. Preparation refuses to
replace an existing world or evidence directory.

## Evidence and rejection controls

`regional-food-source.json` binds the exact source files, real compiled
classes/resources and pinned runtime artifacts. Process reports retain the
observed entity identities, movement totals, causal event ticks, physical
closure and original checkpoint receipts. Stopped reports hash the original
Food, Society, infrastructure, player and entity-region files and retain
byte-for-byte copies of the three original saved owners. The independent
checker reads those actual NBT owners, reconstructs the canonical freight
manifest and checks the separate-process continuity.

A failed qualification records the original owners that actually existed at
normal stop and lists any owners not yet created. This preserves a useful
failure receipt when site selection fails before infrastructure commissioning.
A passed qualification still requires every original owner and all three
checkpoint copies. A normal server exit or successful Gradle task alone is
not a native acceptance pass.

Failed endpoint selection reports its furthest observed rejection stage:
native road, measured last-mile distance, protected native footprint, or
scene-union budget. It retains every category's counts and distinguishes
explicitly loaded chunks from charged query coordinates. An earlier road or
door-distance failure is not labeled as a scene-capacity failure.

The Python tests in `tests/test_native_regional_food.py` are rejection
controls for the checker. Their synthetic dictionaries are never native
delivery evidence. A native pass requires both actual dedicated processes
and the independent verifier to succeed on their unchanged original files.
