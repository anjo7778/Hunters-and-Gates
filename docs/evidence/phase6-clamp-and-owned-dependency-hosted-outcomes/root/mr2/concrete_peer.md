# Independent Modern 529b original-reader concrete tree and ready-only peer

**CLEAR within this static composition scope.** The actual unreferenced candidate is `757477580e0cab7cd7aa7d35a85bb9526d4ea55a`, tree `f88c8981587ed4604b66087d232c6c2810534f0e`. Its sole ordered parent is `529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc`, tree `4056a1cca7e8ade5fcc6bb9b302c625c4da26484`. The parent itself has the sole ordered parent `d21626fbcd48edea0596330955e480b6d56af0f5`.

## Independently read and verified

I fetched the full plan once, both actual Git commit responses, both complete recursive Git tree responses, the ready workflow and the standalone ready spec. Both recursive responses explicitly report `truncated: false`. The entire plan `62fd6992a4b8d7417260f40a8269839568ff7b21` was available and independently rehashed: 3,285,800 bytes, SHA256 `88e42b9f7830fa3b225eeb25658e94bca3c72f7bb46e74a9251bda560f31e873`. No missing-plan fallback was needed.

The checker compares every actual leaf path/mode/type/SHA tuple to the complete plan, reconstructs Git tree objects from all leaves, and compares every directory and root to both the actual API tree and the plan. It also checks actual ordered ancestry and the complete before/after leaf delta. No changed-path-only shortcut was used.

| Actual tree | Leaves | Directories including root | Complete API entries |
| --- | ---: | ---: | ---: |
| Parent 529b | 7,516 | 941 | 8,456 |
| Candidate 757477 | 7,517 | 941 | 8,457 |

All 7,516 prior leaves are byte-identity preserved. There are zero replacements and zero deletions. The only addition is:

`.github/workflows/phase6-modern-owned-dependency-originals.yml`
mode `100644`, type `blob`, Git blob `eab2e32f88d2a575e98bd142d932c61e38eb802d`.

All nineteen fixed source paths in the unchanged reviewed decoder were independently checked against both fresh complete trees. Each actual parent and candidate tuple retains its expected exact blob and mode. This binds the reader's source selection to the original 529b tree; this check does not repeat the earlier complete-source semantic review.

## Exact ready-only fill

The ready workflow is 38,715 bytes, Git blob `eab2e32f88d2a575e98bd142d932c61e38eb802d`; its reviewed pending workflow is `974476edbad506bf5660adfd7ff35b74f14556bc`. The only complete-text change is the single compact JSON scalar `"ready":false` to `"ready":true`.

The ready standalone spec is 3,118 bytes, Git blob `93676a320ac6c84eb4b840358b5a8ec60a7bcaf1`; its reviewed pending spec is `77bc51a96da8a9ab3e2bc8940952653bd0578f70`. Its only complete-text change is the single pretty-printed scalar `"ready": false` to `"ready": true`.

Both changes were applied and reversed over the entire respective file. The complete embedded spec equals the standalone spec as parsed JSON; compact and pretty formatting are intentionally distinct. The complete embedded executable Python equals unchanged producer `57f18da563926eb7acc5fb3e2f556d0dfbc078b1`. Decoder `e99e735bf318b61d19b876e76715b316e467e796` is unchanged, and its fixed pending spec still matches exactly.

The fixed original remains run `47488706602`, job `145576254814`, attempt 1, failed push source 529b, artifact `15919424039`, 42,612 bytes, SHA256 `bc1dbdf950294b7b49f959c8e2e60f055744d7bb5f1a10e799e6461ed808e605`. The consumed original job-log failure remains explicitly `retrieval_failed`, with no recovered log byte count, hash or Git blob and no retry allowed. The earlier 114-byte tool error is not an original job log.

## Durable reproduction

- Independent checker: `db7bf6e08909b5feffb82c7fdfafdd426b5167cf` (9422 bytes).
- Independent proof: `ebab10010758e502cd99547d025cf26689a89d94` (17711 bytes), all 63 aggregate gates passed. Whole-vector gates compare all 15,033 leaf tuples and both complete 941-directory sets.
- Exact Git hashing utility: `28038afa3843be48e4a18ebed257a9790242d5a4`.
- Existing separate producer peer: `e69838095da658d2cdf86963b326b3689213de42`.
- Existing separate decoder/source-preservation peer: `49fa7a668483fd1c8d1b5fcd33b4094ce125891f`.

The proof records complete API response and normalized-vector fingerprints. Those fingerprints are computed identities, not assertions that each response or normalized vector was separately uploaded as a Git blob. The complete plan retains all compared expected tuples and directory hashes; the reproducible checker consumes fresh complete Git API responses and the pinned full texts. Checker, proof and this receipt were uploaded and exact read back. Large transient plan/tree arrays were then cleared and the exclusive slot released.

## Scope

No refs were inspected or changed, no original log or artifact endpoint was requested, no workflow was launched, and no parser/factory, Python, JVM, Gradle or native runtime was executed. Branch existence, fresh original-artifact metadata, one-attempt acquisition custody and launch remain root-owned gates. This receipt grants no native acceptance and makes no inference about the failed original case from metadata alone.
