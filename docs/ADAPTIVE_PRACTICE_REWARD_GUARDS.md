# Adaptive Practice v1: native reward boundaries and qualification plan

## Review state

This is Stage 3 of the isolated ME-03 Adaptive practice implementation. The only affected definition is `huntersgates:adaptive_practice_v1`. The Stage 1 model and Stage 2 carrier, resources, and entry sources retain every frozen handoff hash. This stage adds reward denials and prospective Society operation restrictions; it does not add a time owner, world adoption, account progression owner, mining reserve, completion setter, or replacement raid.

The first isolated Java 21 compilation passed with a 256 MiB heap. All 50 JVM cases passed without skips or aborts: the frozen 36 cases, five body exclusion cases, and nine native session exclusion cases. All 42 Java/resource input hashes were verified before and after the compile and run. These results verify compilation and value rules. They do **not** qualify mixin matching, actual native admission, paid transactions, real encounters, or native world restart.

The mixins remain unregistered. The new profile resources and event subscribers must not be released separately from their complete admission and reward guards. No main repository files or existing mixin lists were changed by this stage.

## Original death ordering

In pinned Solo Leveling Reawakening 1.3.3, `DungeonEncounterRuntime.onLivingDeath` removes the actual mob UUID from its encounter before later death and reward consumers finish. An exclusion that requires membership in the current tracked set would therefore stop protecting a genuine practice body at the exact point where it matters.

The new hook chains the actual `activate -> EncounterState.trackMob` call and observes a successful return. It verifies the original canonical Instance and Encounter, exact body UUID and native tags, original Vindicator type, current native entity lookup, and the executing `activate` frame. Only then does it attach a bounded practice denial to that original body. The denial records the body and Instance UUIDs, this exact dungeon/dimension, immutable profile fingerprint, and version. It also sets the existing mastery farming exclusion on that body. Neither field authorizes entry, creates a spawn, changes native ownership, grants a reward, or changes combat statistics.

Later reward checks can recognize that exact body after native untracking, entity reload, or Instance pruning. Copying its field onto another body does not match the recipient UUID. The native death event itself is not cancelled. Native wave completion, later waves, boss completion, portal creation, arrival, exit, cleanup, and pruning remain active.

## Narrow reward producer map

| Original producer | Practice-specific change | Original work retained |
| --- | --- | --- |
| `XPGainProcedure.execute` | Do not award player XP from an exact practice victim | Other deaths and the original combat/death event |
| `ShadowExperienceManager.targetXpPool` | Return zero for an exact practice victim; the authored XP-zero pool alone is insufficient because the native manager has a floor | Contribution settlement and cleanup for every target |
| `ShadowMonarchXpProcedure.onEntityDeath` | Skip only its mana-stone collection call for a practice victim | Its preceding contribution settlement and all nonpractice drops |
| Legacy `XPGainTShadowProcedure.execute` | Exclude the exact practice victim | Its native table and all other victim behavior |
| Native `LivingDropsEvent` and `LivingExperienceDropEvent` | Clear practice drops and set practice vanilla experience to zero | Native death and nonpractice drops/experience |
| `DailyQuestObjectiveManager` progress methods | Practice cannot add threat, mining, or distance progress | Native movement anchor updates, timers, already-earned completion checks, and all nonpractice progress; the preserved anchor prevents exit distance backfill |
| `UrgentQuestManager.onPlayerTick` | Do not offer a new urgent quest while the actual player is bound to practice | Existing quest timeouts and failure behavior |
| `UrgentQuestManager.onLivingDeath` | A practice monster cannot settle an urgent quest | Real player death and unrelated quest events |
| `DungeonEncounterRuntime.completeInstance` | Its exact Cartenon offer/completion call returns false for the enclosing practice Instance | Actual native completion, exit position, return portal reconciliation/spawn, highlights and encounter cleanup |
| Native boss compatibility setter | Do not set campaign `BossKilled` from practice | Ordinary Instance completion and nonpractice compatibility behavior |
| `DungeonDimensionPlayerLeavesDimensionProcedure.recordStoryDungeonClear` | The exact practice Instance does not award a story dungeon clear | Native saved return anchor, capability resets, gate close, removal and pruning |
| `ServerPlayer.awardKillScore` | Skip only `KilledTrigger.trigger` for a practice victim | Factual native kill statistics and scoreboard updates |
| `PowerMasteryEvents.outcome` | Neither an actual practice participant nor practice target supplies mastery evidence, including recovery of a pre-entry wound while inside | Paid abilities, health, hunger, mana, cooldowns, ordinary useful outcomes and existing farming evidence rules |

