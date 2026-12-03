# Isolated road and timber observations — reviewed preflight

This directory preserves the exact reviewed source and launch proof for
[diagnostic PR189](https://github.com/anjo7778/Hunters-and-Gates/pull/189).
The preflight and launch records make no claim of a game outcome, causal repair,
or canonical acceptance. Later completed outcomes are appended separately below.
The original canonical run remains a failure as recorded in
[its appended completion report](../phase7-canonical-0af83d5b/COMPLETED.md).

## Exact source boundaries

| Boundary | Identity |
| --- | --- |
| Frozen canonical head | `c06c855fe504dd147797d0734e96931e8edc6443` |
| Frozen canonical tree | `d2b95aa9ea7d647999abc0ed5baaa5ddb59e1782` |
| Reviewed road observer source commit | `9bfda3f7bd5cfe1824ef7e5d8cdf798b3e0fc35f` |
| Reviewed road observer source tree | `ec691630bdee22ac57e00fc2faaa4c18891d84ec` |
| Reviewed local workflow commit | `671e32958f4a813857c69c7865697fe338367453` |
| Remote diagnostic head | `6b5745366d889acde621fe042265ec2802fbad38` |
| Actual diagnostic CI merge | `b0ada4506523ddc34c010594822a7609f20cd4ff` |
| Reviewed and executed workflow tree | `95e8c6a601d7d0b87222218ee6458bdbffc2c82d` |

The workflow adds exactly three paths: a new diagnostic workflow, the reviewed
road patch, and the earlier reviewed failure-only timber patch. It authenticates
all 3,186 original paths, modes, blobs, and checked-out bytes against the frozen
source before applying only that job's authorized patch. The always-retained
receipts distinguish checkout source, production base, patch, and post-apply
test hashes. Canonical implementation and workflow definitions are unchanged.

`reviewed-hosted-workflow.zip` retains those exact three files;
`reviewed-road-source.zip` retains both exact reviewed Java files. Their sibling
member manifests preserve individual byte hashes. The road patch SHA256 is
`d20daa37534dcc536c634fa4a86dc3c55300b9c6023c2feddc07f849d9c82508`.
The final helper SHA256 is
`87fbcafc8df570744a3cca98ce5b3f7103d07884cacc081293058c72ab69e89a`;
the instrumented road fixture SHA256 is
`f68a44ce9edfb27df12ff44aa9c924416057f5d7370f3721c603ff9c596c6a10`.

## Bounded observation and unchanged execution

The road patch adds 160 helper lines and five fixture lines, preserving all
original lines and assertions in order. It observes at the existing
100-world-tick diagnostic slot. It retains exact original-body identity,
native tick-list membership, cached entity section and visibility, current
distance-manager range, cached player section and tracking view, raw freeze
state, bounded parent/passenger identities, and at most 25 existing visible
chunk holders with at most 16 existing generation states each. It requests no
chunks, invokes no future wait, changes no tickets, and performs no native tick
or vehicle/state repair. Concurrent future fields form a read-only sample,
not an atomic transaction; observation overhead is unmeasured.

The [independent helper review](phase7-road-tick-observer-independent-review.json)
binds these claims to exact pinned Minecraft/NeoForge/Automobility APIs and
bytecode retained in `native-api-bytecode.zip`. It distinguishes requested
holder full status from completed futures, ID-key tick-list membership from
exact-object membership, and current rendered chunk view from distance-manager
player membership. The [interpretation guide](road-ticking-interpretation-guide.md)
states what later observations would and would not establish.
Its frozen text is accompanied by an
[authoritative clarification](road-ticking-interpretation-clarification.md):
native radius-two entity-ticking preparation depends on scheduled FULL
generation futures on updating holders. The separately observed `full_future`
is accessible promotion on visible holders, and must not be substituted for
that generation dependency. The observer's visible-holder scope remains a
limit; the original guide bytes are preserved.
The separately retained `parse_road_ticking.py` and its preparation receipt
are analysis-only tooling, syntax-checked before future original observations
arrive. Their retention does not claim that the hosted road job has completed
or that the parser has established a runtime condition.

The timber job applies only the previously reviewed failure-only observation:
the original assertion throws first, bounded diagnostics follow, observer
errors are suppressed, and the same assertion exception is rethrown. Original
eligibility, navigation, native walking, economy, custody, and 1000/950/100
fixture bounds remain unchanged. Its earlier local 746/746 pass with zero
observer lines was non-reproduction, and is retained separately.

Both jobs retain the original complete runtime commands and default hosted JVM
settings. The normal job preserves the complete original step order and
60-minute job / 48-minute process / 45-minute fixture / 240-second ordinary-step
limits. The native job retains its original 35-minute job bound and unfiltered
full-modern command. Each is invoked once, without retries or selective
scenario omission. Exit status propagates honestly; original results, logs,
sources and available frames are always collected. A job hard timeout may still
limit the always step, so the complete original GitHub job stream remains
separate required evidence.

The complete authentication/collector dry-run archive preserves before/after
source bytes, exact patch hashes, original-file manifests, and honest skipped
runtime-command receipts. Neither dry run launched a game, fetched runtime
dependencies, opened a display, or invoked a strict runtime verifier. Both
compile logs and the source receipt are retained. Compilation and static review
do not establish runtime acceptance.

## Dated execution status

The immutable [launch receipt](phase7-road-tick-hosted-execution-receipt.json)
records run `47119723152` at **2026-12-03 13:50:38 UTC**. At that observation,
the source authentication and dependency steps had succeeded, and both original
game commands were in progress: native job `144300190181` and normal job
`144300191270`. No live game stage or result is inferred from elapsed time.

The separate [compatibility receipt](compatibility/independent-verification.json)
subsequently records a successful pinned-artifact run `47119723305`, job
`144300190970`: 466 Python tests and one dedicated-server boot/tick/save/shutdown
case. Its original archive and complete compressed job log are retained. This
uses the manifest-pinned `0.5.0-alpha.5` artifact and nine-mod smoke environment;
it is not source-built Phase 7, road/timber diagnostic, or rendered acceptance.
Future game outcomes must be appended with their original artifacts and exact
source proof, leaving this dated launch record intact.

## Appended hosted native outcome: non-reproduction

The [separate completed native record](native/README.md) retains the original
hosted job completed at 2026-12-03 13:57:46 UTC: 746 of 746 native tests and
648 of 648 JUnit tests passed, with zero failure-only timber observations and
the same native inventory as the original failed canonical job. The original
timber denial was not reproduced, its failed guard was not observed, and no
cause or repair is demonstrated. The normal road-observation job remained
pending when this native outcome was retained. No retry was performed.

## Authoritative source correction: read before the earlier passenger audit

The earlier static passenger audit and frozen interpretation guide contain a
withdrawn explanation of the client's `hasChunkAt` condition. Read the
[explicit dispatch correction](client-has-chunk-dispatch-correction.md) before
using those records. In the pinned client, inherited `hasChunkAt` dispatches to
`ClientLevel.hasChunk`, which returns constant `true`. An absent client chunk
therefore cannot suppress the passenger Rot packet through that condition.
Packet/tick cadence during the observed plateaus remains unrecorded; the old
claim must not be used as a current causal mechanism.

The correction and its receipt retain exact pinned source/bytecode hashes;
`client-dispatch-correction-sources.zip` preserves all seven referenced source
and bytecode files. Original audit and guide bytes remain unchanged for
provenance. This appended source-analysis correction changes no observer,
parser, workflow, fixture, timing, or native state, and establishes no gameplay
cause. The hosted road observer is server-only and is unaffected.
