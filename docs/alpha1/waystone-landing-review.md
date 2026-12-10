# Native Waystone landing review

## Finding and scope

The retained first generated Association hub does not have an upper-anchor
off-by-one landing error. The pinned Waystones provider places the arriving
player's feet 1.5 blocks above this hub's actual neighboring floor. The existing
Alpha 1 guard permits that descent and checks the entire body and descent path.
No production guard, native registry coordinate, block, owner, or saved world
was changed for this review.

This is a read-only source, bytecode, and retained-world investigation. It does
not turn the original failed rendered run into a pass, or establish successful
travel, natural survival, or release acceptance. Fresh native and rendered
execution remains necessary.

## Exact inspected inputs

The provider artifact is the pinned
`waystones-neoforge-1.21.1-21.1.48.jar`, 1,254,655 bytes, SHA-256
`55d35d06bc273a97324c0a24728d199dc9e42f43c57f62d3ec61969eb09bae06`.
Its digest and size were recalculated and match
[the audited dependency lock](../../addon/alpha1-waystones.lock.json).
The corresponding upstream source commit is
[`7e28aca5f0a71827fb2cfbbfb151ca76519149f8`](https://github.com/TwelveIterations/Waystones/tree/7e28aca5f0a71827fb2cfbbfb151ca76519149f8).
The exact artifact was inspected with `javap -c -p`; the destination calculation
and final teleport arguments agree with that source.

The production adapter inspected is
[Alpha1Waystones.java](../../addon/src/main/java/com/huntersandgates/integration/waystones/Alpha1Waystones.java),
Git blob `cacf93c3593c7fe9eb48bfaf8d40a0e758ec0be7`. It was unchanged between
the preserved Waystones worktree and the release worktree reviewed through
`8b1693c72841aa2438d25eaf9b74b254e5cc0495`.

The original rendered run is `67c9cd6a-9425-4d1d-a936-47cfc646f592`, source
`9fe79642d6ea0cbe0c9ffab85befdbfe75df7933`, normal seed 9. Its original
`alpha1-settlements-67c9cd6a-9425-4d1d-a936-47cfc646f592` save was decoded
without opening it in Minecraft. The native owner evidence and the fixture
assertion failure are described in the [anchor review](waystone-anchor-review.md).
The independently recalculated original file digests remain:

| Original saved file | SHA-256 |
| --- | --- |
| `data/waystones.dat` | `31fd42758c628d63a3c55d0dffaf56e492e9765654a9c044672f6fe41b842de8` |
| `data/huntersgates_infrastructure.dat` | `7ad6f1d5b7bbc4fa43272e473f7a108bb32d978d8737ccf322d4499dccf2b97d` |
| `region/r.-1.0.mca` | `424567fbc8e47bf1a8be9ffdc441a152d18c0e8769866db0f8e7de5124591dfc` |

The region location entry for chunk `(-13, 5)` was read, its original zlib
payload decompressed, and its native NBT parsed with the existing bounded
decoder. Block states were resolved from the actual section palettes and
padded packed-long indices. This chunk reports `minecraft:full`.

## Actual native position and floor

The facility is `f/0/0/association/0`, facing east, with ground Y=71. Its admitted
hub lower block is `(-193, 72, 92)`; the actual upper block and native registry
anchor are `(-193, 73, 92)`. Both native block entities contain UUID
`e4f91834-6482-403b-9032-3a65a815b8c1`, matching the infrastructure binding.
The native owner is the deterministic facility owner
`304c0353-139a-3409-84a0-1dc5ed7970e5`. Both physical stone halves are dry and
face north. The stone's facing is distinct from the building's facing.

The actual north neighbor is the column `(-193, 91)`. Its original saved blocks
at Y=69, 70, and 71 are `minecraft:smooth_stone`; Y=72 through 76 are
`minecraft:air`. The inspected south and west neighbors have the same vertical
floor and air arrangement. The north neighbor is the provider's first choice.

In the pinned provider, `resolveDefaultDestination` obtains the stone's native
recorded position, checks its horizontal facing, and looks for a horizontal
neighbor with non-suffocating blocks at that height and one block above. It
adds 0.5 to each coordinate of the selected block. It does not add another
vertical block. `teleportEntity` passes the event's final position directly to
`Entity.teleportTo`; there is no subsequent upward offset before movement.

| Quantity | Observed or derived value |
| --- | --- |
| Lower physical stone | `(-193, 72, 92)` |
| Native upper anchor | `(-193, 73, 92)` |
| Selected north neighbor at anchor height | `(-193, 73, 91)` |
| Native arriving feet position | `(-192.5, 73.5, 91.5)` |
| Original solid floor block | `(-193, 71, 91)` |
| Floor's top surface | Y=72 |
| Required descent | `73.5 - 72 = 1.5` blocks |
| Squared distance from native anchor center | `1`, within the guard's limit of `4` |

For an ordinary standing player, the arrival body's horizontal bounds remain
inside that north column. Its descent sweep runs from Y=72 to approximately
Y=75.3, within the saved clear column. This establishes the saved block geometry;
live player state, entity collisions, permissions, and native activation still
require their normal checks at travel time.

## Production boundaries

The production adapter preserves the native upper or lower anchor. Its
`physicalBase` identifies the lower block from the actual half property and
requires the lower and upper native block entities to report the same valid
UUID. `sameRecordedSite` accepts a previously observed anchor only when it is
one member of that exact currently verified pair. Loading the other native
half does not itself invalidate the pending request.

| Boundary | Existing checks relevant to this review |
| --- | --- |
| `WaystoneTeleportEvent.Pre` | Validates the connected living player, native Gate/trial/combat restrictions, physical source, native activation, ordinary registered stones, and Overworld-only request. It does not force destination loading. |
| `WaystoneTeleportEvent.Prepare` | Adds a supported preparation task, rechecks the original actor, level, UUIDs and exact target pair after native destination loading, then resolves the actual native default landing and runs `safeLanding`. A refusal returns the provider's error result. |
| `WaystoneTeleportEntityEvent.Pre` | Rechecks authority and the physical pair, then checks the actual final destination, original player identity, same Overworld, proximity, permissions and complete landing sweep. On denial it clears any override result and cancels the event. |

On the native asynchronous path, the preparation task completes before delayed
requirements validation and consumption. The pinned provider consumes an entity
event override before its cancellation flag, which is why the adapter clears
that override when refusing the final boundary. These are provider-specific
ordering checks, not assumptions about a generic cancellation flag.

For this actual arrival, `safeLanding` starts below the feet-containing block
at Y=72. That block is air, so it examines Y=71, calculates the 1.5 descent, and
checks the original full floor beneath the body and the complete swept volume.
It also retains the loaded-chunk, world-border, fluid, hazard, collision and
permission checks. A neighbor with a deeper hole, hazardous floor, blocked
body or intervening obstacle must still be refused. This review provides no
reason to enlarge the descent allowance or substitute another destination.

## What the existing fixtures establish

The first method in
[Alpha1WaystoneHubGameTests](../../addon/src/alpha1Test/java/com/huntersandgates/test/Alpha1WaystoneHubGameTests.java),
`originalNativeBlockEntityReloadRetainsOneUsableHubIdentity`, creates a controlled
flat site with a random fixture owner. It uses the private placement primitive,
restores both genuine native block entities from native NBT, runs lower then
upper load callbacks, and verifies stable native identity and reconciliation.
It does **not** use a generated facility's deterministic owner, public facility
admission, or an actual teleport.

`activatedPhysicalStonesMoveActualSurvivalPlayerWithoutChargingOrGranting` in
[Alpha1WaystonesGameTests](../../addon/src/alpha1Test/java/com/huntersandgates/test/Alpha1WaystonesGameTests.java)
also restores both native halves, lower then upper, before calling the native
asynchronous travel API. Its controlled same-height stone pads exercise the
upper-anchor arrival geometry and retain the original anchor. Its assertions
cover actual survival-player movement and unchanged XP and Hunter progress.
The adjacent blocked-arrival fixture checks refusal before requirement
consumption. These remain component cases whose runtime results must be read
from their original run evidence.

The production-template test
`awakeningHubForecourtKeepsNativeFoundationAndSeparateDoorwayForEveryFacing`
checks native generated foundation, a usable neighboring position, doorway,
service counter and evaluator for all four building facings. It does not create
the generated hub's reserved native identity or execute provider travel.

The retained rendered save does establish the actual generated first facility's
owner, bound UUID, native pair and floor. Its failed run stopped at the fixture's
old lower-anchor-only assertion, before a travel attempt. The corrected rendered
fixture and a fresh exact-source run are the place to verify both actual
generated hubs, physical discovery, native menu travel and reopening. No
execution or acceptance result is claimed by this review.
