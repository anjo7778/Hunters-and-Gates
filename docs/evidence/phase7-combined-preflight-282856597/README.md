# Combined local preflight with exact source boundaries

This checkpoint preserves the root-owned local preflight for final source **`2828565973e8f02416ca57e89c1b18e744f08c61`**, tree **`f610952e87e2af6e55ecf41988c20bccd7c112f1`**. It records successful build/unit/resource/asset checks and one fresh focused native case after a fixture-cleanup amendment. It is local preflight evidence, not a complete native suite, rendered-journey result or replacement for the canonical CI matrix. The immutable [original receipt](receipt.json) is retained unchanged.

## Which source each result validates

| Source | Actual validation | Boundary |
| --- | --- | --- |
| `c97b3e7647b8d54cae40c458d5bcc06931e89396` | Earlier fresh full-modern focused landmark native case passed | Retained separately in [native landmark evidence](../phase7-native-landmark-readiness/README.md); predates the fixture persistence amendment |
| `5bb1fa09963353b58c36bb7dc7639ca915295c56` | Amended fixture compiled in full modern with Society absent | The historical landmark receipt claims compilation only for this amendment, not its later native execution |
| `78ee1c4b3a9116a7de4b1f96cbd220517ab2f89c`, tree `8a03d952656cabea6b54d0b47112eb2abd6c975e` | Full build, GameTest/client compilation, 648 JUnit cases, 466 Python tests, resource audit and 700 asset records | Combined source before the final cleanup-only fixture change |
| `2828565973e8f02416ca57e89c1b18e744f08c61`, tree `f610952e87e2af6e55ecf41988c20bccd7c112f1` | Amended fixture compiled and executed: **1/1 selected native case passed**, fresh full-modern world with Society absent | One selected case out of 474 registered; no full-profile pass is claimed |

The only changed path between the combined build source and final native source is `NativeLandmarkReadinessGameTests.java`. The amendment obtains the original native Data through its public owner, checks its cached identity, restores that exact object and marks it dirty for the next normal native save. Production, client and unit-test sources were unchanged across that boundary. The [independent source review](independent-source-review.json) and [retention verification](retention-verification.json) authenticate that boundary and all nine final changed-source blobs/hashes.

The independently reviewed final tree preserves 3,173 of the 3,177 original tracked blobs/modes unchanged, changes four original paths and adds five paths. The original canonical workflows, commands, gameplay assertions and bounds remain protected by the recorded review. That is a source review, not proof of all runtime outcomes. The remote source object recorded by the original receipt is `ebfe3a72c3ae1c6ea1d69ee0f4fc52e6b3f4e51d`.

## Original results and logs

The [complete original JUnit archive](junit-original-reports.tar.gz) contains **132 XML reports and 648 passing cases**, with no failure, error or skip. Each member's original bytes and hash is recorded in `receipt.json` and was independently checked. The [combined build log](combined-build.log.gz) retains the full successful build and both source-set compilation tasks. [Python](python-tests.log.gz) records 466 passing tests; the [asset audit](asset-audit.log.gz) records 700 verified asset records.

The initial [resource audit log](resource-audit-initial-path-error.log.gz) records a local PATH failure because `javap` was unavailable. The [corrected audit log](resource-audit-jdk21.log.gz) preserves the subsequent pass with the existing pinned JDK21 `bin` added to PATH. No dependency or source change is asserted between those two audit attempts, and the initial failure is not omitted.

The amended [original native XML](without-society-landmark-native.xml), SHA-256 `e9e7729418d350db6f03bc66997d5892fea362c371df7a3b1c933f061ec18949`, records **one selected case passing**. The [complete native log](without-society-landmark-native.log.gz) retains the actual filtered command, registration inventory and lifecycle output. The same seeded original Farwatch claim remains pending at 650 actual native ticks while FULL readiness is false; releasing the held original FEATURES completion allows one native build, physical checks and cleanup. Native reset and the injected build-call exception exercise their cleanup paths. These controls cover a seeded claim's lifecycle, not automatic site selection or full normal-journey performance.

The commands, cache/JDK paths and local caps are preserved in the original receipt: one Gradle worker, Gradle heap 768 MiB, JavaExec maximum 1,536 MiB with two active processors, and test maximum 512 MiB. These local settings are not presented as the hosted JVM configuration.

## Saved original data after clean shutdown

The unchanged [original native saved-data file](saved-original-landmark-data.dat) is **92 bytes**, SHA-256 `48889d76c99ae6b6366298602e89ce2c2ffb3fea0c57ded143d2d6b15defb2b3`. The [independent read](saved-data-independent-read.json) parses its original gzip NBT without rewriting it: `unraised`, `reachedTheYard` and `landmarks` are empty, and none of the three temporary seeded fixture positions is present.

That observation applies to this normal clean shutdown. It does not simulate a crash or prove interruption before the next native save is safe. It is also separate from the earlier c97 native pass, whose historical receipt did not claim a saved landmark file or an amended-fixture native execution.

## Retention scope

All ten files in the original combined-preflight bundle were copied byte-for-byte, including its original receipt, complete compressed logs, original JUnit archive, native XML and original NBT. The independent source review and saved-data read are copied unchanged. The [retention receipt](retention-receipt.json) hashes the complete retained directory, while the [preceding backup receipt](preceding-evidence-backup.json) records the separately completed PR188 non-reproduction backup.

The eleven historical landmark evidence files were cherry-picked from **evidence-only commit `f4076d4aaa7a276779a6c6fffc441ffe44fd1619`** and independently compared byte-for-byte. No implementation commit was cherry-picked into the evidence branch. This work launched no build, game or workflow and changes documentation only. The original red-return failures and flight-availability question remain separate from this focused local preflight.
