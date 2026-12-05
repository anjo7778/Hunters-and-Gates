# Actual 9e rail diagnostic terminal log evidence

Source: 9e12006541ef97a888b330ed24735e2aef48b819, tree a63480f356db4746d90423724b29e82e8c55391c.
Run 47351621447, attempt 1, job 145105267837, original push diagnostic.
This bundle preserves the single terminal decoded native-job log request and its original API bindings. It does not contain a newly downloaded artifact or claim an artifact replay.

## Actual result

The original runtime command failed at 2026-12-04T15:21:44Z. Its unchanged strict verifier was skipped; collector and artifact upload passed. The job completed failure at15:21:51Z.

Original log line10656 at15:21:43.4463623Z reports:
HUNTERS_GATES_CITY_WATCHDOG_FAILED: modern-smoke native-schedule deadline; step=walk through the actual native open doors for metro_transfer leg 1; diagnostic=diagnostic-watchdog-modern-smoke.txt

The command exited1. This is an actual Metro leg1 native-schedule watchdog, distinct from the preceding source's external AIR command exit124. The selected original report/watchdog, actual admission operands, guide and slow-tick buffers remain pending the root-owned hosted reader at this bundle's creation. No specific refusing predicate or movement correction is inferred from this log alone.

The Metro step began at14:44:49.4463502Z; the difference between the original UTC log timestamps is2,214,000 milliseconds at millisecond resolution. This is a log-time observation, not a recomputed native deadline or clock.

All22 complete controller JSON blocks are retained with original line numbers and literal text: eight for international TRAIN, eight for return TRAIN and six for Metro. Both TRAIN contexts contain original rider-input, actual-motion and server-ack blocks. Metro's six approach blocks end with standing_forward_requested at14:48:57/client32478; no Metro HG_NATIVE_RAIL_RIDER_INPUT block was logged. These are first-event controller observations, not a complete native packet/call history.

## Original custody

The complete decoded log is blob493f939b0b6258a527e96bce955233814e67e6d3:
4,019,468 UTF8 bytes, SHA256 a1e6adc8d1a696eb4813df977a679053f6f6225bc78ba96c567e673ac35c17ad.
No text or BOM was normalized. U+FEFF appears immediately before an anchored timestamp at original lines1 and6194; the latter timestamp is14:47:33.3512304Z. This describes actual held bytes without attributing where the BOM originated.

Original artifact15856377223 is named huntersgates-modern-journeys-9e12006541ef97a888b330ed24735e2aef48b819.
The exact API and upload log both report11,529,122 bytes and SHA256 c695adbfe4af017b1343d1ad00d2e47765b955797af7b217b956b9838a35d0e8. Upload advertises39 files. This owner has not downloaded the ZIP or claimed its member hashes/CRCs. Root's reviewed, source-bound hosted reader owns the single original download and independent unchanged replay.

All source/API identities, original request intent, actual request success, literal selections and interpretation limits are in terminal-receipt.json. The source's56-file closure was separately preserved as dcd9e80467209c906222d333e98500aa97c0c661.

Current canonical PR60b remains19 successful/2 failed required leaves; separate7b site-client success and this9e diagnostic are not substituted into it. No native, source, strict, manual-visual, release or activation acceptance is granted.
