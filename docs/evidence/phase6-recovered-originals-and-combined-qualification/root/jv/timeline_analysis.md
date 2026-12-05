# ED600 Journey: complete saved-log timeline

## Outcome and scope

This episode failed at the overall modern-smoke deadline while waiting for a real empty charter aircraft with open doors. The authoritative marker is log line 9715 at **2026-12-05 08:01:30.4264386 UTC**. The native Gradle task then reports disposable JVM exit 124, and the workflow command exits 1. Saved terminal metadata independently marks native step 7 **failure** and strict verification step 8 **skipped**. There is no whole-scenario pass marker.

This analysis uses the complete saved original job log, exact ED600 fixture sources, and saved terminal/custody metadata. It does not use the original report, watchdog file or archive contents; those remain the separately reviewed JR2 recovery task. It identifies elapsed intervals and observed clock records, not a behavioral repair.

- Original source: `ed600a3db3aa4094b83d755060bef2c96b2bcdf4`, tree `c81d0623d471cf68404e5cababeb5fb76612e10e`, sole parent `286959d27d47b25adcb912190cd5af2ab163de9c`.
- Actual original run/job: `47490471534 / 145581813559`, attempt 1.
- Whole original log: `b2220f06cdd30bb0c5f2de8ead424d7d6d5af2f7`, **4,844,572 bytes**, SHA256 `3d98170b4be70c0dd7e3783e85f1cf64c35700859263d0dd11b82ea765196144`.
- Root custody: `9662fd576c2500cf44bedb23cb29b131064e4df8`; terminal: `c4151ed4ff8ec067f019b8f85d461bfc2d49ccc9`.
- Literal log/source selections: `ba54d06679982361ff7bbb771f7682e587e9ba75`.
- Independent counts, offsets, clock algebra and intervals: `6a9178ce774de9c176c30f061fdb32faa1c65e36`.

The large saved-Git log fetch returned Transport closed without content once. It was not retried. Root's eleven already-saved UTF-8 chunks, map `5a237aa1aaf0161909095cd3a376beedd2bd920e`, reconstructed the exact complete original including BOM and final newline. No original endpoint or archive request was made.

## What the complete timeline establishes

The log contains **994 Modern verification marker rows**. One is the beta-warning notice emitted outside `armNextStep`; the remaining 993 are step-entry rows, not a count of completed checks. The source logs an entry before running that step. A following step establishes that its predecessor advanced through the original completion gate.

The following intervals use those exact logged boundaries. Displayed durations are rounded to milliseconds; the proof retains the original nanosecond subtraction.

| Interval | UTC boundaries | Elapsed | Log lines |
|---|---|---:|---:|
| International-train boarding walk to authenticated-board verification | 07:00:02.527 → 07:02:48.727 | 2m 46.199s | 3766–4254 |
| Return-train boarding walk to authenticated-board verification | 07:04:04.728 → 07:12:49.832 | 8m 45.104s | 4522–5620 |
| Metro transfer, first-leg boarding walk to authenticated-board verification | 07:14:07.129 → 07:38:16.028 | **24m 08.899s** | 5893–8154 |
| Metro transfer, second-leg boarding walk to authenticated-board verification | 07:38:55.027 → 07:40:10.426 | 1m 15.400s | 8375–8758 |
| Passenger-flight boarding walk to authenticated-board verification | 07:40:59.728 → 07:42:35.328 | 1m 35.600s | 9155–9251 |
| Private-charter availability wait to total-deadline marker | 07:54:46.027 → 08:01:30.426 | **6m 44.400s** | 9706–9715 |

The first metro boarding wait is the largest interval between consecutive verification markers. The return-train boarding wait is next. These are observed fixture intervals; neither identifies a native cause or proves that every intermediate tick was stalled.

The broader select-to-next-select segments were approximately 4m03.301s for international train, 10m01.999s for return train, 26m34.400s for both metro legs, and 13m56.801s for passenger flight. This episode also advances past actual bus and border-taxi alighting; the earlier 286 taxi-timeout cause is not transferred here.

The passenger-flight itinerary verification is entered at **07:54:34.3278367** (line 9540), and private-charter stop selection follows at **07:54:34.5277438** (line 9542). That next entry supports completion of the preceding flight itinerary assertion. Charter endpoint and terminal preparation then reaches the availability wait at **07:54:46.0265457**. No later Refresh, charter purchase or boarding step is entered in this complete log.

## Actual native clock evidence and its limits

