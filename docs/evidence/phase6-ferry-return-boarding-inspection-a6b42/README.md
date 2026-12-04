# Fixed original ferry return-boarding inspection

This unlaunched reader is bound to the actual failed push run of the camera-only ferry validation. It is a read-only custody and observation tool. It does not run Minecraft, Java, Gradle, a collector, or a verifier.

## Exact original and source roles

- Original push head and executed checkout: `a6b42e2a63462857a99d275f15708bdb5a57675f`
- Original source tree: `eafe1d4addeb8996501a2e5364d3bed31dedbbef`
- Original source's sole parent: `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b`
- Original branch: `diagnostic/phase6-ferry-passenger-view-20261204`
- Executed original workflow: `.github/workflows/phase6-ferry-passenger-view.yml`, blob `15b56c27214cbf29422b76db056f6e30f3aeb1d5`
- Original run/job/attempt: 47437098919 / 145404958148 / 1
- Exact job name: `rendered-coastal-ferry`; original run and job must both be terminal failures.
- Original artifact: 15897865907, `huntersgates-modern-coastal-ferry-a6b42e2a63462857a99d275f15708bdb5a57675f`
- Exact ZIP length: 1678414 bytes; SHA256 `993007c03f660566f9f1d5411b0b4c453cef37df84013e4caf7ccda262beaff5`.

This is a PUSH source, not a PR merge. The reader checks the original single-parent source tree and the new helper's sole parent independently. It does not invent a PR number, base checkout, or test-merge role.

The original native log was already consumed once and saved as `072e4c8c471c37ea5c954ec8b523174a02a09b75`; custody `e9662ed3bb307c7f0380a2637d32a8c863b9c9a1` and terminal metadata `89fad29bbe5bfdd28048c7e3967a5caf8d8c81ca` provide that provenance. This helper never requests that log.

## Outputs and custody

The helper makes one fixed original-artifact ZIP acquisition with no retry. Before acquisition it verifies actual source, workflow, branch, terminal run/job/attempt and artifact metadata. API credentials are not forwarded to the storage redirect.

It reads every ZIP member through EOF, checks original CRCs, computes SHA256/Git identities, and rechecks every extracted regular member plus the ZIP and exact source checkout after inspection. It preserves the whole ZIP and all inspection outputs through an always-upload path with 90-day retention.

Portable output order is:
1. `inspection.json`
2. `original-result.json.gz`
3. `original-coastal_ferry_leg1_boarded.png`
4. `original-coastal_ferry_leg1_moving.png`
5. `original-coastal_ferry_leg1_arrival.png`
6. `original-return_ferry_ticket.png`

Each PNG uses its exact normal `result.json/screenshots/<stem>` record when present. Filename, SHA256 and IHDR dimensions are checked against held original bytes. No failure-frame path is assumed. Missing, oversized, inconsistent-report and aggregate-omitted cases remain explicit; they do not turn a failed native run into a pass.

The full original report is transported losslessly as deterministic gzip, with separate payload and original byte/hash identities. Its runtime, native wait, passenger and capture observations remain in the complete original report; no normalized replacement report is generated.

## Unchanged bounds

| Boundary | Maximum |
|---|---:|
| Original ZIP | 128 MiB |
| Any original member / full report | 16 MiB |
| Total expanded members | 512 MiB |
| Archive members | 512 |
| One selected PNG | 2 MiB |
| Aggregate portable payload | 4 MiB |
| Inspection JSON | 1 MiB |
| Saved helper log accepted by decoder | 16 MiB |

These are the existing final21 ferry archive bounds. The report decoder reuses the reviewed `f4d735e47f3e25dec637b6d16be7045d6c1aac3a` gzip wrapper and pinned Pako `1a98d5055b5c8a0c21914c063dfada51e235115f`. Although that reusable wrapper has a 32 MiB outer ceiling, this reader validates a 16 MiB original identity before decoding and checks that ceiling afterward. The complete-stream, CRC/ISIZE and original SHA/Git checks are unchanged.

## Readback interface

After verifying the source blobs, evaluate reviewed utility `7852e040beff662ebf95dbcabb83d4003375c934`, the pinned gzip wrapper and this decoder factory. Call:

```javascript
const D = createFerryReturnFrameDecoder(U, decodeGzipBounded);
const parsed = D.parseHostedLog(savedOriginalHelperLog, {
  originalSpec: exactFilledSpec,
  inspectionCommit: actualHelperCommit,
  inspectionRun: actualHelperRunId,
  inspectionJob: actualHelperJobId,
  readerLog: { bytes: exactLogBytes, sha256: exactLogSha256, git_blob: exactLogBlob }
});
const originalReport = D.originalReportBytes(parsed);
const image = D.pngDataUrl(parsed, "original-coastal_ferry_leg1_boarded.png");
```

The actual helper identities must come from its terminal metadata and saved one-request log custody. They remain unknown during preparation. The parser requires exact timestamp framing, permits a BOM only immediately before an anchored Actions timestamp, enforces strict canonical base64 and all header/end/hash bindings, and rejects duplicates, truncation and undeclared exports. PNG payloads remain binary. A strict JSON parse limitation retains verified raw report bytes; it does not substitute a permissive parser or rewrite integers.

The parser independently verifies transported payload and decompressed report identities. ZIP CRC and unexported-member claims remain the exact hosted receipt; it does not acquire or independently unpack the ZIP again. A displayed original PNG carries no automatic visual or gameplay acceptance.

## Launch boundary

Proposed sole helper parent: `a6b42e2a63462857a99d275f15708bdb5a57675f`.
Proposed branch: `diagnostic/phase6-ferry-return-boarding-inspection-20261204`.
Proposed new workflow path: `.github/workflows/phase6-ferry-return-boarding-inspection.yml`.

The template's `ready` field remains false. Root must review the frozen source and concrete complete tree, then fill only the approved ready flag and own branch creation plus the one artifact acquisition. Once artifact 15897865907 is consumed, no later reader may reacquire it. The original journey log on the separate current-source run remains under its existing owner and is outside this helper.

Static preparation checked 16 exact shared Python functions, full indexed reversals to the reviewed producer/workflow/decoder, exact embedded Python/spec, and V8 syntax. No Python/YAML runtime, original endpoint, ZIP, native run, verifier replay, ref mutation or launch was performed.
