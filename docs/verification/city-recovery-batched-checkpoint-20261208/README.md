# City Recovery batched validation — partial checkpoint

**`complete: false`. As of 2026-12-08T17:24:26.245Z, 4 of 51 required cases have been independently audited as passing.** The jobs API reports one successful shard, one running (shard 11), eleven queued, and zero failed. The remaining 47 cases are unverified at this checkpoint. A queued job is not a test failure; these API responses do not establish the queue's cause or a completion estimate.

## Exact run and source

| Field | Value |
| --- | --- |
| Run | [48111412719](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48111412719) |
| Event / attempt | `push` / `1` |
| Tested source | `81679334eaf1d4c98d56b022017c26df95b47470` |
| Tested tree | `7ba63e7eb2156229bab58baa10f1435527772518` |
| Workflow | `.github/workflows/city-recovery-batched-validation.yml` |
| Overall API state | `queued`, conclusion `null` |
| Required inventory | 51 cases in 13 shards |
| Audited inventory | Shard 2: four cases |

The run-level API response still reports queued while its jobs response reports shard 11 running; both returned states are preserved without inferring a cause.

This checkpoint adds documentation only. It records the stated source's run, not a new native run on the later documentation commit. The complete ordered inventory is in `expected-plan.json`. Retrieved run, job, and artifact API responses are retained under `metadata/`; `run-provenance.json` binds the published source and tree.

## Audited cases

| Case | Process exit | Native XML testcases | Audit |
| --- | --- | --- | --- |
| `destroyedworkshopfurnaceiscraftedfromfinitenativestock` | 0 | 1 | Pass |
| `benchrepairrequiresexactstockattendanceandfundingacrossoriginalsave` | 0 | 1 | Pass |
| `destroyedbenchcanbehandcraftedatsurvivingnativestock` | 0 | 1 | Pass |
| `destroyedworkshopreservoircraftsitsowndryreplacement` | 0 | 1 | Pass |

For each case, the original result and shard summary name the exact source, report `passed: true`, `timed_out: false`, and exit zero. Its native XML contains exactly one matching testcase, with no failure, error, or skip. Its original native log reports one required test passed, successful Gradle completion, world chunks saved, all dimensions saved, and native server shutdown. The save messages precede native shutdown. The required source-contract, dependency, native-run, and artifact steps succeeded.

The fresh-world basis is the exact-source CI runner's unchanged absence guards, unique shard/case destinations, separate native processes and evidence, and rename of each native world into its case archive before a passing result is recorded. The artifact retains logs and results; it does not contain world region files. `shard-2-audit.json` records the checks and original per-case file hashes.

## Original artifact

| Field | Value |
| --- | --- |
| Artifact ID | `16190079588` |
| Original name | `city-recovery-batched-2-81679334eaf1d4c98d56b022017c26df95b47470` |
| Original ZIP bytes | `139883` |
| API-verified SHA-256 | `217eb9180ba5ca3e34ee87c25a95114dbd95224037559d42672a11dc7a97fa53` |

`original-zips/city-recovery-batched-2-81679334eaf1d4c98d56b022017c26df95b47470.zip` is the original downloaded ZIP, preserved byte for byte. It includes the shard summary and all four original native logs, XML files, result files, and auxiliary logs. Its actual byte length and SHA-256 match GitHub's artifact API metadata. `artifact-2.json` retains that metadata and the completed job record; `archive-members.json` hashes each of the 21 original files. Paths beginning `extracted/shard-2/` in the audit identify the corresponding ZIP members after extraction.

Run `sha256sum -c SHA256SUMS` from this directory to verify every retained payload. The checksum list excludes itself.

## Pending gate and scope

`aggregate-audit.json` intentionally remains incomplete. Completion requires all thirteen artifacts, all 51 distinct required cases in the original order within each shard, the same source/result/XML/process/shutdown checks, and a successful overall workflow.

This is a component-matrix checkpoint. It does not establish generated-city disaster recovery, all physical transport, sustained replenishment, independent crash/restart durability, or combined food/native-locker integration. Earlier shared-world CI and the separate timber fixture control remain documented in `../city-recovery-native-validation-20261208/`; they do not fill the 47 unverified independent cases here.
