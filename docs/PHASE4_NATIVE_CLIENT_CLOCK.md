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

The native GameTest `nativeVehicleSnapshotClockSurvivesTheActualUpdateAndClientCopyPath` passed in the actual native runtime. It exercises the transformed native serializer, `VehicleUpdate` decoder and client-equivalent `Vehicle` copy while requiring the original ID and timestamp to survive without advancing the live simulator. The focused native run also passed the original retreat case. All 588 Java/mixin input hashes matched before and after this combined check. Exact source and test receipts are in [phase4-native-client-clock.json](evidence/phase4-native-client-clock.json).

## Actual rendered replay

The full coastal client replay passed on exact committed source `ca196f195293eee8d4e4587a3aca496d7ebf81da` on December 2, 2026. It used the locked full native runtime and the original seed 70, eight countries, country size 4,096 and three regionals. The real client rendered through authenticated Xorg and Mesa software OpenGL; all 594 captured source/build/mixin input hashes matched before and after execution. The process exited normally, and the original strict ferry verifier accepted all 176 checks, nine original PNGs, both native trips and actual same-world save/reopen. The verification wrapper additionally required the actual pause receipt to be present.

| Observation | Actual result |
|---|---:|
| Requested / measured server pause | 24,000 / 24,001 ms |
| Rendered world frames during the pause | 456 |
| Recorded client samples | 24, spanning 59–23,684 ms |
| Maximum rendered vessel separation from paused native head | 0.41666143390655497 m |
| Maximum client passenger separation from paused native head | 2.9224600739205373 m |
| Original coastal position allowance | 48 m, unchanged |
| Outbound / return physical movement | 128.11554945588196 / 127.65075030168431 m |
| Fare per original ticket | 2 gold |
| Destination platform distance squared | 0 for both trips |
| Original arrived tickets restored after reopen | 2, with no duplicates |

During the controlled pause, server tick 4,343, native time `1796218551052`, original native vessel head and original server passenger position remained exactly unchanged. The live renderer stopped at no more than the existing 50 ms prediction allowance. Both paid journeys then completed their original movement, identity, fare and dry-platform alighting checks. The actual reopen retained the same fleet, plan identities and wallet of 999,996 gold. Its 45 active server ticks corresponded to exactly 2,250 native milliseconds, excluding the closed-world interval.

The unmodified log also contains ordinary runtime stalls. One 61,475 ms overload event occurred after authenticated return boarding and before the moving screenshot; the original position check subsequently passed. These costs remain visible in the original runtime observations. The deliberate pause has separate before/after state and frame evidence; its duration is not inferred from Minecraft's overload log.

The [rendered receipt](evidence/phase4-native-client-clock-rendered.json) records the exact source, measurements, identities and hashes. The [original evidence archive](evidence/phase4-native-client-clock-rendered-ca196f1.zip) preserves every original PNG and the complete JSON report, client/Xorg logs, source manifest, launcher, verification output and a per-member hash manifest. This establishes the recorded local source's rendered acceptance. A later combined source revision and final release still require their own CI gates.

For a deterministic rendered reproduction, add `-PnativeClockPauseProbe=true` to the existing coastal `runModernClientSmoke` invocation. This fixture pauses only its disposable integrated server for 24 seconds during the real return ferry ride. It records original server tick, native clock, vessel head, paid ticket and passenger before/after, along with actual ongoing render frames and native client samples. It never changes a clock, vehicle, ticket or position. The original arrival and save/reopen assertions still run afterward, and watchdog bounds remain unchanged. The strict ferry verifier validates any pause receipt present, including its frame coverage, exact original identity, constant native server state and unchanged 48 m coastal position allowance. The induced pause is explicitly labeled `controlled_integrated_server_pause_v1` and logged separately from ordinary runtime cost.

The coastal CI lane enables this property on its existing 35-minute invocation and passes `--require-clock-pause` to `tools/verify_modern_ferry.py`. An absent pause receipt now fails that lane even when the ordinary ferry metadata passes. A subprocess regression exercises this exact CLI path. Local historical evidence can still be inspected without requesting the new required probe; the mandatory release lane always requests it.

