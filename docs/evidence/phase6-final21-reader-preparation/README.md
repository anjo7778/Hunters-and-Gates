# Unlaunched final21 original-evidence reader

This is preparation for inspecting the eventual complete original Phase6 source-qualification evidence while the local executor is unavailable. It is not a native rerun, a release gate, or a qualification result. The specification is deliberately `ready:false`; every actual source/run/job/artifact/log identity is null. No branch or run has been created for this template.

## Frozen deliverables

| Item | Immutable Git blob |
| --- | --- |
| Complete Python reader | b374fad0495a0d0f21d2b159e6f771e65bae1123 |
| Complete workflow template | 27ee32e001b31b0b00d448fe63e7cc632be7ce1c |
| Unfilled specification | 3bdfbdcd399e3b264ca42b366390713df4040270 |
| Shared API/source/ZIP component | 13e6b1872c76945b40ac52d563dd00d8b5c65815 |
| Corrected verifier adapters | cb661aa8b6bb2f821f28b3819ffd02874aea45da |
| Custody/replay/export component | 1352beef53e44eabf2fe1a13be470748fa200cd6 |

The proposed workflow path is `.github/workflows/phase6-final21-evidence-reader.yml`, on the exact isolated push branch `diagnostic/phase6-final21-evidence-reader-20261204`. Its eventual helper commit must have the frozen original PR head as its sole parent. Root retains all ref, source, filling, full-tree and launch ownership.

The workflow grants only contents:read and actions:read. It uses pinned existing checkout/setup-Python/upload-artifact actions, two exact source checkouts, Python standard-library inspection and the unchanged original Python verifiers. It has no Java setup, Gradle, Minecraft, native display, collector, dispatch, publishing, content-write or ref-write operation. The 120-minute helper job and 300-second per-lane Python-processing bound are inspection limits; they do not alter any original native bound.

## Exact source roles and fixed leaves

The future head, generated test merge and base are separate immutable commit/tree pairs. The reader requires the generated merge's ordered parents to be [base, head], its complete tree to equal the reviewed head tree, and both checked-out sources to be clean before and after inspection. Fifty fixed verifier/import/assets/workflow blobs are independently hashed in both checkouts. The initial contract hashes are bound to actual 9e120065/a63480f3 source bytes; they do not supply future acceptance.

| Fixed lane | Actual source role | Original evidence handling |
| --- | --- | --- |
| core | generated test merge | Native/unit XML plus God/NPC APIs; results ZIP and candidate-package ZIP are distinct slots |
| staff | generated test merge | Native XML and unchanged staff verifier, including all 29 original PNGs |
| client | generated test merge | Client, appearance and history verify APIs; no collecting CLI |
| city | generated test merge | City verify API and original native XML |
| journey | generated test merge | Unchanged journey verify API, seed 24/size 1024 |
| ferry | generated test merge | Unchanged ferry verify API, seed 70/size 8, clock-pause requirement retained |
| city-order-3 | generated test merge | Terrain verify API on original report and captures |
| city-order-23 | generated test merge | Terrain verify API on original report and captures |
| modern-order-24 | generated test merge | Original forward/reverse read+compare APIs; explicit passed status and complete original comparison-byte equality |
| modern-order-29 | generated test merge | Same unchanged comparison contract with seed 29 |
| city-disabled | generated test merge | Original control read+compare; diagnostic_completed and city_audit_acceptance=false retained |
| native-modern | generated test merge | Full/absence original XML and source_commit declaration |
| preflight-linux | original PR head | Original Linux preflight CLI into separate derived output, plus God/NPC APIs |
| preflight-windows | original PR head | Original Windows verifier CLI into separate derived output, plus NPC API |
| restart-linux | original PR head | Unchanged six-cut restart verify_run with required_os=Linux |
| restart-windows | original PR head | Unchanged six-cut restart verify_run with required_os=Windows |
| compatibility | generated test merge | Original result/stages/XML only; never execute compatibility main or boot a server |
| currency | generated test merge | Frozen terminal API and already-preserved full original log only |
| history | generated test merge | Frozen terminal API and already-preserved full original log only |
| delivery | original head and base | Frozen terminal API and already-preserved original two-checkout execution log only |
| curios | no checkout | Frozen terminal API and already-preserved original audit log only |

