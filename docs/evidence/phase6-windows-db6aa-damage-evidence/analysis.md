# Windows db6aa: actual combat succeeds, original core custody remains unresolved

## Outcome and scope

The corrected diagnostic reached the real original NPC encounter and failed the unchanged 4,000-tick post-discovery stage-5 bound. Its actual records establish ordinary combat execution and accepted damage events. They identify a different collection failure from the earlier live-target episode: the first watched collection call was blocked by the original pickup delay, then the held original core ItemEntity was observed removed without an escrow lot.

The evidence does **not** identify who removed the item or where its stack went. An ordinary player pickup is a source-supported candidate, because the connected fixture player has the same nearby first/last recorded position and the core has no pickup reservation in the inspected production path. It is not an observed cause. No pickup-delay, polling-cadence, target-priority, authority, actor, clock, or fixture-position correction is justified by this record alone.

This review used only saved Git originals and exact immutable source. No original Actions log/artifact endpoint, native/JVM execution, ref, or launch was used.

## Exact episode

- Source: db6aaabee1934fc55d98aac49adb1dd622af7ea8; tree 2d489db6512298140b879d2de526a0352372420e; original run 47458361666 / job 145477451146.
- Full saved original log: 8e1708d9576e513900d25d30c481a79017ea1e7a, 595,583 bytes, SHA256 1002c614d25541360a64f7bff585d0c5f01fff1f6b3c007f8a634ad7eef1da1d.
- Root's three whole JSON records: c2c0c9f2db647bb0a51e0d951b8c4e0ce6b0afb1. I independently reconstructed and matched every raw span and parsed value against the complete saved log, then added the entire phase-0 terminal record at lines 2360–2428.
- The original log binds the exact checkout and both target/damage diagnostic properties. The native NPC task fails at lines 2430–2490. The unchanged strict verifier subsequently reports “Native NPC acquisition did not pass” at line 2516. Other workflow steps cannot turn this into NPC acceptance.

The literal bundle preserves complete raw timestamped CRLF spans separately from the derived JSON, with byte/SHA256/Git identities. It includes every field of all four records.

## Actual call and event facts

| Observation | Actual recorded value | Interpretation |
|---|---:|---|
| Combat contexts | 3,999; zero scope omissions/throws | The held original body continued through the observed native combat path. |
| Native execute | 86 entries, 86 returns, 86 true | Actual native execute calls completed; cached target metadata is not an execute-argument capture. |
| Native hurt | 315 calls; first 256 captured, 59 omitted | Counts continue after the detailed capture cap. |
| Captured base hurt / outer hurt | 256 returns; 243 true | These are original results, not recomputed permission checks. |
| Captured GodDominion refusals | 0 | This applies to captured calls, not all possible later uncaptured damage. |
| Incoming / Post events | 315 / 298; 59 / 42 detail omissions | Their counters and capture limits are separate. |
| Positive captured Post events | 256 | The observed Post.newDamage scalar sum is 6,506.789255261421, **not a measured health delta**. |
| Watched native escrow ticks | 200; zero uncaptured calls/errors | Entire observed collection cadence fits its 256-call cap. |
| Collection method returns | 1 false, zero true | Later query failures do not enter collectCore. |

The first captured hurt receiver is slrdungeons:first_draft, UUID b04c74f4-5e2f-4d5d-818c-246f6b81e030, at original body tick 2357. The actual DamageSource responsible and direct entities match the held original body. GodDominion returned false, Monster.hurt and the outer hurt returned true, and one Incoming plus one Post event share identical receiver and DamageSource references. The first Post.newDamage is 40.068359375.

The last retained hurt is call 256, at body tick 5404. It also returns true with a positive associated Post event, but its receiver differs from the last cached target. That distinction is retained; it is not forced into a single-target story. Thirteen captured Post events are unmatched to the current hurt scope, and their first/latest records remain separate.

The collection-specific LIVE_TARGET snapshot has captured=false and capture_attempted=false. This does not mean the body had no combat target throughout the episode: the damage observer has actual original combat getter and hurt evidence. It means the watched collection path did not capture a live-target refusal in this episode.

## Exact collection sequence and original guard

The original body is 4f801341-1773-4bfd-a0e6-0035bf2a51c9. The witnessed core ItemEntity is 095159ea-104f-45f2-87cc-9d97b984d907. The native death log's core identity 663cc69a-9297-4010-ae53-df46e91787be is discovery.identity(), not the ItemEntity UUID.

