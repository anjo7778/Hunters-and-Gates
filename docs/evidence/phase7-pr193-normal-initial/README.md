# Initial PR193 normal journey evidence

The frozen initial PR193 matrix finished with **9 of 11 required hosted jobs successful**. This normal journey job **failed**, and the unchanged strict validator rejects its original failed status. A later local client correction does not change this historical outcome.

## Exact source and original failure

- Run: `47160648485`; job: `144446828835`; artifact: `15759927575`.
- Actual tested merge: `7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660`.
- Tree: `c42c7a3448edbe1c2e4de04b6bac063128dcbfa9`.
- PR head at this run: `7adf219002cff76d2a66c2263a24d47625cc30bc`.
- First harness failure: the original total fixture deadline during **wait for a real empty charter aircraft with open doors**.
- Original watchdog total: **4,500,048 ms**, against the unchanged **4,500,000 ms** limit.

The complete log places charter availability entry at **18:16:06.815 UTC** and the watchdog at **18:39:05.601 UTC** on December 3, 2026: **22 minutes 58.786 seconds** of availability waiting. The watchdog's `step_elapsed_ms=547` is the age since accepted native clock progress. `CityFixtureWatchdog.Deadlines.nativeProgress` refreshes that stall timer when the exact observed native clock advances; it does not reset the overall deadline. The 547 ms field is not the original step duration.

The retained evidence contains **272 native charter polls**. At the last retained poll, native time was `1796322323582` and its immutable native deadline was `1796323005882`, leaving **682,300 ms**. No available offer was accepted in the recorded completed steps, and no charter purchase or boarding was reached. Individual offer rejection reasons were not recorded. This evidence does not establish a doorway, walking, or production scheduling cause.

## Completed work and remaining requirements

Six paid journey receipts exist: bus, cross-border taxi, outbound train, return train, two-leg metro transfer, and public passenger flight. Their original fare and position-sample subroutines pass as a scoped offline review; fares reconcile to **28 gold**. The public A320 flight reached its destination after **9,137.367 m** of recorded travel and a peak altitude of **387 m**. Its native boarding wall wait was **105.627 seconds**; the complete public-flight component, including travel and fixture operations, occupied **857.403 seconds** of the original log.

`completed-receipts-review.json` separates these scoped checks from full strict acceptance. It invokes unchanged original fare, movement, and AIR schedule/fleet subroutines against present data. It never supplies a substitute final saved fleet. The full native timetable validators, personal aircraft requirements, final saved-fleet membership, and same-world reopen are not claimed complete. Charter completion, three personal aircraft acquisitions, two controlled private flights, and the common-world save/reopen were not reached.

## Facility readiness and visible subjects

All **eight** original per-frame readiness and PNG checks pass. Root directly inspected all eight unchanged original PNGs: **seven have identifiable facility subjects; the airport exterior is not accepted**. Foreground stone/dirt/terrain substantially occludes that airport view. The four native anchor samples and completed visible render sections do not prove an unobstructed view of the whole facility.

The exact root visual receipt and original frame inventory are under `facility-visual-review/`. `frame-inventory.json` gives bundle-relative original image paths and hashes. All eight PNGs are retained without edits. This is an evidence limitation, not a claimed production terrain-clearing defect. The gallery and full normal run remain unaccepted.

## Retention and reproduction

`job.log.gz`, `result.json.gz`, and `diagnostic-watchdog-modern-smoke.txt.gz` are deterministic, lossless gzip copies of the complete originals. Decompressed hashes and byte lengths are in `manifest.json`; every round trip was verified. The complete original ZIP remains in the persistent CI evidence folder and its digest, CRC checks, and all 49 member hashes are retained here. No failed file was edited to pass.

`verification-receipt.json` records the unchanged strict invocation, exact-source Git blob/SHA256 authentication, and original failure. `source-merge-object.json` authenticates the tested tree; `frozen-verifier-source-files.json` lists pinned verifier inputs. The `analysis/` scripts record the offline receipt/timeline derivation; their paths refer to the retained workspace source and originals. `failure-timeline.json` contains original log line numbers, component boundaries, and the longest stages. Wall intervals can include log buffering and must not be equated with direct vehicle movement time.

`checksums.json` covers every file in this bundle except itself. No native test, fixture clock change, production edit, staging, or commit was performed while preparing this evidence folder.
