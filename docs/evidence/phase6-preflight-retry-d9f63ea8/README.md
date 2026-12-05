# Single unchanged Linux preflight retry — d9f63ea8

This is the separately authorized second attempt of the original Linux
preflight job, on the unchanged source
`d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36` / tree
`6c37101c5bfc0e960ba60a69738298e091f5aa47`.
Run `47227833447`, attempt 2, job `144720936795` completed successfully.
The original first-attempt Linux failure and independent Windows success
remain preserved in [the original-attempt bundle](../phase6-preflight-originals-d9f63ea8/README.md).

The original retry ZIP is artifact `15789856473`, 2,595,909 bytes, SHA-256
`65355fe916d9eb64cffe10fe00d949af556df83dad102678ad7891813d74cc5c`.
All 25 original members and CRCs were independently verified. The complete
original archive preserves all genuine player and NPC custody inputs; the
small native/summary files here are exact member copies for convenient review.

## Independently reverified outcomes

- All 55 required native workshop/regression cases passed exactly once, with
  no missing, unexpected, duplicate, failed, errored or skipped case.
- The fresh genuine player God acquisition passed 1/1 and its original nine
  input files satisfy the unchanged verifier.
- The fresh genuine NPC acquisition passed 1/1 and all nine original inventory,
  ledger, intermediate escrow, source and run inputs satisfy the unchanged
  verifier.
- Every declared acquisition source file matches clean d9: 2,958 player source
  files and 2,959 NPC source files. Both fresh-world markers differ from the
  first attempt.

The formerly failing `native_blunt_tanker_x` batch records a true native hit
at tick 8181, accuracy 0.8875 and distance 2.0. The exact contiguous original
log excerpt is retained. The existing 700-tick bound, native accuracy logic,
required native hit, weapon custody, wear and claim checks were unchanged.
This is a successful repeat, not a production fix or a rewritten first result.

## Provenance and limits

`original-data-replay-review.json` binds the exact source, verifier hashes and
all retained acquisition inputs. `replay_retry.py` is the actual local data
review script; it reuses only the two hash-pinned helper definitions from the
first-attempt review, without rerunning that review or any native process.
The original hosted source manifests declare their 3,233 compiled-class hashes
and the hosted verifiers checked that workspace. Those compiled bytes are not
included in this artifact and were not independently rehashed locally.

`retry-job.original.log.txt` is the complete connector-decoded original job
log; raw HTTP log-byte identity is not claimed. `archive-review.json` and
`retry-source-api.json` are clearly identified derived verification/API records.

No local JVM, Gradle, Minecraft, source change, timer change or additional
rerun was performed for this review. This native component evidence does not
by itself establish release publication or released-pack activation.
