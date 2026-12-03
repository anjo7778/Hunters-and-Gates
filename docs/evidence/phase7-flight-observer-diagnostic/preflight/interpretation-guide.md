# Interpreting the PR187 flight observer

Scope: a reading guide, not a diagnosis or a proposed behavior change. The diagnostic is remote head `eb8efeee8b9c4f7905df537af37c36129d181af3`, merge `ffedc14ef9127ca6a8a55aeda02e33a4f24bcf4f`, tree `4c8248b33fedaa1ec199fab9203602574f8458ee`. Its authenticated production reference is `325831dc42f04978855347aed131f55f88fccbf6` / `fd144fd78bdcce226f7992bcd5d79e3aba5b5729`, tree `76e7cfc3dba3dd9cc89ae181026912eeff55aa6f`.

## Establish a usable reading

Use the complete `Native flight boarding diagnostic` log stream for each journey/sample; `result.json` retains only the last 16. Check observation errors and truncation before treating absence as evidence. Require the expected binding (player, ticket, dimension, leg, endpoints, route and, for charter, aircraft), `ticket_binding_matches`, and a unique native client registration. Keep native IDs as decimal strings or signed 64-bit integers; JavaScript numbers cannot represent these IDs exactly.

The server snapshot lies between `client_at_request` and `client_at_completion`. `queue_to_completion_millis` measures that observer interval. They are not simultaneous network acknowledgements.

## Clock domains and units

| Field | Meaning |
|---|---|
| `recorded_at` | UTC wall time, for matching logs only. |
| `server_tick`, client `tick` | Minecraft level game ticks. Compare deltas within one clock; client level time may lag server time. |
| `transport_cycle`, ticket `departure_cycle` | Ledger game seconds: `floor(overworld gameTime / 20)`. These determine ticket eligibility, not aircraft ETA. |
| `native_millis` | Native simulator millisecond coordinate. The addon invokes one 50 ms native quantum per Minecraft-owned simulator tick; it does not catch up wall time. Use deltas, not UTC interpretation. |
| `game_millis_per_day`, `repeat_millis`, `circuit_millis`, dwell/cooldown fields | Native simulation milliseconds. Use the recorded day length and repeat period; do not assume a 24-hour real-time timetable. |
| `railProgress`, path start/end distances | Distance in native block/metre units along this vehicle's path, not world X/Z. Depot return resets progress. |
| `speed` | Blocks/metres per native millisecond: multiply by 1,000 for blocks/s or by 3,600 for km/h. `moving` is simply native `speed != 0`. |
| `nextStoppingIndexAto`, `nextStoppingIndexManual`, `departureIndex` | Indices, not distances or times. In the depot, native code resets both stopping indices to 0 and departure index/time to -1. |
| `lastMovementMillis`, `deviation` | The former is a native clock stamp also refreshed during startup and open-door dwell; it is not strictly the last physical movement. Deviation is signed, circular timetable lateness in native ms, not wall-time delay. |

## Departure semantics

For the finite, non-real-time configuration, `repeat_millis = game_millis_per_day * repeat_departures`. Native timetable generation chooses `repeat_departures = ceil(max siding journey time / game_millis_per_day)`, with 1 for an empty/zero-duration case. The stored `departures` are native schedule slot coordinates, repeated by that period; they are not intervals between departures.

For current native time `N`, first stored slot `d0`, and positive period `R`, the pinned matching code uses `K = trunc((N - d0) / R) * R` and tests each `di + K`. Java integer division truncates toward zero. `Simulator.matchMillis` recognizes a slot crossed between the prior native tick and current native tick, using its 86,400,000 ms circular comparison. The observer does not include the prior native tick, so two-second samples cannot prove the exact dispatch tick.

`sidingDepartureTime` stores the selected **base slot `di`**, not `di + K` or wall time; `departureIndex` points into that siding's departures array. Native `addDeparture` allocates only available vehicle return slots and marks a used slot busy until `departure + circuit time`. Configured frequency therefore need not equal evenly spaced realized departures. A depot departure is also not a guaranteed open-door arrival at this ticket's origin: hidden repositioning and prior public stops can precede it.

