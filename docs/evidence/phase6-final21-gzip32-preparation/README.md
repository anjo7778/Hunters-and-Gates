# Final-21 bounded gzip decoder

This is a separate preparation artifact for the final-21 portable readback. It does not replace or edit the existing 9e decoder.

## Exact production change

`bounded_gzip_final21.js` is blob `f4d735e47f3e25dec637b6d16be7045d6c1aac3a`. It differs from the reviewed 4,393-byte decoder `efdcf9067d386f87d95fd6b7ca294607a036dcf8` by exactly one constant: `MAX_ORIGINAL` changes from 8 MiB to 32 MiB. Reversing that replacement reproduces the entire old source. The factory interface remains unchanged; keep the returned final-21 decoder in a separate caller variable.

The exact unmodified pako2.1.0 source remains `1a98d5055b5c8a0c21914c063dfada51e235115f` (111,926 bytes; SHA256 `62f7e0c38526cf3505ebb2f01d1786dcad0df61cbae68d1258fc8d77f225aefc`). The adapter requires that source's exact size, ASCII bytes, Git blob and SHA256 before evaluating its local CommonJS branch.

## Unchanged boundaries

- Compressed input: at most 4 MiB.
- Expected original length: an exact safe integer, now at most 32 MiB.
- One gzip member, method8, FLG0; optional headers, concatenated members and trailing data remain refused.
- Exact expected-size output allocation and 32 KiB temporary Inflate chunks.
- Completed raw stream, full consumed input, exact written length, ISIZE, CRC32, SHA256 and Git blob all required before output returns.

This upper ceiling does not override any lower report/category cap in the portable reader or parser. Actual expected identities must come from the separately verified reader frame. The compressed payload and decoded original remain separate custody checks.

## Integration

After independently verifying this helper's own blob/SHA, create the factory from its exact source and use the existing pinned pako source plus byte-digest callbacks:

```javascript
const createFinal21 = new Function(final21Source + "\nreturn createBoundedGzipDecoder;")();
const decodeFinal21 = createFinal21(pakoSource, hashes);
const originalBytes = decodeFinal21(parser.frameBytes(frame), frame.header.original);
const originalReceipt = parser.verifyGzipOriginal(frame, originalBytes);
```

The separate final-21 reader source `53ef32c7970935f61ba3c0b71697ea635f10a68d` is a root-supplied integration reference, not an embedding/runtime claim by this receipt. No workflow is created or launched here.

## Synthetic V8 controls

`controls.json` preserves 16 named control rows. Exact byte-oracle outputs of 8,388,609 and 33,554,432 zero bytes passed. The old8MiB decoder rejected both. Above32MiB expected length and above4MiB compressed input rejected. CRC, ISIZE, exact output capacity, SHA256, Git blob, trailing data, a second member and truncated raw DEFLATE negatives rejected.

The 32 MiB fixture is only 211,601 compressed bytes. Every returned original byte was compared. The harness retains the reviewed SHA1 rounds but uses a test-only typed padding array for large fixture hashes; it cross-checks that storage adaptation and the preserved typed SHA256 helper against the reviewed helpers on nine bounded vectors and the known hello-newline identities. This is test-harness memory management, not another production decoder change.

The complete harness took 116,391 ms, including fixture construction, expected hashes, multiple decoder calls, callback hashes and complete byte comparisons. This is not a per-decode latency bound. Caller digest costs and memory remain outside the decoder's own allocation guarantee.

Independent source/cap peer: `01343ee35ddeaf58434bba97b322be6bdd65faf5`. That reviewer did not rerun these controls.

No original repository payload, ZIP or log was fetched or decoded. No filesystem, Python, JVM, native qualification, source/ref change or launch occurred. These controls do not claim universal DEFLATE correctness.
