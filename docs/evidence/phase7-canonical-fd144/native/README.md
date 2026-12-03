# Canonical fd144 native evidence

This directory preserves actual results from canonical run **47077728354**. The tested CI merge is `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`, tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f`, from head `325831dc42f04978855347aed131f55f88fccbf6`.

| Current CI check | Actual result |
| --- | --- |
| Python unittest | 466 passed |
| Ordinary JUnit | 648 passed; 132 original XML files |
| Ordinary native | 655 passed, 1 failed, 656 total; no skipped cases |
| Ordinary Society absence | **Not run** after the ordinary native failure |
| Modern native | 745 passed; no failures, errors or skipped cases |
| Modern Society absence | 473 passed; no failures, errors or skipped cases |

The ordinary job is [144153243958](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144153243958). The modern job is [144153244809](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144153244809). The complete commands in their original decoded logs contain no `gameTestFilter`. The modern job also passed the city-only stale-holder check and restoration of the full profile.

## Original evidence

`ordinary-native.xml`, `modern-full-native.xml` and `modern-without-society.xml` are the complete original native reports. `ordinary-result.json` and `modern-source.json` retain the original source/result declarations. The two original CI artifact ZIPs are preserved unchanged; their SHA-256 digests match GitHub's recorded artifact digests. The ordinary ZIP contains all 132 original JUnit reports under `test-results/test/`, independently counted as 648 passing cases.

`ordinary-job.log.gz` and `modern-job.log.gz` preserve complete decoded original job logs, including source checkout, executed commands and completion records. They are compressed without omitting lines. `python-unittest-summary.log.txt` is a compact excerpt; the full ordinary log retains every Python test line. The modern cost JSON files are copied unchanged from its original artifact.

`receipt.json` records exact source identity, artifact IDs/digests, all inventories, original XML hashes, compressed and uncompressed log hashes, and every retained file's hash. These are CI results; local diagnostic runs do not replace them.

## Unresolved ordinary failure

The only ordinary native failure is `nativeSurpriseRedGatePersistsLockoutAndReturnsOnlyAfterActualBossDeath`, at the original scoped return assertion. `ordinary-red-return-failure.log.txt` retains its actual batch and failure excerpt. No passing ordinary Society-absent result is claimed for this run.

The separate read-only diagnostic commit is `6a6b3698d2277f1641f4dc16f42fbb35810eeb7f`, on branch `investigation/phase7-red-return-20261203`. Its evidence is at `docs/evidence/phase7-red-return-diagnostics` **in that commit**, and remains isolated and unintegrated into the canonical candidate. Its fresh focused and full ordinary local passes did not reproduce or explain the original CI failure. The exact failed constituent remains unknown; no production, readiness, assertion or timing change is claimed here.
