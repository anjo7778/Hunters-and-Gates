package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentSessionTestAccess;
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
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    @GameTest(template="formation_arena",batch="judgment_hall_paid_level40",setupTicks=4,timeoutTicks=240)
    public static void levelFortyTrialCountsUsefulPaidBoneOutcomesWithoutRefill(GameTestHelper h){
        var fixture=FamilyTestFixture.awakened(h);
        var player=fixture.player;var state=fixture.state();
        var staging=h.absolutePos(new BlockPos(8,2,8));
        player.setPos(staging.getX()+.5,staging.getY(),staging.getZ()+.5);player.setYRot(0);player.setXRot(0);player.setNoGravity(true);
        h.getLevel().addNewPlayer(player);
        for(int i=0;i<61;i++)player.tick();
        state.Intelligence=100; // Disclosed native resource baseline, not earned progression.
        boolean[] closed={false};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{JudgmentHallTestAccess.leave(player,true);}
            finally{try{fixture.acknowledgeNativeTeleports();}finally{fixture.close();}}
        };
        // A readiness assertion is retried by GameTestSequence until its timeout.
        // Observe the actual test lifecycle so that failure cannot retain the
        // server's exclusive Hall session and block unrelated later room tests.
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup.run();}
        });
        state.Player=true;state.Level=40;state.prevLevel=40;
        state.jobtimer=JobChangeQuestManager.STATE_SELECTION;state.jobadvpoint=JobChangeQuestManager.requiredPoints(player);
        var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        player.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);player.setNoGravity(false);
        PowerProfiles.ensureAwakening(player);
        h.assertTrue(JudgmentHall.trialSkills(player).isEmpty()
                        &&!com.huntersandgates.power.PowerCombat.canUseAbility(player,"sans_bone_lance")
                        &&!player.hasData(PowerProfiles.FAMILY)&&!player.hasData(PowerProfiles.PROGRESSION),
                "Native class and prepared Job Change eligibility grant no trial techniques outside the real arena");
        state.MP=HunterMana.maximum(player);state.syncPlayerVariables(player);
        double before=HunterMana.current(player);float health=player.getHealth();
        Husk[] struck={null};float[] victimHealth={0};
        String entered=JudgmentHallTestAccess.enter(player,JudgmentTrialProgress.Trial.JOB_CHANGE);
        if(!player.level().dimension().equals(JudgmentHall.DIMENSION)){
            cleanup.run();throw new AssertionError("Native level40 admission failed: "+entered);
        }
        var admitted=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(player.getServer());
        h.assertTrue(JudgmentHall.trialSkills(player).size()==5
                        &&JudgmentHall.trialSkills(player).stream().allMatch(id->NativeHunterAccess.hasLearned(player,
                                PowerCatalog.get().abilities().get(id).name())&&com.huntersandgates.power.PowerCombat.canUseAbility(player,id))
                        &&net.solocraft.api.vessel.VesselRegistry.of(player).isEmpty()
                        &&!player.hasData(PowerProfiles.FAMILY)&&!player.hasData(PowerProfiles.PROGRESSION),
                "Only this actual native class entrant receives the finite live-session training kit; no family or job is granted");
        h.assertTrue(admitted!=null&&admitted.enemies().size()==8,"Admission owns all eight authored guardian identities");
        var guardians=java.util.List.copyOf(admitted.enemies().values());
        // A real client acknowledges the original listener's dimension transfer.
        // Retain that native handshake instead of leaving a mock connection in
        // its pending-transfer state while the server clock advances.
        // This receipt/reward fixture positions its native target explicitly.
        // Stage those exact authored opponents before removing transfer protection:
        // one room chunk may start AI while another is still awaiting its first tick.
        stageGuardians(guardians);
        completeNativeChunkDependencies(player,guardians);
        fixture.acknowledgeNativeTeleports();
        h.assertTrue(!player.isChangingDimension()&&!player.getAbilities().invulnerable,
                "Native teleport acknowledgement ends dimension-transfer protection");
        h.onEachTick(()->{if(!closed[0]){stageGuardians(guardians);fixture.acknowledgeNativeTeleports();}});
        h.assertTrue(HunterMana.current(player)==before&&player.getHealth()==health,"Entry never refills native resources");
        player.setYRot(180);player.setXRot(0);player.setYHeadRot(180);
        h.assertTrue(HunterAbilityRegistry.cast(player,PowerCatalog.get().abilities().get("bone_barrage").name()),"A deliberately missed bone cast really pays natively");
        h.startSequence().thenWaitUntil(()->{
            var live=player.serverLevel().getEntitiesOfClass(Husk.class,player.getBoundingBox().inflate(24),JudgmentHall::isTrialEntity);
            var session=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(player.getServer());
            h.assertTrue(session==admitted&&session.enemies().size()==8&&live.size()==8
                            &&session.enemies().values().stream().allMatch(m->live.contains(m)&&m.tickCount>0
                                    &&player.serverLevel().isPositionEntityTicking(m.blockPosition())),
                    "All eight authored guardians must become visible and actually tick: "+readiness(player));
        }).thenExecute(()->{
            try{
                LOGGER.info("JUDGMENT_PAID_TRIAL_NATIVE ready: {}",readiness(player));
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
            }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
        }).thenExecuteAfter(25,()->{
            try{
                String status=JudgmentHallTestAccess.status(player);
                h.assertTrue(status.contains("1/3 useful paid roots"),"Actual paid lance damage must carry its exact native receipt: "+status+"; victimHP="+victimHealth[0]+"->"+(struck[0]==null?-1:struck[0].getHealth())+"; ownerRegistered="+(player.serverLevel().getEntity(player.getUUID())==player)+"; constructs="+player.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,player.getBoundingBox().inflate(32)).stream().map(e->e.position()+" age="+e.tickCount).toList());
                h.assertTrue(JudgmentTrialStore.read(player).orElseThrow().chambers()==0,"A partial useful outcome cannot certify a room");
                h.assertTrue(HunterMana.current(player)<before,"Actual native mana was spent and never restored");
                JudgmentHallTestAccess.leave(player,true);
                fixture.acknowledgeNativeTeleports();
                h.assertTrue(!player.level().dimension().equals(JudgmentHall.DIMENSION),"Leave recovers the actual journaled Overworld location");
                h.assertTrue(JudgmentHall.trialSkills(player).isEmpty()
                                &&!com.huntersandgates.power.PowerCombat.canUseAbility(player,"sans_bone_lance")
                                &&!NativeHunterAccess.hasLearned(player,PowerCatalog.get().abilities().get("sans_bone_lance").name()),
                        "Leaving the real session revokes and archives its temporary native skill entries immediately");
            }finally{cleanup.run();}
        }).thenSucceed();
    }

    private static void completeNativeChunkDependencies(net.minecraft.server.level.ServerPlayer player,
            java.util.Collection<net.minecraft.world.entity.Mob> guardians){
        // Pinned ChunkMap.prepareEntityTickingChunk requires FULL chunks in a
        // radius-two neighbourhood. The real Hall ticket owns that footprint,
        // but GameTest can exhaust 240 ticks in less than half a wall-clock second
        // before its asynchronous generation has finished. Complete only those
        // native dependencies during fixture preparation; the assertion below
        // still waits for actual entity ticking and never advances a mob itself.
        var occupied=new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        occupied.add(player.chunkPosition());guardians.forEach(m->occupied.add(m.chunkPosition()));
        var required=new java.util.TreeSet<Long>();
        for(var chunk:occupied)for(int x=chunk.x-2;x<=chunk.x+2;x++)for(int z=chunk.z-2;z<=chunk.z+2;z++)
            required.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
        for(long key:required)player.serverLevel().getChunk(net.minecraft.world.level.ChunkPos.getX(key),
                net.minecraft.world.level.ChunkPos.getZ(key),net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);
        LOGGER.info("JUDGMENT_PAID_TRIAL_NATIVE completed {} native FULL dependencies for {} occupied room chunks",
                required.size(),occupied.size());
    }

    private static void stageGuardians(java.util.Collection<net.minecraft.world.entity.Mob> guardians){
        for(var mob:guardians){
            mob.setNoAi(true);mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
    }

    private static String readiness(net.minecraft.server.level.ServerPlayer player){
        var level=player.serverLevel();
        var session=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(player.getServer());
        return "owner="+player.position()+", ownerHP="+player.getHealth()+", ownerTicking="+level.isPositionEntityTicking(player.blockPosition())
                +", transferPending="+player.isChangingDimension()+", status="+JudgmentHallTestAccess.status(player)
                +", expected="+(session==null?"none":session.enemies().values().stream().map(m->m.position()
                        +" age="+m.tickCount+" ticking="+level.isPositionEntityTicking(m.blockPosition())
                        +" visible="+(level.getEntity(m.getUUID())==m)+" alive="+m.isAlive()).toList());
    }
}
