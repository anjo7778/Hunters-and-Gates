package com.huntersandgates.test;

import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real bodies and native steering where opposing traffic used to deadlock. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportTrafficSpacingGameTests {
    @GameTest(template="empty", timeoutTicks=4600, batch="huntersgates_native_transport_spacing")
    public static void opposingTaxisPassInTheirOwnFourMetreLanes(GameTestHelper helper) { trial(helper, false); }

    @GameTest(template="empty", timeoutTicks=4600, batch="huntersgates_native_transport_spacing")
    public static void nativeDriverStillStopsBehindAnOccupiedLane(GameTestHelper helper) { trial(helper, true); }

    private static void trial(GameTestHelper helper, boolean blocked) {
        var level=helper.getLevel(); int x=blocked?802048:801536, z=800000, y=161;
        int minX=(x-16)>>4,maxX=(x+112)>>4,minZ=(z-16)>>4,maxZ=(z+16)>>4;
        for(int cx=minX;cx<=maxX;cx++)for(int cz=minZ;cz<=maxZ;cz++)level.setChunkForced(cx,cz,true);
        for(int xx=x-8;xx<=x+104;xx++)for(int zz=z-8;zz<=z+8;zz++){
            level.setBlock(new BlockPos(xx,y-1,zz),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
            for(int up=0;up<5;up++)level.setBlock(new BlockPos(xx,y+up,zz),Blocks.AIR.defaultBlockState(),2);
        }
        AutomobileEntity[] cars=new AutomobileEntity[2];
        int[] setupTicks={0},ticks={0},stationary={0};boolean[] done={false};double[] last={x+4.5};long started=System.nanoTime();
        var trace=new java.util.ArrayList<String>();
        Runnable cleanup=()->{
            for(var car:cars)if(car!=null){car.hitboxes.forEach(Entity::discard);car.discard();}
            for(int cx=minX;cx<=maxX;cx++)for(int cz=minZ;cz<=maxZ;cz++)level.setChunkForced(cx,cz,false);
        };
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(cars[0]==null){
                    // Forced block chunks may still be awaiting native entity
                    // IO. Do not let one lane start driving while the other
                    // vehicle cannot tick yet; the driving bound is unchanged.
                    var pending=new java.util.ArrayList<String>();
                    for(int cx=minX;cx<=maxX;cx++)for(int cz=minZ;cz<=maxZ;cz++){
                        long key=net.minecraft.world.level.ChunkPos.asLong(cx,cz);
                        boolean loaded=level.areEntitiesLoaded(key),ticking=level.isPositionEntityTicking(new BlockPos(cx*16+8,y,cz*16+8));
                        if(!loaded||!ticking)pending.add(cx+","+cz+"/loaded="+loaded+"/ticking="+ticking);
                    }
                    if(!pending.isEmpty()){
                        if(++setupTicks[0]>=4000||System.nanoTime()-started>=java.util.concurrent.TimeUnit.SECONDS.toNanos(30))
                            helper.fail("Native traffic fixture entity IO did not become ready: "+pending);
                        return;
                    }
                    cars[0]=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",new Vec3(x+4.5,y,z-1.5),-90,true);
                    cars[1]=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",new Vec3(x+(blocked?45.5:92.5),y,z+(blocked?-1.5:2.5)),blocked?-90:90,true);
                    level.addFreshEntity(cars[0]);level.addFreshEntity(cars[1]);
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_TAXI_SPACING_READY blocked={} setup_ticks={} elapsed_ms={}",blocked,setupTicks[0],(System.nanoTime()-started)/1_000_000);
                }
                AutomobileEntity a=cars[0],b=cars[1];
                ticks[0]++;
                AutomobilityAdapter.steer(a,new Vec3(x+99.5,y,z-1.5),false);
                if(blocked)AutomobilityAdapter.halt(b);else AutomobilityAdapter.steer(b,new Vec3(x-2.5,y,z+2.5),false);
                if(ticks[0]==1||ticks[0]%20==0)trace.add("tick="+ticks[0]+" a="+state(a,z-1.5)+" b="+state(b,z+(blocked?-1.5:2.5)));
                helper.assertTrue(!a.isRemoved()&&!b.isRemoved(),"Both real native vehicle identities remain present");
                if(blocked){
                    helper.assertTrue(a.getX()<b.getX()-2,"A stationary car in the same lane remains a real obstacle");
                    stationary[0]=a.getX()>x+20&&Math.abs(a.getX()-last[0])<.005?stationary[0]+1:0;
                    if(stationary[0]>=40){done[0]=true;cleanup.run();helper.succeed();}
                }else if(a.getX()>x+85&&b.getX()<x+12){
                    helper.assertTrue(Math.abs(a.getZ()-(z-1.5))<.25&&Math.abs(b.getZ()-(z+2.5))<.25,
                            "Opposing taxis pass continuously in the two planned lanes without collision or lateral detours: tick="+ticks[0]
                                    +" a="+state(a,z-1.5)+" b="+state(b,z+2.5)+" trace="+trace);
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_TAXI_SPACING_PASSED tick={} a={} b={} trace={}",ticks[0],state(a,z-1.5),state(b,z+2.5),trace);
                    done[0]=true;cleanup.run();helper.succeed();
                }
                last[0]=a.getX();
                if(ticks[0]>=580)helper.fail("Native traffic did not complete: a="+state(a,z-1.5)+" b="+state(b,z+(blocked?-1.5:2.5))+" trace="+trace);
            }catch(RuntimeException|Error failure){done[0]=true;cleanup.run();throw failure;}
        });
    }
    private static String state(AutomobileEntity car,double lane){
        int collision;
        try{var field=AutomobileEntity.class.getDeclaredField("hadVehicleCollision");field.setAccessible(true);collision=field.getInt(car);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
        var level=(net.minecraft.server.level.ServerLevel)car.level();
        return "{pos="+car.position()+",lane_error="+(car.getZ()-lane)+",yaw="+car.getYRot()+",speed="+car.getHSpeed()
                +",motion="+car.getDeltaMovement()+",native_ticks="+car.tickCount+",collision="+collision
                +",entity_loaded="+level.areEntitiesLoaded(car.chunkPosition().toLong())+",ticking="+level.isPositionEntityTicking(car.blockPosition())
                +",driver="+((CityAutopilotAttachment)car.getFrontAttachment()).stopReason()+"}";
    }
}
