# Original Linux preflight failures at published 333af9f

This bundle preserves the two original failures from [Linux preflight job 145391369880](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47433144605/job/145391369880), artifact 15894388114. The tested source is published commit `333af9fc5f147b9323441d98324437d46d007d69`, tree `118f56778dcdcac7e4f563658ba87e66811acabf`. These originals precede the later acquisition-region-ticket and fuel-phase corrections.

## Native acquisition

The fresh NPC acquisition failed the existing untouched-spawn assertion. Its passive diagnostic records exactly one false predicate: `original_native_body`; the other seven original predicates are true. The boss UUID is `2118de96-3fa0-4e09-853a-f15a6ccaeec3`. It joined through the native spawn stack at world tick 60, then its original Java object was removed with `UNLOADED_TO_CHUNK`. The same UUID joined from disk at tick 107. At assertion tick 119, the current loaded body retained the exact instance, encounter and marker, remained inside the lair, and had full health 5683.44/5683.44. It was a different Java object from the originally observed reference.

There were two joins, zero incoming/applied damage events and no truncated history. No keepalive challenge had occurred before this assertion. This is direct evidence for this run's native unload/reload identity failure; it does not establish the cause of the older run that lacked these operands. No completed NPC acquisition, ownership, use or escrow receipt was emitted.

The original NPC XML, spawn/protocol diagnostics, receipt map, fresh-world marker, complete source/classes hash manifest and scrubbed diagnostic log are retained under `npc/`. All five original payload hashes and sizes in `diagnostics.json` were independently checked against the original ZIP. The scrubbed log is preserved exactly as provided by the artifact; it is not represented as an unmodified unsanitized server log.

## Workshop fuel

The original workshop matrix completed 54/55 tests, including all 16 paid native melee cases. The sole failure was `nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness`. After 25 ordinary ticks, the existing assertion required `remaining.status == WORKSHOP_FUEL` and stack count 1. Earlier assertions had already observed positive native Pylon mana, an empty inserted-fuel slot, the CHARGED cue and a successful advance call.

The original evidence does not record the failing lot's actual status, count, live charge phase or authority identity. It therefore does not prove over-consumption or distinguish a lifecycle-state mismatch. An adjacent previous-test observation records world tick 8181 immediately before the fuel batch; the complete decoded runner log is retained for that timing context. A scheduler-phase explanation remains an inference until a native replay records the actual operands. The original 55-test XML and failing exact-once result are under `workshop/`. The separate fresh God acquisition passed 1/1; its original XML and result are under `god/`.

## Preservation

The original ZIP digest matches GitHub. Larger text is losslessly gzipped with decoded-byte equality checked. `receipt.json` records every bundled file's original and stored SHA-256, the exact original operands and the explicit unknown fuel values. `artifact-metadata.json` identifies the original GitHub archive, which remains preserved separately. No source code, clock, native body or test predicate was changed while preparing this bundle.
