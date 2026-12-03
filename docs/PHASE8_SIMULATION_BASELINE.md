# Phase 8 — simulation baseline

## Scope and source

This first development slice starts from released main commit
`e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28` on the isolated branch
`feature/phase8-simulation-baseline`. The candidate addon version is
`0.5.0-alpha.8-phase8.1`. The managed pack pin remains the separately released
alpha.7 version.

Phase 8 uses the existing regional worker and native Hunter Society records.
This slice measures those systems and verifies a focused continuity contract.
It does not introduce a second population, clock, economy or reward owner.
The other development branches retain their own acceptance and integration work.

## Measurements

The country bridge has separate reconciliation and country-advance loops. Each
allows at most 16 records and uses a 1 ms **soft** budget, permitting one record
to make progress. Preparing the identity snapshot, registering guilds and
replaying native response history take additional time. Opening a country work
cycle also sorts the citizen IDs. The native whole-population daily simulation
is an upstream synchronous operation with its own cost.

The new diagnostics distinguish sweep preparation, profile reconciliation,
country advancement and total regional work. Country advancement includes its
opening-cycle snapshot. Regional total excludes the upstream daily simulation
and periodic player registration. These measurements must not be described as
the total server tick or as a hard deadline.

Telemetry uses fixed-size memory windows and is discarded when the server
stops. Reads do not enumerate the population or load chunks. Percentiles are
calculated on request; individual timing windows report their own sample counts.
Backlog, processed records, cycle lag, readiness and budget overruns accompany
timing summaries so deferred work is visible.

Use `/huntersimulation status` as the singleplayer world owner or a server
administrator to read the measurements. The command performs no simulation or
save mutation. Phase timing windows include idle invocations; lifetime counters
separately show how many calls actually processed records. An infrequent daily
advance can age out of its timing window after 256 calls. Sweep preparation has
its own window containing only actual sweeps. These percentiles are invocation
costs, not per-record throughput measurements.

## Native baseline and continuity evidence

The existing population workload remains the first comparable native scenario:
48 physical Hunters, up to 24 controlled hostiles, 1,024 offscreen profiles,
120 warmup ticks and 1,200 active ticks. Its original identity, resource, combat,
chunk-ticket and cleanup checks remain required. The recorded runtime environment
and regional measurements supplement its existing server-tick and native daily
cycle timings. This workload does not establish support for larger populations,
client FPS, country-wide transport or all power families fighting together.

The new continuity regression follows the native discard, saved-data roundtrip
and rematerialization paths while checking the existing character, owned
equipment and cooldown state. An in-process native serialization test is not a
real process restart or proof of atomicity across separate save files.

The baseline report must be tied to the exact tested source, original native
result and matching benchmark log. Missing or invalid evidence remains
unverified. Hardware-dependent timing measurements are observations, not a
universal performance guarantee.

## Validation status

Initial source `50afdd63e75d337c14952903e9c6c541a41483d2` passed the full addon
build, main/GameTest/client compilation, 433 Java unit tests, 361 Python tests
and all 454 native cases in the ordinary full-pack runtime. The new continuity,
diagnostic command and original population workload all passed. The original
native process exited successfully and completed normal saving and shutdown.
Its [receipt and retained evidence](evidence/phase8-initial-baseline-50afdd63e/receipt.json)
remain separate from subsequent source verification.

Independent review then strengthened the evidence collector against malformed
legacy markers and required the final regional sample to come from the current
or preceding server tick. The focused Python evidence and collector checks
passed. Final native and optional-Society-absence checks are pending on that
reviewed source. No rendered-client, broad Phase 8 integration or release
acceptance is established by these local checks.

## Remaining Phase 8 work

- Compare measured population tiers and locate the dominant scheduling costs.
- Add evidence for physical/background transitions across real save/reopen.
- Prove injured-health continuity separately; the first native transition test
  covers saved identity, owned equipment, powers and progression, not health.
- Establish distance/activity budgets across the accepted shared interfaces.
- Run longer combined country, economy, raid, emergency and transport scenarios.
- Measure client frame intervals, memory growth, save size and recovery.
- Verify final integration, representative gameplay and safe release delivery.
