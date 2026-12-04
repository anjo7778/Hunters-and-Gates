# Native charter catalog: original before/after evidence

This package preserves the complete small original ZIPs, complete lossless GitHub job logs, artifact/job/source metadata, member inventories, independent integrity and semantic receipts, and selected small original XML/JSON files. All copied payloads retain their original bytes. `checksums.json` and `copy-provenance.json` identify the exact selection and its original locations.

## Immutable source and outcomes

| | Before | After |
| --- | --- | --- |
| GitHub run | [47213556049](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47213556049) | [47214845260](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47214845260) |
| Job | `144636977984` | `144641532203` |
| Remote source | `bfb596a61587cf5904994a0085a88179c16c3714` | `63ac5f0aec3bae3c3a68d2e2bada22cc23fcecfe` |
| Exact tree | `70e973b8e4cfc218642e73ac4d9ee138bf23e496` | `f5cb2f7e4ce2793ec8cc6390a871ed488cc01549` |
| Immutable local tree match | `30bf16fcf1599be6c2e3c13654ebe5a456f7482a` | `17014508a8f37a3d34dca543c76fb14e58794f6a` |
| Hosted result | FAIL | PASS |
| Exact native cases | 1 passed, 1 failed | 2 passed, 0 failed |
| Native process exit | 1 | 0 |
| Evidence-integrity errors | None | None |

The source, runtime, launch and identity audit is recorded in [before/verification-receipt.json](before/verification-receipt.json) and [after/verification-receipt.json](after/verification-receipt.json). The independent source/behavior review is recorded in [before/independent-semantic-review.json](before/independent-semantic-review.json) and [after/independent-semantic-review.json](after/independent-semantic-review.json).

## What the pair establishes

Both runs selected exactly two cases from the same 773-case native registry, with the same 20 actual mod IDs/versions, 114-entry official launch classpath, full-pack/city/transport profile, workflow, fixture and bounds. The new generated-catalog case has a bound of 2,000 native ticks; the unchanged saved-exclusive-flight isolation control retains its 100-tick bound. No clock, aircraft, door, runtime-resource or per-test-bound change creates the outcome.

The new case builds real production infrastructure/rail transactions into separate physical airport endpoints, waits for normal native registration, and verifies the actual two directed PROVISIONED flights, exact native A-B-A route and available native fleet. Before, both generated directions are rejected by the catalog predicate, reaching the intended final assertion only after setup/readiness and all preceding assertions pass. After, both directions reach the precise empty-aircraft/open-door stock-inspection wait. **Both after observations still have `available=false`: this is stock-stage admission, not an observed available aircraft or completed charter.**

All 14 negative-control offer outcomes are identical before/after. All 16 offer snapshots per run preserve the recorded wallet, full encoded transport ledger, native vehicle/extra-data JSON, native route/depot JSON and clocks. The original saved-exclusive-flight passenger/aircraft isolation control passes in both runs. The after sequence also passes exact retirement checks immediately and two ordinary game ticks after cleanup. Those post-success checks are not reached in the failing-before sequence; no independent before post-cleanup state claim is made.

The after source contains exactly two production-file changes: `PrivateAirService.offer` switches its identity filter, and `TransportState` extracts that shared public mode/identity predicate while preserving `publicPassengerRoute`'s READY requirement. Existing physical readiness, availability, international policy, exact link, aircraft, rider/reservation and fare conditions remain. The original fourteen negative controls retain their outcomes. See [exact GitHub comparison](after/before-after-compare-original.json).

## Original archives

| Attempt | Artifact | Bytes | Original ZIP SHA256 |
| --- | --- | ---: | --- |
| Before | `15777951606` | 44,649 | `54ef3893cfd1c57b7ef35bf0d6aaa12757ef8639bb6e413ead2b603545284f1e` |
| After | `15780170274` | 42,682 | `e043e404cac03551a1d454839d51437c3add6301448edfc0db2c323f6387489b` |

Each ZIP contains all 17 original members, including complete native/stdout/dependency logs, XML, source/input manifests, original launch arguments, selection and collector result. The ZIPs and every member passed independent digest/CRC checks. Full logs and XML inside them are unmodified. The separately retained `job-original.log.gz` files preserve each complete decoded GitHub job log; their uncompressed and compressed hashes are in `job-log-receipt.json`.

Selected small original XML/JSON members are also copied unchanged at each attempt directory root for convenient review. Verification scripts are preserved as the exact programs used in the original `hosted-before-1`/`hosted-after-1` directory layout; they reference the original extracted `original/` folders and sibling attempt paths. This compact selection does not rewrite those provenance paths. Native source inputs are identified by immutable Git blobs and SHA256, without duplicating the source tree.

The after derived integrity receipt's initial carried-over “admission failure” sentence was corrected to “admission correction” before sealing. The matching verifier output string/hash was updated; [the editorial record](after/derived-editorial-correction.json) preserves both hashes. No original artifact, XML, source, observation or log changed.

## Acceptance limit

This is a bounded **2/2 diagnostic pass after a reproduced 1/2 failing-before result**. It does not establish a paid charter purchase, boarding, flight, owned-aircraft sequence, same-world reopen, complete 773-case suite or full Phase7 acceptance. The original required PR193 run remains **8 PASS / 3 FAIL**; later diagnostics do not replace its failures. Main-source integration and a fresh required CI run are separate gates.

No source or remote state was changed, no test was rerun, and no evidence predicate was relaxed while acquiring, verifying or packaging these originals. Signed download URLs are not retained.