## Distinguish the five cases

| Candidate explanation | Evidence needed, and limit |
|---|---|
| No generated/live fleet | Separate absent plan, missing generated depot IDs, missing referenced sidings, and empty siding vehicle lists. `generated_airplane_depots[].native_present`, `depots`, `sidings`, `fleet` identify which layer is absent. One snapshot establishes absence then, not its cause or a generation failure. Pinned `Vehicle.isValid()` always returns true; use actual path/configuration and continuity too. |
| Schedule gap | With all relevant aircraft actually in depots (`on_route=false`, departure index/time -1), compare native time against the repeated recorded slots. A gap between slots supports scheduled waiting. If aircraft are already on route, depot slots alone cannot predict their next origin stop; inspect their progression and route sequence. A missed slot plus no movement needs further explanation, not a timetable-gap label. |
| Route/stop mismatch | Compare the bound origin/destination/native route against generated platform matches, each native route's ordered platform list, and vehicle `current_platform`/`next_platform`. Original boarding accepts the native route in **either** `current_route` or `next_route`. A hidden connector is legitimate repositioning; it does not itself prove misconfiguration. Charter requires its exact purchased native aircraft ID. |
| Stuck aircraft | Track the **same vehicle ID and siding** across advancing `native_millis`. Sustained identical progress/path segment with zero speed establishes native nonmovement; compare dwell, cooldowns and deviation before calling it abnormal. Open-door or schedule-correcting dwell is normal. `lastMovementMillis` alone is insufficient. These fields do not identify a particular blocking signal/vehicle, because the probe deliberately does not invoke reservation or collision methods. |
| Server/client visibility mismatch | Match the same aircraft ID against server `airplane_visibility` and both client snapshots over several samples. `existing` is the server's previous processed view; `pending_updates` and `kept` are transient send-cycle sets and are cleared by native `sendUpdates`. None is a client acknowledgement. Persistent server-visible/client-absent identity is a delivery discrepancy to investigate; one pending update or one frame is not proof. If server view excludes it, inspect registered client position/radius and native path bounds first. Absence from a truncated client ID list is inconclusive. |

`head_available=false` is intentional: the native head getter can refresh path caches and consume shared RNG. The recorded segment endpoints and distance progress are existing native values; they are neither an observed head coordinate nor the complete native visibility bounds (which can include tail-spanned segments and depot/rider fallbacks).

The observer does not set a new waiting allowance. Interpret every outcome under the original 240-second flight step and 45/48/60-minute fixture/process/job bounds.

## Primary evidence used

- Pinned MTR `4.1.0-beta.2+1.21.1` jar SHA-256: `ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa`.
- `/tmp/phase7-forge-flight-mtr-core.javap`: `Siding.startGeneratingDepartures`, `addDeparture`, `getJourneyTime`, `getRepeatInterval`, `matchDeparture`; `Depot.generatePlatformDirectionsAndWriteDeparturesToSidings`, `getRepeatDeparturesForJourneyTime`; `Vehicle.startUp`, `simulateInDepot`, `simulateStopped`, `simulateMoving`, `updateDeviation`, and native visibility.
- `/tmp/phase7-flight-timetable-purity.javap`: `Utilities.circularDifference`, `Simulator.matchMillis`, game-day conversion and repeat clock getters.
- `/tmp/phase7-flight-client-view.javap`: `Client.update`, `process`, `sendUpdates`.
- `/tmp/phase7-flight-PathData.javap`: raw distance/endpoint getters and the excluded cache-refreshing position getter.
- Immutable production source: `MtrServerClockMixin`, `TransportService.clock`, `RailInfrastructureServer.configure`, `NativeServiceSequencer`, and original `RenderedModernTransitJourneys.walkIntoVehicle`.

Prepared by read-only source/bytecode inspection. No test, game, ref or production change was made for this guide.
