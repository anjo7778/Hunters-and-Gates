# Saved road geometry for the native corner investigation

This directory preserves the actual seed 70 road construction checkpoint from the successful `ca196f1` coastal replay, the unchanged analysis script, its results, and the relevant `800ca0b` source snapshots. `manifest.json` records the exact size and SHA256 of every original input and output. This is static source-equivalent analysis, not evidence that a native vehicle drove any derived route.

The original compressed NBT checkpoint has SHA256 `4fba3cd04a71939534335238aebc6a57ec9f1627fd85cb2da7f7184b7778e707`. Its construction fingerprint is `112e71d3bde0b88596eb7e18a7e4f32790011eb00a2828dfc9fe12386a6682b6`, policy 2, with 1,551 vertices, 1,575 spans and 75 saved access endpoints. It is not the seed 29 normal-world road graph.

## Source-equivalent route analysis

`analyze_saved_corners.py` is the original read-only analysis, preserved byte for byte with its original workspace paths. It decodes the native saved data, uses the source's sorted-adjacency Dijkstra ordering and strictly-smaller predecessor replacement, and applies the source's collinear path compaction. The closure set is empty. `saved-corner-analysis.json` retains every classified context, its endpoint IDs and complete compacted route.

Across 5,550 ordered endpoint shortest routes, the analysis found 1,462 distinct oriented compacted turn triples; 599 have an adjacent segment shorter than 16 metres. The interior four-point contexts include 299 oriented S-jogs and 56 oriented U-pairs. These four-point counts are not a partition of the turn-triple count. A route can contain multiple classes. A one-metre U connector is therefore admitted by this actual construction; extending fixed two-metre corner miters to every such connector could reverse its inner lane. The bounded sampler experiment and actual native vehicle results belong to their separate source and runtime evidence.

For replay outside the original workspace, use the retained NBT file for `DATA` and the retained `RoadVehicleRoute-800ca0b.java` bytes for `source_bytes`. Those path substitutions do not change the analysis algorithm. The result's original path field will differ if the file is relocated.

## Exact bank-to-arena U context

The full compacted route is:

```
(336,-3904), (324,-3904), (324,-3944), (328,-3944),
(328,-4000), (324,-4000), (324,-4001), (404,-4001),
(404,-3952), (416,-3952)
```

The short U is the internal `4 / 1 / 80` metre sequence. Its real approach is 56 metres and its following leg is 49 metres. A four-point standalone fixture omits that approach and changes the native heading history; its failure does not alone establish a failure of the full route.

`bank-arena-original-neighborhood.json` retains 18 exact original vertices, 17 exact original spans, every `halfY` grade break, the original indices and full route. It includes the physical spans and junction aprons contributing to the bounded scene. A source-equivalent comparison of full-plan and retained-subset surface queries matched every one of the 7,178 integer columns in x=316..412, z=-4009..-3936. At the truncated fixture's failed block `(324,-4008)`, the actual full plan reports halfY=138, distance 7, shoulder=true; `(324,-4007)` is paved at distance 6. Adding the omitted approach does not turn that shoulder into pavement, but it restores the real approach direction.

This directory does not claim that the exact graded neighborhood has been executed in Minecraft. The checkpoint handoff records that enhancement as unexecuted; the existing native full-approach U trial used translated flat pavement. No source, original save, vehicle, closure, road plan or world was modified by this analysis.
