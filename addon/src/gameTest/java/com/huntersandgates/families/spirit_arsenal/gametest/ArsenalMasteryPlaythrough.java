package com.huntersandgates.families.spirit_arsenal.gametest;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import com.huntersandgates.test.NativeFixtureFailureObservation;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Completes the transferred Arsenal implementation's native progression receipt. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ArsenalMasteryPlaythrough {
    @GameTest(template="formation_arena",batch="arsenal_mastery_playthrough",setupTicks=4,timeoutTicks=25000)
    public static void earnedWeaponRolesLeadToPaidReturningAutonomyWithoutRankOrSystemGrants(GameTestHelper helper){
        var trial=new Trial(helper);try{trial.start();}catch(RuntimeException|Error failure){trial.observeFailure("original_start_failure",failure);trial.close();throw failure;}
    }
    private static final class Trial {
        final GameTestHelper h;FamilyTestFixture fixture;Husk witness;PowerArmamentEntity dominion;
        int outcomes;boolean closed,system;double level,manaAfterTranscendence;String rank;
        net.minecraft.world.phys.Vec3 origin;
        String lastAbility="not_cast";boolean nativeCallReturned,nativeHandled;
        Map<String,?> lastPredicate=Map.of();
        Trial(GameTestHelper h){this.h=h;}
        void later(int delay,Runnable action){h.runAfterDelay(delay,()->{if(closed)return;try{action.run();}catch(RuntimeException|Error failure){observeFailure("original_scheduled_failure",failure);close();throw failure;}});}
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("spirit_arsenal");}
        void start(){
            fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("spirit_arsenal").orElseThrow());
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Arsenal begins without seeded stages, challenge witnesses or legacy grants");
            fixture.state().Intelligence=100;net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",1000000);
            origin=fixture.player.position();
            h.onEachTick(()->{if(!closed){fixture.player.tick();fixture.player.doTick();}});
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);system=fixture.state().Player;next();
        }
        void reserve(){fixture.state().MP=HunterMana.maximum(fixture.player);}
        void opponent(){witness=EntityType.HUSK.create(h.getLevel());witness.setNoAi(true);witness.setNoGravity(true);witness.setPos(fixture.player.position().add(0,0,3));witness.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);witness.setHealth(1000);h.assertTrue(h.getLevel().addFreshEntity(witness),"A fresh eligible combat witness enters the loaded arena");}
        void cast(String id){
            var skill=PowerAbilities.byId(id);double before=HunterMana.current(fixture.player);
            lastAbility=id;nativeCallReturned=false;nativeHandled=false;lastPredicate=Map.of();
            h.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&NativeHunterAccess.hasLearned(fixture.player,skill.name()),"Native learning and elapsed cooldown admit the earned weapon technique: "+id);
            nativeHandled=HunterAbilityRegistry.cast(fixture.player,skill.name());nativeCallReturned=true;
            boolean cooldown=AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id);
            boolean committed=cooldown&&HunterMana.current(fixture.player)==before-HunterMana.cost(fixture.player,skill.cost());
            // These are the same reads formerly used in the original assertion message.
            double after=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,skill.cost());
            var position=fixture.player.position();var mastery=progress().earned();int constructs=PowerCombat.activeConstructs(fixture.player);
            String message="Each survival weapon technique pays its single native initial cost: "+id+" outcome="+outcomes+" mana="+before+" -> "+after+" cost="+cost+" position="+position+" mastery="+mastery+" constructs="+constructs;
            lastPredicate=Map.of("original_precondition_passed",true,"cooldown_after",cooldown,
                    "mana_before",before,"mana_after_message_read",after,"native_cost_message_read",cost,
                    "committed_predicate",committed,"tracked_constructs_message_read",constructs);
            if(!committed)message+="\n"+observeFailure("original_paid_cast_predicate_false",null);
            h.assertTrue(committed,message);
        }
        String observeFailure(String trigger,Throwable failure){
            return NativeFixtureFailureObservation.capture("arsenal_mastery",trigger,()->failureSnapshot(failure));
        }
        Map<String,?> failureSnapshot(Throwable failure){
            var facts=new LinkedHashMap<String,Object>();
            facts.put("test_name",h.testInfo.getTestName());facts.put("completed_encounters",outcomes);
            facts.put("last_ability",lastAbility);facts.put("original_native_call_returned",nativeCallReturned);
            facts.put("original_native_handled",nativeHandled);
            facts.put("handled_is_not_acceptance",true);facts.put("original_predicate",lastPredicate);
            facts.put("failure_class",failure==null?"original_predicate_false":failure.getClass().getName());
            facts.put("snapshot_scope","After original failure, before cleanup; current reads do not identify an earlier native guard");
            facts.put("fixture_closed",closed);facts.put("level_game_time",h.getLevel().getGameTime());
            if(fixture==null){facts.put("fixture_available",false);return facts;}
            var player=fixture.player;var level=player.serverLevel();
            facts.put("player",Map.of("uuid",player.getUUID().toString(),"tick",player.tickCount,
                    "dimension",level.dimension().location().toString(),"position",player.position().toString(),
                    "alive",player.isAlive(),"removed",player.isRemoved()));
            facts.put("current_native_state",Map.of("mana",fixture.state().MP,"level",fixture.state().Level,
                    "system",fixture.state().Player,"health",player.getHealth(),"invulnerable_ticks",player.invulnerableTime,
                    "creative",player.isCreative(),"spectator",player.isSpectator()));
            facts.put("current_chunk_loaded",level.hasChunkAt(player.blockPosition()));
            facts.put("existing_combat_attachment",net.neoforged.fml.ModList.get().isLoaded("epicfight")
                    ?ExistingCombat.snapshot(player):Map.of("status","provider_absent"));
            facts.put("existing_traversal_attachment",net.neoforged.fml.ModList.get().isLoaded("parcool")
                    ?ExistingTraversal.snapshot(player):Map.of("status","provider_absent"));
            facts.put("current_progress",progress().toString());
            if(witness!=null)facts.put("original_witness",Map.of("uuid",witness.getUUID().toString(),
                    "alive",witness.isAlive(),"removed",witness.isRemoved(),"health",witness.getHealth(),
                    "position",witness.position().toString(),"invulnerable_ticks",witness.invulnerableTime));
            // This query only enumerates already loaded entities, like the original regional admission check.
            // It does not re-run admission, acquire a lease, prune authority, or load chunks.
            var formations=level.getEntitiesOfClass(PowerArmamentEntity.class,player.getBoundingBox().inflate(128));
            facts.put("current_region_formations",formations.size());
            facts.put("current_region_nodes",formations.stream().mapToInt(PowerArmamentEntity::nodeCount).sum());
            facts.put("current_own_matching_formations",formations.stream().filter(f->f.ownedBy(player)&&f.sourceAbility().equals(lastAbility)).count());
            facts.put("formation_rows_omitted",Math.max(0,formations.size()-8));
            for(int i=0;i<Math.min(8,formations.size());i++){
                var form=formations.get(i);facts.put("current_formation_"+i,Map.of("uuid",form.getUUID().toString(),
                        "ability",form.sourceAbility(),"exact_owner",form.ownedBy(player),"nodes",form.nodeCount(),
                        "removed",form.isRemoved(),"position",form.position().toString()));
            }
            return facts;
        }
        void arrow(){var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(witness);arrow.setNoGravity(true);arrow.setPos(fixture.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.7);h.getLevel().addFreshEntity(arrow);}
        void next(){
            // Native fixture recovery only between quiet encounters; no refill
            // or deadline reset inside a combination or autonomous observation.
            // Reset only the independent encounter fixture, after the former
            // source was cleaned up and the real quiet world ticks elapsed.
            fixture.player.setPos(origin);fixture.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);fixture.player.setYRot(0);fixture.player.setXRot(0);
            reserve();opponent();
            if(outcomes<3){cast("arsenal_guard");later(8,()->{fixture.player.invulnerableTime=0;fixture.player.hurt(fixture.player.damageSources().mobAttack(witness),2);});}
            else if(outcomes<7)cast("spirit_arsenal");
            else if(outcomes<13)cast("arsenal_pinning_lances");
            else if(outcomes<21){cast("arsenal_pinning_lances");later(32,()->cast("arsenal_parrying_constellation"));later(56,this::arrow);}
            else cast("arsenal_thousandfold_phalanx");
            later(110,this::verifyOutcome);
        }
        void verifyOutcome(){
            outcomes++;int stage=outcomes>=33?5:outcomes>=21?4:outcomes>=13?3:outcomes>=7?2:outcomes>=3?1:0;
            h.assertTrue(progress().earned().ordinal()==stage&&progress().completed().size()==stage,"Actual useful weapon outcome "+outcomes+" earns the consecutive stage: "+progress());
            PowerProfiles.ensureAwakening(fixture.player);PowerCombat.clear(fixture.player);witness.discard();witness=null;
            if(outcomes==33)later(30,this::transcend);else later(590,this::next);
        }
        void transcend(){
            reserve();opponent();cast("arsenal_infinite_blade_dominion");manaAfterTranscendence=HunterMana.current(fixture.player);
            dominion=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(24),c->c.ownedBy(fixture.player)).getFirst();
            later(30,this::arrow);later(125,()->{
                h.assertTrue(dominion.volleys()>=2&&dominion.hits()>=2&&dominion.interceptions()>0&&HunterMana.current(fixture.player)<manaAfterTranscendence,"Earned Dominion returns survivors into later useful volleys, protects against a real threat and pays native upkeep");
                h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&fixture.state().Player==system,"Arsenal mastery changes no native Hunter level, rank or System ownership");
                var portfolio=PowerProgression.get(fixture.player).orElseThrow();h.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(portfolio)).equals(portfolio)&&progress().completed().size()==5,"All five stable milestones survive native portfolio encoding");
                close();h.succeed();
            });
        }
        void close(){if(closed)return;closed=true;if(witness!=null)witness.discard();if(fixture!=null){PowerCombat.clear(fixture.player);fixture.close();}}
    }

    /** Optional owners stay behind loaded-provider guards. Only already present attachments are read. */
    private static final class ExistingCombat {
        static Map<String,?> snapshot(net.minecraft.server.level.ServerPlayer player){
            var provider=player.getExistingDataOrNull(yesman.epicfight.registry.entries.EpicFightAttachmentTypes.ENTITY_PATCH.get());
            if(provider==null)return Map.of("status","attachment_absent");
            if(provider.getClass()!=yesman.epicfight.world.capabilities.provider.AttachmentEntityPatchProvider.class)
                return Map.of("status","unsupported_provider_type");
            var capability=provider.getCapability();
            if(capability==null)return Map.of("status","existing_capability_absent");
            if(capability.getClass()!=yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class)
                return Map.of("status","existing_capability_other_type");
            var patch=(yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch)capability;
            var state=patch.getEntityState();
            if(state==null)return Map.of("status","existing_state_absent");
            if(state.getClass()!=yesman.epicfight.api.animation.types.EntityState.class)
                return Map.of("status","unsupported_state_type");
            return Map.of("status","existing_only","vanilla_mode",patch.isVanillaMode(),
                    "holding",patch.isHoldingAny(),"stunned",patch.isStunned(),"attacking",state.attacking(),
                    "inaction",state.inaction(),"hurt",state.hurt(),"knock_down",state.knockDown(),"can_use_skill",state.canUseSkill());
        }
    }
    private static final class ExistingTraversal {
        static Map<String,?> snapshot(net.minecraft.server.level.ServerPlayer player){
            var parkour=player.getExistingDataOrNull(com.alrex.parcool.common.attachment.Attachments.PARKOURABILITY.get());
            if(parkour==null)return Map.of("status","attachment_absent");
            if(parkour.getClass()!=com.alrex.parcool.common.attachment.common.Parkourability.class)
                return Map.of("status","unsupported_attachment_type");
            var actions=parkour.getList();var active=new java.util.ArrayList<String>();int scanned=0,activeCount=0,unsupported=0,metadataFaults=0;
            for(var action:actions){
                if(scanned==64)break;scanned++;
                try{
                    if(action.getClass().getMethod("isDoing").getDeclaringClass()!=com.alrex.parcool.common.action.Action.class){unsupported++;continue;}
                }catch(ReflectiveOperationException unavailable){metadataFaults++;continue;}
                if(action.isDoing()){activeCount++;if(active.size()<8)active.add(action.getClass().getSimpleName());}
            }
            return Map.of("status","existing_only","action_count",actions.size(),"scanned",scanned,
                    "unscanned",Math.max(0,actions.size()-scanned),"active_actions",java.util.List.copyOf(active),
                    "active_rows_omitted",Math.max(0,activeCount-active.size()),"unsupported_overrides",unsupported,"metadata_faults",metadataFaults);
        }
    }
}
