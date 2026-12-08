# Generated-city food supply: remaining implementation and qualification

**Subsequent implementation:** [owner supplier enrollment](enrollment.md) now
provides production inspect/enroll commands. [Generated native storefront
registration](native-storefront-registration.md) now provides typed observed
shop receipts, persisted original Citylife ownership and physical readiness,
with normal dedicated-process reopen checks. Those additions resolve the two
implementation gaps identified below. They do not demonstrate a food delivery
to a generated store or ordinary full-food-district placement. The body below
remains the historical inspection of its explicitly named source.

This inspection is pinned to source `60c6eb788c10548dd23f230586fdbd39e3a3d96e` on draft PR #301. It examines production contracts and existing fixtures; **no generated placement or delivery was executed for this report**. The pilot remains disabled by default and serves only explicitly enrolled stores. Automatic enrollment, migration of existing stores, and world activation remain outside its scope.

## Three separate claims

| Claim | Current boundary | Required next evidence or implementation |
| --- | --- | --- |
| A commissioned source supplies a commissioned receiver | Covered by the documented local cycle and checkpoint-restart executions | Further recovery boundaries can use the established fixture |
| A commissioned source supplies a generated legacy modern-city receiver | The production mapping can admit an eligible original retail facility | Execute against the real generated plan, completion receipts, CityLife registration and physical doorway |
| A normally built food district supplies replacement CityWorld retail | The native infrastructure contract currently commissions parking only | Add a separately qualified native retail admission contract and resolve source placement/routing |

## Existing enrollment and route contracts

[`CityLifeState.bindFiniteFoodSupplier`](../../../addon/src/main/java/com/huntersandgates/citylife/CityLifeState.java) is a trusted, one-way enrollment operation. It retains stock and accounts and prevents an outage or restart from restoring abstract food generation. At the inspected source, its callers are tests; there is no production enrollment command. That is consistent with the explicit-enrollment pilot boundary and is not evidence of an automatic-enrollment regression.

[`NativeCitySupplyScheduler.localRoute`](../../../addon/src/main/java/com/huntersandgates/food/NativeCitySupplyScheduler.java) requires the published infrastructure fingerprint to match CityLife, and requires matching facility/property identity, kind, country and city. Receivers must be `SHOP`, `SUPERMARKET` or `RESTAURANT`. The supplier must be an original warehouse or agricultural center with one uniquely matching commissioned site, counter position and dimension.

The source dock and receiver door must be more than three and at most 24 blocks apart. Operational checks also require original infrastructure completion, ready source premises, walkable endpoints and the existing property/repair restrictions. [`FoodWorldActors`](../../../addon/src/main/java/com/huntersandgates/food/world/FoodWorldActors.java) additionally checks the original paid driver's physical docking, identity, state and loaded navigation region. These endpoint checks do not establish that a complete navigable path exists; an actual delivery must demonstrate it.

## Replacement CityWorld retail needs a new contract

[`InfrastructurePlan.nativeParking`](../../../addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructurePlan.java) constructs `PARKING` facilities. The native-plan constructor rejects non-parking entries. For a replacement-generator world, [`ModernWorldServer.loaded`](../../../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernWorldServer.java) restores that native parking contract and returns without activating legacy template infrastructure.

Finding a CityWorld shop's blocks or lot metadata therefore cannot enroll it through the current infrastructure owner. Native retail work would need to define and persist an observed retail identity, service doorway, physical readiness and matching CityLife property/business ownership. Its commissioning and restore rules must then make those exact endpoints available to the existing food mapping. This is separate implementation work; parking proof or a constructed test `SHOP` cannot stand in for it.

## Full food-district placement remains distinct

[`FoodSavedData.createPlan`](../../../addon/src/main/java/com/huntersandgates/food/FoodSavedData.java) includes all 19 business kinds. [`FoodRuntime.commission` and `buildPending`](../../../addon/src/main/java/com/huntersandgates/food/FoodRuntime.java) preflight and construct that complete district before normal one-time economy commissioning. [`FoodDistrictBuilder`](../../../addon/src/main/java/com/huntersandgates/food/world/FoodDistrictBuilder.java) refuses existing blocks, fluids, occupied interiors and unloaded construction areas.

The current [cycle fixture](../../../addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityFoodPilotGameTests.java) derives correct warehouse coordinates from the full plan but physically builds only the warehouse sub-plan, then decodes its declared district as commissioned. It also constructs and publishes the receiver's test infrastructure owner. Those declared setup actions do not qualify normal whole-district placement.

The fixed [`FoodDistrictPlan`](../../../addon/src/main/java/com/huntersandgates/food/world/FoodDistrictPlan.java) also exposes a placement constraint. Warehouse and agricultural-center docks are at origin-relative `(35, 1, 21)` and `(58, 1, 21)`. Their distance to the north service-lane boundary at `z = -5` is already 26 blocks, beyond the 24-block local route limit; the other exterior edges are farther. This geometry inference warrants a separate placement/routing design for an ordinary full district. It is not an executed placement failure or proof that every possible modified layout is impossible.

## Bounded generated-receiver qualification

The smallest credible next test should use the real legacy creation path demonstrated by [`RenderedModernWorldSmoke`](../../../addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java), retain its original infrastructure and CityLife owners, and select an actual generated retail facility. Bounded exploration should observe actual chunk completion as in [`ModernGenerationOrderProbe`](../../../addon/src/clientTest/java/com/huntersandgates/test/client/ModernGenerationOrderProbe.java), without replacing the published plan or manually marking completion.

An explicitly declared compact source fixture may be admitted only where original construction preflight and the unchanged local-route checks succeed. After normal CityLife registration, trusted test-only binding should save those original owners. Ordinary registered events must then demonstrate admission, walking, receipt, acknowledgement and return, with unchanged generated receiver geometry and conserved stock/payment.

That result would qualify one generated legacy receiver with a declared source fixture. Full food-district placement, replacement-provider retail, other terrain/seeds and regional freight would retain their separate boundaries. No generation policy or production enrollment is changed by this report.
