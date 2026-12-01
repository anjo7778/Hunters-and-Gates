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
    public static void nativeCursedBeginnerEarnsItsFirstStageThroughPaidChargedHits(GameTestHelper helper){new Journey(helper).start();}
    private static final class Journey {
        final GameTestHelper helper;FamilyKitGameTests.ManagedFixture fixture;SocietyHunterProfile profile;
        Mob enemy;BlockPos web;BlockState original;int index,level;long uses,xp;String rank;boolean closed;
        Journey(GameTestHelper helper){this.helper=helper;}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        FamilyProgress progress(){return PowerProgression.get(fixture.hunter()).orElseThrow().families().get("cursed_energy");}
        void start(){guard(()->{
            fixture=NativeSocietyFamilyGameTests.create(helper,"cursed_energy");fixture.target().discard();
            var actor=fixture.hunter();var identity=NativeSocietyPowerBridge.identity(actor).orElseThrow();
            profile=HunterSocietySavedData.get(helper.getLevel().getServer().overworld()).getHunterProfile(identity);
            helper.assertTrue(profile!=null&&progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty()&&progress().evidence().isEmpty(),
                    "The actual registered NPC starts at individual Beginner despite its independent native level");
            helper.assertTrue(SocietyPowerAccess.maximumMastery(actor,"cursed_energy").orElseThrow().ordinal()>=PowerMastery.INTERMEDIATE.ordinal(),
                    "The native character's actual potential/policy permits this first earned transition");
            level=profile.level;rank=profile.rank;uses=profile.combatSkillsUsed;xp=profile.xp;
            var at=helper.absolutePos(new BlockPos(8,2,8));actor.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            web=actor.blockPosition();original=helper.getLevel().getBlockState(web);helper.getLevel().setBlockAndUpdate(web,Blocks.COBWEB.defaultBlockState());
            scenario();
        });}
        void scenario(){guard(()->{
            var actor=fixture.hunter();enemy=(Mob)FamilyTestFixture.enemy(helper);enemy.setTarget(actor);
            enemy.teleportTo(actor.getX(),actor.getY(),actor.getZ()+2.2);actor.setTarget(enemy);
            var ability=PowerCatalog.get().abilities().get("cursed_energy_1");
            var before=NativePowerStorage.state(actor).orElseThrow();int fatigue=profile.combatFatigue;float health=enemy.getHealth();
            helper.assertTrue(before.ready(ability.id(),helper.getLevel().getServer().overworld().getGameTime())&&PowerEngine.castNpc(actor,ability),
                    "Each learned native charged cast waits real cadence without resetting a deadline or fatigue");
            var after=NativePowerStorage.state(actor).orElseThrow();
            helper.assertTrue(profile.combatSkillsUsed==uses+index+1&&profile.combatFatigue>fatigue
                            &&!after.ready(ability.id(),helper.getLevel().getServer().overworld().getGameTime()),
                    "The existing NPC owner commits exactly one skill use, native fatigue and cooldown");
            helper.runAfterDelay(3,()->guard(()->{
                actor.doHurtTarget(enemy);
                helper.runAfterDelay(3,()->guard(()->{
                    index++;helper.assertTrue(enemy.getHealth()<health,"A real native NPC melee deals settled health damage");
                    var current=progress();var evidence=current.evidence().get("cursed_energy_intermediate");
                    helper.assertTrue(current.completed().contains("cursed_energy_intermediate")||evidence!=null&&evidence.outcomes()==index,
                            "The actual paid NPC charge earns exactly one useful outcome per distinct threat: "+current);
                    enemy.discard();enemy=null;actor.setTarget(null);
                    if(index<3){helper.runAfterDelay(650,this::scenario);return;}
                    helper.assertTrue(current.earned()==PowerMastery.INTERMEDIATE&&current.completed().size()==1
                                    &&profile.level==level&&profile.rank.equals(rank)&&profile.xp==xp&&!actor.isNoAi()
                                    &&!NativeHunterAccess.isSystemPlayer(actor),
                            "Useful native outcomes earn only the individual stage, preserving native level/rank/XP, AI and player-exclusive System");
                    var saved=NativePowerStorage.state(actor).orElseThrow();
                    helper.assertTrue(NativePowerCodec.read(NativePowerCodec.write(saved)).equals(saved),"Actual native NPC power storage round-trips the earned stage and stable character identity");
                    helper.assertTrue(!PowerCombat.canUseAbility(actor,"cursed_energy_precision_black_flash"),"An independently high native level cannot unlock the still-unearned Advanced technique");
                    close();helper.succeed();
                }));
            }));
        });}
        void close(){if(closed)return;closed=true;if(enemy!=null)enemy.discard();
            try{if(fixture!=null)fixture.close();}finally{if(web!=null)helper.getLevel().setBlockAndUpdate(web,original);}}
    }
}
