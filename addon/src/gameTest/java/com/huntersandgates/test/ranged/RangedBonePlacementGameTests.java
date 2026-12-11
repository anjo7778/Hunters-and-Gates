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
