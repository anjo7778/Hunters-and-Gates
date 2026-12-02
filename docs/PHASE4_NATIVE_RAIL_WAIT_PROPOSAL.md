# Finite native rail boarding observation — proposed exception

## Decision being prepared

The saved [Phase 4 handoff](PHASE4_NEXT_CHAT_HANDOFF.md) explicitly prohibits
weakening timeouts. The user has authorized completing acceptance, publication
and separate activation, but the narrower instruction still needs an explicit
decision before changing how long the rail boarding observer may wait.

The proposal extends the existing finite native ferry observation mechanism to
TRAIN boarding in the rendered rail and metro journeys. It permits a legitimate
boarding wait longer than the current fixed 240-second wall deadline. This is a
real change to the allowed test wait and must not be described as preserving
that fixed deadline. It changes only test observation and independent evidence
validation; ordinary gameplay does not use these test source sets.

**Status:** independently reviewed isolated proposal, awaiting the explicit
deadline exception requested from the user. Source
`cb068b6e6beec7178f125643fe75ea2dfc86d3fd` passes 385 Java tests, fresh client
compilation, all five watchdog child-JVM checks, and all 320 Python tests.
The original successful coastal artifact also passes the proposed verifier.
[Original validation reports](evidence/phase4-rail-wait-proposal-cb068b6/validation.json)
retain the exact source, hashes and earlier validation mistakes. The observer
has not been applied to canonical acceptance. This document does not grant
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

Once the code and its negative controls are reviewed, the user can approve
this specific exception. Final acceptance still requires all canonical jobs on
the combined source and independent review of their original artifacts. If the
fixed four-minute boarding deadline must remain absolute, the proposal stays
unapplied and the failed normal journey cannot be marked accepted.
