# Native block readiness for physical traffic lamps

## Scope and production change

This is a focused native fail-before/pass-after regression on the canonical
Phase 7 source `c06c855fe504dd147797d0734e96931e8edc6443`. It is not a full-suite
result, a completed normal rendered journey, or an independent generation-order
acceptance result.

`RoadFurnitureServer.tick` previously required native entity-ticking readiness
before updating a physical traffic-light block. A real native chunk can already
support block ticking while entity simulation remains unavailable. The change
uses `ServerLevel.areEntitiesLoaded(chunkKey)` together with
`ServerChunkCache.isPositionTicking(chunkKey)`, matching the pinned native
`ServerLevel.isPositionTickingWithEntitiesLoaded` predicate used by scheduled
block and fluid ticks. The latter call checks the existing block-ticking range
and successful native ticking-chunk future. It does not load or promote a chunk.

The generated red/black states, loaded-chunk lookup, registry ownership,
256-head update bound, 600-tick phase, green/WALK windows, physical-head and
pedestrian stop decisions, and all native actor behavior remain unchanged.
Production creates no ticket and never changes a world or service clock.

The exact updater method in upstream Phase 4 commit
`101069c6897aff00c10f09414d36ace2cd2bc4b2` is byte-identical to the baseline
method. Its later pedestrian geometry changes do not overlap this patch.
`RoadFurnitureGameTests.java`, which supplies the immutable fixture, is also
unchanged between those source heads.

## Genuine native three-state proof

The additive test is
`actualSignalHeadsRespectFullBlockAndEntityTickingWithoutMovingTheClock`.
The identical source and compiled test class run before and after the
production change. Each execution starts a fresh disposable GameTest world.

| Native state | Actual fixture mechanism | Required result |
|---|---|---|
| FULL only | Native region ticket at radius 0, holder level 33, successful FULL future, entities loaded, block/entity futures unavailable | Original red/black lamps and the entire chunk's full-height block-state hash stay unchanged for 601 original world ticks |
| BLOCK_TICKING only | Native region ticket at radius 1, holder level 32, successful ticking-chunk future, entity future unavailable | Original green/WALK phases update physical blocks for 601 ticks while the same tracked native armor stand remains at tick count 0 |
| ENTITY_TICKING | Native forced ticket, holder level 31, successful entity-ticking future | Both original lamp phases complete for 601 ticks and the same armor stand advances by 600 ordinary native ticks |

The test verifies that consecutive observations advance by exactly one native
world tick. It never changes game time or calls an entity's tick method. Tickets
belong only to the remote disposable fixture. Cleanup removes its tickets and
marker and restores the prior signal registry.

The block hash covers every block state across the actual chunk's complete
build height, in Y/Z/X order, using UTF-8 state strings separated by newlines.
It excludes no lamp or other block. Both executions retained the identical hash
`c47fc071e155811efe002d2376cee570c9aff0931fadccf506163413fe149785` during the FULL-only
phase.

### Before: intended failure

Test-only source: `3bce3b04d00cbc215e95c5954a01936b86ff5cdd`.
Production still had the canonical entity predicate.

The cold 601-tick hash check passed. The native middle holder became level 32 /
`BLOCK_TICKING`, with its block future successful, entities loaded, and the
marker at tick count 0. At game tick 840, the unchanged north/south phase
required a green vehicle lamp; the actual lamp remained red. The selected test
failed for that exact assertion. Native return code was 1, the XML contains one
failed test, and the server completed normal shutdown.

### After: all three native states passed

Production fix source: `d349f3935` (the full object ID is in `receipt.json`).

The same test passed with no test-source, assertion, compiled test-class,
filter, JVM argument, classpath, phase, or timeout change. It recorded 601 ticks
in each native state. The middle state kept the marker at zero ticks while
physical green/WALK states followed the original clock. In the final state the
same marker advanced by exactly 600 ticks. Native return code was 0, the XML
contains one passed test, and normal shutdown completed.

The original cold/entity signal fixture and the original native bus/pedestrian
fixture remain source- and class-identical in the paired inputs. They were not
selected by this focused test filter; their execution on the combined candidate
belongs to the remaining full native acceptance gate.

## Launcher provenance and retained startup aborts

Two earlier Gradle-plus-game launch attempts exited 137 during startup, before
any fixture observation or test XML. Their complete console logs and source
metadata are retained separately. They are infrastructure aborts, not the
causal baseline and not test failures or passes.

After verified compaction of old disposable worlds, the successful proof used
the exact configured native process with the build JVM already stopped. The
pinned ModDev `RunGameTask.exec` bytecode shows that it adds the configured
classpath and environment, selects the configured game directory, and delegates
to JavaExec. `launch-capture.gradle` reads those exact inputs without running
the game. `launch-native.py` invokes the same JDK and `DevLaunch` class with the
captured command. The paired `native-launch.json`, VM argfile, program argfile,
and legacy classpath are byte-identical; their hashes are in the receipt.

ModDev's configured native environment overrides were empty. Each paired game
process inherited the executor environment; the full inherited shell
environment was not snapshotted. The `JAVA_HOME` and `GRADLE_USER_HOME` variables
used to locate Gradle's build tools were not exported into the separate game
process. Its Java executable and every classpath entry were already captured as
absolute pinned paths. No `JAVA_TOOL_OPTIONS`, `JDK_JAVA_OPTIONS`, or
`_JAVA_OPTIONS` override was present. This distinction from the aborted
Gradle-plus-game launches is retained in the receipt.

Both sides used JDK 21.0.13.1+2, Minecraft 1.21.1, NeoForge 21.1.259, the same
verified full pack with cities and transport, a 1536 MiB native heap, and two
active processors. Preparation used the existing 512 MiB Gradle heap and one
worker, offline against the populated cache. Runtime isolation linked all 138
holders for the full profile before each native process. The only concurrent
build process was removed; the native runtime settings were not reduced.

The helper scripts preserve the exact local paths used for this evidence. The
new test is an ordinary registered GameTest and needs no custom launcher when
the standard Gradle or hosted runtime has sufficient memory.

## Relationship to the hosted road observation

`road-observation-summary.json` derives two separate sampled intervals from
diagnostic run `47119723152`, normal job `144300191270`, authenticated merge
source `b0ada4506523ddc34c010594822a7609f20cd4ff`:

- The stationary taxi signal interval spans 3319 world ticks and 3319 native
  body ticks, or 165.953332778 seconds between the recorded endpoint samples.
  Ten observations in five logical green windows show a registered but physical
  red head with native entity ticking unavailable. Its FULL and block-ticking
  futures were already successful.
- A separate interval spans at least 305 observed world ticks with no change in
  the exact body's tick count, or 15.256445545 seconds between endpoint samples.
  That body was absent from the native tick list and its entity readiness was
  unavailable. This is the actual observed body-tick freeze.

These are sampled lower bounds, not exact event onset or clearance durations.
The old long bus tick-count-220 plateau was not reproduced as a multi-sample
freeze. The observer does not directly record the signal head's separate block
range predicate and covers only 16 of its 25 head-centered FULL dependencies.
The reason its native entity future stayed pending is therefore unresolved.
The separate three-state regression establishes the production predicate
correction without inventing the missing native observations.

The combined upstream candidate still requires its full native suite,
independent forward/reverse generation-order checks, and original normal
rendered journey. This focused result does not replace those gates.
