# Road diagnostic fixture with optional Society absent

The complete modern native profile exposed a test lookup problem on
2026-12-02. The no-load road diagnostic itself passed with Hunter Society
installed, but its native regression used `Class.getDeclaredMethod` to reach
the private production sampler. On Java 21 that lookup resolved unrelated
method signatures on `RoadTrafficServer`, including `SocietyHunterProfile`.
When the optional Hunter Society runtime was absent, the fixture failed at
lookup before invoking the sampler.

## Retained failure and exact source

The local combined source `12a5603fd99af7b52c559c2fe3a8708bedfcfd10`, tree
`0b9489ad6fc1ed512626e9ddf9047eb37d6e5117`, completed all 574 full-profile
native tests successfully. Its complete absence run selected 384 tests and
failed only
`actualRoadDiagnosticRetainsLoadedObstacleWithoutLoadingAbsentTargetChunk`.
The other 383 passed, with no errors or skips. Both local profile transitions
also passed: 71 city-only holders, then 91 restored full-profile holders.

The independent hosted run reproduced the same result on the later source
`e5c9575f2b0721eecfd25c4be5f287c915ee7b50`, tree
`70299c7f4c18653f1e0d38f1f034348f7f173d42`:
[workflow 46929313473, native job 143633088906](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46929313473/job/143633088906).
Its original XML records 574 full-profile passes and the same single failure
among 384 absence tests. City-only isolation passed; the final full-profile
restoration step was skipped after the failure. The hosted native lane is
therefore a failed acceptance result. The original ZIP and authenticated job
log are retained, including the stack at `Class.getDeclaredMethods0` and the
missing optional type.

## Narrow fixture correction

Source `ba68e80faf60a9fb4368423a8d71a97c004ad582` changes only
`NativeTransportRoadDiagnosticsGameTests`. It uses
`MethodHandles.privateLookupIn(...).findStatic(...)` with the exact existing
`Map blockDiagnostics(ServerLevel, AABB)` signature, then `invokeExact`.
This resolves the sampler directly without enumerating unrelated optional
method signatures. The test method declares `throws Throwable` for the method
handle invocation; its native `static void(GameTestHelper)` entry remains the
same.

The correction leaves the production source, native dependency selection,
workflows and every diagnostic assertion unchanged. The test still places the
same stone in a real loaded chunk, begins with the adjacent target chunk
absent, repeats the partial observation three times, checks explicit
unavailability and the loaded collision fact, and verifies the fully loaded
control. It preserves the exact loaded chunk, obstacle and forced-chunk set,
restores the obstacle afterward and retains its 200-tick limit. The test is
still selected when Hunter Society is absent.

## Corrected-source native verification

On `ba68e80faf60a9fb4368423a8d71a97c004ad582`, the complete absence run passed
**all 384 native tests**, with zero failures, errors or skips. Its actual mod
list omits Hunter Society and retains the city and transport engines; its
isolated runtime links 53 GameTest holders. The previously failing diagnostic
executes the real sampler and records the absent adjacent chunk, three reads
and successful loaded control.

A separate fresh full-profile world then passed the same diagnostic fixture:
**one selected native test**, zero failures, errors or skips. The explicit
diagnostic filter selected one of 574 registered tests, so this result is not
a new complete full-profile acceptance claim. It verifies that the corrected
lookup also works with Hunter Society installed and the full 91-holder runtime.

The corrected source then passed the explicit city-only isolation check with
71 holders and restored the full profile with 91 holders. These transitions
use their distinct compiled outputs; they do not reuse the absence profile as
evidence for the full runtime.

## Evidence boundary

The [evidence record](evidence/phase4-road-diagnostic-optional-fixture/record.json)
binds corrected-source executions to their actual source and retains both
earlier failed absence runs. Original full-profile passes are attributed to
their original sources. Focused native executions are identified separately
from complete batches; they do not replace the remaining final-source,
rendered, publication or pack-activation gates.

The earlier [production no-load correction](PHASE4_ROAD_DIAGNOSTIC_NO_LOAD.md)
and its negative live-level control retain their own evidence and scope. This
fixture lookup failure does not explain an earlier generated road journey or
alter any chauffeur stop or driving policy.
