# Authoritative clarification: FULL generation and accessible-chunk promotion

This clarification accompanies the frozen interpretation guide with SHA256 `8b970df42ada953b5b7fb89ab36a70f43ceb5baa344617aac67412d10392055c`. Its original bytes remain unchanged. Use this distinction when reading the guide's radius-two readiness rows and the upcoming diagnostic; no new run result is claimed.

Pinned `ChunkMap.prepareEntityTickingChunk` calls `getChunkRangeFuture(holder, 2, ... FULL)`. That method looks up each **updating** holder and invokes **scheduleChunkGenerationTask(ChunkStatus.FULL)**. The corresponding cached generation slot exposed by the observer is **generation_futures["minecraft:full"]**. `ChunkStatus.getName()` returns the full registry key string, including the namespace.

The observer's separate **full_future** is `ChunkHolder.getFullChunkFuture()`, which reflects accessible-chunk status promotion through `prepareAccessibleChunk`. It is not the same future as the cached FULL generation slot. The helper observes existing **visible** holders; it does not prove identity with every updating holder used by an earlier scheduled range operation.

| Recorded combination | Supported interpretation |
| --- | --- |
| A neighbor's generation_futures["minecraft:full"] is pending while the body's entity_ticking_future is pending | An unfinished native FULL generation dependency candidate is visible in the actual radius-two footprint. This is still a point-in-time observation, not a retained dependency graph or proof of the producer/cost. |
| A neighbor's full_future is pending, but its generation FULL slot succeeds | Its accessible-chunk promotion is unfinished. Do not label this unfinished FULL generation or claim that it blocks the body's entity-ticking range dependency. |
| All 25 visible generation FULL slots succeed, but center entity_ticking_future remains pending | The cached observed generation set is complete; a continuation, a holder transition or a visible/updating correspondence question remains. No deadlock or missing callback is proved. |
| All 25 accessible full_future values succeed | This is generally stronger observed readiness, but reads can complete at different instants and holder identity correspondence remains unproved. Retain both generation and promotion states explicitly. |
| Generation FULL is absent, unloaded_or_error, exceptional or missing from a truncated/malformed row | Report that exact state; do not silently substitute the accessible full_future or claim a pending generation dependency. |

Static primary sources: `ChunkMap.java` methods getChunkRangeFuture, prepareEntityTickingChunk and prepareAccessibleChunk; `GenerationChunkHolder.java` methods scheduleChunkGenerationTask and getAllFutures; `ChunkHolder.java` getFullChunkFuture; `ChunkStatus.java` getName. Copies are retained beside the original guide and their byte hashes are recorded in this clarification's receipt. No live world method was invoked.
