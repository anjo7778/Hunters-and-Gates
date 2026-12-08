# City Recovery — PARTIAL independent matrix snapshot

**`complete: false`. At 2026-12-08T18:12:21.071Z, 28 of 51 required cases have been audited as passing; 23 remain unverified.** The jobs API reports 7 successful shards, 0 running, 6 queued, and zero failed. The overall workflow has not completed successfully. Queued jobs are not classified as failures; no scheduling cause or completion estimate is established.

This is an immutable observation of the stated run, not a full qualification record. All files in this directory are frozen at capture, including the auditor input named `run-current.json`.

## Exact source and inventory

| Field | Value |
| --- | --- |
| Run | [48111412719](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48111412719) |
| Event / attempt | `push` / `1` |
| Tested source | `81679334eaf1d4c98d56b022017c26df95b47470` |
| Tested tree | `7ba63e7eb2156229bab58baa10f1435527772518` |
| Overall API state | `queued`, conclusion `null` |
| Audited shards | 1, 2, 3, 6, 9, 10, 11 |
| Missing audit shards | 4, 5, 7, 8, 12, 13 |

`expected-plan.json` preserves all 51 required names and their order within all thirteen shards. `summary.json` and `aggregate-audit.json` explicitly list every missing case. Original inventory and test/process/acceptance bounds are unchanged.

The corrected `combinedtimbershortagerequirescompleterealseedandironsupply` case is now an audited pass in shard 9. The new `regionalleatherfreightprefersonlydeliverablefinishedstock` regression remains unverified in the independent matrix because shard 13 is still pending.

## Original artifacts and accepted evidence

| Shard | Cases | Artifact ID | Original ZIP bytes | API digest |
| --- | --- | --- | --- | --- |
| 1 | 4 | 16194067226 | 140,204 | Verified |
| 2 | 4 | 16190079588 | 139,883 | Verified |
| 3 | 4 | 16194754320 | 139,294 | Verified |
| 6 | 4 | 16194483350 | 139,884 | Verified |
| 9 | 4 | 16195798495 | 138,631 | Verified |
| 10 | 4 | 16193178811 | 139,525 | Verified |
| 11 | 4 | 16193243466 | 138,849 | Verified |

All 7 original ZIPs are preserved byte for byte under `original-zips/`: 976,270 compressed bytes containing 147 original files. Actual byte lengths and SHA-256 values match the retained GitHub artifact API metadata. Full digests appear in `summary.json`, `artifact-N.json`, and `SHA256SUMS`. Every original member's hash appears in `archive-members.json`.

Each archive retains its original shard summary and every case's result file, native XML, native log, and auxiliary logs. Retrieved run metadata is in `run-current.json`; jobs and artifacts API data are under `metadata/`. Per-artifact records include the successful corresponding job.

For every accepted case, the result and summary agree exactly on source and name, `passed: true`, `timed_out: false`, and process exit zero. The native XML contains exactly one matching testcase and no failure, error, or skip. Native logs record one required test passed, successful Gradle completion, world chunks saved, all dimensions saved, and native server shutdown; saving precedes shutdown. All required job steps succeeded. `shard-N-audit.json` preserves individual observations and raw-file hashes.

## Replaying the audit

`audit.py` is the exact capture auditor, with an explicit `--root` option and support for relative retained ZIP paths. Its acceptance checks remain bound to the original source, 51-case inventory, thirteen shards, and run attempt 1. It performs file verification only, without invoking Gradle, a native server, or GitHub.

First verify `sha256sum -c SHA256SUMS`. To replay the audit, copy this entire directory to a disposable location and run `python3 audit.py --root /path/to/disposable-copy`. The script writes extracted original members and regenerated reports into that copy. This frozen partial dataset must reproduce 28 passing cases and `complete: false`. Paths beginning `extracted/shard-N/` in audit reports refer to corresponding ZIP members after extraction.

## Scope and preserved history

The exact-source CI runner's unchanged absence checks reject existing or redirected worlds, evidence destinations, and case archives. Each native launch has separate evidence, and its world is renamed into a unique shard/case archive before a passing result is recorded. The uploaded artifacts do not include world region files, so this record does not independently inspect those files.

This is component evidence. It does not establish generated-city disaster recovery, every physical transport path, sustained replenishment, abrupt-crash or power-loss durability, combined food/native-locker integration, or the separate physical-van work.

The earlier [4-case checkpoint](../city-recovery-batched-checkpoint-20261208/README.md) is preserved unchanged. The [earlier native-validation record](../city-recovery-native-validation-20261208/README.md) retains the original timber failure, its controlled fixture correction, and the shared-suite comparison. This newer partial snapshot can coexist with a later complete 51-case record without rewriting either checkpoint's history.
