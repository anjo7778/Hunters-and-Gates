# Phase 4.19 verification record

Status: implementation and isolated verification in progress. This record is
updated with observed results; pending native or rendered checks are not passes.

## Observed local checks

- Java 21 production and native GameTest compilation succeeded with the isolated
  food fixture and exact native dependencies.
- An earlier source snapshot passed all 468 Java unit tests (427 existing tests
  and 41 food tests). Later additions require a final rerun.
- The ten isolated food dependency-tool contract tests passed.
- All nineteen release-tool contract tests passed, including the new exact food
  mixin class/configuration/metadata check.
- NeoForge discovered all nine pinned food artifacts and their embedded
  dependencies together. The local server process then exhausted available memory
  before completing its game tests. Discovery is not combined gameplay acceptance.

## Required remaining evidence

- Current complete unit suite after final edits.
- Every current food native GameTest in the full food profile.
- Optional Hunter Society absence with food present.
- Optional food-mod absence.
- Rendered world-creation controls, nineteen premises, meal icons, actual server
  quote/purchase, native gold/item settlement and actual saved-world rejoin.
- Visual review of the resulting screenshots.

No active pack, saved player world, deployment or release was changed by these
checks. The dedicated feature workflow records commit-specific results and
artifacts; this file must not be used to replace those evidence gates.
