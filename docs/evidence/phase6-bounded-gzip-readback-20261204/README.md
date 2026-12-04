# Bounded gzip readback for portable Phase 6 evidence

This tooling adapter lets the reviewed portable-frame parser verify a gzip-encoded collector when the local executor is unavailable. It does not execute a native test, alter acceptance, or infer a native failure cause.

## Pinned implementation

[bounded-gzip.js](bounded-gzip.js) uses the unmodified readable [pako inflate-only bundle](pako_inflate-2.1.0.js) from official pako 2.1.0, commit `3c06216518c259b569a5168dee867e6dabbe5160`. The upstream source Git blob is `1a98d5055b5c8a0c21914c063dfada51e235115f`; SHA256 is `62f7e0c38526cf3505ebb2f01d1786dcad0df61cbae68d1258fc8d77f225aefc`. Its 111,926 original ASCII bytes and [license](PAKO-LICENSE) are retained unchanged. The bundle itself retains its MIT and Zlib notices.

The author read the relevant export, inflation, bounds, malformed-input and streaming code before evaluating it. The adapter verifies both exact source hashes again before selecting the local CommonJS export branch. It does not accept arbitrary unreviewed code. Trusted digest callbacks must calculate SHA256 and the Git blob hash over bytes.

## Supported and enforced bounds

The input is one gzip member with compression method 8 and FLG 0, matching the prepared reader's `gzip.compress(..., mtime=0)` output. Other flags, optional headers, multiple members and trailing raw data are refused. MTIME, XFL and OS values do not affect the retained original-byte proof.

Compressed payloads are at most 4 MiB. The caller must supply the exact original length, at most 8 MiB, plus its SHA256 and Git blob. The adapter validates the footer ISIZE before allocating that exact output length. Pako emits at most 32 KiB per callback into that buffer; extra output is rejected. It must report a complete stream and consume all raw input. Exact output count, CRC32, ISIZE, SHA256 and Git blob must all pass before bytes are returned. No text decoder, Node API, file, network, native process or Java runtime is used.

These are bounded implementation checks, not a formal security proof. The upstream decoder is left unchanged. Its original source attribution and license are preserved.

## Integration

Evaluate the reviewed adapter definition, then use the pinned upstream source and trusted byte-hash callbacks:

```javascript
const decode = createBoundedGzipDecoder(pinnedPakoSource, {
  sha256: sha256Bytes,
  gitBlob: gitBlobBytes
});
const compressed = portableParser.frameBytes(gzipFrame);
const original = decode(compressed, {
  bytes: gzipFrame.header.original.bytes,
  sha256: gzipFrame.header.original.sha256,
  git_blob: gzipFrame.header.original.git_blob
});
const verification = portableParser.verifyGzipOriginal(gzipFrame, original);
```

The fields above match the frozen parser's frame/header schema. `gitBlobBytes` must hash the Git `blob <byte-length>\0` header followed by the bytes. It must not hash a decoded string. The reviewed portable parser is blob `7852e040beff662ebf95dbcabb83d4003375c934`; it validates frame provenance/payload bytes separately and keeps gzip originals pending until independent decoding. Root's reviewed SHA256 callback is blob `b530b52e300513906b427f8d53af5275d2347957`.

The adapter returns a `Uint8Array`. Keep that exact byte array for `verifyGzipOriginal` and `verifyCollectorExcerpt`; do not reconstruct originals from parsed JSON, scrubbed text or excerpts. A decoder exception leaves the original unverified.

## Executed tooling controls

[controls.js](controls.js) and [controls.json](controls.json) preserve 53 passing pure-V8 controls. Three positives compare against predefined original bytes: empty, `123456789` and `hello\n`. Fifty negative controls reject every shortened prefix of the hello member, malformed headers/blocks, CRC and size corruption, hidden trailing data, concatenated members, exact-output overrun/underrun, digest mismatches, changed decoder source and input/output cap violations.

The dynamic upstream vector is only an output-bound control with a deliberately false empty expectation. It is not presented as an independently published decoded-byte oracle. No actual repository artifact, collector, world, native runtime or acceptance result was decoded or changed in these controls.

[primary-source-and-review.json](primary-source-and-review.json) binds the source/metadata, deliberate profile limits, test scope and unavailable binary-fixture retrieval. This bundle contains no repository ref or workflow change. All entries in its handoff are actually uploaded immutable Git blobs.

## Independent integration review

[client-peer-review.json](client-peer-review.json) binds the exact helper, upstream source and executed-control receipt. The peer independently fetched and rehashed those bytes and read the source-pin, local export, streaming and parser-integration boundaries. The peer did not execute the decoder, rerun the controls or decode an original collector. It found no material issue within that stated scope.