At the first watched native collection tick, body tick 2320:

- The original item is alive and not removed, with recorded item tick 2.
- The original party/session, body identity, discovery and owner checks pass; exactly one original eligible drop is selected.
- The originally read target is “none”; squared distance is 0.037661857529422714.
- collectCore is actually entered for that same item.
- Its original pickup-delay predicate returns true, and collectCore returns false. Later short-circuited operands are not invented.
- Neither the actual commerce object nor the fixture commerce object contains the original lot.

At the last retained watched tick, body tick 6300:

- The same held item has recorded item tick 10, is removed, and is not alive.
- The actual filtered query returns zero eligible drops. No target predicate or collectCore entry is reached in this call.
- There is still no original lot or authentic core in the observed escrow state.

The item tick of 10 is a later read from the held object. It is not a captured removal time, reason, stack transfer, or actor identity. The first/last records do not reveal the first transition to removed.

Production NpcAegisEscrow 147–169 preserves the pickup-delay refusal before custody creation. Its only successful collection path empties/discards the item and then writes the lot and returns true. The captured one false return, zero true returns and absent lot give no evidence of successful collection through that watched path.

## Fixture and pickup boundary

The current NPC fixture is 986d661a0b758f5a9c7f1a160f7838e8338827db. Its one-time original-body target-clear/teleport remains inside originalDrop==null. Phase 0 subsequently waits for the real commerce lot; it neither calls playerTouch nor repeatedly teleports/clears the body.

The base God fixture has an explicit playerTouch operation at lines 742–759, but the NPC fixture overrides afterDrops. The base stage-5 dispatch is virtual and reaches that NPC override. Therefore the base fixture's explicit pickup cannot be treated as an executed call in this NPC failure.

NativeAegisDiscovery creates an ordinary ItemEntity, calls setDefaultPickUpDelay, and adds custom NPC_DROP provenance. The inspected creation path does not set a native pickup owner/target reservation. ArtifactContent registers the core as an ordinary Item. The custom finder/party proof authenticates NPC escrow; it is not itself an inventory-pickup reservation. UniqueAegisService checks the finder later when awakening. This is a bounded statement about the inspected paths, not a global proof that no other mod has any pickup hook.

The actual production NPC collection callback runs when the original body's tickCount is divisible by 20. That cadence and the first delay refusal make a transition between visits plausible. I did not recover the pinned ItemEntity pickup/removal method body and do not assert a numeric native default delay or exact pickup radius from general Minecraft knowledge.

The full phase-0 record shows 3,999 missing_core_lot waits, no portal-query or return-movement branch, core_pickup_tick=0, and the same held player position at the first and last snapshots: [4030.8235626849437,97.75,4015.4534347537538]. The original item's first and last held positions are nearby. The source establishes a real connected player whose complete native tick runs. These facts make player pickup a candidate explanation, not proof.

Crucially, the fixture assertion requiring player inventory count zero is **after** the core==null early return. That assertion is never reached in this failed phase. Its presence in source cannot be reported as an observed empty player inventory. issued=false likewise concerns awakening issuance, not physical possession of the unawakened core.

The terminal snapshot is emitted before the original bound throws and before fixture cleanup. The later cleanup's originalDrops.discard loop does not explain a removed state already captured in this terminal report.

## Precise missing observation and next action

The complete saved job log contains the exact ItemEntity UUID only at lines 2215, 2294 and 2373, all in these records. It contains no direct original-item removal reason, pickup recipient, or original-token inventory transition.

The next justified diagnostic is a bounded passive observation of the **same already-held original ItemEntity's actual removal/custody transition**. Its required facts are the original operation/callback, actual removal reason or pickup receiver argument, original item/body/player identity relationships, and a bounded caller record. If pickup occurs, the existing native pickup operation's actual result and resulting original-stack recipient should be retained without substituting or re-running it. If no pickup occurs, the actual removal callback/reason must remain distinguishable from pickup.

Exact pinned operation/event ABI must be established before implementing that hook. The existing held-item reference supplies scope; no extra entity/world/authority search is needed. This review does not prescribe a behavior fix or a new native run. It does not authorize changing delay, polling frequency, pickup ownership, target priority, health, actors, or bounds.

The evidence now resolves the earlier “no attack versus refusal” gap within its explicit capture limits. It leaves one narrower custody gap: who or what removed the original ground item before NPC escrow obtained it.
