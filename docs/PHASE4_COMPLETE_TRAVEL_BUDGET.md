# Full-travel test duration proposal — explicitly approved December 2, 2026

The original complete run at 2a0357ec4268a091d1efa2448e8f3e9e85f2a1ee
completed bus, paid cross-border taxi, outward and return international trains,
and both metro legs. It expired at the original 45-minute overall wall limit
during public-flight boarding, after 900 checks and 43 captures.
Artifact15665158693 SHA256
274a79a9235d903e651d07a9f589622dc181b3ceda28f126a6d5613bf877c519.
The failed run stays failed.

Actual completed native rail/metro boarding waits were 393.5,523.5,247.4,
and75.2 seconds: 1,239.6 native seconds (20m39.6s), before travel, generation,
interfaces, private purchases/piloting, and the shared-world reload.
The final public-flight boarding observer ran about125seconds before the
overall deadline. It did not establish successful boarding. This proposal
does not treat stationary aircraft as a timetable success.

## Explicitly approved scope

Only the complete normal-world travel test:
- Overall fixture:45 ->75minutes.
- Outer client process:48 ->78minutes.
- Its hosted job:60 ->90minutes.

Preserve the current ordinary240-second step deadline, native-clock
240-second no-progress guard, immutable per-wait timetable bound and its
existing45-minute maximum. AIRboarding remains on its ordinary240-second
step; no AIR timetable extension is proposed.

Retain every original paid ticket, fare, aircraft purchase, original native
model/identity, native control/physics/collision/fuel/damage sample, passenger
continuity threshold, transfer, screenshot and common-world save/reopen.
Ferry-only, city, generation-order and component test budgets stay as before.
Every aircraft/traffic defect still needs a production correction and proof.

Implementation makes the total budget explicit in the test harness and
surface-observation receipt; the independent full-journey verifier requires
75minutes exactly while ferry verification still requires45. The native
per-wait maximum remains45; no mutable/sliding wait deadline.
Negative regressions must reject mismatched full/ferry/stall budgets.
Only test-source/harness/verifier/workflow/docs files change.
No gameplay timetable, speed, fleet capacity, resource or actor change.

The previously approved contract in
docs/PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md says:
"Keep the existing 45-minute whole-fixture wall deadline" and
"Keep the existing 48-minute client-process and 60-minute normal-job limits".
That narrow rail-wait approval does not authorize this new overall extension.
The user explicitly selected Approve the 75-minute test budget on December 2, 2026. This test-only implementation still needs source-specific validation and does not grant acceptance.
It is a finite diagnostic allowance, not a guarantee the entire journey will
pass; current aircraft corrections and final release gates remain necessary.
