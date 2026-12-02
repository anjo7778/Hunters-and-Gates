# Native terminal alighting follow-up

The preserved coastal diagnostic [46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087)
completed successfully on source `526235f76c6156cf0803050df36533cb706222e6`.
Independent validation of original artifact `15628351562` accepted **179 checks,
nine original PNGs, both paid journeys, the 24,001 ms server pause, and actual
save/reopen**. All original images were decoded, hash checked and visually
inspected. The disposable observer guard canceled no mob attacks, was removed
before the checkpoint, and the original survival state survived reopen.

This run precedes the final road corner source. Its pass does not establish
combined-source acceptance. Its detailed native observations also expose a
terminal-alighting defect that the earlier report could not identify.

## Original observed defect

The return customer boarded original island-depot vessel
`2935842444020796195`. At server tick **6,490**, the boat was physically stopped
at the island terminal with doors open (`door_multiplier=1`), zero native speed,
and native `railProgress`/`stopping_point` both **312.53095851521545**. The booked
destination was native platform `5211660245127593922`. Its actual facility was
ready, exit was clear, passenger was alive and still riding the correct boat,
and squared distance to the exit was only **32.77793031460179**.

At that same stop, native display metadata reported `current_platform=0`,
`next_platform=0`, `current_route=0`, `next_route=0` and `stop_index=3`.
`MtrJourneyServer` required the nonzero destination ID in `getThisPlatformId()`
and therefore did not recognize this real final stop.

The vessel returned to its siding with the ticket still `TRAVELLING` and the
passenger still aboard. Eighteen retained samples from ticks **6,691–10,110**
show the original vessel off route with doors closed. Only its next departure
returned to the island platform with normal metadata. The customer finally
alighted at tick **10,331**. This is an observed 3,419-tick stationary interval,
not an inferred train or client-clock failure. The return journey used 4,398
ticks from authenticated boarding to arrival; outbound used 472.

The older failed push also selected the island depot, but lacked these live
predicates. Its precise cause remains unproven; this diagnostic establishes a
concrete path to the same unchanged movement watchdog without requiring a
boarding-selection, timetable or timeout change.

## Evidence and correction boundary

[The receipt](evidence/phase4-coastal-diagnostic-526235f.json) records the exact
source/tree, unchanged job, original archive digest, authenticated decoded log,
strict validation, terminal-stop sample and actual reopen. The complete
[original ZIP](evidence/phase4-coastal-diagnostic-526235f.zip) retains all nine
unaltered PNGs, report and diagnostics. The earlier pending snapshot remains
historical evidence.

The production correction and regression are pending at this evidence commit.
It must identify the actual native stopped platform from its immutable path
when final-stop display metadata is empty, retain open-door, native identity,
readiness, proximity and safe-exit predicates, and leave the native timetable,
motion, platform configuration and boarding rules unchanged. A merely nearby
platform must never authorize alighting.
