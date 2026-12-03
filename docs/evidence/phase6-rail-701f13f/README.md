# Original 701 flight-stall diagnostic: failed full journey

Source `701f13fb844b7a0dc68930edaa070f261a8297e0`, tree
`c979d5046906bf0e6d18a876ca99db4f510d5b5e`, ran in
[workflow 47180204992](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47180204992),
job `144517039172`. It **failed** the original 75-minute total fixture deadline
while waiting for a real empty charter aircraft with open doors. The strict
full-result verifier was skipped. Diagnostic collection and upload succeeded.

The original [artifact 15768013249](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47180204992/artifacts/15768013249)
is 14,225,167 bytes with SHA-256
`112a55037aa507895f80049de80dc8e9204672e3d554c8faeb7f1d3e73a84514`.
The ZIP was downloaded and checked against that size and recorded GitHub digest
before extracting the unchanged report, watchdog, bounded diagnostic log and
flight-stack TXT. `original-member-manifest.json` records their exact hashes and
the complete original member list. Original PNGs remain in the archive; this
bundle makes no new visual-review claim.

## Observed outcome and clocks

The report records 993 completed checks and 46 screenshot keys, with paid bus,
border taxi, outbound/return train, both metro legs and public-flight arrival
receipts. The global watchdog reports 4,500,050 / 4,500,000 milliseconds. Reload
is empty; charter and private-aircraft acceptance were not completed.

The 40 original public-flight movement observations span
19:44:31.936906757–19:59:53.653830207 UTC: **921.716923450 wall seconds** for
2,693 server ticks and **134.650 native seconds**. These are observation-to-
observation intervals, not the measured cost of one server tick.

At the global cutoff, the charter's own cumulative boarding wait was
**1,051.985 seconds**. Its last retained progress point reached 1,051.982 wall
seconds and 1,051.950 native seconds, from tick 45,188 to 66,227. The original
2,050.250-second native budget and 45-minute boarding wall bound had not expired.
This longer, normally progressing charter wait must be assessed separately
from flight backpressure; the report does not establish that a flight
performance correction alone would complete the charter.

## What the actual stack samples establish

The unchanged original TXT binds the executed source and contains **32 complete,
untruncated samples** within its 256-KiB file bound. Each reports a running
session at capture entry/exit, unchanged trigger/entry/exit heartbeats and no
stopped/transitional flag. Capture durations were 0–20 milliseconds.

Thirty-one samples occur between ticks. Their complete server caller chains
show ordinary move-packet handling through `Entity.move` and `Entity.setPosRaw`
waiting in `ServerChunkCache.getChunk` / `managedBlock`, inside the server's
outer event loop. Sample 8 is inside tick 42,200 and shows Society ambient
dry-spawn selection reaching `Level.getFluidState` and the same native chunk
wait. The selected worker frames were largely parked; one selected worker in
sample 17 was submitting/rescheduling mailbox work.

These are instantaneous observations of the **FULL request consumer**. An aged
RETURN heartbeat includes outer event-loop work; it is not a tickServer
duration. The 32-sample budget covered an early part of the flight only. Server
lifetime CPU increased about 10.44 seconds across the roughly 223.62-second
first-to-last sample span, but that difference does not assign CPU time to any
one stack or identify the awaited producer.

## Confirmed observer selection limitation

The original job explicitly launched `forgeclientdev`. In the exact pinned
NeoForge 21.1.259 sources, development tasks temporarily rename their executing
threads. Active chunk mailbox/task names include `worldgen`, `light`, `sorter`,
`init_biomes`, `wgen_fill_noise`, `IOWorker-chunk`, `IOWorker-poi` and
`IOWorker-entities`. The original observer selected only the numbered idle
worker-name patterns, so it could omit those active workers. Its four-extra
thread cap could also omit otherwise eligible workers. The observed inventory
of 32–34 threads remained below its 128-candidate cap.

Consequently, the selected idle workers **do not establish that all native
generation or I/O workers were idle**. This diagnostic does not attribute the
delay to terrain generation, section recounting, baseline serialization,
lighting or an executor defect, and it does not justify a production
performance patch. `worker-name-source-binding.json` records the pinned source
identities and exact alias derivation. `independent-stack-review.json` retains
the independent review and the same consumer-only limits.

The reviewed follow-up source `a9898336b66466ac0babc02289826d8950665f2f` corrects
only the observer's exact alias selection and adds bounded fixed-category
metadata counts. Its separate result must be assessed on its own source.
The seed, native movement/clock, 8-GiB heap, view/simulation distance 5, 30 FPS,
32-sample and four-extra limits, and 75/78/90-minute fixture/shell/job deadlines
remain unchanged. No full journey pass is claimed here.

## Retained file provenance

The report, watchdog, bounded diagnostic log and stack TXT are unchanged ZIP
members. `flight-original-job-lines.log` contains the 40 unchanged whole job-log
lines whose `HG_NATIVE_PASSENGER_MOVEMENT` payload identifies
`journey == passenger_flight`, in original order with LF separators and final
LF. `job-source-lines.log` is a separately labeled whole-line selection showing
checkout and the actual development launch. Both are selections from the
completed decoded job log, not ZIP members. The derived review receipt records
their selection rule and hashes, plus the full decoded log's identity. No
diagnostic data changes an original native assertion or failed status.
