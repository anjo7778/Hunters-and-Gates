# Eye combat-on capture preparation — frozen proposal

The current source's general-client run failed at the original 120-second wait for `probe_sans_twin_blasters_eye_combat_only_on`. Its recovered original report is `a2d418101a0d91889e7ab5a2dfb9f9b1fa893077`; the source was PR checkout `d285f20293a1d60d08a8604749ab5467f4c59d6c`, event head `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b`.

## What the actual report establishes

The window covered every frame from 12248 through 15840: 3,593 actual layer samples, 3,565 samples with observed Eye quads, no cast samples, and minimum opacity zero. At the final frame, 21 of 22 retained readiness predicates were true; only the whole-window minimum failed. The real final draw had two quads and steady opacity 0.9198125580294442.

The first gap had a current layer at tick9361 but no observed Eye quads. Its retained wire was steady=true at the same game tick. The observer normalizes all zero-quad draws to NONE/steady=false/opacity0, so those normalized fields do not identify the production branch that withheld geometry. The other 27 zero-draw samples are not individually located. Repeated accepted steady packets do not clear the production steady cue pending a tick rebuild; that explanation is unsupported.

The source's running minimum can never recover from the first zero. The original decoded-settings wait correlates owner settings and the passive wire record, but does not establish a real matching draw before allocating the next capture window. The passive wire RETURN hook also does not distinguish a production receive early return from a successful settings put.

## Proposed change

Only the existing COMBAT_ONLY-on decoded-settings wait gains a predicate over the already-recorded current real steady draw. It requires the same current frame, world epoch, owner/source ID, receipt-versus-draw tick order, side/color, steady BONE geometry without a cast, core/head values, and the unchanged opacity threshold.

The wait keeps its original 120-second limit and its original place in the plan. There is no added wait step. Once the subsequent original `beginWindow` runs, all frame sampling, running minima, readiness, native inputs, framebuffer checks and strict verification are unchanged. A later gap still makes that started window fail. The helper does not read or reset a window.

All other modes and the save/rejoin/restore paths retain their existing behavior. In particular, `matches()` remains byte-identical because it is used while the capture view is inactive during the real save sequence. The continuous always-on window across actual cast start and expiry retains its no-reset contract.

## Exact frozen bytes

- Base `SansEyeClientProbe.java`: `27ee88c359c17b696304139044d57633a568b1cd`
- Candidate: `0116a784d3a0c4c74d2ac1681a4e3412a3799b88`
- One-hunk patch: `146e86fa33324409279b51871b3692231c9de981`
- Pure-V8 exact reconstruction proof: `75b22f7de50509ca5366633e5f831766c781d807`
- Reproducible checker: `81bf0381ebdfc7ce091b0e892b49a076e2f41bf4`
- Canonical unchanged acceptance contract: `tools/sans_eye_evidence.py` blob `0b9aab9d68e4367d657715aa98258a7c897e14fc`

The checker binds the complete old/new files, applies and reverses the actual hunk, and checks exact protected blocks. It is source analysis, not Java compilation or native execution. The proposal does not identify the original gaps' production cause or claim runtime efficacy. A complete original client qualification with all strict checks remains required. No ref, launch, original-log request or ZIP acquisition was performed for this package.
