# Manhwa immersion finalization and native raid handoff

**Status: design boundary documented; release acceptance open.**
This checkpoint does not claim autonomous procedural NPC dungeon admission, optional TaCZ gameplay, or Test Studio activation. It does not change the frozen production candidate.

## Exact verified source

- Frozen PR #139 head: `291dbfaac7209d9a0e5bd954c28c72776aac979b`.
- Source tree: `dc3c2c1f5b9c51cc62f660d87aa5a1ce18462387`.
- Actual PR checkout: `5788218cd2bece1599814568fff0bb5d138ff3a1`, independently checked via GitHub commit tree to be identical.
- [Build and native results](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47034579432/job/144007541269): 380 Python tests passed; 485 Java unit tests, 524 native GameTests, 325 Society-absent GameTests, all without failures or skips in their reported integration/unit summaries; required native Society coverage 89/89. This is baseline runtime without optional TaCZ.
- [Rendered client](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47034579432/job/144007541757): job completed successfully.
- [Compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47034579244) and [delivery](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47034579240): passed.
- [Optional native TaCZ trial](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47034574309): queued at this checkpoint. Remaining city and transport lanes are not certified by the core build.
- No dependency promotion, merge, release, local installation, or full gameplay certification.

## Confirmed native ownership boundary

The [hash-verified collector ABI audit](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47035967287/job/144012112976) completed with no missing/ambiguous required classes. It inspected pinned SLR, Hunter Society and Dungeon Expansion binaries, not substituted stubs. The receipt is ABI/call-reference evidence only.

| Native boundary | Actual evidence | Consequence |
| --- | --- | --- |
| DatapackDungeonGateHandler | Native entry, preparation, arrival and recovery receive ServerPlayer | Cannot directly send a managed HunterEntity through the player path. |
| DungeonRuntimeGenerator | Generate accepts a collection of ServerPlayer and registers UUIDs from that collection | Empty collection behavior and NPC-only generation have not been demonstrated. |
| DungeonEncounterRuntime.playerEntered | Reads ServerLevel.players and real participant UUID/position | An NPC participant UUID alone does not activate native encounters. |
| DungeonEncounterRuntime.activeInstanceParticipants | Resolves participants via server PlayerList and their native instance data | Adding NPCs to the set alone cannot establish active participation or completion. |
| GateWorldRuntime.tryStartNpcRaid / resolveNpcRaid | Native roster selection, occupancy, raid duration, economic costs, progression/clear settlement; no procedural generation/physical encounter calls in these methods | Existing unobserved raids are simulation, not proof of actual physical dungeon combat. |
| GateEntryManager.spawnRaidHelpers / finishRaid | Native physical helper creation follows an actual ServerPlayer; settlement follows native observed raid completion | Existing helper and player rewards must remain untouched. |

Phase 3.16.10 already owns the advanced raid physical/offscreen handoff and settlement design (PR #55 and its current advanced-raid checkpoints). Its existing NativeRaidInstance uses a real confirmed player instance, and is not an NPC-only admission owner. Implement the missing autonomous instance lifecycle there, not as another independent Gun Mod raid simulator.

## Final design: collector and industrial handoff

1. One authoritative native raid identity, native guild claim, original gate UUID, and current physical/offscreen owner. Keep noncombat collectors out of combat roster selection. No double daily simulation or duplicate native settlement.
2. The raid owner must expose a genuine **physical cleared-instance work window**: instance identity and dimension, unique current claim, admitted actual worker profile/body identity, loaded safe room access, and proven completion. The opening and closing of the window must be owned by the same raid lifecycle. Explicitly reject ordinary player parties, mixed/unknown ownership, stale claims, absent bodies and active encounters.
3. For NPC-only procedural raids, first implement and verify native generation/admission, NPC encounter activation, native death/completion, return/retirement and persisted physical/offscreen transition. Do not impersonate a player, force native completion, fabricate UUID membership or generate rewards from an unobserved simulated clear.
4. An admitted licensed collector uses existing local movement to obtain eligible actual original native drops only after that work window opens. Native encounter proof, exact item components/count and unique source receipt stay authoritative. No new reward chest, spawned stock or second inventory owner.
5. Record an actual collection receipt only after the existing escrow accepts the original item. Return with the existing native raid/transport owner; preserve original stock if access is revoked or the work window closes. Reuse existing guild warehouse, native mining, porters, paid freight, market, and industrial work. Never route player-owned materials into the autonomous market.
6. Existing industrial production requires a real reachable crafting table in a commissioned public workshop and an actual work receipt. Basic native facing/hand animation meets the initial simple-work-presentation design; separate custom motion assets are visual polish, not evidence of new production or a prerequisite for the ledger transaction. Verify rendering with the actual avatar/animation stack.

## Final design: conventional duty equipment

Retain the implemented police/military roles and existing public duty authority, uniforms, infrastructure, evacuation and gate response. Keep the optional native mod candidate isolated until release acceptance. Existing exact warehouse ownership and paid NPC wallets are the stock owners; temporary physical views do not own another item. Finite native supply stock must be purchased, consumed and reconciled through the existing native inventory and persisted owner. A depleted supply or unavailable dependency leaves no artificial replacement. Maintain the existing in-game magical-beast immunity, protected-world and ordinary-target distinctions. No extra independent equipment economy or competing combat engine.

## Mandatory acceptance before calling the full request finished

| Acceptance case | Required result |
| --- | --- |
| Baseline exact-tree build/native/absence/client | Current core jobs passed as recorded above; complete remaining city/transport jobs. |
| Optional dependency | Actual pinned candidate links and passes the complete native trial; report exact tree and binary hash. |
| Finite duty stock | Funded native acquisition and actual native consumption conserve stock and gold across ordinary save/reopen, absence, revocation, removal and exhaustion. Existing inventory/gear must be preserved. Do not treat direct test extraction alone as native replenishment acceptance. |
| Autonomous physical raid | Real NPC-only native dungeon creation/admission, native encounter activation/death and completion without a synthetic player or duplicate settlement. |
| Collector handoff | Actual admitted collector enters only its cleared native guild instance, transfers one genuine original eligible drop once, returns or retires through the same raid owner. No player or foreign guild reward changes. |
| Interrupted work | Save/reopen, offscreen handoff, worker absence, death, changed claim and full warehouse preserve exactly one authoritative owner; no false work/reward. |
| Workshop | Existing generated furnished workshop, exact input/output, one professional receipt, paid ownership and rendered basic work presentation; additional custom motion is optional polish. |
| Release | Full combined-tree reconciliation and required reports, normal dependency/release approval, publication and actual Test Studio activation. |

The Gun Mod's source implementation is substantially complete; the two remaining cross-cutting gameplay owners are actual native finite-supply use and native NPC-only physical raid admission. Retain all tests and keep the current verified candidate frozen until its remaining runs conclude. This is an implementation contract and handoff, not completed code for the unsupported native lifecycle.
