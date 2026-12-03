# Interpreting the frozen road ticking observer

## Source and scope

This guide applies to observer commit `9bfda3f7bd5cfe1824ef7e5d8cdf798b3e0fc35f`, helper SHA256 `87fbcafc8df570744a3cca98ce5b3f7103d07884cacc081293058c72ab69e89a`, and road fixture SHA256 `f68a44ce9edfb27df12ff44aa9c924416057f5d7370f3721c603ff9c596c6a10`. The isolated workflow is local commit `671e32958f4a813857c69c7865697fe338367453`, tree `95e8c6a601d7d0b87222218ee6458bdbffc2c82d`. All production and original fixture lines are authenticated against frozen head `c06c855fe504dd147797d0734e96931e8edc6443`, original CI merge `0af83d5b4d257212cba9ea43060d36f7b6908955`, tree `d2b95aa9ea7d647999abc0ed5baaa5ddb59e1782` before applying the observation-only patch.

The upcoming full normal diagnostic retains the original seed 24, complete itinerary, 45-minute fixture, 240-second ordinary steps, 48-minute process and 60-minute job. This guide reports no new gameplay result, acceptance, cause or repair.

## Reading a series correctly

The original server-owned road observer runs after each existing 100-world-tick diagnostic interval. Full history appears as `Native road ticking <journey>: observation=<JSON>` in original logs; `native_journey_observations.<journey>_road_ticking` in result.json retains only the latest snapshot. Pair each new row with the adjacent original `Native road journey` row using journey, world tick and body identity. Preserve complete logs and original long identifiers.

`world_tick` is native level game time. `body.tick_count` is the actual Java entity counter, not route progress or wall time. `recorded_at` is a UTC wall timestamp. The helper records tick-rate fields, but does not measure CPU, scheduling latency, packet cadence or client frames. Compare repeated samples at increasing native world ticks and keep wall intervals separately. Native `ServerLevel.tickNonPassenger` increments the entity counter before the NeoForge Pre event and before `AutomobileEntity.tick`; ordinary event cancellation, braking or an early return inside AutomobileEntity.tick therefore cannot explain an unchanged counter for the same object.

First verify the sample is usable: no `observation_error`; expected dimension and UUID; `same_body_as_boarded`, `same_as_loaded_uuid_lookup`, `same_level_as_player` and `player_parent_is_body` true. Object-reference comparisons are stronger than diagnostic identity hashes, which can collide. Missing fields after an observation error are unknown. Future completions can race the 25 sequential reads, so the holder collection is not an atomic global snapshot.

## Native gates and unresolved questions

| Observed combination, sustained where applicable | What the data establishes | What remains unresolved |
| --- | --- | --- |
| Same original object and position; body counter fixed while world ticks advance | The same body is not advancing through its ordinary counter-increment path over the observed interval. | Which upstream scheduler/lifecycle gate prevented entry; neither driver stop flags nor speed alone supplies that answer. |
| Identity-reference checks false, or body removed / not added to the level | The object/lifecycle premise differs from the ordinary original-body ride. | Replacement, unload/reload, removal owner and exact timing; a stable UUID or identity hash alone is insufficient. |
| `tick_list_has_exact_body=false`, with no exact body in an active iteration | This exact object is absent from the recorded active tick list. | Why membership was lost. If `iterated_list_has_exact_body=true`, an existing iteration may still contain it; a single active-map reading does not describe the whole current pass. |
| `distance_entity_ticking_range=false` | The native distance-manager guard for the body's current chunk is false at observation time. This guard is directly checked before ordinary nonpassenger ticking. | Why the ticking-ticket range is absent; nearby loaded blocks or a true client tracking-view predicate do not prove ticking tickets. |
| Distance range true, `position_entity_ticking=false` | The position fails the entity manager's current chunk-ticking condition. The combined native method is entity-manager `canPositionTick` AND distance range. | The specific lifecycle transition or readiness dependency; inspect cached section visibility and holder futures next. |
| Body callback is the expected native type; cached section differs from current block-position section | Native callback bookkeeping and the body's current section disagree in that snapshot. | Which move/update failed or when; persistent disagreement is stronger evidence than one transition sample. |
| Callback section matches, visibility is not `TICKING`, exact tick-list membership absent, and body entity-ticking future pending | The body is in a section that is not currently tick-enabled while native readiness is unfinished. | The producer blocking readiness, its CPU/wall cost, or whether this condition persists until movement resumes. |
| Requested full status is `ENTITY_TICKING`, center full future succeeds, entity-ticking future is pending; one or more radius-two neighbors have unfinished FULL futures | Native entity-ticking preparation can still be waiting for its 5×5 FULL footprint. Pinned `prepareEntityTickingChunk` explicitly depends on radius-two FULL readiness. | A causal dependency trace is not recorded; one cached pending future is not proof of a deadlock or CPU bottleneck. |
| All 25 visible FULL futures succeed but center entity-ticking future remains pending | The sampled cached state has not completed entity-ticking preparation despite observed FULL success. | Pending main-thread continuation, a transition between reads, replacement holders or other native scheduling. Do not call this impossible or force completion. |
| Current player section differs persistently from `player_cached_section` | Server actual player position and the section last registered by `ChunkMap.move` differ. | Packet receipt/cadence, client own-chunk availability, pending native tasks or which update is missing. If pending teleport ack is true, the normal move-player handler currently has a native early guard. |
| Player tracking center follows the actual player, and `player_tracking_view_contains_vehicle=true`, while cached player section differs | Render/send tracking and distance-manager player tracking have diverged in the snapshot. Pinned `ChunkMap.tick` updates the view independently; `ChunkMap.move` updates player distance membership. | Whether client chunks have actually arrived or the ticket map reflects the cached section. View containment is not a client delivery receipt. |
| Body is itself a passenger and a parent chain exists | The normal body tick path may be delegated to an upstream vehicle's passenger traversal. | Valid reciprocal parent membership and complete parent scheduling. The helper bounds the chain at four and does not enumerate every parent's passengers. Honor `parent_chain_truncated`. |
| Tick rate is frozen or not running normally, but the original Player is an actual direct passenger of the body | A global frozen flag alone does not explain this body being frozen: pinned `isEntityFrozen` exempts entities carrying a player. | Any different passenger topology outside the recorded bounds, or other native gates. `controller=null` does not remove the passenger exemption. |
| All visible gate fields look eligible, identity intact, parent chain empty, counter still fixed repeatedly | This snapshot set has not identified the blocking guard. | Native iteration timing, lifecycle transitions between samples, a mod hook outside the inspected path, or unrecorded state. Preserve the unresolved finding; do not equate it with a physics/driver defect. |
| Body counter advances while position stays fixed | Native counter entry is occurring. Inspect the original driver/signal/input/collision records for the motion-specific condition. | The counter alone does not prove the entire physics tick ran, since Pre can cancel after the increment. |

