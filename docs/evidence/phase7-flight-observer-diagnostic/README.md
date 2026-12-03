# Flight observer preflight and pending canonical recheck

This checkpoint records reviewed diagnostic preparation and two pending hosted jobs. It contains no new gameplay result, canonical acceptance, production repair, or explanation of the original flight or red-return failure.

## Pending jobs at the recorded observations

| Job | Immutable source | Last observed status |
|---|---|---|
| [PR187 flight observation, run 47090594198, job 144198185034](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47090594198/job/144198185034) | Head `eb8efeee8b9c4f7905df537af37c36129d181af3`; merge `ffedc14ef9127ca6a8a55aeda02e33a4f24bcf4f`; tree `4c8248b33fedaa1ec199fab9203602574f8458ee` | At 2026-12-03 11:05:58.952 UTC, the single full normal-journey command was in progress. Authentication and setup had passed; verifier, collection, and upload were pending. No live game stage or outcome is inferred. |
| [Original canonical build recheck, run 47077728354 attempt 2, job 144203829352](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144203829352) | Unchanged head `325831dc42f04978855347aed131f55f88fccbf6`; merge `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`; tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f` | Requested at 2026-12-03 11:03:42 UTC. At 11:06:03 UTC, the original build/unit-test step was in progress. The full native and optional Society-absence stages had not been observed as started. |

These are timestamped pending observations, not completion receipts. The original first-attempt [job inventory](../phase7-canonical-fd144/run-attempt-1-jobs.json), [normal-journey failure](../phase7-canonical-fd144/journeys/README.md), and [native evidence](../phase7-canonical-fd144/native/README.md) remain retained. Separate diagnostic non-reproduction does not establish a repair or erase the original failure.

## What this checkpoint establishes

The original [preflight receipt](preflight/receipt.json), source authentication, independent review, compile log, and authentication dry-run records preserve the exact diagnostic patch and source hashes. The dry run authenticated all 3,177 frozen original files and applied the reviewed observation-only additions. Its missing-runtime collection check launched no game or gameplay verifier. The client compile succeeded separately; those preparation results are not runtime acceptance.

The [interpretation guide](preflight/interpretation-guide.md) explains the pinned native fields, clock domains, repeated departures, route binding, and server/client visibility records. It distinguishes observations that could support missing fleet, scheduled waiting, route mismatch, native nonmovement, or a visibility discrepancy. The original 119 flight client samples do not establish any of those causes. Native head computation is deliberately excluded because its getter can update path caches and shared RNG.

The [artifact rerun review](preflight/rerun-artifact-review.json) records why the original uploader's fixed name is not a known duplicate-name failure for a new run attempt. It is a source/API review, not a result of the rerun. Original artifact `15705161487` was still present when reviewed; no artifact was deleted. Older evidence remains backed up independently of GitHub's presentation of subsequent attempts.

All original commands, gameplay predicates, native clocks, timetables, and bounds remain unchanged: 240 seconds for the ordinary flight step, 45 minutes for the full fixture, 48 minutes for its process, 60 minutes for the hosted journey job, and the original 30-minute canonical build job. This docs-only checkpoint does not modify either hosted source or any workflow definition.

The accompanying [checkpoint receipt](checkpoint-receipt.json) records the retained file hashes and verification scope. Outcome evidence belongs in a later checkpoint after the original logs and artifacts are available.
