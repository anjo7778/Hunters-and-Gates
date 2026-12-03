# Phase 7 native red-gate return diagnostics

**Status: the original CI failure remains unresolved. No production fix is included.**

The baseline is the actual canonical CI merge `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`, tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f`, from head `325831dc42f04978855347aed131f55f88fccbf6`. This isolated investigation adds read-only test diagnostics and preserves the original assertion, readiness guard and timing limits.

## Original failure

[Canonical run 47077728354, ordinary build-and-test job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144153243958) completed 656 native cases: 655 passed and one failed. The failed case was `nativeSurpriseRedGatePersistsLockoutAndReturnsOnlyAfterActualBossDeath` at original source line 523:

> The actual scoped native return restores the original world and clears the same native session once

The native boss had died and the original dungeon instance had completed. The retained logs do not record the player's returned position or any individual constituent of the final return predicate. The assertion identifies the failed conjunction, not its failing constituent. The subsequent ordinary Society-absent stage did not run after this failure.

`ci-failure.log.gz` preserves the full original decoded CI job log. `ci-failure-excerpt.log.txt` contains the original red-gate batch through its failure, omitting only progress-bar lines; it is an excerpt, not a complete log. `ci-failure.xml` is the complete original 656-case native report. The originating artifact ID and verified ZIP digest are recorded in `receipt.json`.

## Diagnostic change

Three read-only snapshots are emitted immediately before and after the original native return-portal interaction, and immediately before the unchanged final assertion once its existing readiness guard admits it. Each snapshot records all original predicate constituents, native and world ticks, exact player/instance/gate identities, participants, saved native return coordinates, actual position, expected fixture origin, clear-record contents and eager copies of both persistent-data strings.

The snapshots do not write native state, change the portal interaction, manually tick any owner, add waits or repair any condition. Removing the three observation calls and the observation method restores the baseline source byte-for-byte. The receipt records this check and the source SHA-256. `exact-source.diff.gz` contains the exact uncompressed source diff whose digest is also recorded there.

The original limits remain **120 seconds of wall time** and **30,000 native GameTest ticks**. Every original return condition is unchanged, including the distance-squared threshold below 100 and the existing Overworld/active-gate readiness check.

## Actual diagnostic results

Both runs used a fresh disposable world and the ordinary full-pack profile: `fullPackRuntime=true`, `cityRuntime=false`, `transportRuntime=false`.

| Run | Actual native inventory | Result | Native return tick | Final assertion tick |
| --- | ---: | --- | ---: | ---: |
| Focused original red-gate case | 1 | Passed | 76 | 77 |
| Unfiltered full ordinary suite | 656 | All passed | 11,518 | 11,519 |

Neither run reproduced the original CI failure. Both native XML reports have zero errors and zero skipped cases, and both logs report `BUILD SUCCESSFUL`. The focused process returned exit 0. The complete full-suite log and XML establish its successful completion; the retained receipt does not invent a separately collected process result.

In both runs, the native return-portal interaction synchronously cleared the dungeoning flag, instance tag and participant membership, removed the completed empty native instance, and recorded the gate clear exactly once. The actual return position was `(603.5, 80.0, 344.5)`, at distance squared `9.25` from the fixture's center. Society's active-gate marker and gate occupancy remained until the next actual server tick. The existing readiness guard already waited for that tick, after which every original assertion constituent was true.

The `.log.gz` files retain complete original logs. The `*-observations.log.txt` files are compact diagnostic/completion excerpts, with only trailing whitespace removed. XML files are original reports. The receipt records the uncompressed original-log hashes and all evidence hashes.

## Independent review of existing evidence

The original CI log contains encounter and boss positions around `(24000, 81, 24000)` in the generated dungeon. These are mob death coordinates. They do not identify the player's Overworld return position. Neither the complete job log nor the retained latest/debug logs capture the return coordinates or the individual assertion booleans. No failed constituent can be recovered from those coordinates alone.

The fixture prepares a 13-by-13 stone support platform at Y 79 around origin `(600, 80, 344)`, and clears the cells from Y 80 through Y 83. The normal saved entry position observed in both diagnostic runs is `(600.5, 80.0, 344.5)`. The native return owner requests `(DunX + 3, DunY, DunZ)`, so those saved values select cell `(603, 80, 344)`, inside the prepared platform.

Read-only inspection of the pinned `SLR1.3.3.jar` shows that `findSafeOverworldReturn` tests the requested cell first. It requires sturdy dry support and empty, dry foot/head collision cells. If that test fails, it searches further cells and surface candidates. An intact fixture platform with the observed saved values satisfies the first candidate. The original failed CI run did not preserve that cell's block state or the saved return values, so the review cannot prove whether its safe-return search chose a different candidate.

The same pinned bytecode confirms that native clear recording, return and state reset are synchronous in the scoped return path. `DungeonInstanceSavedData.get` resolves the global Overworld storage even when passed the dungeon level. The reset removes the actual participant and prunes completed empty instances synchronously. The relevant read-only bytecode excerpts and native JAR digest are retained in `native-return-bytecode.txt`.

These observations do not justify an added wait, a wider distance allowance, a state repair or a production change. A recurrence with the diagnostic snapshot is required to distinguish a position problem from another failed predicate. The passing local runs are useful evidence of unchanged behavior; they do not erase or explain the original canonical failure.
