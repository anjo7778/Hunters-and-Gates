# Phase 7 facility capture readiness

The original normal-world report from merge `0af83d5b4d257212cba9ea43060d36f7b6908955`
included sky-only or incomplete facility images. Native generation and block
scans were separately recorded, but the capture's `viewReady()` check did not
establish client rendering readiness: in the pinned Minecraft 1.21.1 client,
`ClientLevel.hasChunk(int, int)` always returns `true`.

The development client fixture now retains its original readiness predicate and
adds these observations before each facility frame:

- The actual first-person camera and player have reached the unchanged requested
  viewpoint and yaw/pitch/roll.
- Four block states from the existing complete server scan match the existing
  client chunk cache: terminal, entrance, headroom, and foundation. A missing
  cache entry remains missing; the observer requests no chunks.
- Their exact native render sections have nonempty compiled meshes, are not
  currently dirty, and occur in the renderer's native visible-section list.
- Each section's latest original native rebuild future has already completed
  successfully, including its original uploads. Native scheduling clears the
  dirty flag before uploads finish, so that flag alone cannot establish readiness.

A development-only mixin retains the exact original `RebuildTask.doTask` return
future in one observer field on that task. It does not replace the return value,
attach a callback, create or complete a future, wait, schedule work, or retain a
global task map. The readiness check reads only the current task's existing
completed result and rechecks its identity.

The observer inspects at most eight facilities, four samples per facility, and
4,096 renderer sections, and logs at most 32 readiness transitions. It changes
no production code, camera, native renderer behavior, block, tick, ticket, or
departure. Every original fixture step, assertion, and time limit remains.
Existing exploration and capture settling remain unchanged.

Each facility screenshot retains the readiness snapshot observed immediately
before capture. The independent verifier checks that frame's facility identity,
original viewpoint, camera, exact sample positions and states, and complete
native section inventory. Its existing framebuffer, source, hash, construction,
service, payment, and same-world reopening assertions remain required.

## Evidence scope

These are bounded readiness observations. Section inclusion does not establish
that all building pixels are unobstructed, that all surrounding terrain has
rendered, or that a particular compiled mesh contains every most recent server
block update. Every original facility PNG still requires direct visual review.
Synthetic verifier controls establish rejection behavior only.

The existing full `runModernClientSmoke` command remains the runtime gate; there
is no new shortened facility-only acceptance path. Until that command and the
original complete journey verifier pass on this candidate and its facility
images are reviewed, this correction is not native or rendered acceptance.

Local preflight compiled the full-profile client test source with the pinned
JDK 21 and passed all 51 modern verifier tests. The two additional tests contain
37 negative control cases for wrong camera, missing or wrong cached samples,
uncompiled or hidden sections, and pending, canceled, or superseded rebuilds.
Source review retained all 47 original verifier `require` calls and 49 original
Java `check` lines. These results do not validate native mixin application or
facility imagery; those remain part of the original rendered run.
