# Phase 4 native passenger clock continuity

## Observed failure and passing comparison

The exact source tree `e606be19086f3973cb01b42d3f052697aa5a0979` was exercised by both source commit `eeb523da0e06df2914b4a4a32ac2a83f8225ca80` and PR merge commit `f601ecdf0e4111867f8b7067bc6a93b8691e3fbc`.

- Push run `46831424353`, coastal job `143289174117`, boarded the original return ferry and captured its passenger moving over water. After a logged 23,606 ms server stall it failed the unchanged assertion `Passenger position diverged from the actual native vehicle` at the 256 m checkpoint. The failed report has no completed return receipt; it does not expose the exact failing separation.
- PR run `46831511279`, coastal job `143289469084`, passed 174 checks, both paid journeys, original screenshots, exact dry-platform alighting, and actual save/reopen. The original native boats carried the passenger 127.92569682498646 m outbound and 127.12648544605221 m back. Each ticket cost two gold, and both original arrived tickets survived reopen. The strict ferry verifier independently accepts the downloaded originals.

The original artifact ZIPs were authenticated against GitHub's metadata:

| Run | Artifact | Bytes | SHA-256 |
|---|---:|---:|---|
| Failed push | 15581128026 | 2,690,796 | `6e9bd6e10cbf4a94905906fa15cb18a3db6ea4487f96c8c4fa29eaec3d049902` |
| Passed PR | 15580788728 | 3,186,325 | `fe90bb472264be129c9fef9d6f71a8f8b4352b285352678fb51f12502a474dfd` |

## Exact native boundary

The audited dependency is the locked `MTR-neoforge-4.1.0-beta.2+1.21.1.jar`, 110,673,298 bytes, SHA-256 `ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa`.

Its `MTRClient` advances a client clock from elapsed wall time. `MainRenderer.getMillisElapsed()` uses that clock or the client frame delta and feeds `VehicleExtension.simulate(long)`. There is one call to `getMillisElapsed()` per native render invocation; the resulting local delta is shared with every native vehicle, the riding renderer and lifts. Native dynamic vehicle updates are change-driven and do not carry a periodic simulation clock.

The existing `MtrServerClockMixin` intentionally advances the original simulator by exactly 50 ms per Minecraft server tick. A server stall therefore stops the real fleet while the upstream client can continue predicting movement. This mismatch is established by the exact bytecode; the failed run's missing active-leg numerical snapshot limits retrospective reconstruction of that individual separation.

`Simulator.tick(long)` increments its native clock before simulating vehicles and sends dynamic updates afterward. Consequently the native `Data.getCurrentMillis()` observed when serializing a vehicle identifies the time already represented in its position. `PacketUpdateDynamicData` constructs a replacement `VehicleExtension` from the native `VehicleUpdate` read/copy path. A delayed client frame must not add the entire frame interval to a replacement that already contains that interval.

## Production correction

The existing modern-plan/state/simulator owner publishes read-only samples of completed native time. Publication continues if service admission is suspended; it never re-enables a route or advances the fleet. Worlds without that owner supply no clock and retain upstream behavior.

The client accepts samples only from its current originating network connection and dimension, binds a server-session UUID, and clears ownership on disconnect or client-world replacement. Equal, older and different-session samples cannot refresh the prediction allowance. Render interpolation is bounded to one existing 50 ms native quantum beyond the most recent authoritative sample. A wall-time stall cannot create further native elapsed time.

A read-only `huntersGatesNativeMillis` field follows the native vehicle's existing serialization/read/copy path. Each native client vehicle keeps a render cursor anchored to its own received timestamp. An eight-second frame interval therefore means eight seconds for an old body, five seconds for a body sampled three seconds into that interval, and zero for a newly received body already at its end. Time consumed by upstream prediction before clock ownership is also counted. The server's native timetable, fleet, path, physics and clock remain unchanged.

The passenger observer retains its original identity, fare, door, movement, jump and alighting assertions. A position failure now logs the active original ticket/vehicle, native head, server passenger, native clock, previous sample and unchanged allowance before throwing.

## Verification

Nine pure JUnit regressions cover the observed 23.606-second server stall, duplicate and stale packets, session reset, clock initialization, blocked frames, exact vehicle snapshot debt and ownership acquisition. They passed both independently and within the full 376-test Java suite. Client and GameTest compilation passed. Twenty Python tests cover the existing strict ferry/timetable contract and optional controlled-pause proof.

The native GameTest `nativeVehicleSnapshotClockSurvivesTheActualUpdateAndClientCopyPath` passed in the actual native runtime. It exercises the transformed native serializer, `VehicleUpdate` decoder and client-equivalent `Vehicle` copy while requiring the original ID and timestamp to survive without advancing the live simulator. The focused native run also passed the original retreat case. All 588 Java/mixin input hashes matched before and after this combined check. The new production renderer's actual replay remains a separate gate; these tests alone do not establish it. Exact source and test receipts are in [phase4-native-client-clock.json](evidence/phase4-native-client-clock.json).

For a deterministic rendered reproduction, add `-PnativeClockPauseProbe=true` to the existing coastal `runModernClientSmoke` invocation. This opt-in fixture pauses only its disposable integrated server for 24 seconds during the real return ferry ride. It records original server tick, native clock, vessel head, paid ticket and passenger before/after, along with actual ongoing render frames and native client samples. It never changes a clock, vehicle, ticket or position. The original arrival and save/reopen assertions still run afterward, and watchdog bounds remain unchanged. The strict ferry verifier validates any pause receipt present, including its frame coverage, exact original identity, constant native server state and unchanged 48 m coastal position allowance. The induced pause is explicitly labeled `controlled_integrated_server_pause_v1` and logged separately from ordinary runtime cost.
