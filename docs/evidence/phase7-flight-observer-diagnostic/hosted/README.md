# Hosted flight observation: earlier taxi failure

The single reviewed PR187 diagnostic failed at **`border_taxi travelled checkpoint 256m`**, before any flight step. The original report contains **294 checks and 21 PNG records**. Its native observation map contains only `bus_road` and `border_taxi_road`, and the complete job log contains **zero flight observer samples**. This run supplies no aircraft, timetable, boarding-door or flight-reach evidence. The original canonical flight failure remains unresolved. See the [original result](original-result.json), [independent verification](independent-verification.json) and [complete job log](original-job.log.gz).

## Exact source and result

| Item | Original recorded value |
| --- | --- |
| Hosted run / job | [47090594198 / 144198185034](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47090594198/job/144198185034) |
| Diagnostic PR / head | PR187 / `eb8efeee8b9c4f7905df537af37c36129d181af3` |
| Actual diagnostic CI merge | `ffedc14ef9127ca6a8a55aeda02e33a4f24bcf4f` |
| Diagnostic tree | `4c8248b33fedaa1ec199fab9203602574f8458ee` |
| Frozen production head | `325831dc42f04978855347aed131f55f88fccbf6` |
| Original canonical CI merge / tree | `fd144fd78bdcce226f7992bcd5d79e3aba5b5729` / `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f` |
| First failed step | `border_taxi travelled checkpoint 256m` |
| Watchdog | Step deadline: 240,070 ms elapsed against the unchanged 240,000 ms bound |
| Total fixture elapsed | 1,034,493 ms against the unchanged 2,700,000 ms bound |
| Exit / verifier | Native child 124; Gradle command 1; log-copy command 0; strict verifier skipped after failure |
| Collection / upload | Succeeded; original artifact `15711142822` |

The failure was the original per-step watchdog, not the 45-minute full-fixture limit or 48-minute process limit. Source authentication passed for all **3,177 original tracked files**; independent byte/mode/blob verification covered all **3,179 diagnostic checkout files**. The original full step order, native commands, predicates, traffic behavior, bounds and default hosted JVM configuration were preserved. [Source authentication](source-authentication.json) and the [hosted receipt](hosted-diagnostic-receipt.json) distinguish frozen source, diagnostic checkout, patch and executed target hashes.

The exact reviewed patch has SHA-256 `64ea6246d2743cab4480d4d07f5d4d48a81a0d73b36361f61e0368f89c1b7c21`: 241 helper additions and 56 journey-observer additions, with no deletions. Its two before-run and two after-run source copies are identical and retained separately inside the [original nonimage evidence ZIP](original-nonimage-evidence.zip). Those are patched sources. The [frozen journey source](source/frozen-RenderedModernTransitJourneys.java.gz) is separately reconstructed from the immutable original Git blob and matches the hosted before-patch hash. No game or test was launched to prepare this evidence.

## The observed taxi state

Both this run and the original canonical run used endpoints `f/0/1/bus_terminal/0` → `f/1/0/rail_station/0`, the recorded 1,743 m road distance and the same 14-gold fare. All five recorded world-plan identities match. The full saved waypoint list was not recorded; this comparison does not assert waypoint-by-waypoint identity. The [paired analysis](analysis/taxi-first-blocker-analysis.json) binds both runs to their complete original result and log hashes.

The last completed taxi observation is at server tick **5,389**. The original native vehicle, passenger and `TRAVELLING` paid ticket remain identified, with the wallet still 929,921 after the 14-gold debit. The vehicle is at **(-689.1157430179187, 71.0, -286.4997165502144)**, with projected progress **230.3842569820813 m** and observed movement **219.8329829034803 m**. This checkpoint tests projected progress despite the `travelled` label. The observer reports `commanded_stop`, `red_phase` at signal phase 589, zero speed and zero input. Route, loaded-ahead, pavement and clearance predicates are true; recorded rigid-box and clearance-entity lists are empty. These are last completed observations, not world queries performed after timeout. [Original result](original-result.json); [complete road samples](analysis/road-samples.json.gz).

At tick 4,886, a green-phase record shows `pedestrian_in_crossing`: an actual living Hunter occupied the junction. Signal code short-circuits on red before checking pedestrians, so later red samples do not prove that Hunter remained. Signal yielding also checks a larger junction region than the next-target collision box; empty rigid-box lists do not contradict a legitimate pedestrian yield. The earlier passing taxi likewise yielded to a living Hunter and held at the exact same coordinate. It later resumed under a clear native signal and completed native alighting with **1,707.0112782048093 m** of observed movement. [Passing-run receipt](analysis/baseline-border-taxi-fd144-receipt.json); [all 56 passing-run observations](analysis/baseline-border-taxi-fd144-observations.json.gz).

## Paired clocks and the timeout stack

The original passing first-256 m step took **164.595073 seconds**. The failed attempt reached its unchanged 240-second step deadline. These intervals use paired log timestamps and server-tick labels, rather than dividing whole-fixture duration by the final tick number. Original UTC timestamps are retained in the analysis.