There are 21 required leaves over 8 original root workflows, 17 artifact-producing leaves and 18 artifact slots. No historical result is promoted to the future source. The fixed case counts require a future `case_inventory_review_blob` explicitly binding the unchanged case inventory to that source.

## Filling boundary

Only after original jobs are terminal, root fills the specification and reviews the exact resulting helper tree:

- Head, merge and base commit/tree pairs; actual source inventory review blob.
- Every lane's original run ID, attempt, job ID and conclusion.
- Every artifact slot's present/absent state, canonical exact name, ID, exact API byte size, SHA256 and separately reviewed custody bounds.
- Every original-log slot's present/not_requested/retrieval_failed state. Present logs require their already-uploaded Git blob, exact size/SHA256 and original retrieval-receipt blob; failed retrievals retain that receipt. A log-only lane cannot be not_requested.
- `ready:true` only after those bindings and root review. The fixed PNG selectors, original job/workflow/source-role definitions and verifier source hashes remain reviewed code.

The workflow embeds one JSON specification and the complete Python source byte-for-byte. The separate JSON file is the reviewable specification. Actual IDs are not hidden in secondary defaults. All ready=false/null checks and byte-embedding comparisons were executed in V8; no Python/YAML interpreter or native runtime has executed this template.

## Original custody and credential boundary

Every original run is checked through its exact attempt endpoint. Job ID, run, name, terminal conclusion, original pull-request event/head/branch/workflow and optional job attempt/head fields are checked. The optional PR tuple is checked when present. Artifact metadata is checked against the original run/head, canonical name, exact size, digest and expiry.

Each present artifact gets exactly one download attempt. Authentication is sent only to the fixed GitHub API. The signed storage redirect is HTTPS with an admitted storage hostname, no user information and no unusual port. A fresh request carries no Authorization or cookies and cannot follow another redirect. Signed URLs and arbitrary HTTP exception text are not printed.

The complete downloaded ZIP is retained before log readback or replay. Each lane retains both CORE slots independently; an error in one does not suppress custody of the other. Safe extraction refuses normalized/NUL-hidden names, traversal, links, duplicates, encrypted/nonregular entries and unsupported compression. All stored/deflated member streams, including PNGs and empty directory entries, are read through CRC checks and independently hashed. The exact original members and ZIP are rehashed after replay; outcomes of incomplete checks remain explicit.

The always-upload artifact `phase6-final21-original-custody-<helper SHA>` retains the complete original ZIPs, API records, manifests, original text gzip copies and derived receipts for 90 days, subject to the repository's retention policy. Portable-log omissions do not delete those originals. The full archive and all restart raw worlds remain available even if a later inspection step fails. A partial or failed transfer is not labeled a verified original.

The helper never calls an Actions log endpoint. It reads only the fixed Git blobs that the original owners already uploaded after their sole native-log request. Exact byte/SHA256/Git identity and UTF8 are checked. Lossless deterministic gzip copies are round-trip checked. The retrieval receipt is a reviewed external provenance binding, not a newly executed native log retrieval.

## Separate finite bounds

Proposed per-artifact custody bounds are unfilled-source inspection policy, not canonical verifier limits:

- Default ZIP 128 MiB, member 32 MiB, expanded 512 MiB,1,024 entries.
- Client ZIP 256 MiB, expanded 1 GiB,2,048 entries; enough for the source-bound historical700-member envelope without treating historical bytes as future metadata.
- Restart member 128 MiB so complete raw worlds are streamed rather than confused with JSON limits.
- CORE results and candidate package each have their own 128 MiB ZIP slot; a 16 MiB results convention does not govern the package. The known 16,887,087-byte alpha1 JAR already exceeds 16 MiB.
- Hard ceilings: ZIP512MiB/member 128 MiB/expanded4GiB/8,192 entries, with aggregate selected original ZIP bytes at most 2 GiB. Any actual future artifact outside its reviewed slot bound requires an explicit specification/code review, not silent widening.
- Source manifests are independently checked entry-by-entry against exact Git blobs and SHA256. The 10,000-entry scan ceiling is explicitly an additional inspector cap.
- Selected text members are capped at 32 MiB. This preserves the terrain verifier's 24,000,000-byte report allowance. Present original files outside a selected portable-text cap remain in the original ZIP.

