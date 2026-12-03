# Phase 3.17 assembled acceptance checkpoint

Status: integration checkpoint, NOT release approval, NOT a verified combined build.

This branch preserves the runtime-pin regression correction and inactive release-template review from `b56217e9d7c1386192d44c4d52bd273faf8c0d98`. It imports the following paths by exact Git blob identity, with no changes to the original donor branches.

- Dispatcher/release gate donor: `0ad1ea9828bce737e4e134e7ea55de8d7dbd223b`
  - `.github/workflows/history-rules.yml`
  - `.github/workflows/powers.yml`
  - `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java`
  - `docs/RELEASING.md`
  - `docs/PHASE3_17_ACCEPTANCE_LEDGER.md`
  - `tests/test_history_release_gate.py`
- Generated-world diagnostic donor: `d0d20f3d21229c740b232ddefdac48ccd7184348`
  - `addon/build.gradle`
  - `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java`
  - `tools/verify_generated_history_memorial.py`
  - `tools/verify_generated_history_repair.py`

The common comparison base is `ea38c933adf0cf12ebc638cc73452c4a6f017fc1`. Every selected path was checked for an unchanged base blob or shared absence before assembly. The independent diagnostic workflows were intentionally not copied; their original runs and source branches remain intact. The inactive template checkpoint's scoped workflow is retained. No release, promotion or gameplay acceptance is claimed by assembling these files.

## Recorded acceptance evidence and open work

The predecessor candidate #108 recorded 621/621 native checks, 392/392 optional-Society-absence checks, and 2,821 rendered checks with 321 screenshots. Those results apply to the tested predecessor, not this newly assembled checkpoint. The runtime-pin regression in #134 has a source correction; its CI result and the inactive template's own regression result must still be verified.

The independent dispatcher, generated city repair and autonomous evacuation/memorial diagnostics must pass before the corresponding coverage is treated as accepted. Confirm actual gameplay checks, not just workflow scheduling. The previous complete transport journey failed; the Phase 4 aircraft-dispatch correction remains a separate candidate pending its native regression. Do not import it on the basis of source changes alone. See [aircraft regression](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47005098713).

## Promotion rules

1. Review the original diagnostic results and reconcile any failures, preserving their evidence and all existing acceptance assertions.
2. Once independently green, reconcile the current transport and starting-era integration prerequisites, and run the exact assembled candidate with full required gameplay, compatibility, published-pack delivery and history checks. Add the generated-world probes to the appropriate required acceptance route after their independent validation; simply importing the probes does not make their execution mandatory.
3. Keep the active pack manifest and lock unchanged until a genuine immutable release is verified. The template remains inactive, with no invented publication size or digest.
4. Do not merge, publish or activate until the exact candidate passes all applicable gates and the actual released bytes are checked.

No new full CI run is requested by this checkpoint. It is a review-only integration branch, not an alternative release route.
