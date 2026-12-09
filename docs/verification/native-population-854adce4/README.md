# Population04: physical home refusal after normal native execution

**Population qualification failed.** The exact original native process on clean
source `854adce44bc3e0972a466435549ed466aa014413` generated its declared scene,
reached the home observation, saved its world and stopped normally. Both the
fresh report and stopped report are `failed`. Gradle's successful exit is not a
population pass, and no reopen was admitted.

The failure was:

```text
Actual native HouseLot at [76, -51] lacks the required complete reachable ground-floor furniture and road access
```

No native home, police premises or workshop was admitted. The independently
decoded original Society primary contains no properties, businesses, households
or civilians and has zero initial capital and external flows. There was no
employee publication, walk, wage, regional cargo or recovery observation.

## Exact process and source

| Item | Observed value |
| --- | --- |
| Frozen source | `854adce44bc3e0972a466435549ed466aa014413` |
| Run label | `native-population-04` |
| Original task | `runCityPopulationNative` |
| Native runtime | Pinned original pack/provider; 18 artifacts |
| Source manifest | 3,036 source inputs; 5,044 compiled/resource inputs |
| Native heap | Original `-Xms512m -Xmx3G`, confirmed in the native log |
| Gradle daemon | Existing 512 MiB launch cap; repository default is 2 GiB |
| Metadata query | 3.629 seconds; original bounded query and seed 9 |
| Declared scene | 143 chunks, within the unchanged 196-chunk limit |
| Actual doorway limit | Unchanged 96 blocks |
| Process duration | 189.817 seconds |
| Process result | Launcher exit 0; native save and normal shutdown complete |

The selected original metadata was HouseLot `(76,-51)`, Courthouse
GovernmentBuildingLot `(74,-50)` and StoreBuildingLot `(80,-47)`. The declared
rectangle was `(71,-54)` through `(83,-44)`. The original failure stack reached
`furnish()` after the existing stage-one guard had finished the declared loads
and required their entity readiness. The periodic progress report was last
written before those loads; its cursor zero is not evidence that no chunks
loaded. The original generated world, region hashes and final failure report
are retained separately from that earlier progress snapshot.

No heap, scene, time limit, dependency pin, observer, source, or acceptance gate
was changed during this invocation. `preserved-prior.json` records the earlier
population02 and population03 reports and worlds; their report hashes were
checked again after this invocation and remained unchanged.

## Resource observations

The reviewed wrapper sampled the launch namespace once per second, producing
191 observations without a sampling failure. Maximum sampled native RSS was
1,628,404 KiB (1,590.2 MiB); the maximum observed native high-water mark was
1,628,616 KiB. Gradle's sampled peak RSS was 753,320 KiB. Minimum visible
`MemAvailable` was 1,991,664 KiB (1,945.0 MiB).

No signal or nonzero native exit was reported. Cgroup memory counters were not
available in this namespace. RSS may include shared pages; visible available
memory is not a process limit, and one-second samples do not establish an
unobserved peak. This run establishes a physical qualification refusal and
normal shutdown. It does not explain population03's earlier exit 137.

## Read-only physical diagnosis

The stopped original HouseLot has six complete lower/upper door pairs at Y=65,
within the unchanged observer scan, and one original complete yellow bed.
The two exterior jungle doors are at `(1230,65,-811)` and `(1230,65,-805)`.
Immediately outside each is a clear grass-supported column with surface Y=65.
Every column of the eastern adjacent boundary, X=1232 and Z=-816 through -801,
contains a dry original bottom stone slab at block Y=65 with two air cells
above it. Its pedestrian surface is therefore Y=65.5.

The reviewed production `NativeStorefrontObservation.Reader` begins its support
search at `feetY - 1`. For this doorway it inspects Y=64 downward and never
examines the original slab at Y=65. The lower asphalt/grass support fails its
air-headroom check because that slab occupies the cell above. This is a concrete
missed upward half-step even though the existing connector rule permits adjacent
surface differences up to one block. The provider already includes its original
stone-slab sidewalk material. Recognizing this surface requires no new terrain,
material, larger step allowance or larger scene.

`geometry/` retains original door/bed states, supporting columns, the entire
east boundary and the containing original region hash. A separate arithmetic
diagnostic over the saved plain-cube/air cells finds 8 and 15 empty furnishing
candidates reachable from the two exterior-door interiors, respectively, with
11 and 69 separated two-bed arrangements before the fixture's existing cap.
That diagnostic does not execute native voxel-shape, furniture or provider
qualification, and does not establish that correcting the support search will
make every subsequent gate pass.

## Retained evidence

- Exact fresh, stopped and earlier progress reports.
- Complete source/class/runtime manifest and original process log, compressed.
- Complete resource samples, launch record and the exact hashed launcher inputs.
- Original stopped Society/provider primary bytes, verified against their final
  world counterparts and the stopped report.
- Original region-file hashes and the read-only physical diagnostics.
- Structured result, resource measurements and payload provenance in
  `summary.json`; checksums in `sha256.json`.

The stopped full world remains at
`native-population-runtime-02/addon/build/city-population-native-native-population-04/world`.
It is not replaced with a passing scene and is not used as evidence of native
population, police attendance, towing or regional delivery.
