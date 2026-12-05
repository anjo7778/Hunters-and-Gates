(function runFinal21GzipControls(oldDecoderSource, final21DecoderSource, pakoSource, gitHelperSource, sha256Source) {
  "use strict";
  const require = (ok, message) => { if (!ok) throw new Error("CONTROL_" + message); };
  const H = new Function("return " + gitHelperSource)();
  require(H.blob(gitHelperSource) === "28038afa3843be48e4a18ebed257a9790242d5a4", "GIT_HELPER_PIN");
  require(H.blob(sha256Source) === "b530b52e300513906b427f8d53af5275d2347957", "SHA256_PIN");
  require(H.blob(oldDecoderSource) === "efdcf9067d386f87d95fd6b7ca294607a036dcf8", "OLD_DECODER_PIN");
  require(H.blob(final21DecoderSource) === "f4d735e47f3e25dec637b6d16be7045d6c1aac3a", "NEW_DECODER_PIN");
  require(final21DecoderSource.replace("const MAX_ORIGINAL = 32 * 1024 * 1024;",
    "const MAX_ORIGINAL = 8 * 1024 * 1024;") === oldDecoderSource, "EXACT_ONE_LINE_REVERSAL");
  const sha256 = new Function("return " + sha256Source)();
  // Test-only storage adaptation: retain the reviewed SHA1 rounds verbatim,
  // replacing the boxed padding array with one bounded Uint8Array.
  const start = gitHelperSource.indexOf("function padded(a){");
  const end = gitHelperSource.indexOf("\nfunction hex(h)", start);
  require(start >= 0 && end > start, "PADDING_SOURCE_BOUNDARY");
  const typedPadding = `function padded(a){const n=a.length,b=new Uint8Array(Math.ceil((n+9)/64)*64);b.set(a);b[n]=128;const hi=Math.floor(n/536870912),lo=(n*8)>>>0;for(let i=0;i<4;i++){b[b.length-1-i]=(lo>>>(i*8))&255;b[b.length-5-i]=(hi>>>(i*8))&255;}return b;}`;
  const typedSource = gitHelperSource.slice(0, start) + typedPadding + gitHelperSource.slice(end);
  const T = new Function("return " + typedSource)();
  const gitBlob = bytes => {
    const prefix = new Uint8Array(H.utf8("blob " + bytes.length + "\0"));
    const input = new Uint8Array(prefix.length + bytes.length);
    input.set(prefix); input.set(bytes, prefix.length);
    return T.sha1(input);
  };
  const rows = [];
  for (const n of [0, 1, 55, 56, 63, 64, 65, 1024, 4097]) {
    const bytes = new Uint8Array(n);
    for (let i = 0; i < n; i++) bytes[i] = (i * 131 + 17) & 255;
    require(T.sha1(bytes) === H.sha1(bytes), "TYPED_SHA1_" + n);
    require(sha256(bytes) === H.sha256(bytes), "TYPED_SHA256_" + n);
    require(gitBlob(bytes) === H.object("blob", bytes), "GIT_PREFIX_" + n);
  }
  rows.push({name:"test_only_typed_padding_and_digest_callbacks",status:"passed",vector_lengths:[0,1,55,56,63,64,65,1024,4097],scope:"SHA1 rounds unchanged; callback checks against reviewed helpers on bounded vectors."});
  const hashes = {sha256, gitBlob};
  const factory = source => new Function(source + "\nreturn createBoundedGzipDecoder;")();
  const oldDecode = factory(oldDecoderSource)(pakoSource, hashes);
  const decode = factory(final21DecoderSource)(pakoSource, hashes);
  const crcTable = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let i = 0; i < 8; i++) c = (c >>> 1) ^ ((c & 1) ? 0xedb88320 : 0);
    crcTable[n] = c >>> 0;
  }
  const crc32 = bytes => {
    let c = 0xffffffff;
    for (let i = 0; i < bytes.length; i++) c = (c >>> 8) ^ crcTable[(c ^ bytes[i]) & 255];
    return (c ^ 0xffffffff) >>> 0;
  };
  function little32(out, at, value) {
    for (let i = 0; i < 4; i++) out[at + i] = (value >>> (8 * i)) & 255;
  }
  function gzip(raw, original) {
    const out = new Uint8Array(raw.length + 18);
    out.set([31,139,8,0,0,0,0,0,0,3]);
    out.set(raw, 10);
    little32(out, out.length - 8, crc32(original));
    little32(out, out.length - 4, original.length);
    return out;
  }
  function fixedRaw(original, repeatedZeros) {
    // One BFINAL fixed-Huffman block. All large fixtures are predetermined zero
    // bytes, encoded by one literal then length258/distance1 repetitions.
    const n = original.length, runs = repeatedZeros && n ? Math.floor((n - 1) / 258) : 0;
    const literals = repeatedZeros ? (n ? 1 + (n - 1) % 258 : 0) : n;
    const out = new Uint8Array(Math.ceil((3 + runs * 13 + literals * 9 + 7) / 8));
    let bit = 0;
    const put = (value, count) => {
      for (let i = 0; i < count; i++, bit++) if ((value >>> i) & 1) out[bit >>> 3] |= 1 << (bit & 7);
    };
    const reverse = (value, count) => {
      let r = 0; for (let i = 0; i < count; i++) r = (r << 1) | ((value >>> i) & 1); return r;
    };
    const symbol = value => {
      if (value < 144) put(reverse(0x30 + value, 8), 8);
      else if (value < 256) put(reverse(0x190 + value - 144, 9), 9);
      else if (value < 280) put(reverse(value - 256, 7), 7);
      else put(reverse(0xc0 + value - 280, 8), 8);
    };
    put(1, 1); put(1, 2);
    if (repeatedZeros) {
      if (n) symbol(0);
      for (let i = 0; i < runs; i++) { symbol(285); put(0, 5); }
      for (let i = 0; i < (n ? (n - 1) % 258 : 0); i++) symbol(0);
    } else for (const byte of original) symbol(byte);
    symbol(256);
    return out.slice(0, Math.ceil(bit / 8));
  }
  const expected = bytes => ({bytes:bytes.length,sha256:sha256(bytes),git_blob:gitBlob(bytes)});
  function positive(name, original, payload) {
    const want = expected(original);
    const output = decode(payload, want);
    require(output.length === original.length, "POSITIVE_LENGTH_" + name);
    for (let i = 0; i < output.length; i++) require(output[i] === original[i], "POSITIVE_BYTE_" + name);
    rows.push({name,status:"accepted_exact_original_bytes",compressed_bytes:payload.length,expected:want});
    return want;
  }
  function negative(name, operation, code) {
    let error = null;
    try { operation(); } catch (caught) { error = caught.message; }
    require(error === "GZIP_READBACK_" + code, "NEGATIVE_" + name + "_" + error);
    rows.push({name,status:"rejected",error});
  }
  const hello = new Uint8Array([104,101,108,108,111,10]);
  const helloGzip = gzip(fixedRaw(hello, false), hello);
  const helloExpected = positive("fixed_hello_lf_existing_profile", hello, helloGzip);
  require(helloExpected.sha256 === "5891b5b522d5df086d0ff0b110fbd9d21bb4fc7163af34d08286a2e846f6be03"
    && helloExpected.git_blob === "ce013625030ba8dba906f756967f9e9ca394464a", "KNOWN_HELLO_IDENTITIES");
  for (const n of [8 * 1024 * 1024 + 1, 32 * 1024 * 1024]) {
    const original = new Uint8Array(n);
    const payload = gzip(fixedRaw(original, true), original);
    const want = positive(n === 32 * 1024 * 1024 ? "exact_32MiB_original_ceiling" : "above_legacy_8MiB_original", original, payload);
    negative("legacy_decoder_still_rejects_" + n, () => oldDecode(payload, want), "ORIGINAL_EXPECTATION");
  }
  negative("original_above_32MiB", () => decode(helloGzip, {...helloExpected,bytes:32 * 1024 * 1024 + 1}), "ORIGINAL_EXPECTATION");
  negative("compressed_above_4MiB", () => decode(new Uint8Array(4 * 1024 * 1024 + 1), helloExpected), "COMPRESSED_BOUND");
  const crcBad = helloGzip.slice(); crcBad[crcBad.length - 8] ^= 1;
  negative("crc32", () => decode(crcBad, helloExpected), "CRC32");
  const sizeBad = helloGzip.slice(); sizeBad[sizeBad.length - 4] ^= 1;
  negative("isize", () => decode(sizeBad, helloExpected), "ISIZE");
  const tooSmall = helloGzip.slice(); little32(tooSmall, tooSmall.length - 4, 5);
  negative("exact_output_capacity", () => decode(tooSmall, {...helloExpected,bytes:5}), "OUTPUT_BOUND");
  negative("original_sha256", () => decode(helloGzip, {...helloExpected,sha256:"0".repeat(64)}), "ORIGINAL_SHA256");
  negative("original_git_blob", () => decode(helloGzip, {...helloExpected,git_blob:"0".repeat(40)}), "ORIGINAL_GIT_BLOB");
  const trailing = new Uint8Array(helloGzip.length + 1);
  trailing.set(helloGzip.subarray(0, helloGzip.length - 8));
  trailing.set(helloGzip.subarray(helloGzip.length - 8), helloGzip.length - 7);
  negative("raw_trailing_byte", () => decode(trailing, helloExpected), "TRAILING_DATA");
  const concatenated = new Uint8Array(helloGzip.length * 2);
  concatenated.set(helloGzip); concatenated.set(helloGzip, helloGzip.length);
  negative("second_gzip_member", () => decode(concatenated, helloExpected), "TRAILING_DATA");
  const truncated = new Uint8Array(helloGzip.length - 1);
  truncated.set(helloGzip.subarray(0, helloGzip.length - 9));
  truncated.set(helloGzip.subarray(helloGzip.length - 8), helloGzip.length - 9);
  negative("truncated_raw_deflate", () => decode(truncated, helloExpected), "DEFLATE_INCOMPLETE_OR_INVALID");
  return {schema:1,kind:"final21_gzip32_synthetic_v8_controls",status:"passed",rows,
    scope:"Only synthetic fixed-Huffman gzip and independently specified original bytes. No original reader payload, filesystem, network, Python, JVM or native acceptance.",
    limits:["The decoder production delta is only the original ceiling8→32MiB; old decoder remains unchanged.",
      "The harness uses a test-only typed padding adaptation of the preserved SHA1 rounds to avoid boxed arrays for32MiB inputs; bounded vectors and known hello identities cross-check callbacks.",
      "Large synthetic originals are all-zero byte oracles and all returned bytes are compared; this is not a claim about every DEFLATE stream.",
      "The compressed limit stays4MiB; exact allocation,32KiB chunks and source/stream/footer/original-identity checks remain mandatory."]};
})
