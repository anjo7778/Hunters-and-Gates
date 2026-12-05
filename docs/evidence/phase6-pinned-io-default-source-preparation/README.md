# Pinned I/O default-output source recovery preparation

This package prepares a source-only correction for the actual duplicate-output failure in helper a1a44a99cb1261a41936a5872d064c9a73c10bf4. It does not recover or qualify any Minecraft source by itself. The pending spec remains `ready=false`; root owns the separately reviewed concrete tree, launch, and original helper-log custody.

## Actual evidence and correction

The complete 3,772-byte dependency subprocess log is preserved at c61b2cdd815f782d2cc43c6a05a0ba1b2a6b1f98. Its exact inspection is eef6fd902d66d3bd3f9423e8bdcb11343f9b236e, and root's recovery proof is 7a1f2b05698f92e49f715e282909209d2eea6c50.

The process returned 1 after 41,660,762,487 ns. Process and reader were stopped, EOF was true, and timeout, overflow, and reader error were absent. No archive or selected source was recovered. The complete log reports `Duplicate key gameSourcesWithNeoForge` while merging these outputs:

- The explicitly requested `build/pinned-sources/sourcesWithNeoForge.zip`.
- The existing default `build/moddev/artifacts/neoforge-21.1.259-sources.jar`.

The isolated build removes exactly the 126-byte additional-artifact declaration. The producer reads the default path named by the actual exception, with its existing containment check and one extra ancestor in the no-symlink check to cover the deeper path. No new Gradle API, output request, dependency version, or source substitution is introduced. The complete retained archive still uses `inputs/sourcesWithNeoForge.zip`.

## Exact preserved acceptance and limits

The generated archive must still be exactly **9,400,903 bytes**, with SHA256 **cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3**, before any selected source is accepted. All 20 source selections, 10 known member pins, and eight source pins remain exact. A different archive is retained and refused; this package makes no claim that the default output will match.

All archive path, member, CRC, hash, expanded-size, and post-read checks remain unchanged. So do the child environment allowlist, two-worker source command, 1,200-second process wait, bounded abnormal shutdown waits of up to 40 additional seconds, 30-minute workflow limit, four-MiB process-log capture and portable aggregate, receipt reserve, and 90-day custody.

The complete stopped retained subprocess log remains a distinct portable output. Whole retained bytes do not imply a complete subprocess capture: timeout, overflow, EOF, reader error, and stopped flags remain separate. An unavailable retained identity has no invented file row; aggregate omissions are explicit. Invalid UTF-8 remains raw bytes, without replacement text.

## Reviewable artifacts

- `producer.py`, `spec.pending.json`, `workflow.pending.yml`, and `decoder.js` are the frozen code.
- `full-indexed-derivation.json` and `full-artifact-changes.patch` contain complete changes against 6d3e/1afc/05bd/d715.
- `preservation-checker.js` and `preservation-proof.json` reconstruct all four files in both directions.
- `ci-source-and-decoder-review.md`, its proof, and its checker provide the independent source/transport pairing review.
- `pending-contract.json` binds the source, exact output, caps, and root's ready-only fill rule.

Producer/workflow/spec/decoder have respectively 2/6/3/4 indexed spans and 1/3/3/2 unified hunks. Thirteen other complete Python blocks remain byte-identical. The decoder's four changes are identity or label literals only; reversing them reproduces every prior d715 logic byte. No decoder factory, hosted-log parse, dependency materialization, native gameplay, acceptance verifier, original endpoint, or ref operation was run in this preparation.

## Source and handoff

The helper is a sole child of D285, d285f20293a1d60d08a8604749ab5467f4c59d6c, preserving the tested source tree 86a2c743b6e956c8dd612bd84610eecc2d14b7ae and its ordered base/head parents.

The proposed branch is `diagnostic/phase6-pinned-io-default-source-20261205`, with workflow `.github/workflows/phase6-pinned-io-default-source.yml`. Root may fill only the ready scalar after independent source and concrete-tree review. Older 546d and a1a44 helpers and their observed failures remain preserved. Actual future run, archive, source bytes, and causal interpretation remain separate evidence.
