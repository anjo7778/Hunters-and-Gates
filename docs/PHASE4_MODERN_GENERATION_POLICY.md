# Phase 4 modern native feature ordering

## Verification status

This document records the implementation contract and the evidence available at
the policy checkpoint. It is **not a completed Phase 4 acceptance claim**.

- The pure `ModernFeatureOrderTest` suite passed **8 of 8 tests** using Java 21
  and JUnit 5.11.4. The tests include exact finite bounds, negative coordinates,
  overflow, closed prerequisites, and an order-sensitive mutable feature model
  exercised under reversed and shuffled exploration.
- Combined production, unit-test, client and native-fixture compilation passed
  for the revised baseline integration, with **285 unit tests passing**.
- All **three native guard/baseline cases passed** in focused run 11: real
  receiver/local-coordinate handling; original terrain after live mutation and
  attachment reload; and malformed, wrong-owner or missing-later snapshot
  rejection. These include defensive block-entity NBT, native multi-property
  state roundtrip, corrupted state/property preservation, read-only cached bulk
  access and unchanged native rejection of out-of-radius writes. The complete
  focused run passed five of five selected native cases; it was not the full
  native acceptance suite.
- Fresh, independent forward/reverse modern worlds for **both seeds 24 and 29**
  pass at source `eeb523da0e06df2914b4a4a32ac2a83f8225ca80`. The original
  full-height comparisons and exact artifact hashes are retained in the
  [CI checkpoint](evidence/phase4-ci-eeb523/checkpoint.json). Seed 24 matches
  all 225 target chunks / 22,118,400 blocks per world; seed 29 matches all
  238 / 23,396,352. Both have zero differences, preserve native feature
  execution, release their work/tickets and close normally. Their validators
  were rerun against the authenticated original archives. The final combined
  source must still pass its own required workflow before release.
- Focused run 14 passed both actual native light-input regressions, the
  schema-1/2/3 activation roundtrip, all three baseline cases, and the selected
  taxi/ferry cases: **8 of 8 native tests**. The real shared-light fixture
  observed raw brightness 0 and block brightness 14, then actual native empty
  defaults 15 and 0 inside the scoped view, and restored the original engine
  afterward. It exercised unchanged native mushroom, crop and biome decisions,
  read-only mutation rejection, radius bounds and absence of chunk requests.
  This isolated proof does not establish fresh-world order equality.
- The read audit below examines the exact pinned native source and mod bytecode.
  It establishes the relevant access paths; it does not substitute for executing
  those native operations in the independent worlds.

The wider acceptance lanes remain in [PHASE4_ACCEPTANCE.md](PHASE4_ACCEPTANCE.md).

## Observed failure and its boundary

