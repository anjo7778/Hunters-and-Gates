package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Authored displaced on-duty checkpoint and actual native approach only.
 * No traveled commute, procurement, paid restoration or restart claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadWorkerApproachGameTests {
    @GameTest(template="empty",batch="huntersgates_native_road_worker_approach",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_200)
    public static void originalNativeRoadWorkerApproachesFromBeyondDirectPathRangeAndReleasesOnlyItsOwnIntent(GameTestHelper h)throws Exception{
        var run=new Approach(h);
        NativeFixtureReadiness.run(h,"native_road_worker_approach",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),1_200,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,()->"started="+run.started+",walked="+run.walked);
    }
    private static final class Approach implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;
        NativeJourneyVillager body;CityLifeState.RepairJob job;BlockPos target;Vec3 previous;long previousTick,started=-1;double walked;boolean passed,closed;
        Approach(GameTestHelper h)throws Exception{
            this.h=h;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,"native-road-worker-approach-scene.json",true,true,true,new Point(1_400_000,900_000));
        }
        void prepare()throws Exception{
            var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
            var accessClass=Class.forName("com.huntersandgates.citylife.MunicipalRoadAccess");
            var capture=accessClass.getDeclaredMethod("capture",ServerLevel.class,CityLifeState.class,MunicipalRoadWorkAuthority.Permit.class);capture.setAccessible(true);
            var record=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
            search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
                if(cell.channel()!=MunicipalConduitGeometry.Channel.ELECTRICITY||cell.position().distSqr(j.civic.entrance())>32*32)continue;
                @SuppressWarnings("unchecked") var permit=(Optional<MunicipalRoadWorkAuthority.Permit>)query.invoke(null,j.level,j.state,cell.position());
                if(permit.isEmpty()||capture.invoke(null,j.level,j.state,permit.get())==null)continue;
                job=(CityLifeState.RepairJob)record.invoke(null,j.level,j.state,cell.position());break search;
            }
            h.assertTrue(job!=null,"The original actual public road admits the authored on-duty checkpoint");j.job=job;
            var access=value(job,"roadAccess");var parts=(List<?>)value(access,"parts");
            var before=parts.getFirst().getClass().getDeclaredMethod("before");before.setAccessible(true);
            var original=(CityLifeState.RepairBlock)before.invoke(parts.getFirst());var p=original.position();target=new BlockPos(p.x(),p.y(),p.z());
            var site=job.conduitSite().position();j.level.setBlock(new BlockPos(site.x(),site.y(),site.z()),Blocks.AIR.defaultBlockState(),2);
            // One declared initial actual copper stack moves to the existing
            // unpaid checkpoint DTO. This component certifies neither its
            // production/collection nor a restoration/payment.
            int slot=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(j.sourceStock.getItem(i).isEmpty()){slot=i;break;}
            h.assertTrue(slot>=0,"The finite authored checkpoint stock has native capacity");j.sourceStock.setItem(slot,new ItemStack(Items.COPPER_BLOCK));
            var actual=j.sourceStock.removeItem(slot,1);h.assertTrue(actual.is(Items.COPPER_BLOCK)&&actual.getCount()==1,"Exactly one actual declared source stack enters unpaid checkpoint custody");
            set(job,"repairCargo",new CityLifeState.RepairCargo(j.source.id(),j.worker.id(),"minecraft:copper_block",0));actual.setCount(0);
            set(job,"repairWorker",j.worker.id());set(access,"carrier",j.worker.id());
            set(j.worker,"location",job.facility());set(j.worker,"destination","");set(j.worker,"routine",CityLifeState.Routine.WORKING);set(j.worker,"lastRoutineSlot",j.level.getGameTime()/6_000);
            var start=new BlockPos(target.getX()-88,72,target.getZ()+2);
            h.assertTrue(j.level.getBlockState(start.below()).isFaceSturdy(j.level,start.below(),net.minecraft.core.Direction.UP),"The single declared displaced publication starts on existing actual original road pavement");
            body=new NativeJourneyVillager(j.level,j.state);j.body=body;body.setUUID(j.worker.id());body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job.id());
            // The authored at-work checkpoint includes the original finite
            // source tool on loan. With no loan, the normal duty correctly
            // returns to the supplier instead of approaching excavation.
            int toolSlot=-1;for(int i=0;i<j.sourceStock.getContainerSize();i++)if(MunicipalRoadTool.ordinary(j.sourceStock.getItem(i))){toolSlot=i;break;}
            h.assertTrue(toolSlot>=0,"The original finite source tool exists for the declared checkpoint loan");
            var tool=j.sourceStock.removeItemNoUpdate(toolSlot);
            var chances=body.saveWithoutId(new CompoundTag()).getList("HandDropChances",net.minecraft.nbt.Tag.TAG_FLOAT);
            var loan=new MunicipalRoadTool.Lease(j.state.infrastructureFingerprint(),j.source.id(),j.state.property(j.source.id()).version(),UUID.randomUUID(),Float.floatToRawIntBits(chances.getFloat(0)));
            MunicipalRoadTool.mark(tool,loan);body.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,tool);body.setGuaranteedDrop(net.minecraft.world.entity.EquipmentSlot.MAINHAND);set(access,"tool",loan);
            body.setPos(Vec3.atBottomCenterOf(start));j.state.density(1);
            h.assertTrue(j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body,"One original native fixture engineer is published at its declared initial road-duty checkpoint");
            previous=body.position();started=previousTick=j.level.getGameTime();
        }
        void step()throws Exception{
            if(body==null){prepare();return;}
            long now=j.level.getGameTime();h.assertTrue(now==previousTick+1&&now-started<1_200,"Approach retains its declared normal native observation budget");
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.isNoGravity()&&!body.isPassenger(),"Every native approach frame retains the same living original actor, AI, gravity and actual walking");
            var frame=body.movement(previous,previousTick);h.assertTrue(frame.valid()&&frame.nativeExits()==0&&frame.nativeBoardings()==0&&frame.ordinaryDistance()<=1.5,"No native approach frame may borrow a seat, exit, relocation or oversized ordinary step");
            walked+=frame.ordinaryDistance();previous=body.position();previousTick=now;
            var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");
            var attended=work.getDeclaredMethod("attended",ServerLevel.class,net.minecraft.world.entity.npc.Villager.class,BlockPos.class);attended.setAccessible(true);
            if(!(Boolean)attended.invoke(null,j.level,body,target))return;
            var access=value(job,"roadAccess");
            h.assertTrue(walked>64&&job.restored()==0&&((Long)value(access,"harvested"))==0&&job.repairCargo()!=null&&!job.complete(),"Actual native walking reaches the worksite without harvesting, creating stock or earning paid restoration; any inspected air is actual original air");
            var foreign=new WalkTarget(j.source.entrance(),.8f,0);body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,foreign);
            set(job,"repairWorker",null);
            try{
                var keep=work.getDeclaredMethod("keepIntent",ServerLevel.class,net.minecraft.world.entity.npc.Villager.class);keep.setAccessible(true);keep.invoke(null,j.level,body);
                h.assertTrue(body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==foreign,"An ended road duty cannot erase a different native instruction");
            }finally{set(job,"repairWorker",j.worker.id());}
            passed=j.passed=true;h.succeed();
        }
        public void close(){
            if(closed)return;closed=true;
            try{
                var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("scope","Authored displaced road-duty checkpoint; actual native walking and owned-intent release only. No commute, production, procurement, payment, restoration or restart claim.");
                report.put("started",started);report.put("stopped",j.level.getGameTime());report.put("walked",walked);report.put("worker",j.worker.id());
                report.put("job",job==null?null:job.id());report.put("native_body",body==null?null:body.saveWithoutId(new CompoundTag()).toString());
                var directory=Path.of("road-custody-evidence");Files.createDirectories(directory);Files.writeString(directory.resolve("native-road-waypoint-approach.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception failure){throw new IllegalStateException(failure);}finally{j.close();}
        }
    }
    private static Object value(Object owner,String name)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void set(Object owner,String name,Object value)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
