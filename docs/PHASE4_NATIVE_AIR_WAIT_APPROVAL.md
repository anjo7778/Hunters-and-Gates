# Native AIR boarding observation - user-approved exception

On December 3, 2026 the user selected **"Approve bounded AIR boarding wait"** for:

> Approve a timetable-based wait for public-flight and charter boarding, capped
> at 45 minutes, while keeping the 240-second clock-stall guard, all other
> 240-second steps and the 75-minute full-journey limit?

This applies only to scheduled native MTR AIR boarding. It does not waive any
actual journey, payment, physics, image, save/reopen, artifact or release gate.
The earlier [rail/metro decision](PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md) remains
unchanged; this is a new explicit exception to the saved timeout prohibition.

## Original failure

Real hidden-client source af68a1c3d2eedbcc7bbfd62c513a2f7db8e36173 failed at
240,030 ms before boarding. Its 24 original server observations advanced
220,000 ms of native time. Original circuits were 297,662 ms and 574,764 ms,
with 1,200,000 ms repeats and max-two capacity. The aircraft was actually on
its original return circuit. This result remains FAILED and does not accept
the separate passenger physics compatibility fix.

## Required implementation and verification

- Freeze a single finite native deadline from the complete original connected
  service's departure gaps, whole circuits and residual active circuit. Never
  extend it. The observed example yields 2,050,250 ms, a conservative bound,
  not a next-landing estimate.
- Cap native boarding at 45 minutes. Independently enforce 45 minutes of wall
  time from the first boarding poll. Retain the 45-minute AIR-component and
  75-minute full-journey wall limits, 78-minute full process and 90-minute CI.
- Retain the 240-second wall guard against a stopped native clock. Stale or
  late reads cannot revive it. Other ordinary steps retain 240 seconds.
- Read original MTR sidings, models, routes, platforms, schedules and bodies.
  Retain original max-two pools and one active aircraft per component. Only
  MTR can populate its pool; no test vehicle, movement or scheduler is added.
- Freeze topology, capacities, models and schedules. Reject excess bodies,
  foreign models, ID rebinding, changed paid routes or destinations, fake
  boarding, changed deadlines, native clock acceleration and missing proof.
- AIR uses a distinct receipt policy. TRAIN/BOAT observers remain unchanged.
  AIR uses bounded five-second reads with compact identity/occupancy evidence;
  entry/final snapshots retain actual positions, routes and doors.
- Receipts retain the initial observation delay and actual boarding wall time.
  Independent verification recomputes both wall and immutable native bounds.
- Preserve paid ticket/charter identity, actual native open doors, original
  passenger continuity and speed limits, arrival, all required framebuffer
  captures, and actual common-world save/reopen. Observation grants no credit.

## Acceptance boundary

Focused synthetic AIR/canonical-journey validator controls pass. An earlier
prepared iteration passed 394 fresh JVM tests; final combined-source checks
remain required. The older isolated AIR branch's full Python run retained
Windows path, symlink-privilege and Git-discovery failures. These are separate
from final-main checks, which already contain accepted Windows corrections.

No actual flight, full journey or release is accepted by these unit receipts.
The user's target of 08:00 Toronto does not waive any gate. Phase 8 is authorized
only after Phase 4 is finished and merged; other chats remain paused.


### Charter availability is the same boarding window

The first full local run completed the paid public flight, then failed its
ordinary 240-second poll for an empty charter aircraft at an open native gate.
That pre-purchase availability predicate is the same original door/aircraft
window needed to board. The approved AIR-only observer now starts at that poll,
using the actual quoted origin, destination, route and existing native pools.
Its original entry, immutable native deadline, 45-minute wall start and complete
history remain the same through ordinary menu actions, payment and boarding.
There is no second allowance or rebased schedule after purchase. No ticket or
native wallet mutation happens during observation; actual purchase and native
boarding still perform their existing checks. A fresh read timestamp is needed
when the exact watchdog step changes; old pending read handles cannot refresh
that new step. A deadline regression checks both stale-callback rejection and
expiry of the original partly spent native bound across the two phases.
