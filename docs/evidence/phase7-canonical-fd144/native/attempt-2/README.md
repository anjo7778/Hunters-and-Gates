# Canonical ordinary profile: second original failure

The unchanged canonical ordinary job failed again in [run 47077728354, attempt 2, job 144203829352](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47077728354/job/144203829352). The original source is head `325831dc42f04978855347aed131f55f88fccbf6`, actual CI merge `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`, tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f`. No diagnostic patch was applied to this job.

| Original stage | Actual result |
| --- | --- |
| Python unittest | 466 passed |
| JUnit | 648 passed, 0 failed/error/skipped, across 132 original XML files |
| Full ordinary native | 655 passed, 1 failed, 656 total; 0 errors or skipped cases |
| Ordinary Society absence | **Not run** after the native failure |
| Native command exit | 1 |

The sole failing case is `nativesurpriseredgatepersistslockoutandreturnsonlyafteractualbossdeath`. Its original compound assertion again reports: **“The actual scoped native return restores the original world and clears the same native session once.”** The XML records fixture coordinates `(-7918972, -60, 7603828)` and a 1.087-second case. This unchanged fixture does not identify which constituent failed. The separate earlier hosted diagnostic pass remains a non-reproduction, not an explanation or fix. See the [complete native XML](ordinary-native.xml), [original result](original-result.json) and [independent verification](independent-verification.json).

The exact commands remain `./gradlew --no-daemon -PfullPackRuntime=true build` and `./gradlew --no-daemon -PfullPackRuntime=true runGameTestServer`; the job log contains no native test filter. The complete [job log](original-job.log.gz) is losslessly compressed, retaining checkout, all Python results, build/native commands and failure/upload records. The [original collection receipt](original-collection-receipt.json) and [API metadata](github-metadata.json) preserve completion and source provenance.

The complete original [artifact ZIP](original-artifact-15711926985.zip), artifact **15711926985**, is retained unchanged: **231,390 bytes**, SHA-256 `7d4e1aa088901d276e6ac195f171896475a38ee38ec3b38e04370e02c3cbb6d1`. Its 139 original members include all 132 JUnit XML reports, full native XML and original native logs. Every archived member was compared with the untouched extracted original. The [artifact manifest](original-artifact-manifest.json) authenticates all members, and the [retention receipt](receipt.json) hashes each repository copy and the raw/compressed log.

The [first-attempt evidence](../README.md) and artifact **15705161487** remain separate and unchanged. This directory preserves the second failure; it does not overwrite the first attempt, substitute a local pass, or claim ordinary absence coverage. No game or test was run for this documentation checkpoint.
