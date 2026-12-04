# Fixed original Windows NPC evidence inspection

This unlaunched helper inspects the original failed Windows job **145346175975**, run **47420134195**, attempt **1**. Its actual checkout is PR head **0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b**, tree **86a2c743b6e956c8dd612bd84610eecc2d14b7ae**, with sole source parent **7bffa218beb0731a061711d7f33fb78bca28f635**. The original artifact is **15893564932**, **306,713 bytes**, SHA256 **093771f7727a2626a44d331f008ad69b5394979ca75f4c222e67d828f12fb33c**.

The proposed workflow path is **.github/workflows/phase6-0dba-windows-core-inspection.yml** and the proposed branch is **diagnostic/phase6-0dba-windows-core-inspection-20261204**. The spec is deliberately **ready=false**. No helper commit, ref or run is created by this handoff.

## What the helper preserves

It makes one fixed original-artifact download, verifies the exact ZIP size and digest, safely extracts and CRC/hash checks every member, and rehashes all original members after read-only inspection. The complete original ZIP remains under an always-uploaded artifact with 90-day retention, independently of portable output limits. No original log endpoint, native task, JVM, verifier or collector is invoked.

The selected paths are the unchanged collector's nine NPC receipt paths, plus diagnostics.json and latest.scrubbed.log. All selected file bytes are transported losslessly as gzip. The five NBT/data receipts remain binary; the decoder exposes a strict UTF-8 accessor only for explicitly declared text/JSON/XML roles. Missing files and individual/compressed/aggregate omissions remain explicit.

The archive limits exactly reuse the reviewed final21 preflight profile: 128 MiB ZIP, 32 MiB per member, 512 MiB expanded and 1,024 members. The nine canonical selected paths each have an 8 MiB portable-original bound, diagnostics.json has 1 MiB, and latest.scrubbed.log has 2 MiB. Gzip output and total portable payload are each limited to 4 MiB. Those bounds govern inspection/export; they do not redefine the native fixture or its verifier.

## Evidence limit

The original console is already preserved as baa2db980b2b9b0f0b515776d1e152215b8b3b7c, with once-only custody receipt 1c7da619aef8fa890acda33df12fc10732ef3b92. This helper does not request it again.

The canonical compatibility scrubber replaces UUID strings with [UUID] before latest.scrubbed.log is written. That original file cannot restore erased identities or establish a target relationship from the console UUIDs. The current first/last collection snapshots establish an alive target at those retained calls, with no type or relationship field. Any additional incidental context must be read from the actual retained original bytes; no identity or cause is inferred by the helper.

## Root fill and launch

1. Confirm the fixed original artifact has not already been consumed, and recheck the saved run/job/head/artifact identities. The original failed job is authoritative; the parent workflow run's status is recorded separately.
2. Change only ready=false to true in the frozen spec and its exact embedded workflow literal. Keep Python a974ab414970d5bf2263640083d34a95a3c6bdab unchanged.
3. Create a reviewable candidate with sole parent 0dba, preserving all 7,504 source leaves and adding only the proposed workflow. Verify the complete tree and exact fill independently before creating the branch.
4. Root owns the single artifact acquisition performed by the helper, and the single terminal helper-log retrieval. Never retry or use another original endpoint if one fails. The original failed Windows full log is already consumed.
5. Decode only the saved helper log using decoder206a and the actual helper commit/run/job/log identity. Preserve the full original ZIP and all explicit omissions. The current 0dba final21 reader remains retired; this helper cannot turn the failed source into qualification.

## Exact readback API

The decoder source evaluates to a factory accepting the unchanged strict utility object7852 and pinned bounded gzip decoder32. Call parseHostedLog with originalSpec (ready=true), inspectionCommit, inspectionRun, inspectionJob and readerLog {bytes,sha256,git_blob}. Use originalBytes(parsed, outputName) for exact raw bytes and originalText only for declared utf8 roles. The factory does not call the old generic parseHostedLog.

Dependencies: utility7852e040beff662ebf95dbcabb83d4003375c934; gzip wrapperf4d735e47f3e25dec637b6d16be7045d6c1aac3a; pako1a98d5055b5c8a0c21914c063dfada51e235115f. Raw NBT must never pass through UTF-8 normalization.

## Review scope

The producer/workflow derivation reverses exactly to reviewed535e/7e005; fourteen complete shared Python routines are unchanged. The decoder derives from reviewed0c8f with its existing strict framing and binary handling. All nine canonical source identities match the actual86a2 tree. Native peer reviews independently cover producer/custody/schema and decoder pairing.

All checks in this handoff are static or pure V8 source/hash comparisons. No original archive, Python/native runtime, or actual/synthetic accepted helper log was executed during preparation. Actual source/tree fill, archive custody, readback and evidence interpretation remain subsequent distinct steps.