The restart verifier's default 8 MiB bound applies to bounded JSON reads; prepared-source JSON uses 16 MiB and native XML 2 MiB. Its raw NBT, .dat, .mca and player-file digest reads stream all bytes without that 8 MiB cap. The original six world IDs, all six cuts and every fault_owner_sha256 file remain necessary. The original restart runner is never invoked.

## Verifier and failure semantics

All artifact replays use exact checked-out original source. Client/city/terrain APIs are called directly because their CLIs recollect. Modern comparison's returned failed dictionary is explicitly rejected; disabled-profile diagnostic completion stays acceptance=false. Appearance returns its original phase dictionary. A successful Python call without a status field is recorded as call success only where the unchanged API contract defines that return.

God/NPC reconstruction copies the exact nine original inputs into separate derived directories. Each unchanged verify_run(reconstructed,None) result stays workspace_bytes_verified=false. Original hosted source_commit, committed_source_clean=true and workspace_bytes_verified=true are independently retained and compared; absent compiled class/JAR bytes are neither rebuilt nor manufactured. Every replay result field except that documented false/true distinction must match the original hosted receipt.

Windows verification copies originals only into a separate derived output directory. Replaying those receipts on a Linux reader does not claim a new Windows native execution. Restart requires status=passed and all six cases; the full original verified-provider result must match. All original raw-world bytes participate in the unchanged digest checks.

XML record counts remain distinct from unique classname/name pairs. Failures, errors, skips, disabled records and suite counters remain bad. Missing status defaults to run; only run/pass/passed are positive. DOCTYPE/ENTITY declarations are refused. The bounded group facts are saved before count/status requirements can fail.

Original carrier conclusions, each verifier result, custody completeness and inspection completion are separate fields. Failed/skipped/missing originals never become passes. The reader always reports native_acceptance_granted=false. Complete inspection is not source qualification, public release, activation, released-pack operation or manual visual acceptance.

## Portable readback and manual PNG candidates

Portable records are emitted with exact BEGIN/END labels, original and payload byte/SHA256/Git identities, source/lane/artifact context and base64 encoding. Root must recover complete bytes, verify matching END identity and independently rehash before creating any Git blob. A computed Git ID alone is not an upload receipt.

The total emitted payload is at most 4 MiB. Original PNG payload is a 2 MiB subset; each selected PNG is at most 4,000,000 bytes. Framing metadata has a separate 1 MiB ceiling and at most 512 prioritized candidates are considered for framing. Base64 adds roughly one third plus line breaks, so the job-log transport is larger than 4 MiB. The full portable index records every omitted candidate; bounded omission records and the final index identity/counts make incomplete export explicit.

Overall/lane/source/member/replay receipts are prioritized, followed by exact selected original reports, original manual PNG candidates, other selected text and full logs. All source/replay receipts and originals remain in the custody artifact regardless of these portable limits.

Each optional PNG is copied without modification from its fixed original member. It must match the direct sibling result.json's exact screenshots[stem].filename and SHA256. No ancestor search or file/path alias is accepted. The selection does not replace the unchanged verifier's full capture requirements. Missing/omitted images stay missing; decoded/hash-checked images are not automatically visually accepted. reopened_property is property UI, not a whole-aircraft rendering proof.

## References and status

Native contract:73532bc66a70f4fbd5cfe078176443f3be0f5970.
Rendered/generation contract:bb5cd3a013d10e6cd47f30632291559c1a4dcff5.
Superseding native adapter peer:bda5a593bc91ce2a160d69d4e85b31463b54706c.
The earlier draft XML findings5ae3009c are preserved and resolved by the frozen adapter; they were not a native failure.

Rendered adapter/PNG peer:7120110c15366f1802105d380f33c524b4b3f848.

The final shared-path revision changes exactly one expression: one optional final directory slash is removed for comparison, rather than rstrip removing any number of slashes. This rejects foo// without changing the parent/adapters/spec. The final script/workflow above supersede 53ef32c7/fcef14b1 only by that27-byte expression delta; both adapter components remain byte-identical.

Root reviews shared source/custody/transport/output and the eventual actual specification/full tree. Adapter peer clearances are narrow and do not imply that the unfilled workflow has executed. No original source behavior, guard, assertion, timer, geometry, native clock, production code or existing canonical workflow is changed by this preparation.

