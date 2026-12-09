# Construction-context discovery correction

The regional metadata survey now includes `ConstructionContext` in its existing context allowlist. This corrects an omitted source of original completed parking and store lots. **No viable geography or successful regional delivery is established by this change.** No updated discovery execution or native qualification was run for this correction.

## Pinned original evidence

The [provider lock](../../../addon/modern-city-dependencies.lock.json) pins CityWorld 7.3.1, source revision `96353dc12247ed15cefcc4385f59e9b03e29149c`, and `cityworld-7.3.1-mc1.21.1.jar` with SHA-256:

```text
7997840cd9cd786730a665059cc59397d0f5a5d82aa486881d05fd5320cf2ada
```

Read-only hashing confirmed that exact runtime JAR, also recorded in the [regional-10 source manifest](../regional-native-d2771e8/regional-food-source.json.gz). Python classfile inspection, without starting a JVM, confirmed that `me.daddychurchill.CityWorld.Context.ConstructionContext` extends `UrbanContext` and declares only its constructor: it does not override `getBackfillLot()` or `getBuilding()`.

The retained original source at that pinned revision supplies the behavior:

- `Context/ConstructionContext.java` sets `oddsOfUnfinishedBuildings` to `Odds.oddsVeryLikely`; `Support/Odds.java` defines that value as `2.0 / 3.0`.
- `Context/UrbanContext.java#getBackfillLot` selects unfinished construction on that branch and otherwise calls the inherited `getBuilding`.
- `UrbanContext#getBuilding` can create an original `ParkingLot` under its existing modern-style, enabled-car-park and road-frontage conditions. Its completed-building choices also include `StoreBuildingLot`.

The context therefore describes a mixed district, not an assertion that every returned lot is unfinished. The correction changes only the [survey allowlist and its comment](../../../addon/src/cityRegionalFoodTest/java/com/huntersandgates/test/city/NativeRegionalFoodScenePlanner.java).

## Already discovered but excluded maps

The [regional-10 report](../regional-native-d2771e8/regional-food-fresh.json), under `observations.metadata_scene_selection.cached_city_survey.map_observations`, records:

| Cached city rank | City center | Map origin in chunks | Original road count | Previous sampling |
| ---: | --- | --- | ---: | --- |
| 1 | `(4496,71,-2608)` | `(270,-170)` | 24 | Center only; cell survey excluded |
| 2 | `(1296,65,-784)` | `(80,-60)` | 23 | Center only; cell survey excluded |

Their observed center cells were `(275,-165)`, an `UnfinishedBuildingLot` at shared query 33, and `(85,-55)`, an `OfficeBuildingLot` at shared query 40. No parking or qualifying store in either map is inferred from those observations.

## Unchanged bounds and admissions

The two maps join the existing round-robin cell survey. They do not receive another query allowance. The saved survey used 25 cached-site reads plus 743 lot observations, reaching the original shared survey cut of 768. That same cut reserves 256 of the unchanged 1,024 total queries for selected-city discovery.

The single 120-second deadline, seed 9, anchor `(4096,0,0)`, discovery radius 4,096, lot-search radius 512, 16-lot limits, 64-case/origin limits, 144-chunk physical ledger and 24-block external-walk limits remain unchanged.

Endpoint selection still requires actual non-schematic `ParkingLot` records and actual `StoreBuildingLot` records marked as shops. Construction shells and unknown cells gain no qualification. Original road adjacency, native endpoint observation, protected volumes, route checks, the complete normal 19-site Food preflight and append-only physical scene accounting remain mandatory.

The [saved-world rejection analysis](../regional-native-d2771e8/scene-analysis/README.md) still rejects all 48 evaluated regional-10 translations. Further original observations are needed to determine whether the newly surveyed maps add a different eligible pair; full physical admission is still needed to establish a usable scene.
