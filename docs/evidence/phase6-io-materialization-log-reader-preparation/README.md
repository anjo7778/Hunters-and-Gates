# Retained dependency-process log recovery

This is an unlaunched, read-only preparation for the complete 3,033-byte dependency subprocess log retained by failed source-only helper546d. The original Actions log is already saved and its request is permanently consumed. Artifact15904527193 has not been acquired; root owns its single future acquisition.

## Fixed provenance

The failed helper is commit546d67750c45dfd7a026a24b5f53415f664241dd, tree8feed3122ac09ef566a34458511a23327f9847cf, sole child ofD285. Its run47454429227/job145464166538/attempt1 failed. The saved inspection5165dfd510d34b938633a1a782b7fc492aadf83c records a stopped dependency process with exit1 after21.903167949seconds, no timeout, overflow or reader error. It produced no requested source archive or Java source bodies. These facts do not identify the subprocess failure's cause.

The never-acquired artifact is phase6-pinned-io-source-47454429227, ID15904527193, exactly5,964bytes/SHA25659795307ae707fe6e0505ff7a3e243b7d3356a5905d8a529d8d9d929be34c0ad. The producer verifies its source/run/job metadata, all ZIP member names, sizes, CRCs and hashes, and retains the whole ZIP for90days. Before accepting the process log it requires the complete original inspection.json bytes to equal the already-saved Git receipt, fetched through the ordinary Git API.

The process-log identity878fd233eed5fe53cca383ae2f0288a1d921d7f0 is a prior producer-computed pin, not a recovered/uploaded original. Its expected bytes are3033 and SHA2561e392a98994d1e92cfa017eae5be4adb07dbc4f6daca49eb80a153ea7d136525.

## Exact outputs and decoder

The portable output has exactly three complete raw frames: the new custody inspection.json, the original receipt renamed original-source-inspection.json, and dependency-source-materialization.log. Their maximum total is1,069,202bytes, below the existing4MiB aggregate cap. Missing, omitted, duplicate, malformed, truncated, out-of-order or mismatched required frames are refused. Neither original member is sampled or truncated.

The decodercbf2ada6ee726c450eb66020968152fff3a6beab uses the exact strict utility7852e040beff662ebf95dbcabb83d4003375c934. Its complete timestamp/BOM/framing control prefix is unchanged from reviewed raw ferry decoder25f87189bcedcedf9a296b382df525cc876de4d4. The saved helper log's complete identity and actual future helper metadata must be supplied independently by root. ZIP CRC/source/API statements are hosted custody claims; the decoder independently verifies each exported raw payload's full length, SHA256 and Git hash. It preserves exact raw process-log bytes even if strict UTF-8 text is unavailable, without guessing a charset.

## Static preservation and pending gates

The full indexed adaptation44a85000b3594d6d20b3bdc979f746efd7cc2bec reconstructs producer, workflow, spec and decoder in both directions. Proof4fb2c00747eb327bd91e2ea900eb4f73ab19636d checks25/33/5/19 spans, fourteen whole shared Python definitions plusNoRedirect, eight JS helpers, the complete framing prefix and member inventory loop, exact Python embedding and all fixed-spec copies. Decoder syntax was compiled only; its factory/parser was not invoked and no actual or synthetic accepted log was used.

CI's independent producer review8235d870e6ac5af5da2807343a04707e47f559d2 is clear. The independent decoder review 753ea129e08e9e4b21e053b403a41efc801f16de is also clear, with proof 5da72a1a0058138d5a28a46eb353c3caadbae8b8 and checker d66f30ed9a17c4fde0221b625ecc4fa3e23193ea. No code changed after either peer. The ready-false contract leaves future commit/tree/run/job/acquisition/recovery facts null.

Root may prepare the sole546d child with one workflow at .github/workflows/phase6-io-materialization-log-inspection.yml, branch diagnostic/phase6-io-materialization-log-inspection-20261205. Only the spec's ready flag and its matching embedded workflow flag may change for the reviewed concrete launch; producer/decoder bytes stay exact. Full-tree, parent, ready-fill and independent review gates precede any ref or original acquisition.

No dependency pipeline, JVM, GameTest, native gameplay, verifier, collector or acceptance is executed by this reader. No source behavior, deadline, chunk policy, native authority or qualification claim changes.
