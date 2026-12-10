# Local native qualification attempts: 39f334a3 and e1b70fad

Recorded 2026-12-10T19:31:14.001301Z. Both attempts selected 68 native cases; **neither started
or completed a case**. Neither source is qualified by these attempts. The
[JSON record](local-native-attempts-39f334a3-e1b70fad.json) retains exact original
paths, byte sizes, SHA-256 hashes, source trees, run markers, summary timestamps,
and preparation state. No original evidence was rewritten.

## Confirmed setup failure

- Source: 39f334a3dd6cd839219c9ed5d91369b177520de0
- Tree: 52375aa076897ef8a40db3e703528424d1b4fd73
- Run: 0da95e36-fcb8-4e68-85ea-7f1823d0cd68
- Original summary: blocked, updated 2026-12-10T19:18:56.644005307Z
- Selected 68; started 0; completed 0; finished batches 0; original runner not started.

The normalized holder was
com.huntersandgates.test.NativeSocietyCityLifeGameTests, but the preparation
guard still compared it with the short name NativeSocietyCityLifeGameTests.
That yielded zero matches against the required two and raised the original
nine-facility preparation exception. The summary had assembled 16 arena
columns; it declared the later 40-column service group but had requested no
columns or tickets.

The launch log ends **BUILD SUCCESSFUL in 3m 31s**. Its native summary remains
blocked, so launcher success is not a native pass. Source e1b70fad corrected
the comparison to NativeSocietyCityLifeGameTests.class.getName().

## Native process termination during preparation

- Source: e1b70fad5354f8cd9999ad5f97572756cbc126d3
- Tree: ca17b6f07e6691a1fe8b374baccb3498ea89c783
- Run: 19db2d64-9d38-401a-b6e5-1157eaabd2e1
- Last original summary: preparing, updated 2026-12-10T19:26:26.276805176Z
- Selected 68; started 0; completed 0; finished batches 0; original runner not started.

All 16 arena columns reached native FULL residency in 111,039 ms. At the last
checkpoint, the service stage had run 79,001 ms: 20 of 56 columns were ready,
24 had been requested, four were pending, and 24 private tickets were recorded.
The server had advanced 3,800 real ticks over 190,040 ms of preparation.

The launcher records the native JVM's **exit value 137** and **BUILD FAILED
in 6m 24s**. Neither 180-second stage budget had expired, and no case assertion
had run. The retained summary is a pre-termination checkpoint, not a terminal
result; its ticket count does not attest cleanup after the JVM terminated.
This attempt supplies no new evidence about the repaired class assertions.

## Qualified host context

The root agent reported /proc/vmstat oom_kill=1 at 2026-12-10T19:27:50Z.
That cumulative counter does not identify a victim PID or establish this
termination's cause.

A separate authorized continuation was also running native run
f9d0ba80-7d68-417d-96bd-2e5f51d5d176 from source
2dd6b228dd678e5e5f49de8a41f46ff661bad69a. Its original log records preparation at 14:26:25.411
and 14:26:34.155, around the stopped run's last 14:26:26 checkpoint.
The JSON preserves those original lines and a byte-bounded SHA-256 snapshot
of that separate log. Its later progress or results are not aggregated here.

**The termination cause is undetermined.** Neither the counter nor concurrency proves
that a particular process or memory pressure caused exit 137. The next
qualification remains a fresh complete exact-source run. Root's reported plan
is to serialize local native/rendered execution after the other run finishes
and use an isolated hosted CI runner. No watchdog, case timeout or preparation
budget is changed by this record.

## Original artifact hashes

Full paths and sizes are in the JSON; every row below hashes an original,
completed-attempt artifact. The separate live-log snapshot is identified as
a prefix in the JSON so later append operations are not mistaken for corruption.

| Source | Original artifact | SHA-256 |
| --- | --- | --- |
| 39f334a3 | original_gradle_launch_log | d055286f4b35faf08543a64a9686bb053978d05b67ab429c307d3d2cf6ae8e81 |
| 39f334a3 | original_native_latest_log | 1758d6a7bfefcb232f30f0272fb8b59147f11d7b4a57405013f5a1b77110600e |
| 39f334a3 | original_native_summary | 57e1e59a406b6d6c7e72eddcbe4e29fccad244b51e0a5289e3cddf27dc933e06 |
| 39f334a3 | original_runtime_inputs | 45df97267205b7b1f1e8f3ecc8c8b8c52ca998a3a6b51e88c46fb521f0a66d4b |
| 39f334a3 | original_run_marker | aaeb8eb40271a5dc4d302f2b196435cd8b678982630206e42a1176645fbd056a |
| e1b70fad | original_gradle_launch_log | a1515ec9f39e8d89011b5ee4210894f3bf3c548083c1457fa55546c66b4496f0 |
| e1b70fad | original_native_latest_log | d81b45028bd69c0cbbbf64ee1002a4e013096267df4e621bd7e79e868742ec41 |
| e1b70fad | original_native_summary | 36d31d28d181c2568156b89c37fc2bd95931d6125878fd7fbe1d280add25b045 |
| e1b70fad | original_runtime_inputs | 27f4c0b591cba741503478cd9fdf7d2b3554dfe5347b8b16537b5535aeb5e3a6 |
| e1b70fad | original_run_marker | 121a1c4a51028d97da5ebb506d0484f9afe579bd54ea1943a47d19bdeacebe02 |
