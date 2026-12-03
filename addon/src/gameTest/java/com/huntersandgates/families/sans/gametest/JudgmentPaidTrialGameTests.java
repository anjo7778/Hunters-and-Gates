package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.JobChangeQuestManager;

/** Fixture entitlement is synthetic; entry, targeting, costs, outcomes and return use the actual native runtime. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentPaidTrialGameTests {
    @GameTest(template="formation_arena",batch="judgment_hall_paid_level40",setupTicks=4,timeoutTicks=240)
    public static void levelFortyTrialCountsUsefulPaidBoneOutcomesWithoutRefill(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.INTERMEDIATE);
        var player=fixture.player;var state=fixture.state();
        state.Player=true;state.Level=40;state.prevLevel=40;
        state.jobtimer=JobChangeQuestManager.STATE_SELECTION;state.jobadvpoint=JobChangeQuestManager.requiredPoints(player);
        var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        player.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);player.setNoGravity(false);
        PowerProfiles.ensureAwakening(player);
        for(String id:java.util.List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact"))
            NativeHunterAccess.learn(player,PowerCatalog.get().abilities().get(id).name());
        state.MP=HunterMana.maximum(player);state.syncPlayerVariables(player);
        double before=HunterMana.current(player);float health=player.getHealth();
        Husk[] struck={null};float[] victimHealth={0};
        String entered=JudgmentHallTestAccess.enter(player,JudgmentTrialProgress.Trial.JOB_CHANGE);
        if(!player.level().dimension().equals(JudgmentHall.DIMENSION)){
            fixture.close();throw new AssertionError("Native level40 admission failed: "+entered);
        }
        h.assertTrue(HunterMana.current(player)==before&&player.getHealth()==health,"Entry never refills native resources");
        player.setYRot(180);player.setXRot(0);player.setYHeadRot(180);
        h.assertTrue(HunterAbilityRegistry.cast(player,PowerCatalog.get().abilities().get("bone_barrage").name()),"A deliberately missed bone cast really pays natively");
        h.startSequence().thenWaitUntil(()->{
            var live=player.serverLevel().getEntitiesOfClass(Husk.class,player.getBoundingBox().inflate(24),JudgmentHall::isTrialEntity);
            h.assertTrue(live.size()==8&&live.stream().allMatch(m->m.tickCount>0),
                    "All eight authored guardians must become visible and actually tick: "+live.size()+" "+live.stream().map(m->m.position()+" age="+m.tickCount).toList());
        }).thenExecute(()->{
            try{
                h.assertTrue(JudgmentHallTestAccess.status(player).contains("0/3 useful paid roots"),"A paid miss cannot satisfy the useful-root objective");
                var victims=player.serverLevel().getEntitiesOfClass(Husk.class,player.getBoundingBox().inflate(24),JudgmentHall::isTrialEntity);
                h.assertTrue(victims.size()==8,"All eight real authored guardians are admitted: count="+victims.size()+"; "+JudgmentHallTestAccess.status(player)+"; owner="+player.position()+"; mobs="+victims.stream().map(e->e.position()+" age="+e.tickCount+" hp="+e.getHealth()).toList());
                var target=victims.getFirst();struck[0]=target;victimHealth[0]=target.getHealth();
                double xp=state.Xp;
                net.solocraft.procedures.XPGainProcedure.execute(player.serverLevel(),target,player);
                h.assertTrue(state.Xp==xp,"The actual native XP procedure excludes authored trial entities");
                h.assertTrue(!net.solocraft.util.daily.DailyQuestObjectiveManager.isEligibleThreat(target,player),"The actual native daily quest excludes trial entities");
                target.setPos(player.getX(),player.getY(),player.getZ()+5);target.setTarget(player);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target.getEyePosition());player.setYHeadRot(player.getYRot());
                h.assertTrue(HunterAbilityRegistry.cast(player,PowerCatalog.get().abilities().get("sans_bone_lance").name()),"The real lower-level lance pays inside the level40 trial");
            }catch(RuntimeException|AssertionError failure){JudgmentHallTestAccess.leave(player,true);fixture.close();throw failure;}
        }).thenExecuteAfter(25,()->{
            try{
                String status=JudgmentHallTestAccess.status(player);
                h.assertTrue(status.contains("1/3 useful paid roots"),"Actual paid lance damage must carry its exact native receipt: "+status+"; victimHP="+victimHealth[0]+"->"+(struck[0]==null?-1:struck[0].getHealth())+"; ownerRegistered="+(player.serverLevel().getEntity(player.getUUID())==player)+"; constructs="+player.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,player.getBoundingBox().inflate(32)).stream().map(e->e.position()+" age="+e.tickCount).toList());
                h.assertTrue(JudgmentTrialStore.read(player).orElseThrow().chambers()==0,"A partial useful outcome cannot certify a room");
                h.assertTrue(HunterMana.current(player)<before,"Actual native mana was spent and never restored");
                JudgmentHallTestAccess.leave(player,true);
                h.assertTrue(!player.level().dimension().equals(JudgmentHall.DIMENSION),"Leave recovers the actual journaled Overworld location");
            }finally{if(player.level().dimension().equals(JudgmentHall.DIMENSION))JudgmentHallTestAccess.leave(player,true);fixture.close();}
        }).thenSucceed();
    }
}
