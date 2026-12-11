package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared native terrain-only cases, not paid movement/evasion acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedMobilityRouteGameTests {
    private static Zombie body(GameTestHelper h){
        for(int x=2;x<=9;x++)for(int z=2;z<=5;z++){
            h.setBlock(new BlockPos(x,2,z),Blocks.STONE);
            for(int y=3;y<=6;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        var body=EntityType.ZOMBIE.create(h.getLevel());h.assertTrue(body!=null,"Native living body");
        var origin=h.absolutePos(new BlockPos(3,3,3));body.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
        body.setNoAi(true);body.setNoGravity(true);
        h.assertTrue(h.getLevel().addFreshEntity(body),"Original native spatial index owns the body");return body;
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_rangedmovementcannotskipaninterveningwallorgroundgap")
    public static void rangedMovementCannotSkipAnInterveningWallOrGroundGap(GameTestHelper h){
        var body=body(h);
        try{
            var end=body.position().add(4,0,0);
            var clear=RangedMobilityRoute.prepare(body,end,RangedMobilityRoute.Mode.GROUND_STEP,8,b->true);
            h.assertTrue(clear.denial()==RangedMobilityRoute.Denial.NONE,"Actual loaded floor and entire swept route are clear");
            for(int y=3;y<=5;y++)h.setBlock(new BlockPos(5,y,3),Blocks.STONE);
            h.assertTrue(!clear.plan().orElseThrow().current(),"A newly blocked real route invalidates its old plan");
            h.assertTrue(!RangedMobilityRoute.supportedForecast(body,body.getBoundingBox().minmax(body.getBoundingBox().move(4,0,0))),"The full current evasion forecast independently rejects the same actual intervening wall");
            for(int y=3;y<=5;y++)h.setBlock(new BlockPos(5,y,3),Blocks.AIR);
            for(int x=4;x<=6;x++)for(int z=2;z<=4;z++)h.setBlock(new BlockPos(x,2,z),Blocks.AIR);
            var gap=RangedMobilityRoute.prepare(body,end,RangedMobilityRoute.Mode.GROUND_STEP,8,b->true);
            h.assertTrue(gap.denial()==RangedMobilityRoute.Denial.UNSUPPORTED,"Clear air over a real floor gap is not a grounded escape");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_rangedshortcutchecksoriginalboundaryandactuallandinghazards")
    public static void rangedShortcutChecksOriginalBoundaryAndActualLandingHazards(GameTestHelper h){
        var body=body(h);
        try{
            var end=body.position().add(3,0,0);var before=body.position();
            var denied=RangedMobilityRoute.prepare(body,end,RangedMobilityRoute.Mode.SHORTCUT,8,b->false);
            h.assertTrue(denied.denial()==RangedMobilityRoute.Denial.BOUNDARY,"Native boundary veto is not ignored by a clear destination");
            h.setBlock(new BlockPos(6,2,3),Blocks.MAGMA_BLOCK);
            var hot=RangedMobilityRoute.prepare(body,end,RangedMobilityRoute.Mode.SHORTCUT,8,b->true);
            h.assertTrue(hot.denial()==RangedMobilityRoute.Denial.HAZARD,"Actual landing contact includes the hazardous native floor");
            h.assertTrue(body.position().equals(before),"Geometry observations never teleport or move the original actor");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativeforecastfullfloorproofstillrejectsaninteriorgapandhazard")
    public static void nativeForecastFullFloorProofStillRejectsAnInteriorGapAndHazard(GameTestHelper h){
        var body=body(h);
        try{
            var envelope=body.getBoundingBox().minmax(body.getBoundingBox().move(3,0,0));var before=body.position();
            h.assertTrue(RangedMobilityRoute.supportedForecast(body,envelope),"Complete original full-block native floor supports the entire bounded forecast");
            h.setBlock(new BlockPos(5,2,3),Blocks.AIR);
            h.assertTrue(!RangedMobilityRoute.supportedForecast(body,envelope),"An interior hole cannot hide behind supported endpoints or full adjacent cubes");
            h.setBlock(new BlockPos(5,2,3),Blocks.MAGMA_BLOCK);
            h.assertTrue(!RangedMobilityRoute.supportedForecast(body,envelope),"A full collision cube is still unsafe when its actual native material is hazardous");
            h.assertTrue(body.position().equals(before),"Native floor observation never moves the original body");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativeforecastpartialfloorusesactualcollisionsupport")
    public static void nativeForecastPartialFloorUsesActualCollisionSupport(GameTestHelper h){
        var body=body(h);
        try{
            for(int x=2;x<=9;x++)for(int z=2;z<=5;z++)h.setBlock(new BlockPos(x,2,z),Blocks.STONE_SLAB);
            body.setPos(body.getX(),body.getY()-.5,body.getZ());
            var envelope=body.getBoundingBox().minmax(body.getBoundingBox().move(3,0,0));
            h.assertTrue(RangedMobilityRoute.supportedForecast(body,envelope),"Native partial slabs use actual collision probes, never a fabricated full-cube shortcut");
            h.setBlock(new BlockPos(5,2,3),Blocks.AIR);
            h.assertTrue(!RangedMobilityRoute.supportedForecast(body,envelope),"A partial-floor gap still vetoes the full original forecast");
        }finally{body.discard();}
        h.succeed();
    }
}
