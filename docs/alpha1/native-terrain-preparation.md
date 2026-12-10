# Native component terrain preparation

The original `90093053751e85acca14901397538c73060998e0` hosted native run
failed five assertions and then reached the normal server's watchdog.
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

The runner prepares the original 16 arena columns, then the 49 service-support
columns, with an exact union of 65 and one fixed 360,000 ms total deadline.
The original monotonic start covers both regions and every scheduling interval
before the first case. The second region starts only after every arena column
is genuinely FULL and its pending set is empty. That boundary freezes the
arena's diagnostic elapsed time; it never starts another admission clock.
The city-life diagnostic duration is the observed total minus that fixed arena
duration, so both regions account for the entire total without a dropped gap
or reset. The same total bound is checked on every preparation tick, at the
region boundary, and again immediately before admitting the first case.
At most two requests per real server tick, four pending futures, the normal
60-second server watchdog and all original case limits remain unchanged.
It observes only completed native futures and loaded FULL chunks. It never
joins a future, pumps the server executor, changes terrain generation, starts
a case early, or changes a case deadline. Temporary FULL tickets are released
on completion or abort. The original summary records the separate arena and
support counts, both ordered diagnostic region durations, all exact support
coordinates, request limits, total elapsed time, and retained tickets. The
native evidence reader requires
all 65 requested columns ready, no pending futures or retained tickets, the
original 16/49 split, equality with the exact 49-coordinate support set, and
completion strictly before the fixed six-minute total deadline. Missing or
changed total bounds, an independent per-region allowance, a reset clock,
region durations that do not sum to the total, non-finite durations and
incomplete preparation cannot qualify. A set of 49
distinct but substituted or translated coordinates is also rejected.

The runner persists a `running` summary and progress log after every original
batch's terminal hook. This retains completed outcomes if a later case or the
watchdog stops the process. Those checkpoints never qualify as success: only
the terminal observer can publish `passed`, after all 74 selected cases,
all original batch hooks and the native XML reporter have finished.

The geometry extraction from `49eb9fc7ef7081d512b29d633623981a327601b6` is
retained. The single total-clock policy is reintroduced by
`186d217a29212726a19c02fa8f574d8f7f7606bc` after the separate-stage source-043
attempt documented below.
The flags-3 entry writes were already present in `35fe6da9`; the additional
support prepares their existing neighbor reads without changing fixture
semantics. The later batch checkpoints and exact-coordinate reader checks are
also retained. The earlier reader checked only 49 distinct coordinate pairs;
the current reader checks the actual expected coordinates as well.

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
That failure used an earlier single three-minute allowance. It remains blocked;
changing the later preparation policy does not qualify it.

Original evidence identities:

| Evidence | SHA-256 |
| --- | --- |
| `addon/build/alpha1-native/f9d0ba80-7d68-417d-96bd-2e5f51d5d176/alpha1-native-summary.json` | `e608e82af4d3a49e1e029cc1f78add679de9d02224c72e075504a966b19f6c23` |
| `alpha1-native-expanded68-isolated.log` | `21a21b62d71c2a5d3d634319b0dc1c608f20cf709841c3aa53fa4aa98fb95435` |

## Original separate-stage attempt remains blocked

Source `04327a8aaf5b24a0e7ecc5f479a30adf6e754e7d`, workflow
[48640790250](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48640790250),
native run `e2dbb67a-a41c-4b78-83c4-6133b1c547e3`, retained the separate
180,000 ms caps. Its original summary records `status: blocked`, 302,813 ms
total, 50/65 columns ready, 54 requested, four pending, 6,056 real ticks,
`runner_started: false`, zero finished batches and all 74 cases unstarted.
The arena took 122,782 ms; the 49-column city-life region hit its stage cap at
180,030 ms. The old independently rounded region values differ from its total
by one millisecond. Cleanup left zero preparation tickets, and there is no
gameplay XML result to qualify.

The original native artifact `16455380034` has SHA-256
`664265ee2480f623458664af41f4c3b5c528752d5b3390be0657d5246da630db`.
The original summary has SHA-256
`aca898b3c9de17b42c69f094cae23049c910f1c7e5a1aaf947535552a1dda56e`.
Those failed bytes and their original stage policy remain unchanged.

The correction deliberately relaxes the individual 180,000 ms region admission
limits while preserving the same 360,000 ms combined preparation ceiling. The
16-column arena and 49-column service-support workload share that fixed total;
this is a test-harness budget recalibration, not a terrain-generation optimization
or a new gameplay performance claim. It adds no requests, concurrency or retries,
and a run reaching 360,000 ms still fails before any case starts. The blocked
043 run does not prove that its remaining columns would have finished inside
the total deadline. Its original failure is not reinterpreted under the new policy.

