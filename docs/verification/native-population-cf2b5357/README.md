# Native population05: house observation passes, courthouse observation refuses

## Result and exact source

The fresh dedicated process at **`cf2b5357e1be9dfb4fdf5b03dd0d458024346433`**
completed its normal world save and shutdown, but **the population proof failed**.
It qualified the original house doorway and two declared complete beds, then
refused the original courthouse doorway. No premises were registered, no
household or civilian was created, and no hiring, walking, publication, recovery
response or wage was observed. Reopen was not admitted.

The final [fresh report](population-fresh.json) and independently stopped
[owner report](population-fresh-stopped.json) both say `failed`. The launcher
returned zero after 197.390 seconds; the Gradle task's successful completion is
not a population qualification. The original native failure was:

> Actual native GovernmentBuildingLot at [74, -50] lacks the required complete reachable ground-floor furniture and road access

The dedicated process identity was PID154 in the retained launch namespace,
session `7b8f32fe-d5c1-477c-b34c-023d3f888b58`. The complete native log is retained
as `native-runtime.log.gz`. `launch.json` records the exact command, source,
namespace, return status and launch-input hashes. The three original launcher
inputs are copied under `launcher-inputs/`.

## What changed from population04

The scene, seed, generator, native heap and physical gates remained unchanged.
The same 143 declared chunks contain HouseLot `[76,-51]`, GovernmentBuildingLot
`[74,-50]` and StoreBuildingLot `[80,-47]`. The original actual doorway distance
limit remains96 blocks, with the196-chunk maximum and original query budgets.

The only production Java change between population04 source `854adce4` and this
source is the bounded `NativeStorefrontObservation.Reader` up-step correction:
it first keeps the exact old support scan and successful choice; only an empty
result can inspect support at the original feet height. Existing shape,
material, fluid, headroom, identity, step and exact doorway predicates remain.
The test-only publication and movement measurements do not change CityLife.

The [saved block comparison](geometry/house-before-after.json) verifies that
the original HouseLot metadata and32 doorway, frame, inside, outside and
sidewalk positions are identical in population04 and05. Their canonical block
digest is
`880030e5a1ae6b2f562a3fce312902915201ed5bffa55e8f36ab41284a32303b`.
Population05 actually observed the house door at `[1230,65,-811]`, whose path
uses the existing dry half-slab sidewalk. Its four declared furniture writes
created two complete beds in previously empty cells. Those declarations and
the observed door are in the final report.

This is actual evidence for this half-step house observation. It does not prove
a full-block up-step, waterlogged or blocked-headroom rejection, saved receipt
replay, a registered home, or the later population lifecycle.

## Courthouse diagnosis and existing alternatives

The [courthouse inventory](geometry/courthouse-inventory.json) contains its
original provider-reported `Courthouse` identity, street level64 and saved
blocks. Its only complete door in the original y65..72 search is the intact
west-facing birch pair at `[1196,68,-794]`. The floor is white wool and its
flanks and lintel are full end-stone bricks. It is not a paired-portal or
missing-frame case.

The required east-side support at `[1197,67,-794]` is a dry, straight, bottom
dark-oak stair; the west side is a flat white-wool floor. The current observer
accepts one full-XZ cuboid support and requires both immediate columns at the
door's exact floor level. A stair cannot satisfy that representation in either
orientation. The [approach block columns](geometry/courthouse-approach.json)
retain this physical evidence. No stair or frame gate was changed.

The [room diagnostic](geometry/courthouse-room-diagnostic.json) finds64 empty
interior cells and32 possible lectern/bell arrangements using only the saved
plain full-cube floors, air and roof blocks. This narrow arithmetic check
explains why furnishing is not the identified obstruction; it is not a second
Minecraft collision or readiness execution. The unsuccessful fixture restored
all attempted civic furniture, and the original lecterns remain original.

The same143 declared chunks already contain all nine eligible original
`City hall`/`Courthouse` lots in the retained metadata. The other four government
lots are Schools and remain ineligible. The
[complete candidate inventory](geometry/all-civic-candidates.json) shows:

| Original civic lot | Saved doors within the unchanged height bound | Initial-column obstruction |
| --- | ---: | --- |
| City hall `[75,-46]` | 0 | No candidate door |
| Courthouse `[74,-47]` | 0 | No candidate door |
| Courthouse `[74,-44]` | 2 | Native stairs; both doors also exceed96 from the observed home |
| City hall `[73,-47]` | 6 | Exterior stairs or interior bookshelf/chest/slab |
| City hall `[78,-45]` | 2 | Exterior stairs or interior chest; both exceed96 |
| City hall `[78,-47]` | 0 | No candidate door |
| Courthouse `[74,-50]` | 1 | Native stairs |
| Courthouse `[79,-45]` | 2 | Native stairs; both exceed96 |
| City hall `[73,-50]` | 3 | Exterior stairs or interior chest |

All16 retained lower doors have matching complete upper halves. None of these
doors has the two admissible initial columns required by the unchanged
observer. The successful bounded metadata query retained70 lots and one
municipal forecast among eight accepted cached sites. It supplies no second
already-qualified civic neighborhood. These observations do not justify an
arbitrary anchor, an enlarged search or scene, terrain edits, or a relaxed
physical predicate. Adjacent road-lot identity was not retained in this failed
report and is not inferred from pavement blocks.

## Original owners, source and resources

The original stopped Society and provider primaries are retained under
`original-owners/`, with their hashes in the stopped report. An independent
typed NBT read matched the Society CityLife bytes exactly to the stopped JSON.
Properties, businesses, households, civilians and public funds are empty;
initial capital and external money flows are zero. No infrastructure or
native-building registry primary was admitted.

`population-source.json.gz` retains hashes for3,038 source inputs,5,046
compiled/resource inputs and18 runtime artifacts. Every reported source input
was rehashed against the still-clean frozen runtime checkout. The original
native profile remained `-Xms512m -Xmx3G`; the diagnostic launcher retained its
previous512MiB Gradle daemon cap instead of the repository's2GiB Gradle default.

The199 one-second resource samples are retained in `native-memory.jsonl.gz`:

| Observation | Value |
| --- | ---: |
| Native peak sampled RSS and observed high-water mark | 1,741,008KiB (1,700.2MiB) |
| Gradle daemon peak sampled RSS | 771,728KiB (753.6MiB) |
| Lowest sampled `MemAvailable` | 2,566,300KiB (2,506.2MiB) |
| Sampler failures | 0 |
| Reported nonzero native exit or signal | None |

Cgroup memory counters were unavailable. RSS can include shared pages and
one-second sampling can miss intervals. This normally stopped run does not
explain population03's earlier exit137.

All files in the population02-retry,03 and04 run directories, including their
worlds, were hashed before this run and verified unchanged afterward.
`preserved-prior-runs.json` retains that complete comparison inventory.
`world-region-sha256.json` identifies the original population05 region files;
the full world remains in its original run directory. The periodically emitted
progress file predates the completed physical attempt; use the final report and
native failure stack for the reached stage.

`summary.json` links the retained payloads and their original digests.
`SHA256SUMS` covers this evidence directory. The scripts under `geometry/`
read saved files only; their temporary decoded chunk copy is separate from
every original world.
