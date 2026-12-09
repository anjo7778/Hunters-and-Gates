# Original native pedestrian stairs

Population05 at `cf2b5357e1be9dfb4fdf5b03dd0d458024346433` observed the
same original house after the half-step correction, then refused the courthouse.
Its [retained evidence](verification/native-population-cf2b5357/README.md) records
the actual doorway, original block states and all nine eligible government lots
already inside the143-chunk scene. Every exterior civic doorway used native
stairs. The old single-cuboid column representation could not describe those
approaches. No household or civic property was admitted by that failed run.

## Bounded physical representation

`NativeStorefrontObservation.Reader` continues to establish the original loaded
lot, exact provider identity, country, border, adjacent road lot, allowed
material and256-column budget. The physical column subroutine first performs
both existing flat scans in their original order, including the original
fluid/block-entity breaks, shape/headroom checks and receipt serialization.
Every successful old flat choice returns before the stair branch runs.

Only an otherwise unobserved column may use `NativePedestrianSupport`. It
accepts a registered vanilla-namespace `StairBlock` with all of these facts:

- Bottom half, straight shape, dry and not waterlogged.
- No block entity and the same two empty headroom cells.
- Actual native collision shape exactly equal to a full lower half plus the
  facing-side upper half. A bounding-box maximum alone is insufficient.
- Original `WalkNodeEvaluator.getFloorLevel(BlockGetter, BlockPos)` agrees
  exactly with the stair's complete upper tread height.

Top stairs, inner/outer corners, modded or arbitrary partial shapes and changed
collision geometry do not receive this new support classification. The helper
uses the same existing block getter as the flat scan and creates no actor.
The native `PathfindingContext` requires a real mob; admission does not
fabricate one to obtain a path result.

The original pedestrian evaluator is the floor authority. In the pinned
NeoForge21.1.259/Minecraft1.21.1 native classes, its public static floor method
reads the below-block collision shape. Native walking node acceptance applies
the actual mob's jump limit and native navigation retains body collision
checks. Those mechanisms continue to control each later movement; observing a
support column does not grant navigation, arrival, work, delivery or wages.

New stair columns use `native_storefront_stair_column_v1` and bind the original
lot and four physical block-state rows, including stair facing, half, shape and
waterlogging. Existing flat columns keep `native_storefront_column_v1` and
byte-identical receipts. The endpoint codec and original economic owners do
not change. Reobservation still has to reproduce the saved physical receipt.

Door frame, original roof, exact inside/outside doorway height, furniture,
connector length, at-most-one-block neighboring step, immediate native-lot
boundary,196-chunk scene and96-block commute limits remain unchanged. Neither
native vehicle-road observation nor parking/berth shape policy calls this
pedestrian helper.

## Native civilian targets and saved cells

The native entrance is the original cell immediately outside its door. A civic
entrance can therefore stand on the same upper stair tread admitted by the
physical receipt. The original `CityLifeService.safeSpawn` requires a full
sturdy upper face, which a bottom stair does not provide. It remains unchanged
for generic activity points, transit, ordinary publication and parking service
cells.

The native local walk target and native freight receiver's store entrance now
use an additional exact-cell check. Original `safeSpawn` success wins first.
Otherwise only the canonical stair at `feet.below()` can provide support, and
its original native floor measurement must equal the requested integer feet
height. There is no scan for another floor. The same loaded-chunk, body-box
collision, liquid and other-living-body checks remain mandatory. Direct calls
also retain the original reader's build-height bounds. A retained cargo
reservation grants no new terrain authority: the current native plan,
infrastructure fingerprint and original workplace identity must still match
before a receiver uses this extra support policy.

The existing native in-flight, reserved receiver and native roadside view
restoration branches use a separately named exact-saved-cell wrapper. They
retain every original owner, UUID, entity-section, readiness and observer
condition. They do not change the saved cell or use a destination as a
replacement. An upper tread may support the original integer cell; a body
saved while on a lower half-step still fails if integer quantization puts its
body box inside the stair. It is never lifted to the upper tread. First
publication at an ordinary activity point keeps its prior support policy.

These physical checks do not update location, wages, cargo arrival or any
economic receipt. Existing actual-body distance and native readiness checks
continue to decide those transitions.

## Focused controls and proof limits

`NativePedestrianStairGameTests` contains two focused native methods:

1. `nativeColumnsPreserveFlatReceiptsAndRefuseUnsupportedStairs` reads actual
   placed blocks. It checks the fixed old flat digest, a valid lower flat room
   beneath a separately valid upper stair, four native orientations and exact
   stair replay, material refusal, unsupported/wet/headroom cases, and the
   existing half/full flat up-step observations. Through the test-owned
   reflection seam, it also invokes the actual CityLife standing and saved-cell
   predicates for old full support, four upper treads, lower-half refusal,
   preserved old-positive shapes, wet/obstructed/liquid/living-body cases,
   unavailable terrain and original build-height bounds.
2. `sameNativeVillagerClimbsAndDescendsStairsAroundAPillar` constructs a compact
   two-stair corridor with the same lateral turn required by the saved
   courthouse approach. A single actual villager must visit both stair rows in
   both directions, around the pillar, under normal gravity, collision and
   navigation. The bounded walls prevent a side bypass; each observed movement
   is checked for relocation and the same body UUID remains authoritative. The
   actual CityLife predicate must accept the course's upper stair target.

The access helper stays inside the test module's own package and invokes only
the original physical routines. The runtime isolation gate remains enabled;
the earlier attempt at `40749220` failed that gate before any native test ran.

These are component controls. Their source compilation does not constitute an
executed pass, and even passing them does not qualify an original government
lot, household or employee. The separately frozen generated population scene
must still pass actual premises observation, original registration, automatic
hiring, same-person walking and normal-stop/cold-reopen checks. Population05's
failed report remains a failure.

The API design was checked against the already pinned native JAR with SHA256
`f3626d88d80c707f3ae6de6da2eab6f3a99f5ccd99eda7ac9dc6ac85c26e5c61`.
The read-only seven-class `javap` command completed successfully with64MiB;
both production classes and both test-source files subsequently compiled
against the genuine native classpath with256MiB. Neither step launched a
world or executed a movement control.
