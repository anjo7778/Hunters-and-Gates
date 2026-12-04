# Original coastal endpoint-exploration timeout

Published head `333af9fc5f147b9323441d98324437d46d007d69`, tested merge `18ef0c2ec97684a781ada79dbd55576b0a28218c`, exact tree `118f56778dcdcac7e4f563658ba87e66811acabf`.

The hosted coastal fixture failed at 22:54:52 UTC on 2026-12-04 while exploring the generated endpoint footprints. Its original 240,000 ms step limit expired at 240,041 ms (sequence 26); total fixture time was 386,765 ms of 2,700,000 ms. The later boarding-readiness step had not begun.

The original log records all 16 origin footprint chunks, x=182..185 and z=-109..-106, reaching FULL. The first took 2,513 native ticks / 125,608 ms; the last completed at 22:53:34.833. No later endpoint completion is logged before the watchdog. The result's zero explicit request count is RenderedModernWorldSmoke.chunkRequests, a separate counter from the transit explorer's RenderedModernTransitJourneys.explicitRequests. The former is exported in the last completed report; the latter reaches 16 completed requests in the original log. No pending request coordinate was measured; a subsequent queue entry is source-based inference only.

The bounded thread snapshot shows the server running ChunkMap unload scheduling, the renderer drawing clouds, and Worker-Main-2 / Worker-Main-3 waiting. It also records redacted thread 55 RUNNABLE in native NoiseChunk.wrap and DensityFunctions mapAll generation symbols; the workers were not all idle. It contains no pending-future or holder operands, so it does not by itself establish which chunk that generation serves or why exploration exceeded the bound. No boarding, paid journey, return, pause, or reopen pass is claimed.

## Preserved originals

- `result.json.gz`: original result, losslessly compressed.
- `diagnostic-latest.log.txt.gz`: original artifact log, losslessly compressed.
- `diagnostic-watchdog-modern-smoke.txt.gz`: original bounded thread diagnostic, losslessly compressed.
- `creation.png`: unchanged original creation screenshot.
- `artifact-metadata.json`: provider metadata and exact source binding.
- `receipt.json`: original/preserved byte counts and SHA-256 pairs, original archive digest, exact published source hashes, and extracted factual operands.

Every preserved payload was checked against its member in the retained original ZIP. The gzip timestamp is fixed to zero; decompression exactly reproduces the artifact bytes. This failure precedes the unpublished acquisition/fuel follow-up corrections.

[Original CI job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47433144412/job/145391371739)
