// Bounded gzip readback adapter. The DEFLATE implementation is unmodified pako2.1.0.
// Tooling only: no file, network, native, Node, TextDecoder or atob access.
// Supported input profile: one gzip member, compression method8, FLG0 (the Python
// gzip.compress(...,mtime=0) collector profile). Other headers/members are refused.
function createBoundedGzipDecoder(pakoSource, hashes) {
  "use strict";
  const SOURCE_BYTES = 111926;
  const SOURCE_GIT = "1a98d5055b5c8a0c21914c063dfada51e235115f";
  const SOURCE_SHA256 = "62f7e0c38526cf3505ebb2f01d1786dcad0df61cbae68d1258fc8d77f225aefc";
  const MAX_COMPRESSED = 4 * 1024 * 1024;
  const MAX_ORIGINAL = 32 * 1024 * 1024;
  const CHUNK_BYTES = 32768;
  const fail = code => { throw new Error("GZIP_READBACK_" + code); };
  if (!hashes || typeof hashes.sha256 !== "function" || typeof hashes.gitBlob !== "function") fail("DIGEST_CALLBACKS");
  if (typeof pakoSource !== "string" || pakoSource.length !== SOURCE_BYTES) fail("SOURCE_SIZE");
  const sourceBytes = new Uint8Array(SOURCE_BYTES);
  for (let i = 0; i < SOURCE_BYTES; i++) {
    const code = pakoSource.charCodeAt(i);
    if (code > 127) fail("SOURCE_ENCODING");
    sourceBytes[i] = code;
  }
  if (hashes.gitBlob(sourceBytes) !== SOURCE_GIT || hashes.sha256(sourceBytes) !== SOURCE_SHA256) fail("SOURCE_PIN");
  // Evaluate only these exact hash-verified upstream bytes, already independently
  // reviewed. Supplied CommonJS objects select the local-export UMD branch.
  const exported = {}, module = { exports: exported };
  const pako = new Function("exports", "module", "define",
    '"use strict";\n' + pakoSource + '\nreturn module.exports;')(exported, module, undefined);
  if (!pako || typeof pako.Inflate !== "function") fail("SOURCE_API");
  const Inflate = pako.Inflate;
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let bit = 0; bit < 8; bit++) c = (c >>> 1) ^ ((c & 1) ? 0xedb88320 : 0);
    table[n] = c >>> 0;
  }
  const crc32 = bytes => {
    let c = 0xffffffff;
    for (let i = 0; i < bytes.length; i++) c = (c >>> 8) ^ table[(c ^ bytes[i]) & 255];
    return (c ^ 0xffffffff) >>> 0;
  };
  const le32 = (bytes, at) =>
    (bytes[at] | bytes[at + 1] << 8 | bytes[at + 2] << 16 | bytes[at + 3] << 24) >>> 0;
  return function decodeGzipBounded(payload, expected) {
    if (!(payload instanceof Uint8Array) || payload.length < 20 || payload.length > MAX_COMPRESSED) fail("COMPRESSED_BOUND");
    if (!expected || !Number.isSafeInteger(expected.bytes) || expected.bytes < 0 || expected.bytes > MAX_ORIGINAL
        || typeof expected.sha256 !== "string" || !/^[0-9a-f]{64}$/.test(expected.sha256)
        || typeof expected.git_blob !== "string" || !/^[0-9a-f]{40}$/.test(expected.git_blob)) fail("ORIGINAL_EXPECTATION");
    if (payload[0] !== 31 || payload[1] !== 139 || payload[2] !== 8 || payload[3] !== 0) fail("HEADER_PROFILE");
    const footer = payload.length - 8;
    if (le32(payload, footer + 4) !== expected.bytes) fail("ISIZE");
    const data = payload.subarray(10, footer);
    const output = new Uint8Array(expected.bytes);
    const inflater = new Inflate({ raw: true, windowBits: 15, chunkSize: CHUNK_BYTES });
    let written = 0, endStatus = null;
    inflater.onData = chunk => {
      if (!(chunk instanceof Uint8Array) || chunk.length > output.length - written) fail("OUTPUT_BOUND");
      output.set(chunk, written);
      written += chunk.length;
    };
    // Do not let pako concatenate unbounded chunks or synthesize string output.
    inflater.onEnd = status => { endStatus = status; };
    // Raw mode stops at the first stream end. Exact consumed-input checks below
    // reject concatenated members, zero padding, and any hidden trailing bytes.
    const ok = inflater.push(data, false);
    if (!ok || !inflater.ended || endStatus !== 0) fail("DEFLATE_INCOMPLETE_OR_INVALID");
    if (inflater.strm.avail_in !== 0 || inflater.strm.next_in !== data.length
        || inflater.strm.total_in !== data.length) fail("TRAILING_DATA");
    if (written !== expected.bytes || inflater.strm.total_out !== expected.bytes) fail("ORIGINAL_SIZE");
    if (crc32(output) !== le32(payload, footer)) fail("CRC32");
    if (hashes.sha256(output) !== expected.sha256) fail("ORIGINAL_SHA256");
    if (hashes.gitBlob(output) !== expected.git_blob) fail("ORIGINAL_GIT_BLOB");
    return output;
  };
}
