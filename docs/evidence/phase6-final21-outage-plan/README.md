# Final 21-job evidence processing during an executor outage

This is a planning map, not a new reader or a qualification result. It is bound to the unchanged canonical workflows and verifier sources at `60b78010071ae6f75c6512a1f1bd585a65ec01c9` (tree `c9b2092aae05b4c22f5d0caa22320a3fa021fbbb`) and the original 21-row ledger `e41117b5627659e35675708152010db3525d0fc5`. That source remains **19 successful / 2 failed**. Every eventual final source/run/job/artifact field remains unset.

## Retrieve the actual originals first

For each terminal leaf, freeze the run/attempt, full API job name and conclusion, API head, actual tested checkout, calling workflow, and exact artifact ID/name/size/SHA256 before transfer. Assign one full-job-log owner and one original-artifact downloader; retain errors without silent retries. Send terminal artifact metadata before lengthy analysis so a reviewed fixed reader can run concurrently.

There are **21 required leaves across 8 top-level workflows**. Seventeen leaves produce artifacts, while currency, history, delivery and Curios produce only original logs. CORE also produces a separate candidate-package artifact on success. A package uploaded by CORE is not a published release.

## Source identity is specific to the lane

The existing push-only journey reader equates API head and tested source; it cannot be reused unchanged for PR jobs. In the baseline, API head was 60b but the ordinary PR jobs executed merge `d5e3c1599f2d6d5d3c1c8e340e06a776617d5acc`. Preflight/restart explicitly checked out 60b; delivery checked out both head and base; Curios performed no checkout. For each future run, verify the actual merge and ordered parents/tree and pass the actual original source to the unchanged verifier. Also preserve the full reusable-workflow API job name and calling `powers.yml` path separately from its reusable workflow source file.

| Lane group | Leaves | Tested checkout | Original processing |
|---|---:|---|---|
| core | 1 | PR generated merge | Both test-results ZIP and separate candidate-package ZIP. Original units/full/absence XML; unchanged God/NPC APIs on separately reconstructed native-data layouts. Compiled-byte limits remain explicit. |
| staff | 1 | PR generated merge | Native XML/provenance plus client-evidence and original frames; unchanged staff verifier. Fixed artifact ID is essential because its name contains no source SHA. |
| client | 1 | PR generated merge | Three unchanged APIs: client, appearance, history. Client CLI recollects. A separately reviewed reader must support the evidenced700+ member class. |
| city | 1 | PR generated merge | Unchanged city verify API plus independent native-city XML. CLI recollects; keep original prerequisite records. |
| journey | 1 | PR generated merge | Safe unchanged journey CLI with explicit original source/seed24/size1024. The current helper needs a reviewed PR identity adaptation. |
| ferry | 1 | PR generated merge | Safe unchanged ferry CLI with seed70/countries8/size4096/regionals3 and required clock-pause proof. |
| city-orders | 2 | PR generated merge | Seeds3 and23 separately; unchanged verify_city_terrain_audit.verify API. The CLI recollects. |
| modern-orders | 2 | PR generated merge | Seeds24 and29 separately; original forward/reverse directories, safe comparator CLI, compare complete derived/original comparison bytes. |
| city-disabled | 1 | PR generated merge | Two original result files and comparison; diagnostic_completed does not mean equal worlds or city acceptance. |
| native-modern | 1 | PR generated merge | Original source/full/absence XML/cost/retention records. Hosted unit and runtime-isolation steps remain separate; no native rerun is an evidence replay. |
| preflight-linux | 1 | Explicit PR head checkout | Original native.xml plus God/NPC originals; unchanged preflight CLI and acquisition APIs, exact head-source method list. |
| preflight-windows | 1 | Explicit PR head checkout | Original native and three provider unit XMLs plus NPC originals; unchanged Windows verifier preserves its actual recorded Windows-provider proof. |
| restart | 2 | Explicit PR head checkout | Both OS lanes need all six cut directories and original native .dat/.mca/level/player bytes; unchanged restart verifier with the actual OS. |
| compatibility | 1 | Default PR merge checkout | Original result/JUnit/log archive; inspect original boot/tick/save/stop outcome. compatibility.py would boot a new server and must not be used as replay. |
| currency | 1 | Default PR merge checkout | No artifact upload. Once-fetched terminal original full log and exact source/run/job metadata. |
| history | 1 | Default PR merge checkout | No artifact upload. Original javac/java smoke output only; no JVM re-execution. |
| delivery | 1 | Explicit separate PR head and base checkouts | No artifact upload. Original Windows log, both head/base identities and five transaction checkpoints; not future activated-pack qualification. |
| curios | 1 | No checkout; bind actual event/workflow source separately | No artifact upload or checkout. Retain original exact-JAR audit/signature output and workflow/event identity; no new curl/javap claim. |

