# Original mall-parking discovery correction

The regional survey omitted a second original producer of `ParkingLot`
objects: the mall pre-pass in `NeighborhoodContext`, `FarmContext`, and
`OutlandContext`. The planner now checks those road-bearing maps with the
original public `Mall.couldStandNear` predicate and surveys their cells only
when that predicate returns true. Every predicate call consumes one of the
existing shared metadata observations.

**This correction establishes no new parking pair, clear Food footprint, or
successful regional journey.** The current retained diagnostic still selects
the blocked regional-10 pair. The corrected selector needs a new bounded
metadata-only observation before any physical retry is justified.

## Pinned original evidence

The [provider lock](../../../addon/modern-city-dependencies.lock.json) pins
CityWorld 7.3.1 at source revision
`96353dc12247ed15cefcc4385f59e9b03e29149c`. Read-only hashing confirmed the
runtime JAR `cityworld-7.3.1-mc1.21.1.jar` has SHA-256:

```text
7997840cd9cd786730a665059cc59397d0f5a5d82aa486881d05fd5320cf2ada
```

The retained original source at that revision shows:

- Each of `Context/NeighborhoodContext.java`, `Context/FarmContext.java`, and
  `Context/OutlandContext.java` calls `Mall.place(generator, platmap)` before
  its ordinary backfill.
- `Plats/Urban/Mall.java#place` creates actual `ParkingLot` objects around a
  fitting original mall. It retains the two-ring parking area only where its
  lots connect to an original road. A parking lot connected through another
  parking lot does not necessarily have its own road frontage.
- `Mall.couldStandNear(CityWorldGenerator,int,int)` checks original modern
  style, enabled buildings, enabled malls, and the original deterministic
  nominee for a region of 4 by 4 platmaps. It asks for no lot plan or blocks.
- `Mall.nominated` uses a fresh `Odds` returned by
  `ShapeProvider.getMacroOddsGeneratorAt`; it does not advance a shared
  generation stream. The predicate does not call `Mall.place`, increment its
  placement counters, or approve its later dice, shape, terrain, and road
  checks.
- `CityWorldAPI.nearestCity` has already initialized the same original
  context through `CityWorldChunkGenerator.getContext(level)` before this
  survey starts.

Python classfile inspection of the pinned JAR, without a JVM, confirmed the
three context classes' references to `Mall.place`, and these public APIs:

```text
Mall.couldStandNear:
  public static (Lme/daddychurchill/CityWorld/CityWorldGenerator;II)Z
CityWorldChunkGenerator.getContext:
  public (Lnet/minecraft/world/level/LevelHeightAccessor;)Lme/daddychurchill/CityWorld/CityWorldGenerator;
```

The existing [provider predicates](../../../addon/src/cityProvider/java/com/huntersandgates/cityprovider/CityWorldProvider.java)
already recognize a mall's `ParkingLot` by the same non-road, non-schematic
native type as a district parking lot. They continue to reject `MallLot` as
an individual storefront. The receiving store still must be an actual
`StoreBuildingLot` classified as a shop. Native parking observation still
requires a cardinal original road, supported service/connector/berth geometry,
and all its original physical checks.

## Known maps previously excluded

The [873 metadata report](../regional-metadata-873b462/regional-food-metadata.json),
under `observations.metadata_scene_selection.cached_city_survey`, records
these ten road-bearing maps. Their nomination predicates were not observed
by that run; none is asserted to contain a mall or parking.

| Cached city rank | Context | Map origin, chunks | Original road count |
| ---: | --- | --- | ---: |
| 0 | Neighborhood | `(160,-50)` | 3 |
| 0 | Neighborhood | `(170,-40)` | 12 |
| 0 | Neighborhood | `(160,-30)` | 3 |
| 1 | Neighborhood | `(280,-160)` | 8 |
| 1 | Farm | `(270,-160)` | 7 |
| 2 | Neighborhood | `(70,-60)` | 19 |
| 3 | Neighborhood | `(80,60)` | 7 |
| 4 | Neighborhood | `(430,-70)` | 4 |
| 5 | Neighborhood | `(360,230)` | 9 |
| 5 | Neighborhood | `(360,220)` | 5 |

The existing map envelope and ordering are unchanged. The correction does
not survey every rural map or declare any unobserved road or parking lot.
Only original nominees among these already bounded maps can join the same
cell round robin.

## Accounting and expected coverage

The [planner change](../../../addon/src/cityRegionalFoodTest/java/com/huntersandgates/test/city/NativeRegionalFoodScenePlanner.java)
calls `spendQuery()` and increments `original_mall_nomination_reads` before
each predicate call. It records that call's `mall_nomination_shared_query`
and `original_mall_eligible` result in the map receipt, and checks the same
deadline after the original call. A map whose predicate cannot be read before
the shared survey cut is marked unread and receives no eligibility.

The accounting is now:

```text
additional_metadata_queries = cached_site_reads
                            + original_lot_metadata_queries
                            + original_mall_nomination_reads
```

If the existing 873 map inventory recurs, the correction adds ten charged
predicate reads. At the same inclusive 768 survey cut, 25 cached-site reads
and ten nomination reads would leave 733 lot observations instead of 743.
Any eligible nominated maps divide that finite lot allowance with the
existing eleven urban maps; they receive no extra per-map or per-city budget.
The actual future nomination results and coverage must come from the next
diagnostic, not from this arithmetic.

The shared 1,024-query limit and 256-query selected-city reserve, 120-second
deadline, seed 9, anchor `(4096,0,0)`, 4,096 discovery radius, 512 lot radius,
16-lot limits, 64-case/origin limits, 144 charged physical chunks, 24-block
external walks, original protected volumes, and full normal 19-site Food plan
are unchanged. Nature or rural metadata remains insufficient to establish
physical clearance.

## Validation and next gate

This record covers source/API inspection, exact pinned-JAR hashing, review of
the retained 873 observations, and static diff checks. No JVM, source build,
metadata execution, or physical native run was performed for this correction.
The next gate is the existing [metadata-only diagnostic](../../native-regional-food-metadata-diagnostic.md)
on a frozen source. It must show the charged predicate reads and any actual
new parking/road/store observations before a different physical scene can be
considered. The [48 saved regional-10 rejection witnesses](../regional-native-d2771e8/scene-analysis/README.md)
remain valid; this change supplies no reason to repeat those placements.
