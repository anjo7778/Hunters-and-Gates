# Timber output observation receipt

## Original failure and remaining uncertainty

The fresh ordinary-profile suite on `79e2c76c5190018095b67c4af73cfee2d119d2cd`
ran 655 cases and reported one failure in
`originalCollectorWalksChopsAndListsFiniteOriginalOak`: the walking/chopping
assertion. Its original message contained no elapsed ticks, output count, or
position. The original failed suite XML and compressed log are retained here.

**The original failing sequence was not reproduced.** Two additional fresh
ordinary-profile runs retained the original assertion and added observations;
both passed. Their logs are retained. No causal claim is made about which
condition failed or whether the original failure occurred during idle movement.

## Test correction

Source commit: `b601fceaacb1c6168fbfa9bc62d322fa32e22d45`.

The old assertion checked the collector's current distance from its starting
position every tick after any output existed, including idle periods and the
100-tick completed-job replay check. The corrected fixture checks the identical
`elapsed >= 40 && distanceSquared > 4` predicate at every increase in original
output count. It logs native body ticks, world ticks, position, output counts,
and replay ticks at those transitions.

The original live-entity identity and squared per-tick movement limit of four
remain checked continuously. The 950-tick overall deadline, interruption and
resumption, exact tool wear, no loose duplicates, native save round trip,
replacement replay check, callback controls, and funded supplier sale remain.
There is no production change in this test correction. The optional-MTR guard
belongs to the separate earlier commit `949438f07cf891d3532ed65d1a7f53a86d59b888`.

## Executed focused validation

The actual disposable `build/gametest-world/world` save was removed before
each run. Merely regenerating reports does not create a fresh world.

| Runtime profile | Result | Output native body ticks | Squared distance at each output |
| --- | --- | --- | --- |
| Full pack, no cities, no transport | 1/1 passed | 211, 360, 500 | 8.080334254956771 |
| Full pack, cities and transport | 1/1 passed | 211, 360, 500 | 8.080334254956771 |

Both runs compiled and executed the unchanged production harvesting path. The
JSON manifest records exact source hashes, runtime flags, observation values,
timestamps, and report/log hashes. These are focused regression results; the
root integration run owns the complete revised-candidate suite result.