The [CI gate receipt](evidence/phase4-native-client-clock-ci-gate.json) records the exact workflow/validator hashes, 21 passing ferry/timetable/pause contract tests, and successful revalidation of the unchanged original `ca196f1` artifacts with `--require-clock-pause`.

## Combined-source CI: one pass and one unresolved return trip

The later published source `1f9b9114d3ffc38682be0a6b2aadcd5064e204d3` and PR merge source `8a3179da4dc5c51a333881abea503f87f615e079` were authenticated through GitHub's Git API to the same tree, `ffd5e4742fa1e42e40e696a42cfc5b91045186ee`. Both used the required clock-pause property and the original seed 70 / eight-country coastal configuration. Their different outcomes remain visible in the [combined-source receipt](evidence/phase4-coastal-ci-1f9b911.json).

| Actual observation | PR run `46905279725` | Push run `46905261225` |
|---|---:|---:|
| Coastal job | `143545649441` | `143545590810` |
| Completed checks / original PNGs | 176 / 9 | 125 / 8 |
| Measured controlled server pause | 24,000 ms | 24,002 ms |
| Rendered frames during pause | 570 | 558 |
| Maximum native head separation | 1.1248970060195909 m | 0.41666143390701904 m |
| Maximum client passenger separation | 3.671886640017201 m | 6.397179613145621 m |
| Original position allowance | 48 m | 48 m |
| Independent strict verifier with required pause | Passed | Rejected the failed run |
| Both arrivals and actual same-world reopen | Passed | Not reached |

The PR's original native boats carried the passenger 128.03362086583087 m outbound and 128.60481527602565 m back. Each distinct ticket cost two gold. Both alighting records show the exact generated dry platform with distance squared zero. Reopen retained all eight original native fleet IDs, both original arrived tickets with no duplicates, the frozen plan identities, and 999,996 gold. Its 62 active ticks corresponded to exactly 3,100 native milliseconds. The four unmodified moving and arrival PNGs were also inspected directly; every required PNG passed the independent hash, pixel and dimension checks.

The push run completed the outbound trip, bought a distinct return ticket, boarded and rendered the actual return boat, then completed its controlled pause. It subsequently timed out at `return_ferry leg 1 native movement checkpoint 256m` after 240,078 ms under the unchanged 240,000 ms step bound. The watchdog captured a live server in `MinecraftServer.waitUntilNextTick`; the last recorded runtime window reached tick 12,164, following pause tick 7,600. No observer death, lost-native-identity assertion, separation exception or failed-ticket outcome was reported. The unfinished leg's actual platform, door and exit-readiness state was not retained, so these originals cannot establish why the return stopped progressing. The successful PR does not erase this failed acceptance run.

Both original ZIP archives are preserved byte for byte, including their original reports, captures and scrubbed diagnostic files:

| Artifact | Bytes | SHA-256 |
|---|---:|---|
| [PR original ZIP](evidence/phase4-coastal-ci-1f9b911-pr.zip), artifact `15621575375` | 3,314,642 | `4f1599034f2a9e394d64535f2962e2fc2dc0d5a7a81808d97551c019b923065c` |
| [Push original ZIP](evidence/phase4-coastal-ci-1f9b911-push.zip), artifact `15620690467` | 2,549,472 | `816e92a7027ddb515ba6b84822e6d3e2702889983707b3d84b487fa2ae0ddd69` |

The receipt also contains authenticated job metadata, decoded-log hashes, each original archive member's hash and CRC, exact verifier inputs/output, the complete observed pause samples, and the distinct success/failure boundaries. ZIP CRC and extracted byte identity checks passed for both archives.

The follow-up fixture adds bounded, read-only server observations while an actual ferry leg is in progress: original ticket and native fleet identity, native serialized speed/progress, passenger position, current/next native platform and door state, and the already-loaded destination's exit conditions. It retains at most 32 observations, sampled at ten-second intervals plus arrival/assertion boundaries, separately from the strict successful journey receipts. The original passenger observation method and all arrival, identity, position and fare assertions are unchanged. The watchdog still uses its last completed report and never queries the world after timeout. Invalid numeric diagnostic values become a finite identity/tick error record before publication. This adds evidence for the next replay; it does not claim to fix an unproven production cause or complete the failed return trip.
