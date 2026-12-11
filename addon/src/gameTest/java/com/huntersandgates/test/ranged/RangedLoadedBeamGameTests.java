package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared native terrain components, not executed or registered in the live
 * checkout. No firing source, payment, hostile damage, trial or render proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedLoadedBeamGameTests {
    private static void clear(GameTestHelper h){
        // Entirely inside the original32x16x32 disposable native template.
        for(var p:BlockPos.betweenClosed(new BlockPos(1,3,3),new BlockPos(16,11,14)))h.setBlock(p,Blocks.AIR);
    }
    private static RangedLoadedBeamTrace.Trace trace(GameTestHelper h,FamilyTestFixture f,double height,double width){
        Vec3 start=h.absoluteVec(new Vec3(3.5,height,8.5)),end=h.absoluteVec(new Vec3(13.5,height,8.5));
        f.player.setPos(h.absoluteVec(new Vec3(3.5,4,8.5)));
        var result=RangedLoadedBeamTrace.clip(f.player,start,end,width);
        h.assertTrue(result.denial()==RangedLoadedBeamTrace.Denial.NONE&&result.trace().isPresent(),
                "Original loaded native shape trace must fit its work bounds: "+result.denial());
        return result.trace().orElseThrow();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativewidebeamstopsbeforeitsedgereachesstone")
    public static void nativeWideBeamStopsBeforeItsEdgeReachesStone(GameTestHelper h){
        clear(h);h.setBlock(new BlockPos(9,6,8),Blocks.STONE);
        try(var f=FamilyTestFixture.unawakened(h)){
            var before=f.state().serializeNBT(f.player.registryAccess());
            var wide=trace(h,f,6,4);
            var narrow=trace(h,f,6,1);
            h.assertTrue(wide.obstructed()&&narrow.obstructed(),"Both envelopes meet the original native stone shape");
            h.assertTrue(Math.abs(wide.start().distanceTo(wide.end())-3.5)<2e-5
                            &&Math.abs(narrow.start().distanceTo(narrow.end())-5)<2e-5,
                    "Actual wide edge stops before the center-line endpoint");
            h.assertTrue(before.equals(f.state().serializeNBT(f.player.registryAccess())),
                    "Terrain observation cannot debit/refill/rewrite the native capability");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativediagonalcornerdoesnotbecomeafalsetitanwall")
    public static void nativeDiagonalCornerDoesNotBecomeAFalseTitanWall(GameTestHelper h){
        clear(h);h.setBlock(new BlockPos(9,8,10),Blocks.STONE);
        try(var f=FamilyTestFixture.unawakened(h)){
            var result=trace(h,f,6,4);
            h.assertTrue(!result.obstructed()&&Math.abs(result.start().distanceTo(result.end())-10)<1e-8,
                    "The real native box lies outside the round beam even though its inflated corner overlaps");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativepartialslabshapeisusedinsteadofitsfullblockbox")
    public static void nativePartialSlabShapeIsUsedInsteadOfItsFullBlockBox(GameTestHelper h){
        clear(h);h.setBlock(new BlockPos(9,6,8),Blocks.STONE_SLAB);
        try(var f=FamilyTestFixture.unawakened(h)){
            var narrow=trace(h,f,7.6,1);
            var wide=trace(h,f,7.6,4);
            h.assertTrue(!narrow.obstructed()&&Math.abs(narrow.start().distanceTo(narrow.end())-10)<1e-8,
                    "Standard beam clears the actual native half-height slab");
            h.assertTrue(wide.obstructed()&&wide.start().distanceTo(wide.end())<5,
                    "Titan width still meets the same actual slab shape");
        }
        h.succeed();
    }
}
