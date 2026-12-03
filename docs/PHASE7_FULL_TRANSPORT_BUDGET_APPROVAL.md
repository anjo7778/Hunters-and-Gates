# Phase 7 full transport budget — approved December 3, 2026

The user explicitly selected **"Approve 120 / 123 / 135 minutes (Recommended)"**
in response to this concrete question:

> Approve the prepared Phase 7 full-transport test limits of 120 minutes for the fixture, 123 minutes for its process, and 135 minutes for CI? The current run exhausted the previously approved 75-minute total after about 23 minutes waiting for charter availability. All 45-minute AIR bounds, 240-second guards, gameplay assertions, and save/reopen checks remain unchanged; extra time does not guarantee a pass.

This replaces only the 75/78/90-minute enclosing full-normal limits in the
[earlier AIR approval](PHASE4_NATIVE_AIR_WAIT_APPROVAL.md). It authorizes the
exact reviewed [120/123/135 proposal](evidence/phase7-full-normal-budget-proposal/README.md),
patch SHA256 `57709a219c5e3a7336370a5ae41fc015f3f23df255a927d01cd35af341380ef0`.
The historical proposal files are retained verbatim as they were reviewed;
their former unapplied/pending status is superseded by this approval record.

## Retained requirements

All individual AIR native and wall limits remain 45 minutes. The original
charter availability, purchase and boarding sequence shares one immutable
window. TRAIN/BOAT per-wait bounds, ferry/order component budgets, 240-second
ordinary-step and native-clock stall guards, native schedules, physics,
payments, captures, every gameplay assertion, and actual common-world
save/reopen remain required. The longer envelope is finite and does not itself
establish availability, boarding, a completed journey, or acceptance.

## Evidence behind the decision

Current PR193 merge `7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660`, tree
`c42c7a3448edbe1c2e4de04b6bac063128dcbfa9`, entered charter availability about
52m01s into the fixture and reached its 75-minute total deadline after about
22m59s on that step. The watchdog's 547 ms field is recent native-progress age,
not the duration of the wait. At the last retained native observation,
682,300 native milliseconds remained before its immutable deadline. No
charter offer, purchase, boarding or final reopen completed.

The [original evidence](evidence/phase7-pr193-normal-initial/manifest.json)
remains failed. A fresh complete hosted run on the final corrected source is
still necessary. No release or Test Studio activation follows from this
approval alone.