| Recorded interval | Server-tick progression | Measured wall interval |
| --- | --- | --- |
| Original passing run, 4,121 → 4,224 | 103 ticks | 51.303042 s |
| Original passing run, 5,330 → 5,430 | 100 ticks | 43.398953 s |
| Failed diagnostic, 4,182 → 4,282 | 100 ticks | **93.101205 s** |
| Failed diagnostic, last road observation → watchdog report | No later road observation retained | **81.535954 s** |

The failed run also logs an explicit 88,140 ms behind-schedule warning. The last published runtime-cost report records a completed server-tick maximum of **88.112834840 seconds**, one active tick, and last-completed tick start label 5,399. This measures elapsed `tickServer` entry-to-return time, not CPU time, and does not identify the owner of the earlier long completed tick. No continuous client-tick series is recorded for these road observations. In the failed run's earlier 4,082 → 4,182 span, the automobile's own counter stays at 282 with identical position and recorded speed. The passing baseline records that same body-counter value, position and speed at tick 4,121, then advances by tick 4,224; its samples do not establish an identical 100-tick hold. `loadedAhead` does not establish current-body entity-ticking eligibility. [Paired analysis](analysis/taxi-first-blocker-analysis.json); [original baseline observations](analysis/baseline-border-taxi-fd144-observations.json.gz).

The [original watchdog](original-watchdog.txt) directly samples the server thread in:

`LandmarkHandler.onLevelTick → raiseTick → finish → Landmarks.build → buildFarwatch:505 → set:214 → Level.setBlock → ServerChunkCache.getChunk → managedBlock`

This is direct evidence of native landmark construction waiting for a chunk at the sampled timeout. It does **not** record the landmark base, actual missing chunk, readiness boolean, `raisingSince`, or whether the readiness-wait expiry or ticket release led to the miss. The nearby stele announcement is not assigned to the sampled Farwatch base. The [exact server-thread excerpt](analysis/timeout-server-thread-original.txt) remains separate from the full thread dump.

The [GC receipt](analysis/gc-pause-windows.json) counts only events explicitly marked `Pause`. During the 93.101205-second interval, their sum is **1,792.111 ms**, with a maximum individual pause of **48.049 ms**. During the final 81.535954 seconds, their sum is **1,024.552 ms**, with a maximum of **59.087 ms**. No comparably long stop-the-world pause is recorded. Concurrent mark durations are excluded; these figures do not attribute total GC CPU work or establish a general performance cause.

## Static native interpretation and its limits

The immutable [pinned native audit](analysis/landmark-stall-static-audit.json) and [bytecode listing](analysis/landmarks-pinned.javap.gz) show a 1,200-tick claim poll and a 600-tick chunk-readiness wait. The original handler checks loaded chunks around the center, but still enters synchronous construction when its wait expires unready; it also releases its original region ticket before construction. The ticket itself is created without a timeout: the 600-tick expiry belongs to the readiness wait. The sampled Farwatch foundation write is within base ±2 X/Z, and its complete direct structure footprint spans at most four chunks. These are source findings, not captured branch values.

The last-completed tick label 5,399 is compatible with a fourth claim near 4,800 followed by a 600-tick wait. That remains an inference. The artifact contains no saved landmark state or world archive establishing that timeline, actual readiness decision or cause of the missing chunk. This evidence does not prove that ticket release caused either long interval and does not claim a repair. The [preflight interpretation guide](../preflight/interpretation-guide.md) remains available for later real flight observations; none were obtained here.

## Retention and image scope

The original GitHub ZIP is **6,666,414 bytes**, SHA-256 `46a16920bbcf9be2f29b747ffea7b7bc6ff4bb00fcf4b3b48c12481b87b23a4f`. Its API digest, size, CRC and all 40 original member hashes were verified. That ZIP remains at the local path in the [artifact manifest](original-artifact-manifest.json); it is not duplicated in this compact repository checkpoint.

All **19 original non-PNG members** are retained losslessly in `original-nonimage-evidence.zip`: original result, complete collected native debug/latest/GC logs, raw and compressed Gradle logs, watchdog and bounded diagnostic log, all source authentication and manifest proof, exact patch, separate before/after-run targets, and original exit records. The complete decoded GitHub job log is also retained as `original-job.log.gz`, without omitted lines. Small result, watchdog and key receipts have accessible copies alongside the ZIP. The [compression receipt](compression-receipt.json) authenticates derived lossless compressed inputs.

The [PNG manifest](original-png-manifest.json) authenticates all **21 original PNGs**, but only **three original taxi PNG byte payloads** are copied here: [paid ticket](selected-images/border_taxi_paid_ticket.png), [boarded](selected-images/border_taxi_boarded.png) and [moving](selected-images/border_taxi_moving.png). The moving frame was reviewed by the root agent. The other 18 image payloads are omitted from this compact copy; hashes do not imply that those payloads are retained here. These frames precede the timeout and are not post-timeout views.

The [retention receipt](receipt.json) hashes every retained file and records the source, result and scope. This checkpoint changes documentation only; it does not change canonical source or rerun the diagnostic.