## Replay without changing originals

The JSON companion includes exact safe CLI/API forms and member layouts. Client, city and city-terrain-audit CLIs call their collectors, so the reader must call their unchanged verification APIs instead. Journey/ferry/comparison CLIs verify without collection when explicit original paths are supplied. All newly derived outputs belong outside original extraction directories and the tested checkout.

Use Python 3.12, `-B`/`PYTHONDONTWRITEBYTECODE`, and a clean full exact-source checkout. Keep repository-relative imports/assets: even city and modern paths import the client verifier, which reads `addon/src/main/resources/data/huntersgates/powers/catalog.json`; modern also reads `asset-library/modern-infrastructure.json`. Applicable shader-lock data must remain available. The listed evidence APIs need no native runtime preparation, JDK, display or dependency-JAR download.

Acquisition receipts require exact lossless reconstruction into a separate world-shaped directory. Reviewed helper `72781eae5638a2a0daef154f142ecd8541972bb1` supplies the original mapping, but its hardcoded 60b/d5e source context is only an example: a future harness must bind the actual new source. Canonical strict verifier bodies stay unchanged. Independently hash every declared source file. Keep artifact-only `workspace_bytes_verified=false` apart from the original hosted compiled-byte `true` receipt; do not fabricate absent compiled classes or JAR bodies.

## Bounds and retained bytes

The current journey reader's 512 members,2 MB report,240-second inspection replay and4 MiB portable payload budget are scoped to that reader. Client archives have a source-bound 700-member historical example and need independently reviewed lane-specific limits. Future actual API metadata decides fixed size/digest; no historical size is copied into a new specification. Reference `414c968513f3e32259213933e94734b8484e4387` identifies the historical sizing source explicitly; it is not the later 7b artifact or final qualification.

Restart custody cannot be replayed from compact receipts alone. Preserve the complete exact native world archive and all six distinct cut/run identities, including `interrupted-native-files/` entries, `fault.nbt`, `result.nbt` and `startup-level.nbt`. Do not omit or regenerate raw world bytes. Keep raw archives durably available beyond temporary artifact expiry when needed; a computed Git hash is not an uploaded Git object.

Inspect all safe original ZIP members and CRCs, then verify member bytes unchanged after replay. XML record counts are not necessarily unique classname/name counts; keep authentic duplicates while retaining every failed/error/skipped/disabled record. Native-modern's canonical artifact collector does not retain every possible failure-only stdout line, so the once-fetched original full log remains important and missing markers remain unknown.

Portable output should retain raw originals or lossless gzip with complete framed readback and independently matching byte/SHA256/Git-blob identities. Explicitly record omissions and incomplete framing. PNG manifests or automatic decoding do not create manual visual acceptance; any required manual review needs actual selected original frame bytes through an approved recovery path.

## Status boundary

Preserve runtime process result, report status, original hosted strict status and independent replay separately. Successful inspection never converts a failed or unavailable original into a pass. The later 12 release prerequisites plus publisher, actual publication, pack activation and released-pack Windows checks remain separate from these 21 source leaves. No new reader code, native run, source/ref or release action is authorized or performed by this plan.
