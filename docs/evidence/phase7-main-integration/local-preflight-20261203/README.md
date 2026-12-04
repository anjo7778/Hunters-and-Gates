# Phase 7/current-main local preflight

Recorded on 3 December 2026 in Toronto; machine-readable receipts use UTC.
This evidence checks the development integration of current main
`d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` and Phase 7 candidate
`c165529a82719c90a8a3451d6687f5b7e06a32d6`.

## Final observed results

| Gate | Result | Original evidence |
| --- | --- | --- |
| Main, client test, native test and provider compilation | Passed | `gradle-after-native-fixes.log` |
| Java unit tests | 851; zero failures/errors/skips | `gradle-after-native-fixes.json` |
| Complete Python discovery | 782; zero failures/errors | `python-after-native-fixes.json` and `.log` |
| Family generator | 74 families, 322 abilities, all ten outputs unchanged | `family-generator-final.log` |
| Asset records and packaged notices | 738 verified | `asset-verifier-final.log` |
| Focused native integration | Exactly 11 of 1,041 registered tests; all eleven passed | `native-focused-attempt2/run-result.json`, `gametest-results.xml` and `native.log` |

The source was an uncommitted local merge when these commands executed. Its
HEAD identifies the main parent, not the combined test input. The frozen source
and runtime inventories are the authority for this local run; all 3,458 source
inputs and 4,616 runtime inputs plus launcher hashes remained unchanged. The
source inputs were rechecked when this record was collected. The complete
combined hosted native/rendered/generation matrix remains required.

## Preserved failed attempts and corrections

The initial full Python run contains the stale shared-asset provenance failures.
After the two source inventories were reconciled, the full suite passed; it was
run again successfully after the native corrections. The original compile run
contains a Gradle daemon disappearance before unit XML was produced. Explicit
one-worker heap limits allowed the subsequent unit run to complete. The final
corrected compile/unit run also completed successfully.

`native-focused/` preserves the first native run: exactly eight cases selected,
six passed and two failed. It includes the original XML/logs and the exact prior
versions of the three subsequently changed Java files under `failed-source/`.
The failed world remains an external local checkpoint, as recorded in its
preservation receipt; this directory does not claim to include that world.

`native-corrections.patch` records the production retirement guard, the real
repeated-departure case and the positive refinement fixture's native chunk
readiness. Both initial tracking tests retain their assertions. The shared
departure queue, admission fence and tournament callback are preserved.
The refinement case retains its 160-tick deadline, native payment/cooldown,
ownership, unique-report and stale-receipt requirements, with additional exact
quote, rendering-admission and coexistence checks.

The successful second native invocation used a fresh world and the captured
root ModDev launcher after Gradle exited. It ran the original eight cases plus
the repeated-departure test and both existing main entity/tournament departure
tests. Normal world saving and shutdown followed. The helper scripts and
captured arguments retain their original local paths as execution evidence.

`evidence-index.json` authenticates the copied originals. `verification-summary.json`
summarizes their scope. Neither this filtered native run nor the separate
original PR 193 run certifies the complete combined matrix or a release.
