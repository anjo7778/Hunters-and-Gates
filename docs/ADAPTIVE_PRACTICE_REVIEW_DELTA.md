# Adaptive Practice v1: PvP reward and lifecycle review increment

## Status and exact scope

This is a separate increment over the frozen Stage 3 handoff. The Stage 1 and Stage 2 sources, immutable definition, native Instance carrier, receipt codecs, and all original raw quarantine behavior remain byte-for-byte unchanged. The four modified Stage 3 sources have their exact frozen preimages retained. One new mixin handles the original kill-skill reward procedure. No mixin list or main repository source has been changed by this increment.

The source corrections below have not yet been qualified in a transformed native runtime. The earlier 50 passing JVM controls are model/codec evidence, not proof of these live hooks.

## Reachable original PvP reward path

The pinned SLR 1.3.3 owners permit this sequence in a world where PvP is enabled:

1. Two players join the original `PartyService` party, consent independently and enter the same native practice Instance.
2. `PartyService.leave` is available inside the dungeon. Its original membership update clears the leaving player's legacy party value; it does not revoke the already frozen Instance roster.
3. `PartyMemberDisableDamageProcedure` blocks matching current nonempty parties. It does not independently enforce the historical entry roster, so combat between the former party members can proceed normally.
4. `XPGainProcedure` uses the original credited player, including projectile, tame and shadow ownership. With `SOLO_DUNGEON_PROGRESSION_ONLY=false`, a victim outside its native monster table and without dungeon-spawn metadata falls through to base XP 1. A Player is such a victim.
5. `UnlockSkillMurderiousIntentProcedure` directly grants its skill and advancement when a System-enabled player kills another Player. It does not require a practice monster.
6. `UrgentQuestManager.onLivingHurt` may call `startPvpQuest` after its native critical-hit, offensive-skill or three-weapon-hit conditions. This is a different offer producer from the already guarded periodic player tick.

These are actual original reward paths, not reasons to cancel native combat. Practice still permits whatever damage, death, inventory loss and paid combat effects the original world permits.

## Narrow corrections

| Exact original call or method | Increment |
| --- | --- |
| `XPGainProcedure.execute -> awardBaseXp(LevelAccessor, Player, int, double, int, double)` | Preserve the native credited owner and calculation, but do not execute that reward call for a canonical current practice participant. This closes the fallback branch for Player and attackable paid-summon victims without replacing kill credit. |
| `ServerPlayer.awardKillScore -> KilledTrigger.trigger` | Also exclude the canonical practice recipient. Factual kill statistics and scoreboard work still run. |
| `UnlockSkillMurderiousIntentProcedure.execute(Event, Entity, Entity)` | Exclude its vessel/skill/advancement-only producer when the actual source or victim belongs to practice. The death event is untouched. |
| `UrgentQuestManager.startPvpQuest` | Refuse a new practice PvP quest before its original progress/reward fields are allocated. |
| `UrgentQuestManager.recordPvpDefeat` | Return false before practice progress, so the enclosing native death method can still execute its real victim-failure branch. No whole player-death cancellation is introduced. |
| `ShadowExperienceManager.awardContributions -> ShadowMonarchManager.grantCombatXp` | A leased `PowerSummonEntity` is an attackable Mob without native dungeon-spawn metadata, and the original shadow eligibility predicate accepts non-shadow Mobs. Keep the original awarded ledger and cleanup, but return zero at its actual credited practice owner's XP grant. |

The native legacy tame XP table does not contain Player, Vindicator or `PowerSummonEntity`; no speculative new table guard is added. Ordinary rewards resume after native return removes the participant's binding. No persistent player-wide reward blacklist is introduced.

## Gate instance lifetime

The pinned `slr_datapack_gate_instance` entrance field is written when generation succeeds and copied by original entity save/load. Its only native removal is in `DatapackDungeonGateHandler.initializeSpawn`, the fresh-gate initializer. Native return removes the **player** `slr_dungeon_instance`, not the entrance's stored Instance. The later native gate-close tick discards the entrance and consumes its transient completion token. The existing exact Society settlement witness already supports both a still-present entrance with matching binding and a subsequently absent entrance.

Native acceptance must observe both positions and confirm that the original permit/refund, helper cleanup, occupancy release, session removal and later unrelated clear remain native.

## Unknown body records and native pruning

`DungeonEncounterRuntime.completeInstance` discards remaining loaded tracked bodies and then clears tracking. The final victim is already dead and untracked; during the remaining death callbacks the Instance still has its participants and is retained.

Original `onEntityJoin` admits a native dungeon body only when its original Instance exists, is not completed, and its encounter regards that body as pending or tracked. Otherwise it cancels the join and discards the body. A malformed native Instance UUID follows the same denial. This applies after native Instance pruning too. A saved completed/pruned practice body therefore cannot reload as a live reward source through this original owner.

The increment does not interpret a future denial version, rewrite malformed raw records, or classify an unrelated body as practice merely because a foreign NBT key is present. Native completed/pruned reload rejection remains a required acceptance case; value/codec controls alone do not establish this lifecycle fact.

## Correction to the frozen native-test plan

The frozen Stage 3 document named `initializeSpawn(COMMAND)`. The pinned initializer makes only `MobSpawnType.SPAWN_EGG` a manual gate. New positive fixtures must use that actual manual spawn mode and public `bindSelection`; `COMMAND` would not exercise the approved manual-selection route. This correction changes the test plan, not production admission.

## Required actual controls

Use a real connected, individually consenting native party. After actual generated entry, perform the original leave-party action and real player combat. Observe actual damage and death, unchanged practice XP/skill/reward state, original player inventory consequences, and no PvP quest offer. Keep all combat costs and original participant/return cleanup. Include a later ordinary nonpractice eligible kill by the same surviving player to prove that native XP and the original kill-skill producer still work after the practice binding ends.

The native suite must also observe the same genuine practice bodies after untracking, a completed/pruned saved-body reload rejected by the original join owner, and the gate/session witness retired before a later ordinary clear. Test callbacks must not manufacture a death event, completion flag, native Instance or reward receipt to make a positive result pass.
