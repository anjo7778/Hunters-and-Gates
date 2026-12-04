# Native Metro floor binding for original 30de

This is a static source and asset audit, not a native runtime replay. The full cached MTR JAR was independently rehashed to the exact dependency pin: 110,673,298 bytes, SHA256 `ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa`.

The original job log records model `light_rail_3r_rht`, car 0, vehicle `-7381122440913178068`, local rider position `[1.1596342431302924, 1, 0.6089318835359452]`, zero ordinary input requests and an empty floor target. [original-metro-rider-input.log](original-metro-rider-input.log) preserves the exact timestamped lines 6748–6801 selected from the original full log; it is a log selection, not a ZIP member.

## Exact native construction

The model entry is `vehicles[223]` in the original MTR resource index. The primary model uses `light_rail.bbmodel`, the `light_rail_3r.json` part properties and the `light_rail_rht.json` position definitions. The `door_floor` children remain separate cuboids throughout the native model loader and cache construction.

| Native central part | Resulting local AABB `[minX,minY,minZ,maxX,maxY,maxZ]` |
| --- | --- |
| Main door floor | `[-1.125,1,-1,1.125,1,1]` |
| Narrow doorway floor | `[1.125,1,-0.875,1.25,1,0.875]` |
| Doorway | `[1.25,1,-0.875,1.5,1,0.875]` |

`BlockbenchElement.setModelPart` applies the exact division by 16 and an intermediate Z reversal. The non-flipped part calculation reverses Z back, adds the part position divided by 16, and adds the authored `modelYOffset=1`. The selected central door uses position `(0,0,0)`. The resulting doorway equals the original recorded doorway.

All three explicit vehicle models together contribute **12 floors and 3 doorways**. The two overlay models contain no FLOOR parts. The modern resource constructor supplies no legacy extra-model supplier; bogie holders do not append floor boxes. The empty-floor/empty-doorway fallback is not taken. The derived cache therefore remains below the original 32-floor bound.

## Original controller implication and limits

The original source `1803b3ea` first requires each candidate floor to contain the current center. This excludes the main floor because `1.159634 > 1.125`. The only containing floor in the derived list is the 0.125 m doorway strip; it cannot contain an ordinary 0.6 m player footprint inset by a further 0.0001 m on each side. This identifies a concrete source mechanism for the zero target/input result with the pinned built-in geometry.

The audit does **not** dump the old runtime floor list or rule out a runtime resource override. The recorded model, doorway and local position match the construction; actual body width was not separately emitted. The audit does not attribute the later fall to this rejection or establish that a new ordinary-input request will receive server acknowledgment. It changes no native geometry, actors, authority, bounds or clocks.

[native-floor-binding.json](native-floor-binding.json) binds the original log and source, the exact dependency pin, every inspected class/asset member, selected method-code hashes, all derived floor/doorway boxes and these limitations. [selected-native-assets.json](selected-native-assets.json) contains labeled selections of the original asset data. [selected-transform-bytecode.txt](selected-transform-bytecode.txt) is a pure-Python disassembly of the hash-bound original methods. Computed member Git hashes in the report identify bytes; only the separate handoff's uploaded proof entries claim actual immutable Git uploads.
