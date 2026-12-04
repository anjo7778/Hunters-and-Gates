# Fixed original ferry frame inspection — unlaunched

This helper inspects one already-failed original ferry artifact. It performs no native task, verifier replay, fixture collection, original job-log request, image reconstruction, ref write or release action.

## Exact original and source roles

- Original powers run 47420134157, attempt 1; terminal failed ferry job 145346175476.
- Event head and proposed helper sole parent: 0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b.
- Exact tested checkout: d285f20293a1d60d08a8604749ab5467f4c59d6c; tree 86a2c743b6e956c8dd612bd84610eecc2d14b7ae.
- The tested merge must have ordered parents [86bfb6838065cc5703cf5fb989d1bc70b76e7c15, 0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b], and the event head must have the same tree.
- Artifact 15891426291: 191173 bytes, SHA-256 371c0ce4604fdd6c5f4c2355922d30473e6df8e74a8ebc93743d0d4d4a6b1431.
- The shared run's state is recorded only. Its endpoint can remain stale queued while the attempt-specific ferry job is terminal; exact job failure is mandatory.
- Original ferry configuration is seed 70, eight countries, size 4096, three regionals. No configuration is executed by this helper.

The original job log is already preserved once as 8d9bedd24093fc413d4a55292dfaa487b557c3d7, with receipt ec307aee76adc2179276ecfe86a87226cad9b6b9. It must never be fetched again.

## Exact selected files

All selected files are direct original artifact members, without ancestor searches or aliases.

| Original member | Report binding | Portable name |
| --- | --- | --- |
| result.json | Full original UTF-8 JSON bytes | original-result.json |
| coastal_ferry_leg1_boarded.png | capture_diagnostic.filename and sha256 | original-coastal_ferry_leg1_boarded.png |
| creation.png | screenshots.creation.filename and sha256 | original-creation.png |
| coastal_ferry_ticket.png | screenshots.coastal_ferry_ticket.filename and sha256 | original-coastal_ferry_ticket.png |

The source writes a PNG and capture_diagnostic before the detail assertion. It inserts only successful captures into screenshots. Therefore the failed boarded image is not fabricated into the passed screenshots map. A missing or inconsistent report record is explicitly reported; the original file remains an original file and may still be exported for inspection. There is no separate platform capture in this source sequence.

The helper records PNG signature/IHDR dimensions and exact original report-record hashes. It does not decode pixels, test PNG chunk CRCs, modify images or grant visual acceptance.

## Reused custody and limits

Fourteen complete functions are byte-identical to reviewed AIR reader c79061effdd3ae34aa8d8bfec74bc8789cda593a: require, unique, invalid_constant, decode, identity, write_json, read_bounded, api, git, source_proof, download_original, inspect_zip, check_originals, export_frames.

There is one fixed original ZIP GET attempt. The credential is sent only to the fixed GitHub API; the storage redirect uses a fresh unauthenticated request and cannot follow another redirect. Original ZIP/member bytes are hash-bound, every member is read through EOF for ZIP CRC validation, and all originals plus source bytes are rehashed after inspection.

Unchanged archive caps: 128 MiB ZIP, 16 MiB per member, 512 MiB expanded, 512 members. Selected export caps: 2,000,000-byte report, 2 MiB per PNG, 1 MiB inspection receipt, 4 MiB aggregate payload. Raw base64 lines have at most 1,024 characters. Missing members, individual omissions and aggregate omissions are distinct. The full original ZIP and selected raw files are under the always-upload path with 90-day retention, independently of portable export success.

## Root fill and launch boundary

Proposed path: .github/workflows/phase6-0dba-ferry-frame-inspection.yml.
Proposed branch: diagnostic/phase6-0dba-ferry-frame-inspection-20261204.

The published spec and embedded workflow spec remain ready=false. Root must freshly bind terminal ferry/artifact metadata and the same tested source, review the exact final helper tree as a sole child of event head 0dba, and change only the embedded spec ready field to true. The Python FIXED constants have no ready field and require every fixed source/job/artifact identity. No branch or run has been created here.

Once this original ferry ZIP is consumed, the full21 reader must not be launched against this source. A later corrected qualification source needs fresh original IDs.

## Exact bounded V8 decoder

The new decoder is a factory. Fetch and independently hash the exact utility source 7852e040beff662ebf95dbcabb83d4003375c934 with Git helper 28038afa3843be48e4a18ebed257a9790242d5a4, then eval it to obtain U. The new decoder calls only U's strict byte/base64/UTF-8/JSON/hash methods, never its older incompatible rail parseHostedLog.

Evaluate the new decoder source to obtain makeDecoder. Then:

```js
const decoder = makeDecoder(U);
const parsed = decoder.parseHostedLog(exactSavedReaderLog, {
  originalSpec: { ...fixedSpec, ready: true },
  inspectionCommit: actualHelperCommit,
  inspectionRun: actualHelperRun,
  inspectionJob: actualHelperJob,
  readerLog: { bytes: exactBytes, sha256: exactSha256, git_blob: exactGitBlob }
});
const originalImage = decoder.pngDataUrl(
  parsed, "original-coastal_ferry_leg1_boarded.png"
);
image(originalImage.image_url);
```

The caller independently binds the complete saved reader log to its terminal helper run/job. The decoder checks that exact full-log identity, the helper commit in the receipt, all fixed original identities, eight canonical source rows, original member manifest, payload counts/order and complete BEGIN/END hashes. Optional U+FEFF is recognized only immediately before an anchored Actions timestamp, never inside payload characters.

All PNG data remains raw bytes/base64 and is never UTF-8 decoded. The original raw report is retained even if the strict JSON parser refuses it; that refusal disables independent report-membership replay rather than substituting a permissive parser. A complete transport can truthfully contain explicit omissions. No accepted or fabricated log was used to test this decoder; only syntax/factory initialization and static contract checks were performed.

## Reviews and remaining work

Client's corrected reader scope is clear in 125acec179bf639b17c00124fbcb0ef95c81bd18, proof e426a31aec416971dc7d21ad324093a349b7cfea. The matching decoder is independently clear in 5762e594ae16fbd53884fa0f9282257e5f74a697, proof 4e1f873af6cbe64952f97b9d1a145a80eebbefca. Root source/tree/fill review remains a separate prerequisite. Actual archive, report and image observations remain unavailable until the sole authorized hosted reader executes.
