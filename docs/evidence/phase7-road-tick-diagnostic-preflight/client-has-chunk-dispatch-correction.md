# Correction: the pinned client hasChunkAt gate is vacuous

This corrects the earlier static passenger audit (SHA256 `589cce88fa8930a5369ddad496255a0509c72d3f49d6057bb97a5c15fa5bf455`) and interpretation guide (SHA256 `8b970df42ada953b5b7fb89ab36a70f43ceb5baa344617aac67412d10392055c`). Their frozen original bytes are retained for provenance, but their claim that the LocalPlayer.tick conditional tests actual client chunk receipt is withdrawn.

The exact pinned source and compiled-bytecode call chain is:

1. `LocalPlayer.tick` calls `level().hasChunkAt(int blockX, int blockZ)`; compiled offset 12 invokes `Level.hasChunkAt(II)Z`.
2. `Level` inherits the `LevelReader.hasChunkAt(int,int)` default, which converts block coordinates to section coordinates and dynamically invokes `this.hasChunk(int,int)`.
3. The actual client level is `ClientLevel`. Its override `hasChunk(int,int)` returns constant **true**, confirmed as `iconst_1; ireturn` in the pinned compiled jar.
4. The BlockPos overload delegates to that same int overload and does not change this result.

**An absent client chunk cannot suppress the passenger Rot packet through this particular condition.** The earlier audit incorrectly followed the generic/cache hasChunk implementation without resolving the ClientLevel override. This is a source-analysis correction, not a newly observed gameplay cause.

The retained conclusions that a noncontrolling passenger sends Rot and PlayerInput when LocalPlayer.tick executes, that only MoveVehicle requires local control, and that the server passenger Rot handler updates ChunkMap.move after its teleport-ack guard remain supported by the exact bytecode. Whether and when the actual client tick and packets occur during a plateau is still unrecorded.

Do not use client own-chunk absence as the packet-gating mechanism in the prior guide's unresolved-cause table. Do not add `ClientLevel.hasChunkAt` as a purported real cached-chunk-availability observation: it would always report true here. A direct read `ClientChunkCache.getChunk(x,z,ChunkStatus.FULL,false)` is the separate real cached lookup; even its null result would not show that this LocalPlayer conditional blocked a packet.

The minimal hosted road helper is server-only and is unaffected; no observer source, workflow, fixture, timing or native state has changed. The prepared parser does not infer client chunk or packet state and requires no semantic change for this correction. No causal claim has been made from either run's missing client observations.

Pinned primary source copies and compiled dispatch are retained beside this correction: LocalPlayer.java, LevelReader.java, Level.java, ClientLevel.java, ClientChunkCache.java, native-passenger-tracking.javap and native-client-chunk-dispatch.javap. The associated receipt records their hashes and the exact mapped jar hash.
