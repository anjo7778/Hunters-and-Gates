package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.power.*;
import com.huntersandgates.test.TestHunters;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Real loaded shape checks only; controlled component fixtures grant no
 * combat, payment, native learning, actor readiness or progression proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedBonePlacementGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void centeredEruptionKeepsTheActualNativeFloorRodAndTelegraphGuards(GameTestHelper h){
        for(int x=2;x<=22;x++)for(int z=2;z<=22;z++){
            h.setBlock(new BlockPos(x,2,z),Blocks.STONE);
            for(int y=3;y<=9;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        try(var f=TestHunters.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);f.player.setPos(h.absoluteVec(new Vec3(8.5,3,8.5)));f.player.setNoGravity(true);
            h.getLevel().addNewPlayer(f.player);var body=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,3,16));
            try{
                var target=new RangedBoneProgram.Target(body.getUUID(),body.position(),body.getEyePosition(),new Vec3(0,-.0784,0));
                var program=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),new Vec3(0,0,1),RangedPreferences.BonePattern.ERUPTION,
                        java.util.Collections.nCopies(8,RangedBoneProgram.Kind.STANDARD),java.util.Collections.nCopies(8,RangedBoneProgram.Color.ORANGE),java.util.Collections.nCopies(8,target),100,40);
                double mana=f.state().MP;float health=body.getHealth();var first=program.bones().getFirst();
                h.assertTrue(first.fireTick()>=8&&RangedBoneProgram.condition(first.color(),0)
                        &&RangedBeamGeometry.intersects(first.baseAt(first.fireTick()),first.tipAt(first.fireTick()),first.kind().radius*2,body.getBoundingBox()),
                        "The actual original stationary body is in its fully telegraphed committed orange center; no instantaneous damage is issued");
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("NONE"),"Every actual full rod remains above the real loaded native floor");
                var obstruction=BlockPos.containing(first.tipAt(0));var original=h.getLevel().getBlockState(obstruction);
                try{
                    h.getLevel().setBlockAndUpdate(obstruction,Blocks.STONE.defaultBlockState());
                    h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("TERRAIN"),"A centered target never overrides the new actual solid full-rod obstruction");
                }finally{h.getLevel().setBlockAndUpdate(obstruction,original);}
                h.assertTrue(f.state().MP==mana&&body.getHealth()==health,"Native preparation changes no original bank or HP, creates no paid hit and grants no progress");
            }finally{body.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void smallerAutoBarrageMustProveItsWholeRodFitsTheRealOneBlockOpening(GameTestHelper h){
        for(var pos:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(pos,Blocks.AIR);
        try(var f=TestHunters.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
            h.getLevel().addNewPlayer(f.player);
            var body=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));
            try{
                for(int x:new int[]{7,9})for(int y=2;y<=5;y++)for(int z=11;z<=13;z++)h.setBlock(new BlockPos(x,y,z),Blocks.STONE);
                var target=new RangedBoneProgram.Target(body.getUUID(),body.position(),body.getEyePosition(),Vec3.ZERO);
                double mana=f.state().MP;int before=RangedNativeProbe.workUse(f.player);
                var pattern=RangedPreferences.BonePattern.BARRAGE;
                var counts=RangedNativeProbe.boneCounts(4,false,pattern);
                h.assertTrue(counts.equals(List.of(4,2,1))&&RangedNativeProbe.boneCounts(4,true,pattern).equals(List.of(4)),
                        "Production Auto proposes smaller complete workloads; manual4 remains exact");
                for(int count:counts){
                    var program=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),pattern,
                            java.util.Collections.nCopies(count,RangedBoneProgram.Kind.STANDARD),java.util.Collections.nCopies(count,RangedBoneProgram.Color.WHITE),
                            java.util.Collections.nCopies(count,target),100,40);
                    h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals(count==4?"TERRAIN":"NONE"),
                            "Actual complete centered native rods must be blocked at4 and clear at"+count);
                    h.assertTrue(program.weightedPoints()==count&&program.bones().size()==count&&program.selectedRawOutput()==100,
                            "A smaller proposal contains exactly its real work, retaining selected output");
                    h.setBlock(new BlockPos(8,3,11),Blocks.STONE);
                    h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("TERRAIN"),
                            "No earlier clear proposal proves a newly obstructed opening safe");
                    h.setBlock(new BlockPos(8,3,11),Blocks.AIR);
                }
                h.assertTrue(f.state().MP==mana&&RangedNativeProbe.workUse(f.player)>before&&RangedNativeProbe.workUse(f.player)<=4096,
                        "Read-only proposals consume the same original bounded work budget without native payment or source");
            }finally{body.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void repeatedBoneOriginCannotBorrowClearanceFromAnotherAim(GameTestHelper h){
        for(var pos:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(pos,Blocks.AIR);
        try(var f=TestHunters.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
            h.getLevel().addNewPlayer(f.player);
            var first=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));var second=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(18,2,20));
            try{
                var one=new RangedBoneProgram.Target(first.getUUID(),first.position(),first.getEyePosition(),Vec3.ZERO);
                var two=new RangedBoneProgram.Target(second.getUUID(),second.position(),second.getEyePosition(),Vec3.ZERO);
                var assigned=new java.util.ArrayList<RangedBoneProgram.Target>();assigned.addAll(java.util.Collections.nCopies(8,one));assigned.addAll(java.util.Collections.nCopies(8,two));
                var program=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),RangedPreferences.BonePattern.BARRAGE,
                        java.util.Collections.nCopies(16,RangedBoneProgram.Kind.STANDARD),java.util.Collections.nCopies(16,RangedBoneProgram.Color.WHITE),assigned,100,40);
                var original=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),RangedPreferences.BonePattern.BARRAGE,
                        java.util.Collections.nCopies(8,RangedBoneProgram.Kind.STANDARD),java.util.Collections.nCopies(8,RangedBoneProgram.Color.WHITE),java.util.Collections.nCopies(8,one),100,40);
                h.assertTrue(program.bones().get(0).origin().equals(program.bones().get(8).origin())
                        &&!program.bones().get(0).tipAt(0).equals(program.bones().get(8).tipAt(0)),"Actual repeated emitter origin has two different authored rod directions");
                h.getLevel().setBlockAndUpdate(BlockPos.containing(program.bones().get(8).tipAt(0)),Blocks.STONE.defaultBlockState());double mana=f.state().MP;
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,original).equals("NONE"),"First complete native row is clear beside the actual stone");
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("TERRAIN")&&f.state().MP==mana,
                        "Later different aim at the same origin must receive its OWN native full-width trace, without effects/payment");
            }finally{first.discard();second.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void clearBoneOriginCannotAdmitARodThroughActualNativeStone(GameTestHelper h){
        for(var pos:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(pos,Blocks.AIR);
        try(var f=TestHunters.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
            h.getLevel().addNewPlayer(f.player);
            var body=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));
            try{
                var target=new RangedBoneProgram.Target(body.getUUID(),body.position(),body.getEyePosition(),Vec3.ZERO);
                var program=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),RangedPreferences.BonePattern.BARRAGE,
                        List.of(RangedBoneProgram.Kind.STANDARD),List.of(RangedBoneProgram.Color.WHITE),List.of(target),100,40);
                var bone=program.bones().getFirst();var wall=BlockPos.containing(bone.tipAt(0));double mana=f.state().MP;
                h.getLevel().setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
                var origin=RangedLoadedBeamTrace.clip(f.player,bone.origin(),bone.origin().add(0,.01,0),bone.kind().radius*2).trace().orElseThrow();
                h.assertTrue(!origin.obstructed(),"Old origin-only check is actually clear while the complete rod enters stone");
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("TERRAIN"),"Native preparation must reject the complete actual rod, including its tip and width");
                h.getLevel().setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,program).equals("NONE")&&f.state().MP==mana,
                        "Fresh full native rod check can prove the now-clear shape without native debit/refill or source");
            }finally{body.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void blockedBarrageAndClearEruptionRemainDifferentLoadedProposals(GameTestHelper h){
        for(var pos:BlockPos.betweenClosed(new BlockPos(2,2,2),new BlockPos(26,12,26)))h.setBlock(pos,Blocks.AIR);
        try(var f=TestHunters.unawakened(h)){
            h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Original native class fixture");
            PowerProfiles.assignForTest(f.player,PowerFamily.SANS);
            f.player.setPos(h.absoluteVec(new Vec3(8.5,2,10.5)));f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
            h.getLevel().addNewPlayer(f.player);
            var body=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,20));
            try{
                var target=new RangedBoneProgram.Target(body.getUUID(),body.position(),body.getEyePosition(),Vec3.ZERO);
                var kinds=List.of(RangedBoneProgram.Kind.STANDARD);var colors=List.of(RangedBoneProgram.Color.WHITE);
                var barrage=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),RangedPreferences.BonePattern.BARRAGE,kinds,colors,List.of(target),100,40);
                var eruption=RangedBoneProgram.layout(f.player.position(),f.player.getEyePosition(),f.player.getLookAngle(),RangedPreferences.BonePattern.ERUPTION,kinds,colors,List.of(target),100,40);
                h.getLevel().setBlockAndUpdate(BlockPos.containing(barrage.bones().getFirst().origin()),Blocks.STONE.defaultBlockState());
                double mana=f.state().MP;int before=RangedNativeProbe.workUse(f.player);
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,barrage).equals("TERRAIN"),"Original full-width barrage origin really intersects stone");
                int blocked=RangedNativeProbe.workUse(f.player);
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,eruption).equals("NONE"),"Separate original loaded eruption origin is actually clear");
                h.assertTrue(blocked>before&&RangedNativeProbe.workUse(f.player)>blocked&&RangedNativeProbe.workUse(f.player)<=4096,
                        "Both original geometry proposals consume the same unchanged owner budget");
                h.assertTrue(f.state().MP==mana&&barrage.weightedPoints()==1&&eruption.weightedPoints()==1&&barrage.nativeEntryPrice()==eruption.nativeEntryPrice(),
                        "Read-only alternatives neither debit/refill nor change the exact requested workload");
                h.getLevel().setBlockAndUpdate(BlockPos.containing(eruption.bones().getFirst().origin()),Blocks.STONE.defaultBlockState());
                h.assertTrue(RangedNativeProbe.boneGeometry(f.player,eruption).equals("TERRAIN"),"A now-blocked alternative cannot inherit its earlier clear observation");
            }finally{body.discard();}
        }
        h.succeed();
    }
}
