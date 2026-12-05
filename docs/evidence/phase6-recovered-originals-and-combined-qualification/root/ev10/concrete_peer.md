# Checkpoint 10 independent complete-tree peer

**CLEAR for the concrete additive evidence composition.** This review covers root's actual candidate `3d6f3f45e55fa3fd3fbf371180d596c60db4fdcb`, tree `aec2d9f38e419800c2e2f5489adcfde038d8c65a`, against exact frozen additions map `c74194cd57f2651fc99ce39bb48bae8300d448cd`.

## Actual ancestry and complete comparison

The fresh candidate commit API reports the sole ordered parent `f3eedea4032c66d25ece204d203d94562146e706`. That parent has tree `f3bfd51b266c64313ba1faf6712b4c624fa1f4a4` and sole ordered parent `4716ba728a5fce0fd4668962c9a415020f6e5856`.

Both fresh recursive tree responses were complete and explicitly untruncated. The checker compared every path, mode, type and Git SHA, then independently encoded every directory and root using Git's byte ordering and tree-object format.

| Measure | Verified result |
| --- | ---: |
| Parent leaves | 10,202 |
| Candidate leaves | 10,376 |
| Preserved leaves | 10,202 |
| Exact mapped additions | 174 |
| Replacements / deletions | 0 / 0 |
| Parent directories, including root | 1,378 |
| Candidate directories, including root | 1,401 |
| New directories | 23 |
| Mapped addition bytes | 14,860,434 |

The reconstructed parent-plus-map leaf vector equals all 10,376 actual candidate tuples. Its full 1,401-directory hash vector equals the actual candidate directory vector. All 1,378 actual parent directory/root hashes were separately reconstructed. All 174 added API byte lengths match their map metadata, and all 10,202 preserved leaf size metadata values remain unchanged. Every addition and new directory is under `docs/evidence/`; existing source, workflows and all other prior leaves are preserved.

## Frozen document and provenance checks

The exact README, INDEX, final map, normalized component map and frozen state bodies were rehashed from their previously saved verified copies. All 170 original normalized rows and their complete provenance remain unchanged in the final map and INDEX. INDEX lists all 173 other paths and excludes itself. Its full frozen-state value is unchanged.

The snapshot remains **2026-12-05 07:39:03 UTC**. No later outcome is backfilled. The original metadata-composition review and its payload verification qualifications remain intact. This tree review verifies actual Git identities and API size metadata, not a fresh SHA-256 of every old or added payload body.

## Full-plan transport limitation

The single permitted fetch for `d30b8d8a5abe2cf5b30c51031019480e0148d2fa` returned a **Transport-closed tool error with no complete plan body**. There was no retry. Root supplied its expected 4,662,805-byte length and SHA-256, but this peer does **not** claim to have verified that plan body or hash.

The authorized fallback was used: complete fresh parent and candidate Git APIs plus the exact frozen 174-file additions map. This independently closes the complete tree, tuple, directory/root and ordered-parent comparison without depending on the unavailable plan body.

## Reproducible artifacts and scope

- Checker: `630a24341fea34c9a833caf209527784c7bfbcfe` (10,268 bytes).
- Proof: `7260e95c513d30297c9bbfcdf33a14eadd417fc7` (51,481 bytes).
- Hash/tree helper: `28038afa3843be48e4a18ebed257a9790242d5a4`.
- The proof contains 34 aggregate gates with complete-vector comparisons, computed identities for both full fresh API responses and their leaf/directory vectors, every expected addition, all new directory paths, and the exact one-attempt transport failure.
- Replay `checkCheckpoint10ConcreteTree(G, I)` using the immutable metadata texts and fresh complete commit/tree API texts named by the proof. The raw API response identities are computed provenance; those large response bodies were not separately uploaded by this peer.

The checker and proof were uploaded and exact full-text read back. No reference action, original endpoint, native execution, runtime repair or acceptance was performed or asserted. Root's fresh CAS and readback remain separate. Inherited non-document differences on the evidence branch remain preserved and are not approved as a production overlay.
