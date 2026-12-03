# Native AIR boarding observation â€” explicit user approval

On December 3, 2026 the user selected **"Approve bounded AIR boarding wait"**
for this exact request: "Approve a timetable-based wait for public-flight and
charter boarding, capped at 45 minutes, while keeping the 240-second clock-stall
guard, all other 240-second steps and the 75-minute full-journey limit?"
This extends only scheduled native MTR AIR boarding observation. It does not
waive any actual journey,resource,physics,artifact or release gate.

## Actual failure and scope

Real hidden-client source af68a1c3d2eedbcc7bbfd62c513a2f7db8e36173 failed after
240,030ms before boarding. 24 original server observations advanced 220,000 ms
of native simulation. Original circuit durations were 297,662 ms and 574,764 ms,
with 1,200,000 ms finite repeats and max-two capacity. The aircraft was moving
on its original return circuit. The failed receipt remains FAILED; it does not
certify the separate in-flight passenger physics compatibility fix.

The earlier rail/metro-only exception is recorded in
[its original decision](PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md). This AIR decision
is a new explicit exception to the saved prohibition on weakening timeouts.
It is not a claim that a fixed240-second AIR boarding allowance was retained.

## Approved implementation contract

- Freeze one finite native deadline from the complete original connected service's
  departure gaps, whole circuits and residual active circuit. Never extend it.
- Cap that deadline at45 minutes of native time. The existing45-minute AIR component
  and approved 75-minute complete journey wall limits still apply,with78-minute
  full-process / 90-minute full-CI caps. Other ordinary steps remain 240 seconds.
- Retain the 240-second wall guard against a native clock that stops advancing;
  stale or late observations cannot revive the guard. No native ticks are driven.
- Read only original MTR sidings, route/platform IDs, models, schedules and actual
  native bodies. Retain original max-two pools and one active aircraft per
  connected component. Only MTR may populate its bounded pool; no test vehicle
  or scheduling owner is added. Reject identity rebinding and foreign models.
- Keep TRAIN/BOAT observer behavior unchanged. AIR uses an explicit separate
  receipt policy and independently checks every bounded pool observation.
- Preserve original paid tickets, charter identity,actual open native doors,
  passenger/body/speed continuity, arrival,required framebuffer captures and
  actual common-world save/reopen. A timetable observation earns no flight credit.
- Independent verification recomputes the same immutable deadline from retained
  original inputs,and rejects changes to capacity,models, schedules, paid itinerary,
  clock quantum,source component,deadline or actual boarded native body.

The measured snapshot yields a conservative 2,050,250 ms native budget using the
existing per-siding rotation mathematics. This is not an exact next-landing ETA.
Original AIR capacity two is never relabeled as the older max-one surface fleet.
Read-only AIR samples use a bounded 5-second cadence with compact per-pool
identity/occupancy evidence; entry/final snapshots retain native positions,
routes and doors. Actual native timing remains 50 ms per real Minecraft tick.

## Verification boundary

Focused synthetic validator positive/negative tests pass. The earlier prepared
iteration passed 394 fresh JVM tests; final source verification is still required.
These tests do not accept a real flight. The first complete
Python run on the older isolated AIR branch had pre-existing Windows path,
symlink-privilege and git-discovery failures,which remain preserved separately.
Final-main verification,actual corrected rendered boarding/flight/charter and
full75-minute journey acceptance remain pending until their exact artifacts pass.
The user asked to target 08:00 Toronto for completion/merge; that is not a waiver.
