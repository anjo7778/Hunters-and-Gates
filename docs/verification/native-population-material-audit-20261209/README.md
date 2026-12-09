# Native population material audit

This read-only audit rules out an incorrect proposed fix for the courthouse
approach. The pinned CityWorld sidewalk fallback is `minecraft:stone_slab`.
Replacing it with `minecraft:smooth_stone_slab` would contradict the original
generator. No production material policy was changed by this audit.

## Verified original inputs

[`audit.json`](audit.json) binds the restored CityWorld 7.3.1 JAR to its exact
2,853,534 bytes and SHA-256, the inspected class bytes, the original upstream
revision `96353dc12247ed15cefcc4385f59e9b03e29149c`, source URLs and hashes, and
the successful 64 MiB / one-CPU `javap` command. The command completed normally
in 0.450 seconds; it did not start Minecraft.

The complete inspected bytecode is retained in
[`pinned-bytecode.txt.gz`](pinned-bytecode.txt.gz). The six relevant original
source files are retained, unchanged and compressed, under `source/` for
comparison. They remain CityWorld GPL-3.0-only source; see the repository's
[CityWorld license](../../modern-city-overhaul/licenses/CityWorld-GPL-3.0-only.txt).

Both original source and pinned bytecode establish this chain:

1. `MaterialProvider.itemsMaterialListFor_Roads` entry 2 is `Material.STONE_SLAB`.
2. `PlatLot` chooses `Palettes.Part.STREET_SIDEWALK`, falling back to that entry.
3. `Material.STONE_SLAB` maps to `Blocks.STONE_SLAB`.
4. `Material.SMOOTH_STONE_SLAB` is a separate mapping to
   `Blocks.SMOOTH_STONE_SLAB`.

No modern or unscoped street-sidewalk tag resource exists in the pinned
CityWorld JAR. Runtime tag presence must still be checked in an actual native
level; absence from one JAR alone does not prove the complete loaded tag set.
The adapter's existing unscoped-palette identity restriction remains intact.

## The observed smooth slab is not the default sidewalk

The already published
[population05 approach columns](../native-population-cf2b5357/geometry/courthouse-approach.json)
record a dry bottom smooth stone slab at `[1200,65,-795]`, in local column
`[0,5]` of chunk `[75,-50]`. The earlier diagnostic did not retain that
neighbor's native lot metadata. The block alone cannot prove that the neighbor
is a road, that its material is accepted, or that a complete connector exists.

The original `RoadLot.dropKerbs` does use a bottom smooth stone slab for a
raised forecourt's ramp. That placement is at depth 2 or 3 from the relevant
edge and excludes corner columns. Local column `[0,5]` cannot be that ramp
placement: it is at depth 0 from the west edge and outside the north, south
and east ramp strips. This source fact does not identify the actual owner of
the observed slab. It rules out using the ramp assignment as justification
for replacing the default sidewalk material at that cell.

## Failure diagnostics for the next exact native scene

`NativePopulationProof` now records a failure-only snapshot after all attempted
furniture arrangements have been restored. It reads the existing lot and four
immediate neighboring metadata snapshots with `peekLot`, records their actual
type, road flag, schematic identity and loaded status, and samples the actual
door approach blocks. At most 16 lower doors and 256 unique columns are
recorded. Support samples retain block state, collision boxes, fluids, block
entities, headroom, the actual provider material result, and canonical stair
support if present.

These are diagnostic strips, not connector paths. They do not register a
premise, replace furniture, change the selected neighborhood, plan a lot,
request a chunk, alter the original 256-column admission reader, or extend a
wall/tick/scene limit. The fixture verifies that loaded-chunk count and forced
chunk ownership remain unchanged across the snapshot. The original rejection
is retained even if the diagnostic itself cannot complete.

Compilation and a native rerun remain separate verification steps. This audit
does not qualify the courthouse, its household, a commute, wages or reopening.