`player_tick_list_has_exact_body` is named in the helper but checks the **player object's** exact membership, not automobile membership. A native Player passenger has special handling in `tickPassenger`; do not use that field as a substitute for `tick_list_has_exact_body` or as a universal passenger eligibility rule.

## Future and section vocabulary

`ticket_requested_full_status`, `ticket_level`, `old_ticket_level` and `queue_level` describe requested/native scheduling state. They are not completed chunk readiness. `entities_loaded` describes native entity-data loading, separately from FULL block terrain and ticking eligibility. `body_cached_section_visibility` is the currently cached native section status; it is not a rendered visibility test.

Future states have deliberately limited meaning:

- `success`: completed `ChunkResult` success at the instant read.
- `pending`: not done at the instant read; no wait or producer invocation occurred.
- `unloaded_or_error`: completed non-success result; the observer intentionally does not invoke the native error supplier. This includes legitimate unloaded sentinels and cannot be called an exception without separate evidence.
- `exceptional` / `cancelled`: the cached CompletableFuture itself reports that state.
- `absent` / `completed_null`: no cached future, or a completed null value; neither may be silently counted as ready.

The generation map is capped at 16 existing states per holder. The footprint is exactly 25 existing visible-holder slots. `holder_present=false` is absence from that visible map at observation time, not proof that no updating holder or queued work exists elsewhere. Check `generation_states_truncated` before claiming all generation stages were inspected. Holder identity hashes are only hints when comparing transitions.

## What remains deliberately unobserved

The minimal helper has no new client polling loop. It does not capture client own-chunk existence, client player tick count, camera identity, or individual inbound/outbound movement packets. Pinned LocalPlayer.tick sends Rot and input packets for noncontrolling passengers only when its own client chunk exists; server move-player then calls ChunkMap.move after the pending teleport guard. That source path supplies a question to resolve only if the new server snapshots show a discrepancy; it is not evidence that such a discrepancy occurred.

The diagnostic must not call native tick/move/positionRider, request a chunk, wait/join a future, add tickets, change controller/input, force departures or change time. Future observations should identify an actual gate and correlate its natural transition with original movement resuming before any production correction is proposed.

## Original recurrence boundary

The old fd144 run already contains the exact bus plateau at `(-808.7801602489901,72,-447.73497230995764)`, body counter 220, with clear driver/signal fields: three retained rows span 200 world ticks and 9.9961792 seconds. Current 0af has 17 rows at that same coordinate/counter spanning 1616 world ticks and 80.800118 seconds. The last retained bus body and passenger positions also match exactly between runs and share chunk (-54,-22). Earlier original rows lack the new scheduling fields. This recurrence does not identify a newly introduced production cause.

The exact source and bytecode provenance are in `passenger-tracking-review.json`; all 189 old/current original road rows and bounded counter groups are in `native-counter-plateau-comparison.json`. Relevant native methods are `ServerLevel.tickNonPassenger`, its entity tick lambda, `tickPassenger`, `isPositionEntityTicking`; `TickRateManager.isEntityFrozen`; `ChunkMap.move`, `tick`, `prepareEntityTickingChunk`; and `LocalPlayer.tick` / `ServerGamePacketListenerImpl.handleMovePlayer`.
