# Original candidate journey failure and Codex handoff

The original canonical push run [46929313473](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46929313473), job 143633089140, failed on source `e5c9575f2b0721eecfd25c4be5f287c915ee7b50`. The unchanged 45-minute whole-fixture watchdog fired while waiting to board metro transfer leg 1. This is not accepted Phase 4 completion.

`original.zip` is the unmodified hosted artifact 15636906753. Its exact bytes are retained here as `original.zip.part-01`, `original.zip.part-02` and `original.zip.part-03`; concatenate them in the order listed in `archive-parts.json`, then verify the complete hash and size before extraction. `retained-file-hashes.json` records the complete original archive, while `archive-parts.json` additionally authenticates each storage part. Its SHA-256 and 11,055,216-byte size match GitHub's receipt. All 36 original PNGs fully decode with matching declared hashes and dimensions. The original strict journey verifier rejects the failed result. `failure-summary.json` retains the partial actual journeys and native/wall wait measurements; `original-job.log.gz` preserves the complete original job log.

Actual paid bus, border taxi, international train and reverse train completed. Both train rides retained original native identities, physical movement and destination alighting. Native wait progression was effectively 20 ticks/second. The international wait took 628,000 native milliseconds; the return wait took 525,050. Metro remained unboarded for 326,300 native milliseconds before the total watchdog ended the run. No later flight, charter, private-aircraft or common reopen acceptance is established by this failed artifact.

## Precise next diagnosis

The original client/server boarding diagnostics stopped permanently after 25 samples, near 240 seconds. Their last metro sample is near the first native stop approach, with matching origin/destination/route metadata but a moving train and closed doors. They cannot establish why the observer remained unboarded during the following 86 seconds.

Read-only diagnostic commit `d314a4b` keeps a bounded recent window throughout the original finite wait: 16 client decision snapshots at two-second intervals, eight server rail snapshots at ten-second intervals, and the final actual fleet/client visibility in native wait evidence. It changes no production code, boarding predicate, route choice, canonical journey sequence or timeout.

The native `light_rail_3r_rht` model has right-side doors only, while generated platforms occupy a fixed world-side. A mirrored platform/door mismatch at a metro reversal is a **hypothesis**, not a proven defect. Inspect the actual native open-stop car orientation, transformed original doorway targets, `platform_valid`, and real platform blocks before changing production. Current diagnostic snapshots retain those transformed door targets and the unchanged native platform predicate. Do not change timetable or admission behavior speculatively.

## Interrupted local diagnostic

`metro-diagnostic-interrupted.zip` preserves a local-only isolation patch based on `d314a4b`, full source input hashes, the actual Xorg/Mesa launcher and logs. Its exact isolated source was `18675e164598bfd4b926a56e9a04332bf0cd372e`. It keeps the normal fresh seed 24 / two countries / size 1024 / one regional generation, original metro endpoint selection and both paid legs, and native wallet/fleet save/reopen, but omits earlier unrelated journeys. It labels itself `metro_boarding_diagnostic`; it is never a substitute for the canonical acceptance chain.

The user requested that Codex handle the remaining work. This local diagnostic was interrupted before world/journey execution, during native client/resource loading. Its session exited 130. It is **interrupted**, neither a passing nor a failing gameplay result. All source input hashes matched when stopped. The local-only isolation commit must not be integrated into the canonical source. No production fix was made or verified in this investigation.

Keep the explicitly approved finite rail/metro native wait observer, the 240-second native-clock stall guard, and the original 45/48/60-minute fixture/process/job limits. Complete the full canonical journey and every other source gate before merge, publication or activation.
