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

The pending correction supplies the existing `RoadSurfacePalette` through the explicit provider planning boundary. Legacy providers retain their original material policy. The native full profile includes its Roads policy in the saved provider identity, so earlier concrete prototype worlds cannot silently switch materials on reload. Schema-two construction evidence additionally requires an actual full-layer Roads lane through the canonical committed FEATURES transaction, clear head space, and an identical sample after native save/reopen. This correction is not accepted until its native tests pass.

## Remaining gates

Full native rendered city/residence/rural/rejoin checks and the new actual Road-surface/save/reopen regression remain pending on this profile. Physical connected transport, full air/maritime requirements, NPC boarding/cargo, architectural quality, utilities/growth/reconstruction and workload/balance/performance acceptance remain required. The earlier f64 city CI run passes its city-specific jobs but its broader present-Society regression job retains two failures: native aircraft real entity-chunk IO readiness and an NPC night-vision wallet observation. No full overhaul or integration/main merge is claimed.
