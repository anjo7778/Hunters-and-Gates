# Native construction component checkpoint

The overhaul remains isolated on `feature/modern-city-overhaul`. This component does not certify a complete city, working passenger/cargo services, coastal infrastructure, visual quality or performance. Dev 005 remains the latest verified player preview.

## Actual implementation

The explicit source-verified CityWorld civilization v2 codec receives HG's existing country-aligned geometry and a frozen mask derived from the existing infrastructure, road construction and rail plans. These existing owners retain planning, saved identities, chunk completion, facility readiness and transportation. The mask reserves facility and transport space before native lot selection. One outer FEATURES transaction invokes the original construction writers; the legacy Lost Cities path retains its existing behavior.

Waterway admission obtains original Tellus block columns rather than substituting CityWorld's vanilla shaper. Its existing four-block water depth and seven-block overhead checks remain intact. Existing MTR depots receive only genuinely reachable public services; no connector is invented across rejected rail geometry. Routes without a connected existing depot remain unavailable and are counted in status.

The Countries creation screen reads the actual selected generator. The explicit native preset shows its city option as supplied by that world type and stages the corresponding exact-world infrastructure request. The real creation-widget audition at `21ec8067` applied four countries and reached the actual saved native owners; its full rendered run failed later during road selection, so it is not a completed visual gate.

## Verification

Runtime/source `b03f159b9a08476b115a9f71909c765a59bb5cce` passes 986 JVM tests with zero failures, errors or skips; main, optional-provider, native-test and client-test sources compile. A focused real MTR graph test at parent `c362fd81` verifies separated components, orphan-depot denial, original connected ordering and intermediate native reversal stops. This graph test is not physical train movement evidence.

Five real fresh-world construction checks and six actual same-world new-server reopen checks pass the independent reader. The first hospital uses six actual FULL chunks, 24 bed blocks, six door blocks and two rooms with actual standing clearance. Its original readiness transition and final native save are observed. Its exact block SHA-256 remains `311756dc7c4107ad366d89e140a8d7f98a732bf29dc6e74faa7b6182af238afa` after process replacement. Final HG saved-owner bytes are independently checked after native shutdown.

The fixture admits 19 of 32 political city sites and contains 589 planned facilities. Those are planning counts, not completed cities or facilities. It has zero admitted waterway connections and one planned passenger route without a connected depot. No coastal/shipping or complete rail-service claim follows from the hospital proof. Original raw dataset cache files are reused; these runs are not cold-download performance measurements.

Immutable evidence: `work/evidence/native-construction-b03-pair/receipt.json` and its fresh/reopen exports. The earlier passing single-run source is preserved separately at `work/evidence/native-construction-c362-first-pass`. The original failed vanilla-only water guard and disconnected-depot server crashes remain separately retained. Gradle returned zero for those crashes; missing/failed native evidence was correctly rejected.

The native GPL-3.0-only source recipe remains separate at `vendor/cityworld-construction/`. Native JAR SHA-256: `1b641ff22cef3292a579e0afd7add77f6ebbf0f8988f5c153ee10f54629605f9`. Earlier accepted terrain and civilization v1 recipes/previews remain intact.

## Native Roads correction under verification

The next native preview at `d593c7b2` identified an actual RoadLot with `naturePercent=0.85`. That number describes the larger native platmap, including its wilderness. The construction preview now selects from the original HG road reservations and still requires actual asphalt, body clearance and a native framebuffer. This physical check exposed a production integration omission: the full construction coordinator invoked the old concrete-only road-builder overload. The failed saved FULL chunk contains zero Roads blocks; the observation and original failure are retained.

The pending correction supplies the existing `RoadSurfacePalette` through the explicit provider planning boundary. Legacy providers retain their original material policy. The native full profile includes its Roads policy in the saved provider identity, so earlier concrete prototype worlds cannot silently switch materials on reload. Schema-two construction evidence additionally requires an actual full-layer Roads lane through the canonical committed FEATURES transaction, clear head space, and an identical sample after native save/reopen. At source `4b180d44`, all six fresh native checks and seven real new-process reopen checks pass. The original road sample is `roads:asphalt`, layers 16, at `[466918,71,-154798]`, with native lane clearance; the hospital block hash remains unchanged. Exact receipts and original final saved bytes are retained under `work/evidence/native-construction-roads-4b180d44-pair` and `native-construction-roads-4b180d44-fresh-saved-bytes`. This is component evidence, not full city or transport acceptance.

## Settlement footprint correction under verification

The full `4b180d44` client preview reached actual pavement and captured downtown, then correctly failed because it could not find an actual residence. The diagnostic-only `61d5a52b` replay reused that exact owned failed world. Its 64-block site bounding box contained 63 native nature lots, 12 road lots, five concrete lots and one flower farm, with zero housing lots. Its scoped diagnostic cannot pass the full fresh-creation verifier. Both failures and the actual frames remain preserved; the sparse downtown image is not accepted visual quality.

New full native worlds now select an explicit persisted settlement layout through the existing country owner: towns, cities or large cities. The default city layout requests 512-block capital cores and 320-block regional cores; smaller countries fit these cores to their actual existing country grid. Existing schema-one legacy worlds retain their 96/64 cores. New modern layouts use country schema two and the updated country packet codec; a malformed modern layout cannot silently load as legacy. The actual creation numeric controls preserve the chosen layout, and final handoff rechecks the decoded world type. No building, transport or population owner is replaced.

Eight new pure contracts cover generation/footprint bounds, legacy save loading, modern native save roundtrip, no silent layout downgrade, exact owner/world handoff, actual packet-codec roundtrip, and requested native street inputs at existing maximum owner limits. All 994 JVM tests pass. New native/rendered acceptance of these larger cores remains pending. Full-construction screenshots now wait for the native visible-section renderer to finish as well as actual loaded chunks.

## Generation-region biome correction under verification

The larger-core `3b2f956d` preview genuinely saved CITIES/512/320 and selected HighriseContext with nature fraction 0.05 at the earlier sparse location. It failed the original downtown capture deadline before providing a world framebuffer. The retained worker stack shows `RealBlocks.getBiomeHolder` requesting `ServerLevel.getBiome`, then joining a live chunk during the same FEATURES operation. Its region already contains the native prepared biome data. Evidence is preserved under `work/evidence/native-layout-3b2-generation-biome-stall`; this is not a successful city preview.

The full-construction adapter now wraps the four native RealBlocks biome lookups and the matching overgrowth helper to use their existing WorldGenRegion, including the native vertical city shift. The snow-height test uses the same actual world height. Calls outside a generation region retain the original method; ordinary/terrain-only profiles do not load these mixins. The frozen full-construction policy records this boundary so an older prototype cannot silently change its generation contract. Required injection counts fail startup if a pinned target is absent. Compilation passes, but actual native acceptance remains pending.

The `4b180d44` CI regression also exposed four older native fixture helpers reflecting the previous road-owner constructor. The helpers now explicitly pass the existing legacy palette; no production constructor overload, assertion relaxation or material change is added. Their targeted native rerun remains pending. The prior CI failures remain separate.

## Remaining gates

Full native rendered city/residence/rural/rejoin checks and actual larger-core native/save/reopen acceptance remain pending on this profile. Physical connected transport, full air/maritime requirements, NPC boarding/cargo, architectural quality, utilities/growth/reconstruction and workload/balance/performance acceptance remain required. The earlier f64 city CI run passes its city-specific jobs but its broader present-Society regression job retains two failures: native aircraft real entity-chunk IO readiness and an NPC night-vision wallet observation. No full overhaul or integration/main merge is claimed.
