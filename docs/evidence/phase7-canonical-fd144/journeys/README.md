# Original normal journey: four completed rail legs, then flight boarding failure

The [original canonical job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144153245098) failed on exact merge `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`, tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f`. Its full strict journey verifier did not run after the original command failed. This evidence does not turn a partial journey into acceptance.

## What completed

The international train, return train and two-leg metro transfer completed using original paid tickets, native open-door boarding, actual vehicle movement and native destination alighting. The existing canonical verifier's fare and movement helpers were independently applied to these three completed itineraries and four legs. At every alighting, both server and client positions matched the exact expected native platform, with distance squared zero. Every retained native waiting clock delta was 50 milliseconds per actual server tick.

The international train's 178 sampled boarding observations include five `RETURNING` decisions from the bounded waiting helper. Actual ordinary forward input was recorded in three samples; five samples showed a touching pushable native mob. All waiting samples remained at Y85, with maximum sampled horizontal drift of approximately 0.310 blocks. This establishes that the corrected observer completed actual train and metro journeys in this run. A separate metro-leg-one Y84 sample belongs to a selected-door approach that subsequently boarded and arrived; it is not an idle-platform fall.

## First remaining blocker

The passenger-flight ticket was genuinely purchased for 5 gold at `f/0/1/airport/0`, for destination `f/1/0/airport/0`. The wallet changed from 908313 to 908308. The original next boarding step reached its 240-second deadline at 240007 milliseconds, with 900 completed checks and 43 original captures. Total fixture elapsed time was 2654666 milliseconds, within its unchanged 2700000-millisecond limit.

All 119 flight client samples in the complete original job log reported `at_origin=0`. The one visible foreign vehicle matched neither the requested origin nor route. No matching aircraft reached the model, door or vertical-reach checks. The player stayed grounded at `(-834.5, 75, -82.5)` on original MTR platform blocks, with zero movement input and no nearby body/contact observations. The existing train/ferry server observer does not capture AIRPLANE fleets or departures, so this record cannot distinguish a native timetable gap, unavailable fleet or visibility condition. No door-geometry repair or longer timeout is supported by these samples.

The airport's “boarding eligibility in 0 game seconds” reply describes ticket eligibility. It does not prove an aircraft was present or supply its actual native arrival time.

Passenger-flight boarding, movement and arrival; private charter; private-aircraft purchase, flight and storage; arrived-ticket persistence; and the final same-world reopen were not reached. The original result's reload record is empty. Normal bounds remain 240 seconds for this flight step, 45 minutes for the fixture, 48 minutes for the process and 60 minutes for the job.

## Retained originals and review

`receipt.json` records the exact artifact, original source, original and retained hashes, all 43 decoded capture hashes and the selected original images. `result.json.gz`, `original-job.log.gz` and `diagnostic-latest.log.txt.gz` decompress to complete unchanged original bytes. `derived-boarding-samples.json.gz` and `diagnosis.json` are explicitly derived analyses; they do not replace the originals. The unmodified watchdog report is retained separately.

The original artifact is `15709170724`, 13821742 bytes, SHA-256 `64bbdafa370ccf799c6e77d36b3cc0a998f6b83bcabaa36ad0da74d89119fef4`. Its complete original archive was verified before extraction. Four selected original PNGs are retained here, and their direct visual-review scope is recorded in the receipt. Agent review is not a human playtest.

`native-flight-source-audit.json` separately records the pinned source-derived route/depot sequencing and native scheduling behavior. It explicitly distinguishes static source facts from observations of the failed run. No source, selector, native timetable, input handling, acceptance assertion or time bound changed during this investigation.

## Exact timing summaries

[timing.json](timing.json) accounts for the 900 original step-arm records using their retained UTC log timestamps and separately records the fixture's monotonic watchdog values. The four completed rail boarding intervals total 1208.794726 seconds of log wall time. Flight boarding exhausted its 240-second step allowance with 45.334 seconds still remaining under the whole-fixture limit. Log spans include scheduling and delivery effects; they are not CPU measurements or estimates of the time required by unfinished stages.

[native-wall-timing.json](native-wall-timing.json) compares all 600 retained server progress readings for those four rail waits with their separately measured monotonic wall spans, and reconciles the client and parallel diagnostic streams. Native advancement was close to measured wall duration across those completed windows. The 50-millisecond native increment per server tick is a clock-unit identity; wall progression is assessed from actual elapsed measurements. The repeated client readings are not independent measurements, and the missing flight native-clock interval is not inferred from the rail data. These summaries assign no timetable, CPU, collision, or visibility cause and preserve the failed canonical result and every original bound.

The separate [flight observer preflight checkpoint](../../phase7-flight-observer-diagnostic/README.md) records the pending observation-only reproduction and the pending exact-source build recheck. It does not supply a flight result or a production repair.
