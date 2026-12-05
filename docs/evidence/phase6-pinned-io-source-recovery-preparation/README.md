# Exact pinned native source recovery — unlaunched preparation

This package prepares read-only recovery of twenty Java source members from the exact historical NeoForge/Minecraft source archive. It grants no native or release acceptance and makes no cause determination.

## Fixed primary input and source

The historical archive is 9,400,903 bytes, SHA256 cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3. The prior inventory and IOWorker manifest bind that archive and ten selected-member hashes. Their computed member identities do not by themselves establish that the member bodies were saved.

A bounded search of the 8,569-leaf evidence tree and twenty-one selected receipts found no accessible custody artifact holding this archive. That is a bounded negative finding, not a statement about every unrelated archive interior. The proposed fallback uses the original Gradle wrapper and exact declared plugin/NeoForge versions in a small separate dependency project. Only :createMinecraftArtifacts runs. No addon build, Minecraft application, GameTest, acceptance verifier or javap task runs.

The tested source is d285f20293a1d60d08a8604749ab5467f4c59d6c, tree86a2c743b6e956c8dd612bd84610eecc2d14b7ae, with ordered base/head parents fixed in the spec. The inspection helper must be its sole child. The intended branch is diagnostic/phase6-pinned-io-source-inspection-20261205 and the only workflow addition is .github/workflows/phase6-pinned-io-source-inspection.yml.

## Mandatory recovery gates

The dependency output must match the entire historical archive byte length and SHA256 before any source is accepted. A different archive is retained as unverified input and reported as an inspection error. There is no fallback to different source versions or an original artifact endpoint.

The inspector checks all archive members for safe names, sizes, CRCs and hashes; retains the complete archive and member manifest; verifies ten already-known member pins; and preserves every selected source as whole original bytes. The selected twenty members cover the old-data I/O producer and mailbox/storage path, the separately failing entity-readiness path, and the five exact move-packet/chunk-wait declarations needed for the current AIR watchdog. These distinct observations are not assigned a shared cause.

The original tested checkout remains clean. The child receives an explicit environment allowlist without GitHub/Actions credentials or injected JVM/Gradle options. The process wait is 1,200 seconds, followed on abnormal shutdown by up to 40 seconds of bounded shutdown waits; the workflow has a separate 30-minute limit.

## Portable custody and interpretation

The producer emits inspection.json first, followed by up to twenty fixed original Java files, in exact declared order. Each file is whole or explicitly omitted under the unchanged 4MiB aggregate bound. The receipt is capped at256KiB, each selected source at2MiB. Complete archive, materialization log, member manifest and selected originals are retained for90days.

The pure-V8 decoder uses the already-reviewed strict byte/UTF-8/JSON/hash utilities. Root supplies independently verified actual helper/run/job/attempt and saved-log identity. The decoder checks the ready-true spec, original lengths and hashes, ten historical member pins, exact export order and omission accounting. An error, incomplete member, invalid UTF-8 or portable omission cannot become a complete portable recovery. Whole-archive CRCs and source/API/process facts remain hosted-inspector claims; the decoder does not acquire an archive.

## Review and remaining limits

Producer peer abeab18c10abe7ef8c211b9161e564ba61858c60 and proof00c9f3a5e303f5562912aeb6d253f8960e05bc64 cover source bindings, original manifests, embedding, environment, process shutdown and archive custody. Author decoder reconstruction has thirty-four exact forward/reverse spans, seven unchanged helper functions and a preserved framing loop after only marker-prefix and actual-helper-binding substitutions.

The source API evidence records current upstream task/additional-results behavior. It does not claim that current HEAD is the exact plugin2.0.149 implementation. Actual dependency API compatibility, exact archive reproduction and all selected bytes remain pending hosted evidence. Independent decoder and concrete-tree reviews are separate from this author package. The committed spec remains ready=false; root alone owns any ready-only fill, launch and single original helper-log acquisition.
