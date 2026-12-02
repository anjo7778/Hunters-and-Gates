package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.society.*;
import com.huntersandgates.test.*;
import com.nexshey.huntersociety.data.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.*;

/** Earned NPC progression uses the existing registered character/resource owners. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyCursedJourneyGameTests {
    @GameTest(template="formation_arena",batch="soul_cursed_npc_journey",setupTicks=4,timeoutTicks=2400)
    public static void nativeCursedBeginnerEarnsItsFirstStageThroughPaidChargedHits(GameTestHelper helper){new Journey(helper,1).start();}
    @GameTest(template="formation_arena",batch="soul_cursed_npc_journey",setupTicks=4,timeoutTicks=10000)
    public static void nativeCursedHunterEarnsHitAndGuardStagesWithoutRaisingItsPotential(GameTestHelper helper){new Journey(helper,2).start();}
    private static final class Journey {
        final GameTestHelper helper;FamilyKitGameTests.ManagedFixture fixture;SocietyHunterProfile profile;
        final int targetStage;Mob enemy;BlockPos web;BlockState original;int index,casts,level,stage=1;long uses,xp;String rank;PowerMastery cap;boolean closed;
        final java.util.List<String> guardAttempts=new java.util.ArrayList<>();
        Journey(GameTestHelper helper,int targetStage){this.helper=helper;this.targetStage=targetStage;}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        FamilyProgress progress(){return PowerProgression.get(fixture.hunter()).orElseThrow().families().get("cursed_energy");}
        void start(){guard(()->{
            fixture=NativeSocietyFamilyGameTests.create(helper,"cursed_energy");fixture.target().discard();
            var actor=fixture.hunter();var identity=NativeSocietyPowerBridge.identity(actor).orElseThrow();
            profile=HunterSocietySavedData.get(helper.getLevel().getServer().overworld()).getHunterProfile(identity);
            helper.assertTrue(profile!=null&&progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty()&&progress().evidence().isEmpty(),
                    "The actual registered NPC starts at individual Beginner despite its independent native level");
            cap=SocietyPowerAccess.maximumMastery(actor,"cursed_energy").orElseThrow();
            helper.assertTrue(cap.ordinal()>=targetStage,"The native character's actual potential/policy permits the tested earned transitions");
            level=profile.level;rank=profile.rank;uses=profile.combatSkillsUsed;xp=profile.xp;
            var at=helper.absolutePos(new BlockPos(8,2,8));actor.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            web=actor.blockPosition();original=helper.getLevel().getBlockState(web);helper.getLevel().setBlockAndUpdate(web,Blocks.COBWEB.defaultBlockState());
            scenario();
        });}
        void scenario(){guard(()->{
            var actor=fixture.hunter();enemy=(Mob)FamilyTestFixture.enemy(helper);enemy.setTarget(actor);
            enemy.teleportTo(actor.getX(),actor.getY(),actor.getZ()+2.2);actor.setTarget(enemy);
            var ability=PowerCatalog.get().abilities().get(stage==1?"cursed_energy_1":"cursed_energy_2");
            var before=NativePowerStorage.state(actor).orElseThrow();int fatigue=profile.combatFatigue;float health=enemy.getHealth();
            helper.assertTrue(before.ready(ability.id(),helper.getLevel().getServer().overworld().getGameTime())&&PowerEngine.castNpc(actor,ability),
                    "Each learned native charged cast waits real cadence without resetting a deadline or fatigue");
            var after=NativePowerStorage.state(actor).orElseThrow();
            casts++;
            helper.assertTrue(profile.combatSkillsUsed==uses+casts&&profile.combatFatigue>fatigue
                            &&!after.ready(ability.id(),helper.getLevel().getServer().overworld().getGameTime()),
                    "The existing NPC owner commits exactly one skill use, native fatigue and cooldown");
            if(stage==2){
                guardAttempts.clear();
                int[] elapsed={0};
                helper.startSequence().thenExecuteFor(80,()->guard(()->{
                    int tick=++elapsed[0];
                    if(tick==3||tick==27||tick==51||tick==75){
                        // Actual spaced attacks let native evasion/hurt windows
                        // run. No deadline or immunity is cleared to force credit.
                        enemy.teleportTo(actor.getX(),actor.getY(),actor.getZ()+2.2);
                        float beforeHp=actor.getHealth();int hurt=actor.invulnerableTime;
                        boolean contact=enemy.doHurtTarget(actor);
                        guardAttempts.add("tick="+tick+" returned="+contact+" hp="+beforeHp+"->"+actor.getHealth()
                                +" hurt="+hurt+"->"+actor.invulnerableTime+" active="+PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.BARRIER));
                    }
                })).thenExecute(()->finish(health));
                return;
            }
            helper.runAfterDelay(3,()->guard(()->{
                actor.doHurtTarget(enemy);
                helper.runAfterDelay(3,()->finish(health));
            }));
        });}
        void finish(float health){guard(()->{
                    var actor=fixture.hunter();index++;
                    if(stage==1)helper.assertTrue(enemy.getHealth()<health,"A real native NPC melee deals settled health damage");
                    String challenge=stage==1?"cursed_energy_intermediate":"cursed_energy_advanced";
                    var current=progress();var evidence=current.evidence().get(challenge);
                    if(stage==1)helper.assertTrue(current.completed().contains(challenge)||evidence!=null&&evidence.outcomes()==index,
                            "An actual paid NPC charge proves exactly one useful outcome against a distinct threat: "+current);
                    else if(!current.completed().contains(challenge))
                        com.mojang.logging.LogUtils.getLogger().info("Native Cursed guard encounter {} evidence={} attacks={}",index,evidence,guardAttempts);
                    enemy.discard();enemy=null;actor.setTarget(null);
                    if(stage==1&&index<3||stage==2&&!current.completed().contains(challenge)){
                        helper.assertTrue(index<(stage==1?3:10),"Bounded real NPC encounters must earn the actual milestone; no cast-based progress is manufactured");
                        helper.runAfterDelay(650,this::scenario);return;
                    }
                    helper.assertTrue(current.earned()==PowerMastery.values()[stage]&&current.completed().size()==stage
                                    &&profile.level==level&&profile.rank.equals(rank)&&profile.xp==xp&&!actor.isNoAi()
                                    &&!NativeHunterAccess.isSystemPlayer(actor)&&SocietyPowerAccess.maximumMastery(actor,"cursed_energy").orElseThrow()==cap,
                            "Useful native outcomes earn only the individual stage, preserving native level/rank/XP, AI and player-exclusive System");
                    var saved=NativePowerStorage.state(actor).orElseThrow();
                    helper.assertTrue(NativePowerCodec.read(NativePowerCodec.write(saved)).equals(saved),"Actual native NPC power storage round-trips the earned stage and stable character identity");
                    helper.assertTrue(NativeSocietyPowerBridge.canUseAbility(actor,PowerCatalog.get().abilities().get("cursed_energy_binding_residue"))==(stage==2),
                            "The Advanced technique's native eligibility changes only after its actual earned stage");
                    helper.assertTrue(!NativeSocietyPowerBridge.canUseAbility(actor,PowerCatalog.get().abilities().get("cursed_energy_precision_black_flash")),
                            "The still-unearned Expert technique remains outside this native character's current stage and potential cap");
                    if(stage<targetStage){stage++;index=0;helper.runAfterDelay(650,this::scenario);return;}
                    close();helper.succeed();
        });}
        void close(){if(closed)return;closed=true;if(enemy!=null)enemy.discard();
            try{if(fixture!=null)fixture.close();}finally{if(web!=null)helper.getLevel().setBlockAndUpdate(web,original);}}
    }
}
