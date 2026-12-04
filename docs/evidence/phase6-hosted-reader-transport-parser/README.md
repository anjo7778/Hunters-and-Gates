# Hosted-reader log transport parser

This is a pure-V8 import helper for the reviewed, fixed-source modern-journey artifact reader. It performs no I/O and grants no native acceptance. The current reader template is unfilled; a real terminal artifact and the actual reader commit must be independently bound before importing a log.

## Fixed implementation

- Parser: `7852e040beff662ebf95dbcabb83d4003375c934`.
- Reader workflow: `6da24cc6f4c797a1bb6624317077a91f54900f9b`.
- Embedded reader Python: `aadfd6bdada2e705376ca3ccf1eb216ee4a155d2`.
- Unfilled reader specification: `ac0be9131a0e3aae9d9fa31767d0f3d57c458846`.
- Independent reader scope review: `075fdaca6c8fbb07df96de003887f7edc119823b`.

The callable is the evaluated parser file itself:

```javascript
const parser = eval(verifiedParserSource);
const imported = parser.parseHostedLog(completeReaderJobLog, {
  originalSpec: actualFilledSpec,
  inspectionCommit: actualReaderCommit
});
const frame = imported.frames.find(
  item => item.header.name === "original-result.json"
);
const rawBytes = parser.frameBytes(frame);
const originalText = parser.decodeUtf8Strict(rawBytes, 2000000);
```

An unfilled specification is rejected. The caller must first bind the complete log acquisition to the actual reader run/job and reviewed reader commit. This helper does not fetch logs or authenticate their origin.

## Byte custody and limits

Only an anchored GitHub UTC timestamp prefix and CRLF line delimiter are removed. Frame markers and active body lines require the timestamp prefix. No ANSI cleanup, arbitrary trimming, replacement decoding, or generic prefix removal is performed. BEGIN/END metadata, exact original source/run/job/artifact, strict JSON, canonical base64, decoded size, SHA256 and Git blob identities must all agree. Duplicate, missing, nested, malformed, reordered, or truncated frames fail.

The limits are 16 MiB of UTF8 log input, 150,000 lines, 4 MiB aggregate exported payload, 1 MiB inspection JSON, 512 declared ZIP members, 16 MiB per declared member, and 8 MiB original collector bytes. These are import bounds, not proof that an arbitrary GitHub log is complete. The reader's matching END markers and receipt-declared outputs are mandatory.

Explicit aggregate omissions remain omissions. Missing or individually oversized originals remain separate statuses. The original job conclusion, original report, strict replay result and inspection completion stay distinct. Failed or malformed original result JSON is preserved as raw bytes; the parser does not repair it.

Each verified frame retains its canonical `payload_base64`. It can be passed directly to Git's base64 blob upload; the returned blob must equal `frame.header.payload.git_blob`. For gzip this is the compressed payload identity, not `header.original.git_blob`.

## Gzip and excerpts

No gzip implementation is included. Import validates the compressed payload and leaves `gzip_original_bytes_pending` explicit. After a separately reviewed decoder produces original bytes, call:

```javascript
const decodedReceipt = parser.verifyGzipOriginal(gzipFrame, decodedBytes);
const excerptReceipt = parser.verifyCollectorExcerpt(excerptFrame, decodedBytes);
```

The first checks exact original length/SHA256/Git blob. The second checks the retained excerpt's exact original byte slices. They return supplementary receipts; they do not silently change the initial import's pending status. Hosted lossless decompression claims remain hosted claims until this separate check succeeds.

Collector `first` and `last` selections may interleave because the original first-fit byte budget can retain a later small line after an earlier large line moves to the tail selection. Merge by original line/byte offsets when presenting chronology. No omitted line or image is reconstructed.

## Verification scope

Twenty meaningful synthetic pure-V8 controls passed: complete failed-replay transport, explicit omission, interleaved excerpt offsets, exact raw recovery, truncation, missing output, duplicate/nested frames, duplicate JSON keys, wrong source/footer/payload identities, noncanonical base64, missing timestamp, reader failure, invalid omission, wrong decoded gzip bytes and invalid UTF8. The harness explicitly uses synthetic archive metadata; its CRC fields are not archive evidence. No original log or artifact was fetched, no Python/native/JVM process ran, and no repository ref changed.

ZIP/CRC/member facts in an imported inspection receipt remain the hosted reader's claims. This parser independently verifies the exported bytes only. Manual PNG review is outside its scope; PNG originals remain in the original Actions artifact.