There are exactly **six complete frozen timetable JSON rows**, **1,135 boarding/timetable diagnostic pairs**, and **five alighting records**. Every diagnostic pair agrees on journey and last server/native clock; every timetable diagnostic agrees with its current frozen deadline and the original 50 ms server-tick relation. The scan found no regression or deadline mismatch in these logged observations.

| Frozen observation | Logged boarding/timetable pairs before the next freeze | Frozen budget | Latest logged native remainder |
|---|---:|---:|---:|
| International train | 81 | 2,207,100 ms | 2,045,000 ms |
| Return train | 259 | 1,803,300 ms | 1,282,400 ms |
| Metro leg 1 | 713 | 2,207,100 ms | 764,350 ms |
| Metro leg 2 | 36 | 2,207,100 ms | 2,137,850 ms |
| Passenger flight | 46 | 2,327,350 ms | 2,236,850 ms |
| Private charter | **0 after its entry freeze** | 2,050,250 ms | **Unknown at termination** |

The remainder values are differences at the last logged timetable diagnostic, not terminal or boarding-completion remainders. The diagnostic logging cadence also means a missing logged selection cannot establish that no eligible door or native action occurred.

For private charter, line **9707 at 07:54:46.2283209 UTC** is an actual first native timetable read, only **0.2017752 seconds** after the availability step entry. It establishes:

- Entry server tick **65,143**, entry native clock **1,796,456,559,621 ms**.
- Native deadline **1,796,458,609,871 ms**.
- Frozen rotation **1,742,527 ms**, residual component **307,712 ms**, rounded budget **2,050,250 ms**.
- One recorded progress row and one schedule revalidation at that instant; its riding-native-vehicle value is empty.
- Two actual timetable component contributions, 591,046 and 1,151,481 ms. Their sum plus the active circuit/grace residual, rounded to the original 50 ms quantum, exactly reproduces the logged budget and deadline.

Thus entering the charter step is not the only observation: the first AIR read did finish. However, neither that row nor the later generic game logs establish completion of a `PrivateAirService.offer` future or the reason for an unavailable offer.

The frozen row is logged only when the progress list first reaches one. Fields named `final_fleet` and `final_schedules` in that row are therefore first-read values, not the terminal fleet. Subsequent native reads update the report through `nativeWaitEvidence`; the charter availability loop does not emit the boarding/timetable diagnostic pair used during physical boarding. There are no further private-charter progress values in this log, so silence cannot be interpreted as an inactive observer or absent progress.

The passenger-flight and charter first-read server ticks differ by 4,907 ticks / 245,350 native milliseconds, while their log timestamps differ by 826.498734 wall seconds. This is a distinction between two observed clocks across intervening activity, not an identified stall mechanism.

## Why the deadline labels must remain separate

Exact `RenderedModernWorldSmoke` source `32691ce2` gives the ordinary complete-run branch a **75-minute total** and a **240-second step/stall bound**. The actual command selects the ordinary modern smoke profile; the logged properties include `modernFerrySmoke=false`, seed 24 and size 1024. The AIR observer's 2,700,000 ms field and the AIR boarding wall check are separate 45-minute per-wait ceilings. They do not replace the outer total.

Exact `CityFixtureWatchdog` source `9f454889` retains the original total start across steps. Genuine native-clock advance can refresh the step-stall reference for the same step, but cannot reset that total or change the frozen native deadline. Its expiry function tests total first, then native schedule, then step/stall. Consequently, the recorded TOTAL reason does not logically prove that either later predicate was false at the same instant.

The total marker arrives 6m44.400s after charter availability began, well before a full 45-minute AIR wall interval could elapse. This does not authorize extending any bound or infer the final native clock. It explains why a newly frozen native budget is not itself a promise that the remaining whole scenario has enough outer wall time.

## Remaining causal discriminator

The exact current fixture intentionally waits for an offer before Refresh and charter purchase. Native's separate source audit `27d2e805fdc3cc7a52f3a3fbf128388d31dc3db3` found that ordering consistent with the production API. The fixture discards unavailable offer messages; this log therefore does not identify an occupancy, reservation, platform, route, door or other offer rejection.

JR2 should recover the whole report, original watchdog and opaque whole movement section. Their own timestamps, active/last-completed labels, caps and omissions must remain authoritative. The watchdog rewrites outer failure metadata from its last published report and explicitly performs no post-timeout world queries, so newly recorded outer time does not make nested observations fresh. Even a complete report may not contain the discarded offer reason.

No behavioral correction, timer or cadence change, forced availability, old-episode cause, or acceptance claim follows from this log-only analysis.
