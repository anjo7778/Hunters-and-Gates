# Finite native rail boarding observation — approved exception

## Explicit decision

The saved [Phase 4 handoff](PHASE4_NEXT_CHAT_HANDOFF.md) explicitly prohibits
weakening timeouts. On December 2, 2026, after the complete change, native proof
and validation were prepared, the user explicitly selected **"Apply the bounded
timetable observer (Recommended)"**. This is a narrow exception for the rail and
metro boarding observer; all other saved requirements remain in force. The
existing authorization to complete acceptance, publication and separate
activation also remains in force.

The proposal extends the existing finite native ferry observation mechanism to
TRAIN boarding in the rendered rail and metro journeys. It permits a legitimate
boarding wait longer than the current fixed 240-second wall deadline. This is a
real change to the allowed test wait and must not be described as preserving
that fixed deadline. It changes only test observation and independent evidence
validation; ordinary gameplay does not use these test source sets.

**Status:** independently reviewed and explicitly approved for integration into
the final combined source. Original implementation source
`cb068b6e6beec7178f125643fe75ea2dfc86d3fd` passes 385 Java tests, fresh client
compilation, all five watchdog child-JVM checks, and all 320 Python tests.
The original successful coastal artifact also passes the proposed verifier.
[Original validation reports](evidence/phase4-rail-wait-proposal-cb068b6/validation.json)
retain the exact source, hashes and earlier validation mistakes. The approved
observer now applies to canonical rail/metro boarding acceptance. This document does not grant
acceptance or imply that the remaining rendered journeys have passed.

## Evidence supporting the proposal

The original [seed-24 generated-world diagnostic](evidence/phase4-normal-diagnostic-750ca6f/checkpoint.json)
completed the real bus and border taxi, then expired during its first train
boarding step. Its retained server observations show the original short-service
train waiting in its siding while the other original train continues its longer
native route. The fixed step failed after 240,040 ms wall time, at 1,112,534 ms
total client time. A missing client train in that trace is consistent with the
actual server trains being outside the native 80-block client view.

The separate [actual native rotation control](PHASE4_NATIVE_TRAIN_ROTATION.md)
then measured the complete behavior, using the existing production registration,
sequencing and admission owners. The long train physically returned to its own
siding 356,050 ms after observation entry. The original short train reached the
requested public open-door platform after 418,800 ms of native simulation time,
or 6 minutes 58.8 seconds. Every elapsed native quantum matched actual server
ticks at 50 ms per tick; fleet, native paths and schedules remained unchanged.

That control uses remote synthetic native rail geometry. It demonstrates a
legitimate finite native service wait; it does not claim to measure the exact
next-stop time in the failed rendered seed-24 world or replace rendered paid
boarding, movement, arrival and save/reopen.

## Proposed limits and required proof

| Contract | Proposed behavior |
| --- | --- |
| Native service | Existing production paths, timetables, native motion, fleet identities and one-active-train admission remain the owners |
| Boarding allowance | Freeze a finite deadline from the actual complete native component's departure gaps, full circuits and residual active circuit; never extend it during observation |
| Clock stall | Keep the 240-second wall guard without a newly observed native-clock advance; repeated, stale or late observations cannot refresh it |
| Total client | Keep the existing 45-minute whole-fixture wall deadline |
| Process and job | Keep the existing 48-minute client-process and 60-minute normal-job limits |
| Required journey | Keep every actual paid ticket, mode, fare, original vehicle, open-door boarding, movement, transfer, arrival, image and common-world reopen requirement |
| Independent verifier | Recompute the deadline from retained inputs; bind TRAIN and BOAT receipts to the required paid leg; reject changed schedules, identities, mode, malformed or expired bounds, stalls and missing boarding proof |
| Scope | Rail and metro boarding observation only; every other existing step retains its current watchdog behavior |

The clock-stall guard is specifically about native simulation progress. A
vehicle that remains stationary while the native clock advances is still
limited by the frozen finite service deadline and unchanged whole-fixture
deadline; it must not be described as subject to a separate 240-second vehicle
movement guard.

Final acceptance still requires all canonical jobs on the combined source and
independent review of their original artifacts. The original failed normal
journey remains failed; approving the observer does not relabel it successful.


## Later complete-journey duration approval

On December 2, 2026 the user explicitly approved the separate
[complete-travel budget](PHASE4_COMPLETE_TRAVEL_BUDGET.md): 75 minutes for the
complete normal-world fixture, 78 for its process and 90 for its CI job.
This supersedes only those three rows for that complete test. Ferry-only,
generation/order and component budgets, the 240-second ordinary step and
clock-stall guards, and the 45-minute maximum frozen native per-wait budget
remain as before. Approval changes the test contract; it grants no gameplay,
journey, release or activation acceptance.
