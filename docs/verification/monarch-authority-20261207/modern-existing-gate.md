# Existing Modern journey gate: retained failure and diagnosis

## Status and source

The existing complete Modern rendered journey gate remains **failed**, not qualified by the Monarch Authority work. This is a read-only diagnosis of hosted evidence from pre-Authority source `13c219de1511a5c1f8d9e069ba4103d432d3f67d`. It is not a native run of the final Authority source and establishes neither an Authority regression nor a final pass.

The retained artifact is `build-tools/monarch-ci-13c-modern.zip` in the verification workspace. Its SHA-256 is `cfd4d90fdee892a8c3cb1465f5c2845a8a9d8b272b2d95e38d1a09879b609844`. The original `result.json` inside it has SHA-256 `689bf9f4ee01e86ac69b55eef9d389e4f27cb6c7b6f9983abc4887d9560c4cf5`. Associated evidence includes `diagnostic-watchdog-modern-smoke.txt`, `diagnostic-latest.log.txt`, and the actual rendered journey captures.

The result was recorded at `2026-12-07T15:51:07.572944019Z` in the fresh seed-24, two-country, 1,024-block-country world. It reports `Disposable city fixture watchdog: total deadline exceeded` at `passenger_flight leg 1 native movement checkpoint 7680m`. Total elapsed time was **4,500,084 ms**, against the unchanged **4,500,000 ms / 75-minute** limit. The current step had used 63,278 ms of its 240,000 ms limit. Thus this receipt failed the overall deadline, not its current movement-step deadline.

## Observed native work

The completed ticket receipts record the actual native boarding waits below. Values are differences between their recorded native entry and boarding clocks; they are not estimates from log timestamps.

| Completed leg | Actual native boarding wait | Recorded finite native boarding budget |
| --- | ---: | ---: |
| International train | 618.65 s | 1,803.30 s |
| Return train | 520.35 s | 2,207.10 s |
| Metro transfer, leg 1 | 775.15 s | 1,803.30 s |
| Metro transfer, leg 2 | 73.10 s | 2,207.10 s |

These four waits total **1,987.25 seconds / 33.12 minutes**. The completed bus and border-taxi journeys record 9,951 native ticks combined (8.29 minutes at the normal 20 ticks/second). Movement after boarding the four completed train/metro legs adds 3,939 native ticks (3.28 minutes). The receipt retains actual ticket payments, distinct native vehicles, movement samples, platform arrivals, and zero explicit route-corridor preloads.

The passenger flight boarded after another 60.45 seconds of native time. Its final retained movement observation, at tick 64,357, shows the original paid ticket still `TRAVELLING`, the original customer alive at 20 health, actual native riding, the original aircraft present and moving, and 7,617.77 metres observed. Arrival had **not** been observed. This is evidence of ongoing work, not successful flight qualification. The charter, private-aircraft checks, and final same-world save/reopen had not completed.

Runtime diagnostics recorded 64,358 server ticks, a maximum server-tick duration of 88.50 seconds, and mean measured tick work of 14.17 ms. They also recorded zero transport work-budget violations and an eight-item maximum work pass. Native ticks alone represent about 53.63 minutes. Startup, rendering, generation stalls and other wall-clock work consume additional time; these totals do not isolate one sole cause for all remaining wall time.

## Source interpretation and retained contract

`RenderedModernWorldSmoke` first exercises facilities, ownership, road travel and its vehicle gallery. `RenderedModernTransitJourneys.appendJourneys()` then queues the international train, reverse train, two-leg metro, passenger flight and reverse charter sequentially for one original customer. Private aircraft and same-world reload checks follow. The recorded per-leg boarding budgets are independently finite, but their sum can already exceed the overall 75-minute envelope before travel or world generation is counted.

This evidence does not support changing a `next_route` predicate, padding a timeout, advancing the native clock, accelerating vehicles, skipping boarding, or preloading route corridors. Reordering journeys to catch a particular departure might improve an individual run; it would not establish a reliable bound for all retained native schedules. Overlapping future endpoint preparation with an earlier wait would likewise cover only part of the accumulated work.

Separate fresh-world journey scopes could bound individual qualification runs while preserving real paid travel and save/reopen within each scope. Such a design would require an explicit composition verifier and a declared change from the current single-world all-modes contract. **No such change was made.** The existing workflow, schedules, route and arrival predicates, 75-minute limit, and `verify_modern_journeys.py` acceptance remain unchanged. A later exact-source successful receipt is still required to claim the original gate passed.