The pinned `GuildBossKillProcedure` already returns before XP or guild clear awards for `slr_dungeon_spawned` bodies. The authored Vindicator is outside the original special boss/Job Change/Arise/upper-deposit allowlists. Those allowlists are unchanged. The actual private System archive may retain a factual practice clear once; the original hidden objective allowlist still prevents that new ID from becoming a campaign reward.

Original paid combat effects that happen on a kill remain paid combat effects. This adapter does not erase their native costs or effects. It does not mint compensating rewards, refund successful practice entry, provide hospital treatment, or normalize an injured entrant.

## Optional Society settlement

The pinned Society 1.0.11 `finishRaid` method performs several independent duties. Its solo permit settlement, helper cleanup, successful-clear reputation, career recording, NPC observed outcomes, occupancy changes, reservation releases, bypass token cleanup, and `hs_active_gate*` removal are not one interchangeable award operation.

Practice excludes exactly two player progress producers inside this method:

1. The call to `reputationForGateClear` returns zero for this exact practice session. The native positive-points branch therefore emits neither reputation nor a false award message.
2. The call to `RankerCareerManager.recordGateClear` is skipped for that same session. This prevents its native career/solo-party counters and the existing Civic observer from treating practice as an earned clear.

The full original `finishRaid` continues. There is no whole-method cancellation. The shared-contact, public-contract, and `HunterLifeSimulation.recordRaidProfiles` branches require native helpers, which practice refuses before reservation. Existing NPC deployment and independent raid outcomes remain original; new practice participation in those operations is prevented at admission instead.

### One exact native entry witness

The original `confirmActiveEntry` writes `hs_active_gate_entered` and the actual `hs_active_gate_entered_at`. Its fresh-entry branch then calls `commitFreshRaidEntry`, which allocates a random native `hs_active_gate_party_id`. The Stage 3 observer runs only after that actual confirmation returns and verifies the canonical player, original gate, current bound frozen Instance, actual native roster and empty helper list.

Its optional saved denial binds all of:

- Player UUID.
- Gate UUID.
- Frozen Instance UUID.
- The original party/session UUID.
- Original `hs_active_gate_started` and `hs_active_gate_entered_at` timestamps.
- Exact practice dungeon, dimension, immutable fingerprint, and version.

At settlement, every current native session field must still match. A different current player Instance, different gate binding, or different live gate Instance also refuses a match. The witness is not a player-wide or gate-wide blacklist. Its native party UUID prevents a later admission in the same gate, even at the same timestamps, from borrowing the old exclusion.

The witness can outlive native Instance pruning long enough for Society's ordinary later settlement. After successful original `finishRaid` or `abandonInterruptedSession`, only the exact captured tag is retired, and only after the native session no longer matches. An exception retains the witness. A nested newly confirmed session cannot be removed by an outer cleanup. Unknown or malformed receipt bytes are not silently rewritten. The original login and logout owners call `abandonInterruptedSession`; no new reconnect authority or catch-up path is introduced.

## New NPC and economic admissions

The original `GateOperationsManager.claim` and `claimForNpc` debit a real treasury and create an abstract rank-based mining reserve. A loot-free arena does not by itself prevent that economic path. Practice therefore refuses these exact new admission calls before their native payment/reservation work, as well as explicit guild `deploy` and the original guild/independent autonomous candidate predicates. Recall, existing extraction, transfer, release, return casualties, and settlement are unchanged.

An unbound manual native gate can already have a paid operation before selection. A separate exact-ID guard at native `DatapackDungeonGateHandler.bind` refuses practice when the original gate has ownership, a retained mining operation, an active raid, an occupied/reserved/interacted state, an Expansion reservation, or a guild deployment. It reads the original ownership flag and SavedData record directly because native `isOwnedGate` also synchronizes fields. This refusal leaves the existing operation and its native identity intact. Selecting another ordinary dungeon retains native behavior.

## Stage 2 review note: native level normalization

