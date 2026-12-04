# Fixed native presence class log decoder

This decoder recovers the three framed outputs of the already completed, reviewed Windows static class inspector. It performs no I/O, archive retrieval, target-class execution, native test, source change or release action.

## Fixed identities

- Decoder: 04a830b0a1da09eb16f9fc42c32f6b54882b9102.
- Unchanged strict utilities: 7852e040beff662ebf95dbcabb83d4003375c934.
- Unchanged Git helper: 28038afa3843be48e4a18ebed257a9790242d5a4.
- Producer script: b82a894b7876aa4937941cd54e6092a64d29d07e.
- Source: 7bffa218beb0731a061711d7f33fb78bca28f635, tree eb93802788290244bbd828dc177cac9c4586bbc6.
- Helper: a564e61adbe3d67c52a433910412721d412e840a, run 47413735074, job 145323835593, attempt 1.
- Saved original log: e4dcfd3a768b7c16c5862beb457e790e8df1d844, 936935 bytes, SHA256 96b98ee3d765b828083dbf18729cf1d20a2f2205dbd23c009dac5a0f3a82abd4.

## Invocation

Fetch and independently verify the immutable source identities before evaluating them. Use only the saved original log; the original endpoint was already consumed once by root.

```javascript
const G = eval(gitHelperSource);
const U = eval(strictUtilitySource);
const P = eval(decoderSource)(U, G);
const recovery = P.parseHostedLog(savedOriginalLog, {
  run_id: 47413735074,
  job_id: 145323835593,
  attempt: 1,
  log_identity: {
    bytes: 936935,
    sha256: "96b98ee3d765b828083dbf18729cf1d20a2f2205dbd23c009dac5a0f3a82abd4",
    git_blob: "e4dcfd3a768b7c16c5862beb457e790e8df1d844"
  }
});
```

Each returned file retains its original header, canonical payload_base64, byte identity, original line bounds, explicit UTF-8 status and optional derived view. Save binary payloads using their original base64 bytes and verify the returned Git blob ID. Save a derived view under a separate name and identity.

The exact output paths are inspection.json; classes/com/nexshey/huntersociety/presence/HunterPresenceManager.class; and com.nexshey.huntersociety.presence.HunterPresenceManager.javap.txt.

## Actual recovery and encoding boundary

The first preserved decoder 9802f964c83965c07a3ded14b41733f2713afbd0 refused the actual javap payload as invalid UTF-8. Refusal 3a5b5cc871d7b0e4f33189f119d959bb723a3963 remains immutable. The payload contains three raw 0x95 bytes at zero-based offsets 124267, 124323 and 469696. The producer retained raw subprocess bytes; its lossy UTF-8 text conversion was only for declaration detection. No original byte is replaced here, and no Windows charset is guessed.

The four-span decoder derivative 00c4ed68b5fea81810be9d3a9ee7478c66647937 leaves all framing, caps, strict utilities and inspection JSON requirements unchanged. For invalid complete javap output, text stays null and escaped_byte_view holds a reversible ASCII byte view. Literal backslashes are doubled; non-ASCII and control bytes other than tab, CR and LF become lowercase backslash-x hex escapes. Reversal compares every byte to the original payload. The view is capped at the unchanged 4 MiB javap bound. Declaration, class owner, class checksum and size checks may use only this labeled derived view.

Actual saved-log replay verified three outputs, 910 chunks, 523262 original decoded bytes and the global completion at original line 1542 with no omissions. The original class is 45900 bytes; raw javap is 471375 bytes; the separate reversible view is 471432 bytes. See author and actual recovery receipt 082751db0b124fd98dcb3e6a6e2f81e0100ebb5f for every identity and hosted claim.

## Limits and scope

Input is bounded to 16 MiB and 150000 log lines; receipt to 128 KiB; class to 2 MiB; javap and total portable payload to 4 MiB. Chunks are exactly 768 base64 characters except the final remainder. Duplicate, missing, reordered or mismatched frames are refused. Only an optional U+FEFF immediately before an anchored timestamp is removed for framing; raw payloads and the original log identity are unchanged.

A partial producer result or an honest portable omission is preserved explicitly and cannot yield complete_static_recovery_verified=true. Original full-JAR and selected-member CRC checks remain hosted-inspector claims; this decoder does not independently download that JAR. Its actual recovery proves framed-byte custody and static class output only. native_acceptance_granted remains false.
