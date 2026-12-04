# Full-normal 120 / 123 / 135 proposal — UNAPPLIED

**New explicit user approval is required before applying this patch or running with longer limits.** The active approved contract remains 75 minutes for the full normal fixture, 78 for its process and 90 for its CI job.

## Concrete scope

Change only the full-normal limits to **120 / 123 / 135 minutes**, preserving the existing three-minute process margin and twelve-minute CI margin. Update the exact enclosing-fixture value in TRAIN receipts and the directly bound independent validators. AIR and BOAT component limits and shared native per-wait limits remain 45 minutes; ordinary and native-clock stall guards remain 240 seconds.

| Repository path | Exact proposed change |
| --- | --- |
| `.github/workflows/modern-world.yml` | Only `rendered-journeys`: job 90→135 and process 78→123. Existing log collector unchanged. |
| `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java` | Full-normal branch only: 75→120 minutes. |
| `addon/src/clientTest/java/com/huntersandgates/test/client/NativeTimetableObservation.java` | TRAIN enclosing-fixture receipt: 4,500,000→7,200,000 ms. Native maximum and BOAT values unchanged. |
| `tools/verify_modern_smoke.py` | Exact full-normal expectation and related wording. |
| `tools/verify_modern_journeys.py` | Exact full-normal expectation and related wording. |
| `tools/verify_native_timetable.py` | TRAIN enclosing-fixture expectation only. |
| `tests/test_modern_evidence.py` | Proposed valid fixture; retains original negative controls and rejects old/adjacent limits. |
| `tests/test_modern_journeys.py` | Proposed full-normal/TRAIN fixture; original plus old/adjacent budget rejections. |
| `tests/test_air_timetable.py` | Additional rejection of larger full-normal limits as AIR component or wall limits. |
| `tests/test_modern_ferry.py` | Additional rejection of larger full-normal limits as ferry limits. |

## Timing rationale and limits

The exact current PR193 merge `7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660` (tree `c42c7a3448edbe1c2e4de04b6bac063128dcbfa9`) entered charter availability at **18:16:06.815 UTC**, approximately **52m01s** after fixture start. Its total watchdog expired at **18:39:05.601 UTC**, after approximately **22m59s** in that wait. The watchdog's `step_elapsed_ms=547` is the time since recent accepted native-clock progress, **not the wait's original age**.

If that existing 45-minute AIR wall window were fully used, it could end around **97m01s** into a comparable run. A 120-minute fixture then leaves about **22m59s** for the remaining sequence. The separate upstream b2 run, on actual merge `13eef779f3aa977a0ea4f06c074840b50b3c6553`, entered availability around **56m46s**; its full wall window could end around **101m46s**, leaving about **18m14s**. These are separate source-tied observations. `review.json` retains original hashes, log lines and calculations.

**120 minutes is a discretionary, finite diagnostic allowance; it is not a measured minimum or a completion guarantee.** The remaining unmeasured tail includes actual charter purchase/boarding/travel/alighting, three owned-aircraft collection/render/storage exercises (including two controlled flights), and actual same-world shutdown/reopen with identity, wallet, native clock, aircraft and property verification. Several ordinary waits retain individual 240-second caps, whose combined maxima can exceed the tail allowance.

The native-time cap and wall-time cap remain distinct. A native timetable deadline is not a real-time completion forecast. This proposal enlarges only the enclosing full-normal wall deadline: it does not grant another AIR window, reset an existing wait, change schedules or physics, or skip any capture, payment, journey or assertion.

## Prepared verification

The patch is based on commit `f9666f7ea7dd3927037b482ed1b4278cf0e23b43`. The ten exact before/after files are in `base/` and `proposed/`. The separately reviewed server-log collector is already part of this baseline and remains unchanged.

- Isolated `git apply --check` passed without applying the patch.
- Workflow structural comparison confirms only its two full-normal timeout values change.
- Python syntax, original assertion-call counts and unchanged validator predicates/operators were checked.
- Five focused **offline synthetic validator tests** passed, including rejection of the old 75-minute, superseded 105-minute and adjacent 120-minute values, and rejection of larger full-normal values by AIR/ferry caps.
- All original 105 / 108 / 120 proposal files remain byte-identical, recorded in `superseded-105-file-hashes.json`. That earlier proposal is superseded for review; it was never applied.

No active checkout was modified, no production code changed, and no build, native gameplay or extended test was executed. The preserved failed runs remain failed. Approval of this budget alone would not establish a charter cause or grant Phase 7 acceptance.
