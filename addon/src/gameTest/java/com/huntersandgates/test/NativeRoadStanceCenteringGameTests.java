package com.huntersandgates.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

/** Actual native centering only; this authored component creates no repair,
 * material, payment, traveled commute or restart receipt. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadStanceCenteringGameTests {
    @GameTest(template="empty",batch="huntersgates_native_road_stance_clearance",timeoutTicks=240)
    public static void nativeRoadStanceClearsItsActualNeighbourWithoutIgnoringOccupancy(GameTestHelper h)throws Exception{
        var level=h.getLevel();var feet=h.absolutePos(new BlockPos(3,3,3));var next=feet.east();
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            level.setBlock(feet.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
            level.setBlock(feet.offset(x,0,z),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(feet.offset(x,1,z),Blocks.AIR.defaultBlockState(),2);
        }
        var body=new Villager(EntityType.VILLAGER,level);body.setPersistenceRequired();
        body.setPos(feet.getX()+.709580629,feet.getY(),feet.getZ()+.410944453);
        h.assertTrue(level.addFreshEntity(body),"The authored native body is published once at the observed edge offset");
        var cell=new AABB(next);
        h.assertTrue(body.getBoundingBox().intersects(cell),"The actual .6-wide body intersects the adjacent empty backfill cell");
        h.assertTrue(body.distanceToSqr(Vec3.atBottomCenterOf(feet))<.25*.25,"The unsafe edge offset is already within the old .25 stance radius");
        var navigate=Class.forName("com.huntersandgates.citylife.HunterCityTravel").getDeclaredMethod("navigateTransit",ServerLevel.class,Mob.class,BlockPos.class,double.class,double.class);
        navigate.setAccessible(true);
        var previous=new Vec3[]{body.position()};var started=level.getGameTime();
        h.onEachTick(()->{
            h.assertTrue(body.isAlive()&&level.getEntity(body.getUUID())==body&&!body.isNoAi()&&!body.isNoGravity()&&!body.isPassenger(),"Centering retains the original actual native body, AI, gravity and walking");
            h.assertTrue(body.position().distanceTo(previous[0])<=1.5,"Every actual ordinary native frame keeps its existing movement bound");previous[0]=body.position();
            if(!body.getBoundingBox().intersects(cell)&&body.distanceToSqr(Vec3.atBottomCenterOf(feet))<=.1*.1){
                h.assertTrue(level.getEntities(body,cell).isEmpty()&&level.getBlockState(next).isAir(),"Native centering actually clears the unchanged empty cell before any placement");
                body.discard();h.succeed();return;
            }
            h.assertTrue(level.getGameTime()-started<200,"Native centering uses at most 200 normal ticks");
            try{navigate.invoke(null,level,body,feet,.1,.8);}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        });
    }
}