The earlier local source-49 run `2dd35844-b224-463b-8f25-a25d2a57c55e` did
prepare all 65 columns in 278,698 ms under one total clock, then completed
73/74 native cases with a historical identity assertion failure. This is
evidence that the original geometry has completed within that finite allowance
on that host; it is neither a native pass nor qualification of a later source.

## CI resource alignment and compared source-043 evidence

Source `04327a8aaf5b24a0e7ecc5f479a30adf6e754e7d` produced different original
preparation outcomes under the same game heap, processor cap and stage limits:

| Original execution | Arena stage | Service-support stage | Prepared | Native outcome |
| --- | ---: | ---: | ---: | --- |
| Local run `7cd8591f-69bd-4ea0-b7ba-351041bc83fa` | 98,670 ms | 162,101 ms | 65/65 | All 74 cases executed; 73 passed and one failed. This is not a component pass. |
| Hosted run `e2dbb67a-a41c-4b78-83c4-6133b1c547e3`, workflow `48640790250` | 122,782 ms | 180,030 ms, rejected | 50/65 | Setup blocked; zero cases started and zero batches finished. |

The hosted original summary records 54 requested columns, four pending native
futures and 6,056 real ticks over 302,813 ms. Cleanup left no preparation tickets.
The four pending columns were `(18561,18537)`, `(18561,18538)`, `(18561,18539)`
and `(18562,18538)`. In the preserved save after shutdown, their native status
is `minecraft:initialize_light`. Across all 49 support columns, 34 are FULL,
five are INITIALIZE_LIGHT, nine are FEATURES and one is CARVERS; the local save
has all 49 FULL. These saved statuses corroborate unfinished native preparation,
but are not live worker stacks or a diagnosis of why it ran more slowly.

The original hosted artifact `alpha1-native-04327a8a.zip` is retained with
SHA-256 `664265ee2480f623458664af41f4c3b5c528752d5b3390be0657d5246da630db`.
The actual settlement generation domain had completed before either run began
component terrain preparation. The hosted progress records continue near 20
server ticks per second; they do not show a server-tick deadlock. Neither the
original logs nor the summary recorded enough CPU, memory, GC or chunk-worker
state to attribute the timing difference to resource contention.

There is an observed launch-configuration mismatch: this hosted native job used
the repository's default Gradle 2 GB heap and parallel-worker settings, while
the isolated local helper and existing rendered lane limit the Gradle process
to 768 MB, two active processors, no parallel execution and one worker. Only
the native-components launcher is now aligned with those existing settings.
The game remains at 4 GB and two active processors. This launcher-only change
did not alter preparation timing. The separate harness recalibration described
above now relaxes each region's former 180-second cap while preserving the
single 360-second overall ceiling. All 65 coordinates, two requests per tick,
four pending futures, native watchdog and original case limits remain unchanged.
The source-043 setup failure remains a failure. Resource contention is an
unconfirmed explanation; neither the resource alignment nor the budget
recalibration promises or establishes a pass. A later combined pass would not
by itself establish which change affected preparation time.

Before launch, a small `test-results/alpha1/native-environment.json` records
the exact source, host CPU count, affinity count, available cgroup CPU-quota
fields, MemTotal/MemAvailable and the explicitly declared Gradle/game settings.
Missing platform readings remain null. It does not dump the environment,
collect secrets, sample gameplay or serve as an acceptance receipt. The existing
artifact step retains it alongside the original native evidence. The subsequent
candidate must still finish preparation under the revised total-clock policy
and every original case within its unchanged limit; the intervening source-6b
execution must retain its own outcome.

Focused source checks parsed the changed workflow, compared every unrelated job
and retained native step with source 6b, and executed the actual recording snippet
in disposable directories. The record preserved an earlier file on repeat and
kept unavailable resource readings null. No Gradle or game process was launched
for this change; these checks do not qualify the revised native launch.

## Correction validation

The focused native-evidence reader suite passes all 20 tests. It retains the
exact-coordinate, incomplete-preparation, ticket, concurrency, source, inventory,
XML and component-only controls. New timing controls admit a region taking more
than three minutes only when both completed regions fit the unchanged total,
reject exactly 360,000 ms and larger totals, require coherent diagnostic sums,
and reject old per-stage receipts instead of relabelling them. Negative duration
and boundary cases require the intended rejection reason so an unrelated
inconsistency cannot make the test pass.

Actual Java 21 mapped compilation of the changed `Alpha1NativeRunner` and its
unchanged `NativeSocietyCityLifeGameTests` geometry owner also passes against
176 retained dependency entries. No Gradle or game process was launched for
this correction.

The 74-case inventory and every selected method remain unchanged. A fresh
normal-world run must still prepare every original column within the total and
complete all 74 cases, including the two cold-load and four service/policy
additions. Compilation and reader tests do not establish native component,
rendered, installed-candidate or release acceptance.
