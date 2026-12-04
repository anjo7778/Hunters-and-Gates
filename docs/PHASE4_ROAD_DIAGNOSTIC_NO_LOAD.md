# Road diagnostic inspection preserves unloaded chunks

The final acceptance review found that `RoadTrafficServer.diagnostics` sampled
its target box using `ServerLevel.getBlockState`. That native accessor can load
a missing chunk. A diagnostic request could therefore change the condition it
was intended to explain. This finding does not establish the cause of any
earlier rendered journey failure.

Source `7e80ed68ee1ca8fbf1e3e83b87df17949c6908ad` changes only this diagnostic
block inspection. It reads already loaded native chunks and supplies the same
loaded-only view to collision-shape neighbor queries. Existing block entities
are read from the loaded map. The original `rigidBoxBlocks` field retains known
collision facts; `rigidBoxBlocksAvailable=false` and `rigidBoxUnloadedChunks`
explicitly identify unavailable terrain. These fields do not authorize driving.
The chauffeur, route geometry, physical stop decisions and observation timeouts
are unchanged.

## Actual native regression

The regression invokes the production sampler against a real `ServerLevel`, a
known native chunk containing one stone obstacle, and an adjacent absent target
chunk. The previous live-level loop was first factored into the same helper
without changing its operations. It failed the unchanged test by loading that
target. The corrected source passed: three repeated partial observations kept
the target absent and retained the actual stone collision; a fully loaded
control retained ordinary diagnostic values. The original loaded chunk,
obstacle and forced-chunk ownership remained unchanged.

The first setup attempt used ordinary block placement at the chunk boundary;
its neighbor notifications made the absent-chunk precondition false. That
invalid fixture attempt is retained separately. Direct native chunk placement
of the fixture obstacle removed that setup side effect before the matching
negative and positive executions.

The positive run passed **one native test**, with zero failures, errors or
skips, plus client/GameTest compilation and full-profile runtime-holder
isolation. The [evidence record](evidence/phase4-native-diagnostic-no-load/record.json)
retains original XML/logs, exact fixture/source snapshots and SHA-256 digests.
This bounded native observation test covers the sampler. Complete generated
travel, all final-source acceptance jobs, publication and activation remain
their separate required gates.

The later complete optional-runtime batch found and corrected a test-only
reflective lookup problem when Hunter Society is absent. Its
[separate follow-up record](PHASE4_ROAD_DIAGNOSTIC_OPTIONAL_FIXTURE.md) preserves
the failed batches and exact-signature fixture correction; the production
sampler and all of this regression's assertions remain unchanged.
