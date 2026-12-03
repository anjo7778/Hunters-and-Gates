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

## December 2 follow-up — passed dispatcher diagnostics and current road blocker

- [Native treatment 47003248789](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47003248789), exact source `9f688e120e2cc63fe5bcd15bd1718cd37bb17660`: 1/1 selected required GameTest and two release-history gate tests passed; uploaded XML/source artifact 15674446478.
- [Native rescue 47005081335](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47005081335), exact source `617f6e01046d17aab2c58e7a3283e0687177eca3`: 1/1 selected required GameTest and two release-history gate tests passed; artifact 15673868853. Fixture relocation is not autonomous generated routing.
- #108 exact PR checkout `4ed08894bc47723c4353efc6bc27ac1ee4f9984f` coastal ferry job 143887966508 passed 179 checks/9 screenshots. Its rendered-journeys job 143887966488 failed at the existing 240-second border taxi 256 m checkpoint.
- Downloaded the original failed artifact 15674869953; archive SHA-256 `441174acf9bc1ed830b94fef9d0e68f6d851fa97e32a0f86a07925f8b22865fe` matches GitHub metadata. Actual report has 294 completed checks and 21 screenshots. Taxi projected progress 139.29/1743 m, speed zero, route unavailable, loaded pavement and clearance true, signal clear. The other stopped native vehicle reports reciprocal blocking, no passengers and no active trip; exact closure source and vehicle registration status were not in the old diagnostic. This does not prove an orphan vehicle, erroneous road closure or the correct gameplay fix.
- Added read-only bounded route-closure ownership and blocking-vehicle registration/incident diagnostics plus a unit regression on this review checkpoint. No change to route admission, incident closure, traffic movement, native vehicle ownership, or acceptance deadlines. Compile and tests on this new source remain pending. No restart of existing CI.
- Phase 3.16 checkpoint 63 still documents guarded original-world activation. No starting-era guard is removed or assumed ready.


- [Native reconstruction 47005621162](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47005621162), exact source `0ad1ea9828bce737e4e134e7ea55de8d7dbd223b`: 1/1 selected required GameTest and both release-history gate regressions passed. Original result artifact 15676990083, ZIP SHA-256 `6ba6b3dee22dd0f290f9a3f571c6ef9b43cf48b78cd439096f2256b248d72765`. All three focused public dispatcher scenarios now have exact-source native passes; this does not accept generated-world repair/evacuation/memorials or the assembled source.

## Generated-world evidence hardening

The assembled checkpoint's two generated-history verifiers now require the original observer identity to equal the reopened observer, and bind the geographic country and city to the original facility ID. For the memorial case, emergency booking and arrival must lie within the controlled stimulus-to-observation native game-tick interval (transport seconds use game ticks divided by 20, not society cycles). The reopened ticket must independently preserve actor, purpose, status, endpoints, route IDs, zero fare and original booking/arrival clocks. Added synthetic positive and rejection controls; they are not Minecraft evidence and have not run on the assembled source. The already queued independent generated-world runs retain their earlier contract and untouched source; new contract requires a fresh exact-source run after prior results are reviewed. No gameplay or acceptance deadline changes.

## Draft exact-source generated-world release gate

The review-only release-gate branch adds an explicitly required callable workflow, with separate fresh-world jobs for generated reconstruction and evacuation/memorial acceptance. Its checkout is pinned to the calling commit and each original evidence verifier must succeed. Publication continues to require all earlier build, client, city, modern and independent history-rule jobs as well. This draft does not import the still-queued corrected probe branches, which must be reconciled before any final combined validation. No release branch was created, no main/pack pins were changed, and no new gameplay run was started. Source-only workflow regressions remain to be executed.

Compatibility run 47008157491 for the runtime-pin correction passed all 378 Python tests and the currently published pack's dedicated server boot, tick, save and clean shutdown. That result does not establish the unpublished combined release's binary or generated-world behavior.

## Native aircraft controller integration review

The corrected runtime-pin PR #134 run 47008157734 passed build and eight other jobs as observed; full rendered journeys failed at public-flight boarding. Original artifact 15679029792 SHA-256 9ef542adac4c64eacde2d4f8e70342b30c12fdcd17ddfa4202867e2c4a48e884 independently matched GitHub. Report source ef5c34aac020888d2cfbc7632e2c0c8e2c804dd5, 900 completed checks, 43 original frames, completed bus, border taxi, international rail, return rail and metro transfer receipts. Final flight boarding observation sample 112 reports no visible aircraft, correct platform block, on-ground player, no horizontal collision. It does not establish the cause of the absent client aircraft.

Staged exact production controller blobs and unit test from Phase 4 donor 32283630b6393177b6fdac18b19504b6c404228a: use the existing departure admission owner for air service components, preserve two-vehicle siding capacity, avoid opposing departures on shared service. Both replacement paths exactly match their old Phase 4 base 4d8d38bbbb0f45d733afa3b53e60e7152cf404b0; no production overlap with history. Original isolated run 47005098713 reproduced the prior repeated-air-service failure, then passed full and Society-absent native repeated roundtrip checks, with at least two circuits for each original siding. Its later rendered profile failed during endpoint exploration before boarding, so no rendered-air acceptance is inferred. Retain the bounded sequence version of the native regression from 4bf3976bb007981b974db615f607ebf3a96c88b6; its separate run was cancelled, not a pass. Retain only the donor's ten-second read-only air boarding observation and its native observer in the original complete fixture. Do not import the donor's forced air-only profile or alter the ordinary four-minute boarding watchdog, original total limit, or other native movement assertions. This is a review candidate with fresh exact-source testing required. The corrected generated repair and memorial probes remain isolated and queued; publication is not authorized.
