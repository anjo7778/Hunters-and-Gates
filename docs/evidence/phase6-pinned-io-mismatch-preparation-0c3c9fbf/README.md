# Retained source archive mismatch inspection

This is a fixed read-only inspector for the never-acquired retained artifact **15908906435** from source helper **0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b**, run **47463325956**, job **145493935241**, attempt 1. Root owns the one artifact request, future helper log, reference creation and launch. The template is **ready=false**.

## Why this inspection is needed

The dependency process completed with return code 0 and a complete 4,708-byte log, then the original inspector rejected its archive. Both expected and actual archives contain 9,400,903 bytes. The required historical SHA256 remains **cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3**; the retained actual archive is **7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3**. The mismatch is not explained by equal sizes, and no new materialization run is proposed.

## What the fixed reader does

It verifies the original source/helper/run/job/artifact binding, requires the complete archived inspection to equal saved blob **fb5daa1b63ddd4c0e7ac95186eaa4b9775d2e775**, and binds the exact actual inner ZIP. The two original historical inventories are rehashed before acquisition. Their 37 rows must form exactly **31 unique pins with six agreeing overlaps**.

The reader preserves the untouched outer ZIP and inner ZIP, checks every member through EOF for CRC and full identity, and saves a complete inner member/ZIP-metadata manifest. Every historical pin receives a matched, mismatched or missing result. A Java source is exported only if its entire actual bytes match the independently recorded historical size and SHA256. All 31 possible matched exports together contain at most **488,827 bytes**.

The complete historical archive remains **unrecovered** even if all 31 members match. Unpinned source members are not exported or assigned historical identity. No normalization, repackaging, source pipeline, JVM, game, verifier or original Actions-log request occurs.

## Bounds and transport

The reviewed outer ZIP limits remain 128 MiB / 16 MiB per member / 512 MiB expanded / 512 members. Inner limits remain 16 MiB archive / 2 MiB member / 256 MiB expanded / 32,768 entries, with a combined 512 MiB expansion bound, 8 MiB complete manifest bound and 2 MiB matched-source bound. Always-upload retention is 90 days; the job has the existing 15-minute limit.

Portable output uses raw frames under the existing 4 MiB aggregate: comparison receipt, exact original inspection and process log, every individually matched source, then the complete inner manifest. Only that final manifest may be explicitly omitted for aggregate budget, while remaining preserved in the artifact. The decoder requires every declared matched source and independently checks its historical size/SHA and actual Git identity.

The unchanged strict JSON parser may refuse a large, already byte-verified whole manifest at its structure bound. That produces an explicit raw-preserved / semantic-replay-unavailable state. It never silently uses a permissive parser. Source and process text similarly use strict UTF-8 without replacement or charset inference.

## Frozen files and review

| Role | Exact Git blob |
|---|---|
| Python producer | 568b1c21637ca3ea319f492e4f6cd3403ff7ac39 |
| Unfilled YAML workflow | e1f70bca8dbd435f8db22729e6c159658930eabd |
| Unfilled JSON spec | 730f621834e2a8598a5a1f21b373c7aa0f91708d |
| Pure V8 decoder | 8cffe282713c9d5134b673eb6bb47999718e2ae9 |
| Full indexed derivation | 00de09f0b4c3400d7852bc9c81a9d2c095118c17 |
| Full unified patch | 64be99f1c6f85814cce4ec5bae3c932c0ec3ceb7 |
| Complete source proof | 428365f3a518012248db876e4762c23f18d5aa77 |
| Reproducible source checker | 52a4d9c79d21ca11a76208a480d6b7bcce2422df |
| Producer peer | ac42292107f1aea64e470a20df1074bd3d7616c3 |

All frozen author files were uploaded and exactly read back. Full indexed and unified forward/reverse checks pass for all four files. Sixteen inherited Python definitions, eight JavaScript declaration blocks and the entire 3,745-byte framing prefix are exact. JavaScript was parsed for syntax only; no decoder factory or accepted/synthetic log was executed. The paired decoder review is now clear at **fcff492fe7d82aad24bcba6a57652fa263299b9a**, with proof **fedc3f26efbccd759f92ca29bfe507d15dea5aa5**. The root-owned concrete tree review remains a separate launch gate.

Only the spec's ready scalar and identical embedded YAML JSON may be filled after review. The branch is **diagnostic/phase6-pinned-io-mismatch-inspection-20261205**, workflow **.github/workflows/phase6-pinned-io-mismatch-inspection.yml**, sole parent **0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b**. No future candidate, run, job or comparison outcome is invented here.
