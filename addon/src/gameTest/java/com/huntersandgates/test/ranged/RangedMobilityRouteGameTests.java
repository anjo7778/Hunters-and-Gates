package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared native terrain-only cases, not paid movement/evasion acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedMobilityRouteGameTests {
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nestedforecastsretainnativeclearancewithlessactualworkandfreshterrain")
    public static void nestedForecastsRetainNativeClearanceWithLessActualWorkAndFreshTerrain(GameTestHelper h){
        var body=body(h);
        try{
            var original=body.getBoundingBox();
            var delta=new Vec3(2,0,0);var motion=new Vec3(.2,0,.1);
            var boxes=RangedNativeProbe.evasionForecast(original,delta,motion,Vec3.ZERO,4,true);
            int before=RangedNativeProbe.workUse(body);
            for(var box:boxes)h.assertTrue(RangedMobilityRoute.supportedForecast(body,box),"Original per-envelope loaded/floor reference must be clear");
            int reference=RangedNativeProbe.workUse(body)-before;before=RangedNativeProbe.workUse(body);
            h.assertTrue(RangedNativeProbe.forecastBatch(body,boxes),"Original complete geometry and every original floor remain clear");
            int batched=RangedNativeProbe.workUse(body)-before;
            h.assertTrue(batched>0&&batched<reference&&RangedNativeProbe.workUse(body)<=4096,
                    "Actual original same-owner native work falls without any budget reset/raised guard: reference="+reference+", batch="+batched);
            var floor=BlockPos.containing(boxes.getLast().getCenter()).below();
            h.getLevel().setBlockAndUpdate(floor,Blocks.AIR.defaultBlockState());
            h.assertTrue(!RangedNativeProbe.forecastBatch(body,boxes),"A fresh boundary cannot retain the previous full-cube floor fact after its real block is removed");
            h.getLevel().setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
            h.assertTrue(RangedNativeProbe.forecastBatch(body,boxes),"The actual restored floor must be freshly observed, without any actor movement or cached denial");
            h.getLevel().setBlockAndUpdate(BlockPos.containing(boxes.getLast().getCenter()),Blocks.STONE.defaultBlockState());
            h.assertTrue(!RangedNativeProbe.forecastBatch(body,boxes),"The next boundary must freshly reject actual newly placed stone; no cached earlier clearance");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_containedforecastcannotborrowalowerenvelopefloor")
    public static void containedForecastCannotBorrowALowerEnvelopeFloor(GameTestHelper h){
        var body=body(h);
        try{
            var p=body.position();var lower=new AABB(p.x-.25,p.y,p.z-.25,p.x+.25,p.y+2.5,p.z+.25);
            var floating=new AABB(lower.minX+.05,lower.minY+.25,lower.minZ+.05,lower.maxX-.05,lower.maxY-.05,lower.maxZ-.05);
            h.assertTrue(RangedMobilityRoute.supportedForecast(body,lower)&&!RangedMobilityRoute.supportedForecast(body,floating),
                    "Actual original lower box has a native floor while its contained higher box does not");
            h.assertTrue(!RangedNativeProbe.forecastBatch(body,java.util.List.of(lower,floating))&&body.position().equals(p),
                    "Dropping only contained collision queries cannot drop the higher ORIGINAL floor check or create free hover/movement");
        }finally{body.discard();}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_proposeddiagonalstillrequirestheentireoriginalloadedroute")
    public static void proposedDiagonalStillRequiresTheEntireOriginalLoadedRoute(GameTestHelper h){
        var body=body(h);
        try{
            var origin=body.position();var direction=RangedNativeProbe.evasionDirections(new net.minecraft.world.phys.Vec3(0,0,1)).stream()
                    .filter(v->v.x>0&&v.z>0).findFirst().orElseThrow();
            var delta=direction.scale(2.5);var destination=origin.add(delta);
            var clear=RangedMobilityRoute.prepare(body,destination,RangedMobilityRoute.Mode.GROUND_STEP,3,box->true);
            h.assertTrue(clear.plan().isPresent()&&clear.plan().orElseThrow().current(),"Actual full diagonal body sweep and supporting floor must be clear");
            var obstruction=BlockPos.containing(origin.add(delta.scale(.5)));
            h.getLevel().setBlockAndUpdate(obstruction,Blocks.STONE.defaultBlockState());
            var blocked=RangedMobilityRoute.prepare(body,destination,RangedMobilityRoute.Mode.GROUND_STEP,3,box->true);
            h.assertTrue(blocked.plan().isEmpty()&&blocked.denial()==RangedMobilityRoute.Denial.BLOCKED&&body.position().equals(origin),
                    "A diagonal cannot skip the real intervening stone, move a native body, bypass support or issue free evasion");
        }finally{body.discard();}
        h.succeed();
    }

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
