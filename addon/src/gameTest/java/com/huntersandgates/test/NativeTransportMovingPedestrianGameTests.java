package com.huntersandgates.test;

import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite unmarked crossing: native walking, braking and collision, with no
 * position writes after the two original entity publications. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportMovingPedestrianGameTests {
    @GameTest(template="empty",batch="huntersgates_native_moving_pedestrian",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1602)
    public static void nativeTaxiAnticipatesAPersonWalkingIntoItsLane(GameTestHelper helper){
        var scene=new Scene(helper);
        NativeFixtureReadiness.run(helper,"moving_pedestrian",()->NativeFixtureReadiness.ready(scene.level,scene.chunks,161),
                1600,scene::step,scene::close,scene::diagnostic);
    }
    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;final ServerLevel level;final Set<Long> chunks=new HashSet<>();
        final Vec3 origin=new Vec3(813312.5,161,800000.5);
        AutomobileEntity car;CrossingCow person;boolean anticipated,closed;double walked;Vec3 previous;
        Scene(GameTestHelper helper){
            this.helper=helper;level=helper.getLevel();
            for(int x=((int)origin.x-16)>>4;x<=((int)origin.x+16)>>4;x++)
                for(int z=((int)origin.z-8)>>4;z<=((int)origin.z+64)>>4;z++){
                    long key=ChunkPos.asLong(x,z);helper.assertFalse(level.getForcedChunks().contains(key),"Scene owns only fresh fixture tickets");
                    chunks.add(key);level.setChunkForced(x,z,true);level.getChunk(x,z);
                }
            for(int x=(int)origin.x-16;x<=(int)origin.x+16;x++)for(int z=(int)origin.z-8;z<=(int)origin.z+64;z++){
                level.setBlock(new BlockPos(x,160,z),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
                for(int y=161;y<=165;y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),2);
            }
        }
        void step(){
            if(car==null){
                car=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_taxi",origin,0,true);
                helper.assertTrue(level.addFreshEntity(car),"Original taxi is registered once after entity readiness");
            }
            AutomobilityAdapter.steer(car,origin.add(0,0,58),false);
            if(person==null&&car.getZ()-origin.z>=10){
                person=new CrossingCow(level);person.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.5);
                person.setPersistenceRequired();person.setPos(origin.add(8,0,20));previous=person.position();
                helper.assertTrue(level.addFreshEntity(person)&&!person.isNoAi()&&!person.isNoGravity(),"The crossing body starts once with native AI and gravity");
            }
            if(person==null)return;
            walked+=person.position().distanceTo(previous);previous=person.position();
            person.getNavigation().moveTo(origin.x-12,origin.y,origin.z+20,1.05);
            helper.assertTrue(person.isAlive()&&person.getHealth()==person.getMaxHealth()
                    &&car.hitboxes.stream().filter(h->!h.isRemoved()).noneMatch(h->h.getBoundingBox().intersects(person.getBoundingBox())),
                    "A person crossing under native walking never receives automobile damage or overlaps a native body: "+diagnostic());
            if(car.getFrontAttachment() instanceof CityAutopilotAttachment driver&&driver.stopReason().equals("pedestrian:"+person.getUUID())){
                var movement=car.getLookAngle().multiply(1,0,1).normalize().scale(3+.55*9);
                boolean currentOverlap=car.hitboxes.stream().filter(h->!h.isRemoved())
                        .anyMatch(h->h.getBoundingBox().inflate(.12,.1,.12).expandTowards(movement).intersects(person.getBoundingBox()));
                anticipated|=!currentOverlap&&person.getDeltaMovement().horizontalDistanceSqr()>.001;
            }
            if(car.getZ()-origin.z>48){
                helper.assertTrue(anticipated&&person.getX()<origin.x-4&&walked>=12,"Real motion must trigger early braking, complete the crossing and then release the taxi: "+diagnostic());
                close();helper.succeed();
            }
        }
        String diagnostic(){return "car="+(car==null?null:car.position())+"/person="+(person==null?null:person.position())
                +"/walked="+walked+"/anticipated="+anticipated+"/stop="+(car!=null&&car.getFrontAttachment() instanceof CityAutopilotAttachment d?d.stopReason():"none");}
        @Override public void close(){if(closed)return;closed=true;if(car!=null){car.hitboxes.forEach(Entity::discard);car.discard();}
            if(person!=null)person.discard();for(long key:chunks)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);}
    }
    /** Only competing wander goals are absent; native navigation, movement,
     * support, gravity, damage and collision run unchanged on entity ticks. */
    private static final class CrossingCow extends Cow {
        CrossingCow(ServerLevel level){super(EntityType.COW,level);}
        @Override protected void registerGoals(){}
    }
}
