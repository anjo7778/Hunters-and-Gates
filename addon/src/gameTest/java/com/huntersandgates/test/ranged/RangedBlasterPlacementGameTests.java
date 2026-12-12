package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Prepared actual-world geometry component, not executed combat acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedBlasterPlacementGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void preparedGasterCannotActivateAfterItsActualSkullHullBecomesStone(GameTestHelper h){
        for(var pos:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(pos,Blocks.AIR);
        try(var f=FamilyTestFixture.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            f.qualifyNativeJobIdentity(h,"judgment");
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setYRot(0);f.player.setXRot(0);
            f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));
            try{
                var observed=RangedCombatObservation.capture(f.player,32,target.getUUID(),body->body==target).orElseThrow();
                var choices=new RangedPreferences.Gaster(RangedPreferences.Formation.WALL,RangedPreferences.Firing.SINGLE,
                        RangedPreferences.BlasterType.STANDARD,1,1,RangedPreferences.Targeting.FOCUS,RangedPreferences.Persistence.FOLLOW);
                var plan=RangedBlasterGeometryPlan.prepare(f.player,observed,choices,List.of(RangedBlasterGeometryPlan.Kind.STANDARD),32).plan().orElseThrow();
                double mana=f.state().MP;int before=RangedNativeProbe.workUse(f.player);
                h.assertTrue(plan.currentActivation(f.player),"The actual loaded complete skull and owner-to-muzzle path are initially clear");
                var wall=BlockPos.containing(plan.nodes().getFirst().origin());
                h.getLevel().setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
                h.assertTrue(!plan.currentActivation(f.player),"A previously prepared Gaster cannot borrow clearance after actual stone fills its skull");
                h.getLevel().setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
                h.assertTrue(plan.currentActivation(f.player)&&f.state().MP==mana&&RangedNativeProbe.workUse(f.player)>before,
                        "Each fresh proof consumes unchanged work and observes actual terrain, without payment, source or grant");
                var node=plan.nodes().getFirst();var actualHull=new AABB(node.origin(),node.origin()).inflate(node.kind().skullRadius);
                int claims=0;while(claims<128&&RangedNativeProbe.consumeMuzzleWork(f.player,actualHull))claims++;
                h.assertTrue(RangedNativeProbe.muzzleStatus(plan).equals("WORK_BUDGET")&&!plan.currentActivation(f.player)
                                &&RangedNativeProbe.workUse(f.player)<=4096&&f.state().MP==mana,
                        "Exhausting the original bounded muzzle work keeps a distinct refusal, never clearance, reset, payment or an effect");
            }finally{target.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_autocanfindclearwallwhileexplicitblockedwingremainsexact")
    public static void autoCanFindClearWallWhileExplicitBlockedWingRemainsExact(GameTestHelper h){
        for(var p:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(p,Blocks.AIR);
        try(var f=FamilyTestFixture.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Native awakening fixture");
            f.qualifyNativeJobIdentity(h,"judgment");
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setYRot(0);f.player.setXRot(0);
            f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));
            try{
                h.setBlock(new BlockPos(10,3,10),Blocks.STONE);
                double mana=f.state().MP;
                var observation=RangedCombatObservation.capture(f.player,32,target.getUUID(),body->body==target).orElseThrow();
                var auto=new RangedPreferences.Gaster(RangedPreferences.Formation.AUTO,RangedPreferences.Firing.AUTO,
                        RangedPreferences.BlasterType.STANDARD,1,0,RangedPreferences.Targeting.FOCUS,RangedPreferences.Persistence.FOLLOW);
                var kinds=List.of(RangedBlasterGeometryPlan.Kind.STANDARD);
                var wall=RangedBlasterGeometryPlan.prepare(f.player,observation,auto,kinds,32);
                h.assertTrue(wall.plan().isPresent(),"Auto must find clear alternate loaded geometry: "+wall.denial());
                var plan=wall.plan().orElseThrow();
                h.assertTrue(plan.requested().equals(auto)&&plan.actualFormation()==RangedPreferences.Formation.WALL
                        &&plan.nodes().size()==1&&plan.weightedPoints()==1&&plan.originalTarget(0).orElseThrow()==target,
                        "Fallback preserves Auto intent, exact point count and original target");
                var explicit=new RangedPreferences.Gaster(RangedPreferences.Formation.WING,auto.firing(),auto.type(),1,0,auto.targeting(),auto.persistence());
                var blocked=RangedBlasterGeometryPlan.prepare(f.player,observation,explicit,kinds,32);
                h.assertTrue(blocked.plan().isEmpty()&&blocked.denial()==RangedBlasterGeometryPlan.Denial.NO_CLEAR_MUZZLE,
                        "An explicit blocked Wing never silently changes formation");
                h.assertTrue(f.state().MP==mana&&plan.currentObservation(f.player),"Read-only planning grants no payment or source");
            }finally{target.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_nativemixedbatchusesonegridandcannotoverlapanearliertitan")
    public static void nativeMixedBatchUsesOneGridAndCannotOverlapAnEarlierTitan(GameTestHelper h){
        for(var p:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(p,Blocks.AIR);
        try(var f=FamilyTestFixture.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Native awakening fixture");
            f.qualifyNativeJobIdentity(h,"judgment");
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(16,2,18));
            try{
                double mana=f.state().MP;
                var observation=RangedCombatObservation.capture(f.player,32,target.getUUID(),body->body==target).orElseThrow();
                var settings=new RangedPreferences.Gaster(RangedPreferences.Formation.AUTO,RangedPreferences.Firing.AUTO,
                        RangedPreferences.BlasterType.MIXED,5,0,RangedPreferences.Targeting.FOCUS,RangedPreferences.Persistence.FOLLOW);
                var standard=RangedBlasterGeometryPlan.Kind.STANDARD;
                var result=RangedBlasterGeometryPlan.prepare(f.player,observation,settings,
                        List.of(RangedBlasterGeometryPlan.Kind.TITAN,standard,standard,standard,standard),32);
                h.assertTrue(result.plan().isPresent(),"Actual loaded native mixed geometry must prepare: "+result.denial());
                var plan=result.plan().orElseThrow();
                h.assertTrue(plan.actualFormation()==RangedPreferences.Formation.CIRCLE&&plan.weightedPoints()==7,
                        "Auto uses the larger common grid while preserving all five requested nodes and actual weighted work");
                for(int i=0;i<plan.nodes().size();i++)for(int j=0;j<i;j++){
                    var one=plan.nodes().get(i);var two=plan.nodes().get(j);
                    h.assertTrue(!new AABB(one.origin(),one.origin()).inflate(one.kind().skullRadius)
                                    .intersects(new AABB(two.origin(),two.origin()).inflate(two.kind().skullRadius)),
                            "No new Standard skull may overlap the earlier Titan");
                }
                h.assertTrue(plan.currentObservation(f.player)&&f.state().MP==mana,
                        "The original native body is still observed; this geometry test grants no resource payment or effects");
            }finally{target.discard();}
        }
        h.succeed();
    }
}
