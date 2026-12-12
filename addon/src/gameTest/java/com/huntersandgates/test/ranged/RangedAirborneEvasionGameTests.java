package com.huntersandgates.test.ranged;

import com.huntersandgates.test.TestHunters;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

/** Actual native physics/spatial components only, not paid player evasion or
 * flight/hover availability, earned progression or a real-client proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedAirborneEvasionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_judgment_air_floor")
    public static void airborneNeedsActualFeetClearanceAndFreshSafeNativeLanding(GameTestHelper h){
        for(int x=2;x<=12;x++)for(int z=2;z<=12;z++){
            h.setBlock(new BlockPos(x,2,z),Blocks.STONE);
            for(int y=3;y<=10;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        try(var f=TestHunters.unawakened(h)){
            f.player.setPos(h.absoluteVec(new Vec3(4.5,3,4.5)));h.getLevel().addNewPlayer(f.player);f.player.setOnGround(false);
            double mana=f.state().MP;var initial=f.player.position();double gravity=f.player.getGravity();
            h.assertTrue(!RangedNativeProbe.airborneCurrent(f.player,gravity,initial.add(2,0,0)),"An onGround=false flag over the actual floor cannot manufacture paid airborne admission");
            f.player.setPos(initial.add(0,1.5,0));var destination=f.player.position().add(2,0,0);
            h.assertTrue(RangedNativeProbe.airborneCurrent(f.player,gravity,destination),"Actual feet clearance and loaded safe nearby native floor permit ONLY read-only aerial preparation");
            var floor=h.absolutePos(new BlockPos(6,2,4));h.getLevel().setBlockAndUpdate(floor,Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(!RangedNativeProbe.airborneCurrent(f.player,gravity,destination),"Fresh validation must reject a real hazardous landing even while the air is clear");
            h.getLevel().setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
            h.assertTrue(RangedNativeProbe.airborneCurrent(f.player,gravity,destination),"Actual restored floor is freshly re-read, not a permanent earlier denial/cache");
            f.player.setNoGravity(true);h.assertTrue(!RangedNativeProbe.airborneCurrent(f.player,gravity,destination),"NoGravity cannot impersonate ordinary paid falling/jumping evasion");
            h.assertTrue(f.state().MP==mana,"Spatial observation creates no native debit, paid movement or resource grant");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_judgment_air_motion")
    public static void auditedAirEnvelopeContainsEightActualOriginalNativePhysicsTicks(GameTestHelper h){
        for(int x=2;x<=12;x++)for(int z=2;z<=12;z++)for(int y=3;y<=15;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        // Original ArmorStand delegates to LivingEntity.travel while it is
        // neither a marker nor NoGravity. It has no voluntary hostile goals
        // to replace/disable. A NoAI Mob can skip effective native travel.
        var body=EntityType.ARMOR_STAND.create(h.getLevel());h.assertTrue(body!=null,"Original native physics body required");
        h.assertTrue(!body.isMarker()&&!body.isNoGravity()&&body.isEffectiveAi(),"Actual unmodified native LivingEntity gravity/travel must be enabled");
        var origin=h.absoluteVec(new Vec3(4.5,10,4.5));var motion=new Vec3(.2,.36,.1);
        body.setPos(origin);body.setDeltaMovement(motion);h.assertTrue(h.getLevel().addFreshEntity(body),"Actual original entity joins its native ticking world");
        int before=body.tickCount;var boxes=RangedNativeProbe.airborneForecast(body.getBoundingBox(),Vec3.ZERO,motion,motion,8,body.getGravity());
        double[] peak={origin.y};
        h.onEachTick(()->{
            int elapsed=body.tickCount-before;if(elapsed==0)return;
            h.assertTrue(elapsed<=8,"Observe each original native body tick without manually ticking or replacing it");
            peak[0]=Math.max(peak[0],body.getY());
            var outer=boxes.get(elapsed-1);var actual=body.getBoundingBox();double e=1e-5;
            h.assertTrue(outer.minX<=actual.minX+e&&outer.minY<=actual.minY+e&&outer.minZ<=actual.minZ+e
                    &&outer.maxX+e>=actual.maxX&&outer.maxY+e>=actual.maxY&&outer.maxZ+e>=actual.maxZ,
                    "Complete audited native gravity interval must enclose actual original body at native tick"+elapsed+": actual="+actual+", forecast="+outer);
            if(elapsed==8){
                h.assertTrue(!body.isNoGravity()&&body.getGravity()>0&&peak[0]>origin.y+.25&&body.getY()<peak[0]-.05&&body.getDeltaMovement().y<-.05,
                        "The real native body must actually rise AND fall under positive original gravity; a stationary held box cannot stand in for native physics: origin="+origin+",peak="+peak[0]+",position="+body.position()+",velocity="+body.getDeltaMovement()+",gravity="+body.getGravity());
                h.assertTrue(body.getX()>origin.x+.2&&body.getZ()>origin.z+.1,"The original native ticks must also carry actual horizontal drift without any manual body move");
                body.discard();h.succeed();
            }
        });
    }
}
