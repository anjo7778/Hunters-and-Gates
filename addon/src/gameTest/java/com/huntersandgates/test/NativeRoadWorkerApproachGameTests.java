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
    @GameTest(template="empty",batch="huntersgates_recorded_interior_road_approach",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_200)
    public static void recordedInteriorCheckpointWalksThroughItsOriginalEntranceBeforeActualRoadAttendance(GameTestHelper h)throws Exception{
        var run=new Approach(h,true);
        NativeFixtureReadiness.run(h,"recorded_interior_road_approach",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),1_200,
                ()->{try{run.step();}catch(Exception error){throw new IllegalStateException(error);}},run::close,()->"started="+run.started+",walked="+run.walked+",crossed_original_entrance="+run.crossedEntrance);
    }
    @GameTest(template="empty",batch="huntersgates_recorded_blocked_interior_road_approach",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_200)
    public static void recordedClosedEntranceNeverGrantsAnArrivalOrErasesItsActualBarrier(GameTestHelper h)throws Exception{
        var run=new Approach(h,true,true);
        NativeFixtureReadiness.run(h,"recorded_blocked_interior_road_approach",()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,72)
                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())&&run.j.society.data.isWorldAgeInitialized(),1_200,
                ()->{try{run.step();}catch(Exception error){throw new IllegalStateException(error);}},run::close,()->"started="+run.started+",walked="+run.walked+",crossed_original_entrance="+run.crossedEntrance);
    }
    private static final class Approach implements AutoCloseable{
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;final boolean interior,blockedEntrance;boolean crossedEntrance;final List<BlockPos> barriers=new ArrayList<>();
        NativeJourneyVillager body;CityLifeState.RepairJob job;BlockPos target;Vec3 previous;long previousTick,started=-1;double walked;boolean passed,closed;
        Approach(GameTestHelper h)throws Exception{this(h,false);}
        Approach(GameTestHelper h,boolean interior)throws Exception{this(h,interior,false);}
        Approach(GameTestHelper h,boolean interior,boolean blockedEntrance)throws Exception{
            this.h=h;this.interior=interior;this.blockedEntrance=blockedEntrance;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,false,interior?"native-road-recorded-interior-scene.json":"native-road-worker-approach-scene.json",true,true,true,interior?new Point(1_208_544,667_584):new Point(1_400_000,900_000));
        }
        void prepare()throws Exception{
            var query=MunicipalDistributionServer.class.getDeclaredMethod("roadWorkPermit",ServerLevel.class,CityLifeState.class,BlockPos.class);query.setAccessible(true);
            var accessClass=Class.forName("com.huntersandgates.citylife.MunicipalRoadAccess");
            var capture=accessClass.getDeclaredMethod("capture",ServerLevel.class,CityLifeState.class,MunicipalRoadWorkAuthority.Permit.class);capture.setAccessible(true);
            var record=Class.forName("com.huntersandgates.citylife.MunicipalRoadRepair").getDeclaredMethod("recordThreatened",ServerLevel.class,CityLifeState.class,BlockPos.class);record.setAccessible(true);
            search:for(var fragment:j.roadConduits.fragments())for(var cell:fragment.cells()){
                if(cell.channel()!=MunicipalConduitGeometry.Channel.ELECTRICITY||cell.position().distSqr(j.civic.entrance())>32*32)continue;
                if(interior&&!cell.position().equals(new BlockPos(1_208_732,69,667_592)))continue;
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
            if(blockedEntrance){
                var center=j.civic.entrance().relative(j.civic.facing().getOpposite(),2);
                for(int side=-1;side<=1;side++)for(int rise=0;rise<2;rise++){
                    var door=center.relative(j.civic.facing().getClockWise(),side).above(rise);
                    h.assertTrue(j.level.getBlockState(door).is(Blocks.IRON_DOOR),"The declared blocked checkpoint starts from the original actual three-door entrance");barriers.add(door);
                }
                for(var door:barriers)h.assertTrue(j.level.setBlock(door,Blocks.STONE.defaultBlockState(),3),"One declared initial physical barrier closes the real original entrance before body publication");
            }
            var start=interior?new BlockPos(1_208_747,72,667_618):new BlockPos(target.getX()-88,72,target.getZ()+2);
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
            if(interior){
                // Declared initial displaced checkpoint, matching the failed
                // CI body/vanilla source POI. No traveled arrival or earlier
                // manufacturing claim, and no later relocation/Brain edit during the admitted approach.
                tool.setDamageValue(5);
                var sourcePoi=MunicipalWaterReservoir.cells(j.source).getLast();
                h.assertTrue(j.level.getBlockState(sourcePoi).is(Blocks.WATER_CAULDRON),"The recorded native source job-site is an actual original cauldron");
                body.setVillagerData(body.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LEATHERWORKER));
                body.getBrain().setMemory(MemoryModuleType.JOB_SITE,net.minecraft.core.GlobalPos.of(j.level.dimension(),sourcePoi));
                body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(sourcePoi,.8f,0));
                body.setPos(1_208_747.4402950213,72,667_618.0201599029);
                h.assertTrue(j.civic.usableBounds().contains(body.position()),"The one recorded initial physical body really begins inside its original civic building");
            }else body.setPos(Vec3.atBottomCenterOf(start));
            j.state.density(1);
            h.assertTrue(j.level.addFreshEntity(body)&&j.level.getEntity(j.worker.id())==body,"One original native fixture engineer is published at its declared initial road-duty checkpoint");
            previous=body.position();started=previousTick=j.level.getGameTime();
        }
        void step()throws Exception{
            if(body==null){prepare();return;}
            long now=j.level.getGameTime();h.assertTrue(now==previousTick+1&&now-started<1_200,"Approach retains its declared normal native observation budget");
            h.assertTrue(j.level.getEntity(j.worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.isNoGravity()&&!body.isPassenger(),"Every native approach frame retains the same living original actor, AI, gravity and actual walking");
            var frame=body.movement(previous,previousTick);h.assertTrue(frame.valid()&&frame.nativeExits()==0&&frame.nativeBoardings()==0&&frame.ordinaryDistance()<=1.5,"No native approach frame may borrow a seat, exit, relocation or oversized ordinary step");
            walked+=frame.ordinaryDistance();previous=body.position();previousTick=now;
            if(interior&&body.distanceToSqr(Vec3.atBottomCenterOf(j.civic.entrance()))<=16
                    &&body.getZ()<j.civic.footprint().minZ()+2)crossedEntrance=true;
            var work=Class.forName("com.huntersandgates.citylife.MunicipalRoadWork");
            var attended=work.getDeclaredMethod("attended",ServerLevel.class,net.minecraft.world.entity.npc.Villager.class,BlockPos.class);attended.setAccessible(true);
            boolean atRoad=(Boolean)attended.invoke(null,j.level,body,target);
            if(blockedEntrance){
                h.assertTrue(!atRoad&&!crossedEntrance&&j.civic.usableBounds().contains(body.position())&&job.cursor()==0&&job.restored()==0&&job.repairCargo()!=null
                        &&barriers.stream().allMatch(p->j.level.getBlockState(p).is(Blocks.STONE)),"Every original native frame preserves the actual closed entrance, finite unpaid cargo and absent road attendance; no terrain erasure or invented arrival");
                if(now-started>=600){passed=j.passed=true;h.succeed();}return;
            }
            if(!atRoad)return;
            var access=value(job,"roadAccess");
            h.assertTrue((interior?crossedEntrance&&walked>8:walked>64)&&job.restored()==0&&((Long)value(access,"harvested"))==0&&job.repairCargo()!=null&&!job.complete(),"Actual native walking reaches the worksite without harvesting, creating stock or earning paid restoration; any inspected air is actual original air");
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
                report.put("recorded_interior_checkpoint",interior);report.put("closed_original_entrance",blockedEntrance);report.put("crossed_original_entrance",crossedEntrance);report.put("started",started);report.put("stopped",j.level.getGameTime());report.put("walked",walked);report.put("worker",j.worker.id());
                report.put("job",job==null?null:job.id());report.put("native_body",body==null?null:body.saveWithoutId(new CompoundTag()).toString());if(body!=null&&job!=null)report.put("passive_original_work_gates",NativeRoadWorkRefusalObservation.read(j.level,j.state,job,j.worker,body));
                var directory=Path.of("road-custody-evidence");Files.createDirectories(directory);Files.writeString(directory.resolve(blockedEntrance?"native-road-recorded-interior-blocked.json":interior?"native-road-recorded-interior-approach.json":"native-road-waypoint-approach.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception failure){throw new IllegalStateException(failure);}finally{j.close();}
        }
    }
    private static Object value(Object owner,String name)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void set(Object owner,String name,Object value)throws Exception{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
}
