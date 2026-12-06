// Pure-V8 tooling controls; no original repository artifact is decoded.
// Arguments are the reviewed adapter factory, exact upstream source and trusted
// byte-hash callbacks. Expected positive outputs are defined before decoding.
function runBoundedGzipControls(create, pakoSource, hashes) {
  "use strict";
  const hex = text => new Uint8Array((text.match(/../g) || []).map(x => parseInt(x, 16)));
  const ascii = text => new Uint8Array(Array.from(text, x => x.charCodeAt(0)));
  const asHex = data => Array.from(data, x => x.toString(16).padStart(2, "0")).join("");
  const concat = (...arrays) => {
    const out = new Uint8Array(arrays.reduce((n, a) => n + a.length, 0));
    let at = 0; for (const a of arrays) { out.set(a, at); at += a.length; } return out;
  };
  const meta = bytes => ({bytes: bytes.length, sha256: hashes.sha256(bytes), git_blob: hashes.gitBlob(bytes)});
  const require = (value, name) => { if (!value) throw new Error("CONTROL_FAILED_" + name); };
  const rows = [];
  const expectFail = (name, operation, code) => {
    let error = null;
    try { operation(); } catch (e) { error = String(e && e.message || e); }
    require(error !== null && error.startsWith("GZIP_READBACK_"), name);
    if (code) require(error === "GZIP_READBACK_" + code, name + "_error");
    rows.push({name, outcome:"rejected", error});
  };
  const decode = create(pakoSource, hashes);
  const vectors = [
    {name:"empty", gzip:"1f8b080000000000000303000000000000000000", original:""},
    {name:"stored_123456789", gzip:"1f8b0800000000000003010900f6ff3132333435363738392639f4cb09000000", original:"123456789"},
    {name:"fixed_hello_lf", gzip:"1f8b0800000000000003cb48cdc9c9e7020020303a3606000000", original:"hello\n"}
  ];
  for (const v of vectors) {
    const compressed = hex(v.gzip), bytes = ascii(v.original), expected = meta(bytes);
    const got = decode(compressed, expected);
    require(asHex(got) === asHex(bytes), v.name + "_bytes");
    require(asHex(compressed) === v.gzip, v.name + "_input_unchanged");
    rows.push({name:v.name, outcome:"accepted_exact_original_bytes", compressed_bytes:compressed.length, expected});
  }
  require(meta(ascii("123456789")).sha256 === "15e2b0d3c33891ebb0f1ef609ec419420c20e320ce94c65fbc8c3312448eb225", "known_sha256");
  const hello = hex(vectors[2].gzip), empty = hex(vectors[0].gzip), expected = meta(ascii("hello\n"));
  const mutate = (data, at, value) => { const out = data.slice(); out[at] = value; return out; };
  for (let n = 0; n < hello.length; n++)
    expectFail("hello_truncated_prefix_" + n, () => decode(hello.slice(0, n), expected));
  expectFail("magic", () => decode(mutate(hello, 0, 0), expected), "HEADER_PROFILE");
  expectFail("compression_method", () => decode(mutate(hello, 2, 0), expected), "HEADER_PROFILE");
  expectFail("optional_header_flag", () => decode(mutate(hello, 3, 8), expected), "HEADER_PROFILE");
  expectFail("reserved_header_flag", () => decode(mutate(hello, 3, 128), expected), "HEADER_PROFILE");
  expectFail("crc_flip", () => decode(mutate(hello, hello.length-8, hello[hello.length-8]^1), expected), "CRC32");
  expectFail("isize_flip", () => decode(mutate(hello, hello.length-4, 5), expected), "ISIZE");
  expectFail("truncated_deflate_with_footer", () => decode(concat(hello.slice(0,17), hello.slice(-8)), expected), "DEFLATE_INCOMPLETE_OR_INVALID");
  expectFail("raw_trailing_zero", () => decode(concat(hello.slice(0,-8), new Uint8Array([0]), hello.slice(-8)), expected), "TRAILING_DATA");
  expectFail("concatenated_members", () => decode(concat(empty, hello), expected), "TRAILING_DATA");
  const five = meta(ascii("hello")), seven = meta(ascii("hello\n!"));
  expectFail("output_exceeds_exact_expectation", () => decode(mutate(hello, hello.length-4, 5), five), "OUTPUT_BOUND");
  expectFail("output_short_of_exact_expectation", () => decode(mutate(hello, hello.length-4, 7), seven), "ORIGINAL_SIZE");
  expectFail("sha256_mismatch", () => decode(hello, {...expected, sha256:"0".repeat(64)}), "ORIGINAL_SHA256");
  expectFail("git_blob_mismatch", () => decode(hello, {...expected, git_blob:"0".repeat(40)}), "ORIGINAL_GIT_BLOB");
  expectFail("compressed_over_4MiB", () => decode(new Uint8Array(4*1024*1024+1), expected), "COMPRESSED_BOUND");
  expectFail("original_over_8MiB", () => decode(hello, {...expected, bytes:8*1024*1024+1}), "ORIGINAL_EXPECTATION");
  expectFail("boolean_original_length", () => decode(hello, {...expected, bytes:true}), "ORIGINAL_EXPECTATION");
  expectFail("wrong_payload_type", () => decode(Array.from(hello), expected), "COMPRESSED_BOUND");
  expectFail("missing_hash_callbacks", () => create(pakoSource, {sha256:hashes.sha256}), "DIGEST_CALLBACKS");
  expectFail("changed_pinned_source", () => create(pakoSource.slice(0,-1)+(pakoSource.endsWith("\n")?" ":"\n"), hashes), "SOURCE_PIN");
  const header = hello.slice(0,10), zeroFooter = new Uint8Array(8);
  const upstreamMalformed = [
    ["invalid_stored_lengths","0000000000"],
    ["invalid_block_type","0600"],
    ["invalid_dynamic_count","fc0000"],
    ["invalid_distance_code","027effff"]
  ];
  for (const [name, body] of upstreamMalformed)
    expectFail(name, () => decode(concat(header, hex(body), zeroFooter), meta(new Uint8Array())), "DEFLATE_INCOMPLETE_OR_INVALID");
  // An upstream valid dynamic stream exercises the cap: its advertised empty
  // output is deliberately false. This is not an independent decoded-byte oracle.
  expectFail("dynamic_stream_false_empty_bound", () => decode(concat(header, hex("edc001010000004020ff571b422c4f"), zeroFooter), meta(new Uint8Array())), "OUTPUT_BOUND");
  return {
    schema:1, kind:"pure_v8_bounded_gzip_controls", status:"passed",
    positive_byte_oracles:3, controls:rows.length, rows,
    limits:[
      "Tooling controls only; no original repository artifact or native runtime was decoded or executed.",
      "Positive outputs are predefined ASCII bytes. The dynamic-stream control tests an output bound, not independent output correctness.",
      "The adapter deliberately supports one method-8 FLG0 gzip member; optional headers and concatenation are rejected.",
      "No claim of universal DEFLATE correctness, formal security proof or native qualification."
    ]
  };
}
