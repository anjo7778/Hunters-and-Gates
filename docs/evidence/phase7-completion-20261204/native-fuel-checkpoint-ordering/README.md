# Native fuel checkpoint ordering and exact surplus

This test-only correction follows the [original Linux preflight failure](../published-333af9f/linux-preflight-failure/README.md) at published `333af9f`. That original failure did not record its actual receipt phase, stock status or count. The native counterexample below establishes the ordering defect directly; it does not reconstruct the missing historical operands.

## Actual native counterexample

The real Pylon absorbed one original crystal during the unchanged 25 native ticks and produced 320 mana. The actual transfer adapter settled the original two-unit stock into a SETTLED receipt with exactly one WORKSHOP_FUEL unit still held. A formerly valid INSERTED receipt was correctly refused on replay.

The negative control then made the old unconditional second `advance` call on that current SETTLED receipt. At world tick 69, the same original owner, lot, stack hash and live commerce owner remained, and mana stayed 320. The native adapter removed the settled receipt and released the remaining unit to STORED count 1. The strict original held-surplus assertion failed, as expected. The process saved and exited with the failing-test code 1. `negative/` preserves the actual XML, nine boundary observations, source/class hashes and complete compressed log.

## Corrected behavior

The checkpoint advances only an exact current INSERTED receipt. For an exact current SETTLED receipt it observes the existing hold. Both routes require the same live authority, native controller objects, original charge/owner/lot/stack, exact positive native charge and empty fuel slot. The original WORKSHOP_FUEL count-1 requirement remains and now also checks the complete surplus stack, receipt and custody ID.

The corrected full-modern run passed all four selected native cases: the original fuel witness, the second-caller regression, and two independent chunk-ticket controls. Both fuel cases passed installed saved-state authority, one release, unchanged mana, exact surplus ownership and denied replay. In the second-caller case every recorded before/after operand was identical apart from the diagnostic boundary label. The source additionally asserts unchanged complete ledger data, change count and both native controller NBT values across that observation. All four cases saved and shut down normally with process exit 0.

The original 25-tick wait and 160-tick timeout remain. The new second-caller case has the same bounds. It is discovered by the complete native suites and the focused replay; the existing 55-case workshop preflight selector is unchanged. No production fuel, scheduler, save or custody file changed. No scheduler opt-out, queue write, artificial clock change or direct scheduler tick was added.

## Diagnostics and validation

The fixture writes at most two case records and sixteen boundary observations per case, within 64 KiB. It publishes snapshots before cleanup and retains timeout failures. The collector retains exact bytes and their SHA-256 independently of oversized broad logs. Fresh-run preparation removes previous-process diagnostics. Linux and Windows preflights, the ordinary collector and both full-modern profiles collect the same bounded receipt. These diagnostics do not grant native acceptance.

Combined native/client compilation and full-profile holder isolation passed. The initial compile's three package-private field access errors are preserved; test-only read-only reflection fixed those accesses. The first corrected process session disappeared during Gradle verification, before native startup or a final XML; its cause and exit code are unknown. The retained partial attempt is separate from the single unchanged focused retry that passed. All 28 collector and existing workshop-validator controls passed, and the five embedded Python blocks in the affected workflows parsed successfully.

`receipt.json` binds every original and stored payload. `source/` includes the exact correction and negative-control patches. `corrected/` records source SHA-256 `faf0312c75fe4dc9deb4570ddfc1e9f91b8f054dbd7fe71c55b4b2f3aafd7d7b`; `negative/` records its one-condition variant. These are focused local proofs on reviewed uncommitted source, not final combined CI, release or pack activation.