The pinned `DungeonLevelHelper.playerLevel` routes its value through the original private `finiteNonNegative(double)`: finite input becomes `Math.max(0D, value)`, and nonfinite input becomes positive zero. Negative values and negative zero also become positive zero. Consequently the suggested malformed-input exception path does not arise from that original level producer. An observed change from a previous nonzero level to normalized zero already invalidates the old offer. No additional Stage 2 normalization, exception swallowing, or hypothetical regression was added for this path.

## Concrete native acceptance plan

The next change is test source and append-only registration after this review. It must use the pinned original owners; these are planned gates, not completed evidence.

### Connected manual journey and actual rewards

Use the existing bounded capital-region fixture and its original native D dimension setup. Log in a survival `TestHunters` player using the real player login lifecycle, register its real connection for ordinary `ServerGamePacketListenerImpl` ticks, and acknowledge only teleport packets actually sent by that listener. Do not invoke player ticks manually. Use `DATAPACK_GATE.create`, native `initializeSpawn(COMMAND)`, and public `bindSelection` for the explicit profile. No generator call or instance/encounter setter creates the positive result.

The player uses the actual self `huntertrial consent` command and the original gate interaction/entry action. Record gold and native permit state before admission and confirmation. Wait for the actual five-tick queued generator, one canonical native Instance, exact frozen inputs, real participant binding, and original return anchor. Enter the authored trigger and allow the original runtime to produce both waves. Defeat the exact original bodies with actual `Player.attack`; controlled entrant prerequisites may be prepared before measurement, but monster health, AI, level, spawn, tracking, completion and death must not be replaced.

Passive native spawn/damage/death observers must prove the three actual body identities and the original producer frames. The result must show zero native/vanilla/shadow XP, loot and mana-stone rewards, new daily/urgent progress, mastery awards, Cartenon/story progress, campaign compatibility, career counters, Civic clears and reputation. A factual native clear/archive may remain. The native return portal must restore the saved anchor, remove the participant, settle the paid session, retire its exclusion, close the gate and prune the same completed Instance. Later real nonpractice combat and an ordinary native clear by the same player must still earn their original eligible rewards.

### Actual party consent and delayed refusal

Create the real original SLR party through `PartyService.handleAction`: `create` with `Name`, `request_join` with `PartyId`, and leader `accept_request` with `PlayerId`. This is distinct from the optional Society gate lobby; writing a shared capability string is not proof of a native party. Use two canonical connected players with distinct original input levels.

One participant's consent must not admit the other. A missing or observed stale consent must refuse the original paid action without changing wallets, pending permits, helpers, gate reservation, or generation state. After both consent, change actual roster/session or level during the native delayed queue and observe the original failure/reset path, with no generated Instance or partial entrants. Fresh actual consents then admit the correct group; the original maximum native level is frozen and later changes do not rescale the existing Instance. A new outsider cannot join its frozen roster.

### NPC and economic prerequisites

Exercise the actual original `claim`, `claimForNpc`, `deploy`, guild/independent selector, and helper-entry paths for an already selected practice gate. Observe unchanged treasury, original stock/reserve and helper contract state on refusal. Separately make a genuine paid native claim on an unbound manual gate, then attempt practice selection: the selection must fail while the same native operation and exact reserved stock remain. An ordinary selection/control must retain original operation behavior. Do not rewrite a reserved operation into a test success.

### Native owner reload and corruption

Save the actual canonical `DungeonInstanceSavedData` and original mob data through their native writers. Reopen through their actual loaders, retaining the valid frozen record and body denial. Exercise the original SavedData cache reload at a single server-thread boundary if testing an active resumed owner; do not insert a fabricated canonical Instance. Keep the original file and raw proof for each malformed-control mutation. Wrong type, unknown native field, changed fingerprint, swapped Instance identity or roster must retain raw quarantine and refuse new activation/reentry. These controls may establish native owner disk reload; a fresh JVM claim requires a separately observed fresh process.

### Optional provider and ordinary controls

The common admission/reward mixins belong only in the common mixin list. The Society admission/selection/settlement mixins belong only in the existing Society-conditional list. Include an actual absent-Society startup and manual native journey. Every new hook requires its exact pinned descriptor; silent zero-match optional injections are not acceptance. The existing ordinary native gate/quest/career controls must still pass, and a later unrelated clear must not match the prior practice session witness.

No native success, restart safety, complete reward isolation, or calibrated combat difficulty is claimed before these gates run and their original results are retained.
