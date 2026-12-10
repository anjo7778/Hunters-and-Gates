# Native component terrain preparation

The original `90093053751e85acca14901397538c73060998e0` hosted native run
failed five assertions and then reached the normal server's 60-second watchdog.
The watchdog is a separate failure from those assertions. Its server-thread
stack stopped in `NativeSocietyCityLifeGameTests.Fixture`, at the synchronous
`level.getChunk(cx, cz)` loop that prepares the original service fixtures.
Native noise generation was active while the server thread waited for that
cold, remote terrain. The original evidence is in
[run 48617724151, native-components job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48617724151/job/149412278362).

The runner already prepared the 16 arena columns asynchronously. The two
reviewed city-life cases also use the original nine remote facilities, outside
that arena. Their shared geometry now comes from the fixture owner itself;
the fixture's coordinates, identities, rooms, state setup, and assertions
remain the same. Both cases retain their original 120-tick deadlines.

The native unrotated structure block is at `(16384, 199, 16384)`. The fixture
formula therefore places its first facility at block X/Z `296608`. These are
the exact footprint columns:

| Original facility | Chunk X | Chunk Z | Columns |
| --- | --- | --- | ---: |
| Penthouse | 18538–18539 | 18538–18539 | 4 |
| Training center | 18542–18544 | 18538–18540 | 9 |
| Workshop | 18547–18548 | 18538–18539 | 4 |
| Hotel | 18551–18552 | 18538–18539 | 4 |
| Shop | 18554 | 18538 | 1 |
| Hospital | 18557–18558 | 18538–18540 | 6 |
| Apartment | 18561–18562 | 18538–18539 | 4 |
| Police station | 18564–18565 | 18538–18539 | 4 |
| School | 18567–18568 | 18538–18539 | 4 |

The total is 40 footprint columns. The original flags-3 entry block writes also
read adjacent blocks through native shape updates. Every entrance lies on the
north chunk edge, adding nine columns at Z `18537`, with X values
`18538, 18543, 18547, 18551, 18554, 18557, 18561, 18564, 18567`.
The fixture helper derives these neighbors from the actual entrance writes;
the runner does not carry a second copy of facility offsets or dimensions.

The runner prepares the 49 service-support columns and the original 16 arena
columns, with an exact union of 65. The two distant cold regions share one
fixed six-minute (360,000 ms) total preparation deadline. A single monotonic
start is recorded before the first scheduling tick; no tick, completed column
or region resets it. The same deadline is checked immediately before admitting
the first case. At most two requests per real server tick, four pending futures,
the normal 60-second server watchdog and all original case limits remain unchanged.
It observes only completed native futures and loaded FULL chunks. It never
joins a future, pumps the server executor, changes terrain generation, starts
a case early, or changes a case deadline. Temporary FULL tickets are released
on completion or abort. The original summary records the separate arena and
support counts, all exact support coordinates, total deadline and scope, request
limits, elapsed time, and retained tickets. The native evidence reader requires
all 65 requested columns ready, no pending futures or retained tickets, the
original 16/49 split, all 49 distinct service-support coordinates, and completion
strictly before the single deadline. Missing bounds, a per-stage or per-tick
allowance, non-finite durations and incomplete preparation cannot qualify.

## Original three-minute attempt remains blocked

The local run `f9d0ba80-7d68-417d-96bd-2e5f51d5d176` executed source
`2dd6b228dd678e5e5f49de8a41f46ff661bad69a` with the original three-minute
deadline. Its unmodified summary records `status: blocked`, 180,021 ms elapsed,
16/65 columns ready, 20 requested, four pending, 3,526 real server ticks,
`runner_started: false`, and zero finished batches. All 68 outcome records
have `started: false`. Cleanup left zero preparation tickets.

The console first recorded four arena columns ready at 113,723 ms, 15 at
118,772 ms and all 16 at 123,729 ms. Its last progress line was 16/65 at
178,722 ms; the first service-region futures were still pending at the total
deadline. The server continued ticking and shut down normally after the setup
failure. Its successful Gradle/process exit is not a native component pass.
The six-minute allowance addresses two cold regions sharing the earlier single
three-minute budget; it is a new bounded qualification attempt, not acceptance
of the failed execution or proof that the next attempt will finish.

Original evidence identities:

| Evidence | SHA-256 |
| --- | --- |
| `addon/build/alpha1-native/f9d0ba80-7d68-417d-96bd-2e5f51d5d176/alpha1-native-summary.json` | `e608e82af4d3a49e1e029cc1f78add679de9d02224c72e075504a966b19f6c23` |
| `alpha1-native-expanded68-isolated.log` | `21a21b62d71c2a5d3d634319b0dc1c608f20cf709841c3aa53fa4aa98fb95435` |

The earlier compilation and direct geometry check covered the original
preparation source. The updated reader's 14 Python regression tests cover
incomplete preparation, retained tickets, changed request limits, invalid or
reset deadlines, malformed support evidence and a bounded component-only result.
They do not establish a fresh Java/native runtime pass.
The combined normal-world run must still demonstrate that every column becomes
FULL within the declared six-minute total deadline and all 74 currently selected
cases finish, including the two cold-load and four service/policy additions.
A deadline failure remains a failure; this preparation change
does not establish native component or release acceptance by itself.
