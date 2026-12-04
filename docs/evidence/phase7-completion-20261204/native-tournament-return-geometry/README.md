# Tournament return: keep the fixture inside the native arena

The original return assertion was reproduced as a real native failure at the alignment recorded by CI. The fixture had selected a destination inside Minecraft's west arena barrier, so production correctly refused to move the actor. Choosing the interior ten-block direction passed the same aligned test. The final permanent fixture then passed all three native controls, including a new test that keeps the real barrier obstructed and requires production to refuse the unsafe return.

This is local evidence for a test-fixture correction. The final combined-source acceptance run remains required.

## Original failure and controlled reproduction

The [published full-modern native job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47433144412/job/145391372177) ran source `333af9fc5f147b9323441d98324437d46d007d69` through equal-tree merge `18ef0c2ec97684a781ada79dbd55576b0a28218c`. It passed 1,128 of 1,129 cases and failed `nativeTournamentReturnMovesOnlyAfterSectionTraversal`. Its original composite failure did not record separate operands. The failed native XML places the test's structure block at `(11292095, -60, -4735146)`, with X modulo 16 equal to 15.

Pinned native source establishes that the XML position is the structure-block position and that GameTest preparation surrounds the real template with barriers. For this unrotated 32-block arena, the fixture's chunk-center snap places the actor at relative X `24.5 − floorMod(originX, 16)`. Its old ten-block westward return is at `14.5 − floorMod(originX, 16)`. At alignment 15, that is `−0.5`, centered in the native west barrier column. Writing the original floor block does not remove the body/head barrier.

The controlled negative used the original return formula in an actual native arena at that alignment. It retained the original five-part assertion and timing. At ticks 61→62, the body stayed at its start: squared distance to the requested return remained 100. Both destination feet and head were real barrier blocks, and native standability was false. The saved return tag was cleared, cleanup was drained, health remained 26.9, and both witnesses survived. Thus this controlled failure isolates the position operand and demonstrates the production safety refusal.

The original CI operand remains unrecorded; its matching alignment and pinned arena behavior support the attribution, while the controlled run supplies the directly observed operands. The original failed CI status is preserved.

## Correction and permanent controls

The final fixture chooses the ten-block direction toward the actual structure bounds' center. Both directions still cross a real chunk boundary from the fixed chunk-center actor. After the original floor-only setup, it requires the entire translated actor bounding box to remain inside the actual arena and requires `PowerTargets.standable` to accept the real destination before departure.

The existing postcondition still requires exact arrival, removal of the owned return tag, drained cleanup, no health gain, and intact independent witnesses. Its five predicate expressions are byte-identical across all retained source variants. The existing effect-retirement case and fixture cleanup remain unchanged.

The new permanent native refusal case targets the actual west barrier. It verifies real barrier blocks and failed native standability before demotion, then requires the same original body to remain unmoved, its owned return record to clear, cleanup to drain, health not to increase, and witnesses and barrier blocks to remain intact. It uses the existing arena; no extra arena placement is present in the final source.

| Run | Source SHA-256 prefix | Actual result | Observed outcome |
| --- | --- | --- | --- |
| Original source with passive observations | `1e13995b` | 2/2 pass; process exit 0, 74.437603 seconds | Ordinary placement was standable; exact movement and unchanged 31.5 health |
| Controlled aligned negative | `86fc8622` | Original case fails; process exit 1, 68.132698 seconds | Actual west barrier; distance-only failure; correct cleanup and safety refusal |
| Controlled aligned positive | `587c3671` | 1/1 pass; process exit 0, 165.070789 seconds | Interior destination; exact movement and unchanged 36.1 health |
| Final permanent source | `791949d2` | 3/3 pass; process exit 0, 54.256936 seconds | Original effects case, interior return, and actual-barrier refusal all pass |

All four completed processes saved all dimensions and shut down normally. Every case retains its 100-tick limit and original one-tick post-departure delay; each process retained the 20-minute cap. Passive diagnostics are bounded to three snapshots per return case.

The aligned positive has a specific observational limit: after movement, native `getEntity` did not return the same object, and the actor tick remained zero, while the actor was unremoved and all five original predicates passed. That run does not prove destination loaded-entity identity. The final permanent positive and negative cases both record the original body loaded and unremoved at ticks 22→23. In that final run the positive actor moved exactly with health 31.5 unchanged; the negative actor stayed put with health 29.2 unchanged and both original barrier blocks still present.

## Preserved evidence and interrupted launch

Each run directory contains its original XML, full process log compressed losslessly, observations, exact source copy, and launch receipt with command and compiled hashes. `source/` retains every project-owned variant, the complete final correction patch, the smaller correction from the passive geometry baseline, unchanged predicate text, and four production-source hashes verified against the original commit and every run receipt. The final three compiled fixture classes are retained and rehashed; earlier variant class hashes are preserved in their original launch receipts.

`native-placement-member-hashes.json` retains the exact pinned source-archive and native-member hashes with concise behavioral findings. Copied Minecraft source excerpts and native Minecraft class files are not included. The full read-only native source audit remains in scratch outside this package.

An earlier aligned-negative launch was explicitly interrupted before native startup when canonical Gradle cache relocation made the asset task rerun. The execution tool reported 130; the native process exit is unreported because the native test had not started. Root restored the original real cache location, and the unchanged retry reported `downloadAssets UP-TO-DATE`. The partial log and original launch receipt are retained in `interrupted-prelaunch/`; that launch is not counted as a native result.

`receipt.json` indexes original and stored sizes/hashes, all source variants, exact run outcomes, limits, observations, and the aligned-positive limitation. Packaging did not modify source, run another JVM, publish a branch, or change any workflow or pack state.