The independent order artifacts from source
[`03a48cbbe6c441d64fa91f7b96509949e4537078`](https://github.com/anjo7778/Hunters-and-Gates/commit/03a48cbbe6c441d64fa91f7b96509949e4537078)
in [workflow run 46804470822](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46804470822)
contained complete raw target scans. They did not pass acceptance. In addition
to the separately corrected save-folder `.` reporting defect, comparison of the
actual block hashes found the following physical differences:

| Seed | Scanned target chunks | Sampled city-writer chunks, all matching | Differing chunks outside city writers |
|---|---:|---:|---:|
| 24 | 225 | 12 | 195 |
| 29 | 238 | 7 | 205 |

The city domains were reconstructed against the exact frozen city fingerprints:

- Seed 24: `22efc6958aac93606644a880eec6dcc55fc11464d8ed3134e8d1a20da2547882`.
- Seed 29: `4dc1b953694386950306f657a4926d18ec11c436dec08cc2ed8094b8089c4a44`.

Every differing target lay outside the existing canonical city writers. Those
targets included prepared terrain, activation aprons and infrastructure beyond
the city activation area. The differing block-count entries were dominated by
native stone, ores and cave decoration; the sampled constructed material counts
matched. Counts alone do not identify the exact vertical positions of each
difference, so this diagnosis does not claim a separate per-height localization.

The existing city policy orders the native writers capable of changing the
admitted city footprint. Its terrain preparation does not order all exterior
FEATURES operations. Airports, rail, roads and other facilities extend beyond
that footprint, exposing ordinary native decoration to opposite exploration
orders. Combining every connected road reservation into a single city batch
would make a connected mainland an eager generation unit. The new policy keeps
the city batches and adds a bounded local order for exterior native features.

The first complete execution of that graph at source
[`10b651879c8214ca2a36457981e4989610bbcec9`](https://github.com/anjo7778/Hunters-and-Gates/commit/10b651879c8214ca2a36457981e4989610bbcec9)
in [run 46814400475](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46814400475)
completed both independent processes for each seed, including all original
target scans and normal shutdown. It reduced the mismatches to one chunk in
each seed, but **neither comparison passed**:

| Seed | Equal target chunks | Remaining actual block-count difference |
|---|---:|---|
| 24 | 224 / 225 | Chunk `-43,-26`: one snow block versus one brown mushroom |
| 29 | 237 / 238 | Chunk `32,-7`: one white versus one black stained-glass pedestrian signal |

The seed-24 native source audit found that mushroom survival reads the shared
server light engine, whose later LIGHT work was outside the terrain ordering
graph. The seed-29 difference is the real pedestrian controller updating a cold
FULL chunk while the fixture is still performing generation comparison. These
are distinct remaining inputs; neither is exempted from the full block hashes.
The exact raw artifacts are `15572074549` and `15574440415` respectively.

## Activation and saved-world compatibility

[`ModernWorldSavedData`](../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernWorldSavedData.java)
distinguishes the following activation records:

| Saved schema | Activation policy | Native feature ordering |
|---|---|---|
| 1 | `modern_world_v1` | Preserve the existing policy; do not enable the new graph |
| 2 | `modern_world_v2_ordered_features` | Retain the original canonical graph and its original shared live-light inputs |
| 3 | `modern_world_v3_ordered_feature_inputs` | Enable the canonical graph and `native_uninitialized_features_light_v1` |

Only a newly authorized modern world receives the fresh schema-3 activation.
Its city, road, facility, construction and rail fingerprints are frozen and saved
before native spawn construction. Reopening a valid schema-1 or schema-2
activation retains its exact schema and policy when saving it; installing an
addon update does not silently migrate
its generation order or reconstruct existing chunks. Other component identity
checks still apply and may stop an incompatible save while preserving it.

Unknown or malformed activation payloads are retained without becoming enabled.
Unreadable activation data cannot be overwritten or interpreted as permission
to create a fresh world. Disabled worlds, ordinary nonmodern worlds and already
persisted FEATURES chunks retain their existing generation/loading paths.

## The finite native ordering graph

[`ModernFeatureOrder`](../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernFeatureOrder.java)
is a pure coordinate graph with policy `canonical_native_modern_features_v1`.
For a native feature origin at chunk `(x,z)`:

```text
phase(x,z) = floorMod(z,3) * 3 + floorMod(x,3)
dependencies = all lower-phase origins within Chebyshev distance 2
stable order = phase, then z, then x
```

The pinned native FEATURES step guarantees CARVERS terrain within radius 1 and
permits block writes within radius 1. This policy also requires mutable terrain
reads to stay within that 3-by-3 region. Native structure metadata keeps its
separate radius-8 requirement.

That CARVERS minimum is **not a native feature-algorithm read limit**. The pinned
large-dripstone configuration allows radius 19. Its stone-embedding ring reads
the positive-X radius point before a write-permission check, so an origin at
local X=15 can read X=34 in the chunk two positions away. Wind can move read
positions farther. The native geode loop also has offsets -16 through 16 and
adjacent fluid/bud queries. A radius-1 rejection guard alone would stop legitimate
native features. The runtime consequently supplies immutable original terrain
for these outer reads, as specified below.

Two feature origins whose mutable regions overlap have centers at Chebyshev
distance at most 2. Distinct origins with the same phase are at least 3 chunks
apart along one axis, so their mutable regions cannot overlap. Every interacting
lower-phase operation completes before its dependent operation. Edges strictly
decrease one of nine phases, giving a maximum dependency depth of 8 and no cycle.
Coordinates use negative-safe modulo and checked arithmetic; a required
out-of-range coordinate is rejected rather than wrapped or clipped away.

The nine origins that can write a target chunk contain exactly one origin of
each phase. Every pair is within distance 2. The phase-8 origin therefore
directly depends on the other eight roots, and the combined prerequisite closure
is exactly its own closure. Translation by multiples of 3 preserves the graph.
Exhausting the nine residue classes gives origin closure sizes
`1, 3, 6, 19, 27, 36, 73, 90, 108`, proving the target's fixed 108-origin bound.

| Quantity for one target's complete exterior closure | Bound or exact union |
|---|---:|
| Native feature origins | 108 |
| Direct dependency edges within that closure | 612 |
| Sum of own/dependency retention claims for the graph alone | At most 720 |
| Union of the origins' mutable radius-1 neighborhoods | 243 chunks |
| Union of their prepared original-CARVERS radius-8 neighborhoods | 943 chunks, a 41-by-23 rectangle |
| Native STRUCTURE_STARTS metadata apron around that prepared terrain | 2,223 chunks, a 57-by-39 rectangle |
| Loose maximum distance of an origin from the requested target | 17 chunks |

The 720 figure counts each origin's own claim plus its graph-dependency claims;
it excludes the added CARVERS preparation and is not the complete runtime ticket
bound. Each origin explicitly prepares its 289-chunk radius-8 square. Shared
retention is deduplicated by chunk position, with reference counts distinguishing
CARVERS and FEATURES requirements. These are geometric bounds, not measured
memory or latency budgets. They exclude a separately activated, already bounded
city batch. Overlapping target closures share native chunk futures. They do not
traverse the road network or enumerate a country. The runtime additionally
limits live exterior operations to 16,384 and shared retained chunks to 65,536.
Terrain prerequisite admission is split into batches of 64 requests so one
origin does not monopolize a main-thread turn.

Native LIGHT requires INITIALIZE_LIGHT in radius 1. A target reaching FULL
therefore has all nine incoming FEATURES origins complete; the graph closes
their prerequisites without replacing the native status pipeline.

## Original CARVERS terrain for outer reads

[`ModernTerrainBaseline`](../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernTerrainBaseline.java)
captures the actual native chunk immediately after its CARVERS step completes
and before that future is published. This precedes every FEATURES writer and
`CityFoundations.prepare`. It copies the original native block-state palettes
once, retains the actual section/vertical envelope and owner coordinate, and
preserves exact native saved or pending block-entity NBT. It holds no world,
chunk, live block entity or live mutable section references.

Before an exterior origin requests its lower-phase feature prerequisites or
runs, its complete radius-8 neighborhood must reach native CARVERS and have valid
snapshots. Reads from radius 0 or 1 use the ordered live terrain. Block, fluid,
height and block-entity reads from radius 2 through 8 use the original saved
terrain. Requests beyond the native radius-8 region remain invalid. Biome and
structure metadata retain their native immutable access paths.

This is an explicit generation-policy choice: the original native algorithms
and RNG calls execute against a frozen CARVERS context for their outer reads.
Their outer inputs no longer depend on which neighboring chunk happened to
decorate first. Far write attempts still receive native `WorldGenRegion` rejection;
an actual mutation through a supplied snapshot section is rejected. No feature
is skipped, reimplemented or replaced with generated block buffers.

The attachment policy is `original_native_carvers_v1`, schema 1. A valid saved
snapshot is reused on loading, including when the actual chunk is already at
FEATURES or later. A missing snapshot at an advanced status is an error; current
decorated blocks cannot be recaptured as original terrain. Decode validates the
exact owner, height, section count, palette fields and indices. Every state tag
must exactly match native `BlockState.CODEC` decode/encode output, preventing
unknown or missing properties from silently becoming defaults. Partial native
palette decode results are rejected.

Malformed attachment data stays attached as an unusable sentinel containing the
original raw NBT. Reads and recapture fail, while serialization preserves that
payload. The loader therefore cannot silently discard a corrupt baseline and
invent a replacement. Block-entity tags, including native pending `DUMMY` tags,
are returned as defensive copies. Native entity reads materialize an isolated
native instance with the actual registry lookup rather than inserting it into a
live chunk. Counts of any original CARVERS block entities must remain visible in
the evidence; their data is never silently omitted.

### Per-chunk storage and memory bounds

The ordinary Overworld has 24 sections. The snapshot accepts at most 64 aligned
sections, within native dimension height limits, and verifies the exact live
chunk envelope when used. Each section is copied with native
`PalettedContainer.copy` and persisted with its native palette codec. Globally
registered immutable block states are shared; mutable storage arrays are copied.

A single-value section needs no packed state words. A local four-bit palette
uses 2,048 bytes of state words per section, or 49,152 bytes across 24 such
sections. Larger native palettes use their native bit width. The broad 32-bit
storage bound is 16,384 bytes of words per section: 393,216 bytes for 24 sections
or 1,048,576 for the 64-section cap. These figures exclude palette/container
object overhead and globally shared registry objects; they are not measured JVM
heap totals. Lazily derived heights use at most six 256-element integer arrays,
6,144 bytes of integer payload per chunk. Read-only section views share the
private frozen palette and do not copy its state words again.

Exact block-entity NBT is limited to 4,096 entries and a cumulative 2 MiB native
`Tag.sizeInBytes` estimate. The complete serialized attachment has an 8 MiB
estimate cap, verified before the snapshot is attached. Exceeding a budget is an
explicit failure, never truncation. `blockEntityNbtBytes()` and
`encodedNbtBytes()` expose those conservative native NBT estimates. The complete
estimate is cached during the already required encoding, so recording it adds
no second encoding pass. The coordinator records coherent totals for actual new
captures, sections, block entities and their NBT estimates, together with the
largest attachment and aggregate/maximum capture duration. These are lifetime
capture totals and native NBT estimates, not simultaneously resident bytes or
compressed on-disk sizes. Loads are counted separately and never presented as
new original-terrain captures.

The rendered cost observer also samples the complete client/server JVM's used
and committed heap every 20 active ticks, alongside loaded holders and visible
entities. This records a sampled high water; it can miss between-sample peaks,
includes the other mods and client, excludes native/nonheap memory, and does not
force garbage collection. Actual generated-world measurements remain pending
the complete independent and rendered acceptance runs. The actual
focused native fixture contained 24 sections and one block entity: its recorded
native NBT estimates were **1,186 bytes for block-entity data** and **14,844 bytes
for the complete attachment**. This is an isolated mixed-state fixture, not a
measurement of representative generated terrain or total JVM memory.

## Native lighting during FEATURES

`WorldGenRegion.getLightEngine` ordinarily returns the live server engine.
Native mushroom survival uses its raw brightness; native crop survival uses raw
brightness; biome snow and freezing checks use block brightness. The pinned Lost
Cities `worldgen/gen/Stuff` also calls `WorldGenLevel.canSeeSky`. Consequently,
later INITIALIZE_LIGHT/LIGHT operations in a previously explored neighbor can
change decoration decisions even when all terrain reads and writes are ordered.

For fresh schema-3 modern worlds,
[`ModernFeatureLighting`](../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernFeatureLighting.java)
provides a separate scoped, actual native `LevelLightEngine` with no initialized
sections or propagation. Its native implementations supply the normal empty
engine defaults: sky 15 in a skylit dimension and block 0. This is an explicit
pre-LIGHT stage input contract, **not terrain-derived illumination**. No mushroom,
crop, snow or Lost Cities algorithm is skipped or reimplemented. In particular,
conditional decoration cannot borrow illumination from whichever neighboring
chunk happened to complete a later stage first.

The light scope covers **every modern native FEATURES operation**, including
atomic city writers, and is independent of the exterior mutable-terrain scope.
Only the exact current `WorldGenRegion` and worker-thread scope receives it.
The actual server engine, subsequent INITIALIZE_LIGHT/LIGHT operations, normal
gameplay light, random ticks and existing saved policies retain their ordinary
native paths. Exception cleanup always removes both scopes.

Unloading leaves a stopped session marker until `ServerStopped`, including when
no lighting session had yet been admitted. A worker that passed an earlier
activation check therefore cannot recreate an active session during cleanup.
Admission rechecks activation inside the map operation. Final removal also
waits for any already admitted native scope's actual return; normal shutdown
must report no retained lighting session or scope.

The read-only view delegates queries to native listeners, rejects engine and
listener mutation, exposes no stored light arrays, and cannot request terrain or
chunks. It holds only an immutable height envelope. Query radius remains bounded
by the native eight-chunk region. Completed scopes, actual brightness reads,
observed maximum radius, native default values and released sessions are recorded
in independent-generation evidence. Both fresh world comparisons and the actual
native light regression must pass before this revised policy is accepted.
The [pinned lighting audit](PHASE4_NATIVE_LIGHTING_AUDIT.json) retains the exact
native-source and mod-archive hashes, relevant callers and observed fixture
results.

## Composition with the atomic city gate

[`CityGenerationCoordinator`](../addon/src/main/java/com/huntersandgates/worldgen/CityGenerationCoordinator.java)
remains the outer gate. Every FEATURES operation first enters its existing city
activation checks. Canonical city writers retain their atomic earlier order,
conceptually phase -1, and bypass the exterior color graph. Their public futures
remain held until their entire city batch completes.

An exterior dependency may activate a dormant city, but that city prepares only
CARVERS terrain and requests its own canonical FEATURES writers. Those writers
do not request colored exterior prerequisites. There is consequently no return
edge from the city batch to the waiting exterior operation. Existing domain
construction also prevents one city's writer from lying inside another
uncompleted city's activation area; interacting city domains are already
resolved by the city policy.

The city terrain/reference preparation and its immutable structure-reference
oracle remain in place. Snapshots are captured at native CARVERS publication,
before city foundations can change the terrain. No road-connected domain merge,
global country batch, or synthetic CARVERS replacement is introduced.

## Pinned mutable-read audit

The audit inspected the locally generated NeoForge 21.1.259 named source archive
and all class-file method references in the four pinned mod jars below. The
method-reference targets were `LevelChunkSection`, `PalettedContainer`,
`PalettedContainerRO`, `BulkSectionAccess` and `Heightmap`; native source searches
also covered section, heightmap and block-entity access from FEATURES helpers.
The concise audit record is retained here with exact SHA-256 identities:

```json
{
  "neoforge-21.1.259-sources.jar": {
    "kind": "locally generated named source archive audited",
    "sha256": "fecaf60e0bc8e7ff509c11020a8062487c434d845ecf3d3fac4dc7d505cf0018"
  },
  "lostcities-1.21-8.4.8.jar": {
    "sha256": "b7de5c873f1b78612c862a711a3ce19c44d057bf9da4b81b5506c84fbe627b5b",
    "classes_scanned": 333,
    "target_method_references": 5
  },
  "SLR1.3.3.jar": {
    "sha256": "06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb",
    "classes_scanned": 4136,
    "target_method_references": 0
  },
  "slrforge-1.0.0.jar": {
    "sha256": "2bf2a02b9de6238b6aca423aa7448518cafaa90da550e2bf16cf1d8a8eb46f79",
    "classes_scanned": 154,
    "target_method_references": 0
  },
  "slrdungeons-0.34.1-beta.jar": {
    "sha256": "e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197",
    "classes_scanned": 949,
    "target_method_references": 0
  }
}
```

Native `OreFeature.doPlace` obtains a section through
`BulkSectionAccess.getSection(BlockPos)` and then calls
`LevelChunkSection.getBlockState` and `setBlockState` directly. Its air-exposure
predicate also reads through `BulkSectionAccess.getBlockState`. These calls
bypass `ProtoChunk` and `LevelChunk` block getters. Lost Cities'
`ChunkDriver.SectionCache.generate` uses the same bulk acquisition before direct
section writes. Its five audited references are bulk construction, acquisition,
close, section write and `Heightmap.update`; its heightmap updates operate on
the supplied construction chunk.

[`ModernBulkSectionReadBoundsMixin`](../addon/src/main/java/com/huntersandgates/city/infrastructure/mixin/ModernBulkSectionReadBoundsMixin.java)
therefore resolves the global position at the **head** of every bulk section
acquisition, including cache hits. Near access retains native behavior; far
access returns a read-only baseline section before a cached live section could
escape. This complements actual receiver-chunk handling for `ProtoChunk`,
`LevelChunk` and `ChunkAccess`.
The receiver check matters when a method receives local coordinates, particularly
heightmap and fluid access: locally small arguments must not conceal a far chunk.

Generic `getSections()` and `getSection()` are not rejected merely for exposing a
section. Native `ChunkGenerator.applyBiomeDecoration` uses sections to read
`getBiomes().getAll`, and `ChunkAccess.getNoiseBiome` reads the biome palette.
These immutable biome paths and radius-8 structure metadata remain permitted.
The three SLR snow tree decorators use `TreeDecorator.Context.isAir/setBlock`,
which return to the guarded region access path.

The wider-radius source review found the concrete large-dripstone exception
described above. Its configuration is `UniformInt(3,19)` for radius, a 0.33
cave-height ratio, search range 30 and wind speed up to 0.3; the ring test and
wind-offset block reads precede write permission checks. Root-system placement
itself uses radius 3 for both rooted dirt and hanging roots and resets each
attempt's horizontal origin; its pinned attached azalea has a short bending
trunk and foliage radius 3. Geode offsets and adjacent reads have a conservative
17-block envelope, though noise/layer thresholds may prune its edge candidates.
The outer snapshot policy handles these paths without claiming a general
radius-1 native read guarantee.

The native task also primes heightmaps before `applyBiomeDecoration` and invokes
`Blender.generateBorderTicks` afterward. The pinned priming code reads only its
origin chunk. Border-tick generation reads and marks postprocessing in the origin;
adjacent chunks provide old-generation metadata. Neither adds a wider mutable
read dependency outside the decorated scope.

This is an audit of the stated pins. A future decorator that retains a raw
section or palette from elsewhere could require explicit section ownership and
receiver guards, or a renewed access-path audit. It must not be assumed safe
merely because the current jars pass.

## Native execution, failure and shutdown

[`ModernFeatureCoordinator`](../addon/src/main/java/com/huntersandgates/city/infrastructure/ModernFeatureCoordinator.java)
schedules original native FEATURES operations through their original worldgen
mailbox and native chunk futures. It preserves their random sources, native seed
calculation, replaceability algorithms and native side effects while explicitly
changing the outer read context to saved original CARVERS terrain. The policy
determines which interacting mutable operation goes first; it does not replay an operation, replace
its blocks with a model, skip vanilla decoration, or merge buffered synthetic
feature patches. First-party construction still follows ordinary decoration and
writes only the current chunk.

Dependencies are asynchronous: neither the server thread nor a worldgen worker
waits synchronously for a neighboring FEATURES future. Retention tickets are
installed before requesting prerequisites. A running operation keeps its claims
until its actual native callback returns. Failures stop further admitted work
and record the existing modern generation quarantine; they are not converted
into successful empty generation.

The chunk construction receipt distinguishes started, committed and failed
work. A failed or interrupted native writer cannot be retried against terrain it
has already changed. Quarantine also writes a separate write-once, forced-to-disk
failure marker, so failure before the first normal autosave cannot reopen under
an older policy. Unknown quarantine data and incomplete worlds remain preserved.

During ordinary shutdown the coordinator retains its still-owned tickets,
limits each unload pass, and polls the existing main-thread generation tasks so
native callbacks can drain and release claims. Forced unload stops new admissions;
an interrupted running operation is quarantined. Only the coordinator's private
cancellation classification is treated as shutdown cancellation. Real native
failures remain failures. Final acceptance requires zero retained feature
operations, tickets and sessions after normal server closure.

## Unchanged physical acceptance gate

[`ModernGenerationOrderProbe`](../addon/src/clientTest/java/com/huntersandgates/test/client/ModernGenerationOrderProbe.java)
and [`compare_modern_generation_order.py`](../tools/compare_modern_generation_order.py)
still compare **every block registry ID at every build height** in each complete
16-by-16 target chunk: y=-64 through y=319, or 98,304 block IDs per chunk, in fixed
y/z/x order. Mutable block-state properties remain excluded exactly as in the
original gate; no additional block, height, decoration or cave exclusions are
introduced.

The two worlds must be independently created, have the same frozen physical
identities and cold manifest, request that manifest in opposite orders, retain
complete scans, release their tickets and close normally. The new diagnostics
also require the declared feature policy, real checked mutable reads and writes,
maximum observed mutable-read radius at most 1, immutable outer-read diagnostics
within radius 8, original snapshot capture/loading counts, bounded live
operations, and a released ordering session. A pass needs exact hash and
block-count agreement.

The prior 195/205 differences remain failures until the fresh independent runs
demonstrate equality on the final source. The pure graph tests and this pinned
audit establish the proposed mechanism; runtime and independent-world evidence
remain the acceptance boundary.
