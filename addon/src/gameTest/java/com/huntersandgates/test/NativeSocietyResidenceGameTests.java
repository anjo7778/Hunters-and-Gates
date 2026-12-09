package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ResidentialFixtures;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityResidenceActivity;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored residence components and one elapsed native walking/sleeping case.
 * Fixture construction and endpoint placement are explicit setup, never evidence
 * of natural generation, a transport arrival, or a second-process world reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyResidenceGameTests {
    private NativeSocietyResidenceGameTests(){}

    @GameTest(template="empty",batch="huntersgates_residence_identity",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+80)
    public static void originalHouseholdsKeepDistinctBedsStorageAndNativeSleepAcrossSocietyReload(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_identity",40,(fixture,progress)->{
            var state=fixture.base.state;
            var assignments=new LinkedHashMap<UUID,CityResidenceActivity.Assignment>();
            for(var person:state.civilians())assignments.put(person.id(),CityResidenceActivity.assignment(fixture.base.level,state,person).orElseThrow());
            helper.assertTrue(assignments.size()==24&&assignments.values().stream().map(CityResidenceActivity.Assignment::bed).distinct().count()==24,
                    "The original twenty-four residents receive distinct authored beds without adding biographies");
            helper.assertTrue(assignments.values().stream().map(a->a.unit().index()).distinct().count()==12
                    &&assignments.values().stream().map(CityResidenceActivity.Assignment::storage).distinct().count()==12,
                    "Each original pair shares one stable unit and its own native storage");
            var person=fixture.person(0,0);set(person,"routine",CityLifeState.Routine.HOME);set(person,"health",11);
            var assigned=assignments.get(person.id());var body=fixture.body(person,assigned.bed().east(),true);
            var barrel=(BarrelBlockEntity)fixture.base.level.getBlockEntity(assigned.storage().getFirst());
            helper.assertTrue(barrel!=null&&barrel.isEmpty(),"The assigned locker starts as an actual empty native barrel");
            var item=new ItemStack(Items.PAPER,3);item.set(DataComponents.CUSTOM_NAME,Component.literal("Original household papers"));
            barrel.setItem(0,item.copy());long money=state.totalGold();long personal=person.gold();
            helper.assertTrue(fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==1,"The original bed starts with one free native reservation");
            physical(body);
            helper.assertTrue(body.isSleeping()&&body.getSleepingPos().filter(assigned.bed()::equals).isPresent()
                    &&fixture.base.level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED)
                    &&fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==0,
                    "The nearby original resident uses native sleep and exactly one assigned-bed reservation");
            helper.assertTrue(body.getHealth()==11&&person.health()==11&&person.gold()==personal&&state.totalGold()==money
                    &&ItemStack.matches(item,barrel.getItem(0)),"Sleep supplies no healing, money or replacement possessions");
            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.base.data.save(new CompoundTag(),fixture.base.level.registryAccess()),fixture.base.level.registryAccess());
            helper.assertTrue(CityResidenceActivity.assignment(fixture.base.level,loaded.hg$getServices().cityLife(),
                    loaded.hg$getServices().cityLife().civilian(person.id())).isEmpty(),"A detached saved copy has no live residence authority");
            fixture.base.carrier.hg$setServices(loaded.hg$getServices());
            var current=CityLifeService.state(fixture.base.level.getServer());
            for(var entry:assignments.entrySet())helper.assertTrue(CityResidenceActivity.assignment(fixture.base.level,current,current.civilian(entry.getKey()))
                    .filter(entry.getValue()::equals).isPresent(),"The original native Society save preserves every household-to-bed assignment");
            var restored=current.civilian(person.id());physical(body);
            helper.assertTrue(fixture.base.level.getEntity(person.id())==body&&body.isSleeping()&&restored.gold()==personal
                    &&current.totalGold()==money&&fixture.base.level.getBlockEntity(assigned.storage().getFirst())==barrel
                    &&ItemStack.matches(item,barrel.getItem(0))&&fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==0,
                    "Society reload reuses the existing body, native reservation and original container without duplication");
            set(restored,"destination","pending-workplace");physical(body);
            helper.assertTrue(!body.isSleeping()&&!fixture.base.level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED)
                    &&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME)&&fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==1,
                    "A pending departure releases native sleep, occupation and the original bed reservation");
            // Exercise the public native release path used by vanilla death/AI,
            // before a different owner claims the newly free reservation.
            claimHome(helper,fixture,body,assigned.bed());body.releasePoi(MemoryModuleType.HOME);
            helper.assertTrue(!body.getBrain().hasMemoryValue(MemoryModuleType.HOME)
                    &&fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==1,
                    "An independent native release cannot leave a stale city-civilian claim in HOME");
            var nextOwner=EntityType.VILLAGER.create(fixture.base.level);helper.assertTrue(nextOwner!=null,"A later native reservation owner exists");
            nextOwner.setNoAi(true);nextOwner.setPos(Vec3.atBottomCenterOf(assigned.bed().south(2)));
            helper.assertTrue(fixture.base.level.addFreshEntity(nextOwner),"The later native reservation belongs to a distinct real villager");
            try{
                claimHome(helper,fixture,nextOwner,assigned.bed());physical(body);
                helper.assertTrue(fixture.base.level.getPoiManager().getFreeTickets(assigned.bed())==0,
                        "Late cleanup of the former resident cannot release the later owner's native reservation");
            }finally{nextOwner.releasePoi(MemoryModuleType.HOME);nextOwner.getBrain().eraseMemory(MemoryModuleType.HOME);nextOwner.discard();}
            progress.complete=true;
        });
    }

    @GameTest(template="empty",batch="huntersgates_residence_admission",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+80)
    public static void missingOccupiedAndUnauthorizedBedsCannotBecomeHomeOrEvictTheirSleeper(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_admission",40,(fixture,progress)->{
            var state=fixture.base.state;var person=fixture.person(0,1);
            set(person,"routine",CityLifeState.Routine.HOME);
            var assigned=CityResidenceActivity.assignment(fixture.base.level,state,person).orElseThrow();
            var body=fixture.body(person,assigned.bed().east(),true);long money=state.totalGold();
            var someoneElses=CityResidenceActivity.assignment(fixture.base.level,state,fixture.person(0,0)).orElseThrow().bed();
            var position=body.position();
            claimHome(helper,fixture,body,someoneElses);
            body.startSleeping(someoneElses);
            helper.assertTrue(!body.isSleeping()&&body.position().equals(position)
                    &&!fixture.base.level.getBlockState(someoneElses).getValue(BedBlock.OCCUPIED)
                    &&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME)
                    &&fixture.base.level.getPoiManager().getFreeTickets(someoneElses)==1,
                    "Rejected native sleep returns its independently acquired reservation without bypassing household assignment");
            var partitionResident=fixture.person(1,0);set(partitionResident,"routine",CityLifeState.Routine.HOME);
            var occluded=CityResidenceActivity.assignment(fixture.base.level,state,partitionResident).orElseThrow();
            var behindWall=fixture.body(partitionResident,occluded.bed().west(2),true);
            try{
                // Explicit adversarial stance: physically clear of the authored
                // partition, yet within vanilla SleepInBed's two-block radius.
                behindWall.setPos(occluded.bed().getX()-1.31,occluded.bed().getY(),occluded.bed().getZ()+.5);
                var beforeAttempt=behindWall.position();
                helper.assertTrue(occluded.bed().closerToCenterThan(beforeAttempt,2)
                        &&fixture.base.level.noCollision(behindWall,behindWall.getBoundingBox())
                        &&fixture.base.level.getBlockState(occluded.bed().west()).is(Blocks.WHITE_CONCRETE),
                        "The native proximity condition is met from a clear stance beyond a real household partition");
                claimHome(helper,fixture,behindWall,occluded.bed());
                behindWall.startSleeping(occluded.bed());
                helper.assertTrue(!behindWall.isSleeping()&&behindWall.position().equals(beforeAttempt)
                        &&!fixture.base.level.getBlockState(occluded.bed()).getValue(BedBlock.OCCUPIED)
                        &&!behindWall.getBrain().hasMemoryValue(MemoryModuleType.HOME)
                        &&fixture.base.level.getPoiManager().getFreeTickets(occluded.bed())==1,
                        "Native HOME proximity cannot move a resident through the partition or leak its bed reservation");
            }finally{behindWall.discard();}
            var foot=assigned.bed().north();var originalFoot=fixture.base.level.getBlockState(foot);
            fixture.base.level.setBlock(foot,Blocks.AIR.defaultBlockState(),18);physical(body);
            helper.assertTrue(!body.isSleeping()&&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME),
                    "An incomplete native bed is never admitted, even if its expected head is present");
            fixture.base.level.setBlock(foot,originalFoot,18);
            var other=EntityType.VILLAGER.create(fixture.base.level);helper.assertTrue(other!=null,"A separate native sleeper exists");
            other.setNoAi(true);other.setPos(Vec3.atBottomCenterOf(assigned.bed()));
            helper.assertTrue(fixture.base.level.addFreshEntity(other),"The unrelated sleeper has its own native identity");
            try{
                other.startSleeping(assigned.bed());physical(body);
                helper.assertTrue(!body.isSleeping()&&other.isSleeping()
                        &&fixture.base.level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED),
                        "A household assignment cannot evict or impersonate a real occupant");
            }finally{other.stopSleeping();other.discard();}
            set(person,"destination","pending-home-arrival");physical(body);body.startSleeping(assigned.bed());
            helper.assertTrue(!body.isSleeping(),"A body beside a bed is insufficient while the authoritative journey is unresolved");
            set(person,"destination","");physical(body);
            helper.assertTrue(body.isSleeping(),"Completing the explicit local fixture admission permits ordinary native sleep");
            var property=state.property(fixture.apartment.id());
            var guests=CityLifeState.Property.class.getDeclaredField("guests");guests.setAccessible(true);
            @SuppressWarnings("unchecked") var admitted=(Set<UUID>)guests.get(property);
            helper.assertTrue(admitted.remove(person.id()),"The adversarial fixture revokes the non-owner resident's actual property access");
            physical(body);
            helper.assertTrue(CityResidenceActivity.assignment(fixture.base.level,state,person).isEmpty()&&!body.isSleeping()
                    &&!fixture.base.level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED)
                    &&state.totalGold()==money,"Revoked property access wakes the original resident without changing funded ownership or money");
            progress.complete=true;
        });
    }

    @GameTest(template="empty",batch="huntersgates_residence_native_walk",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void originalResidentWalksToItsBedAndWakesOnOrdinaryEntityTicks(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_native_walk",240,(fixture,progress)->{
            var person=fixture.person(0,0);var assigned=CityResidenceActivity.assignment(fixture.base.level,fixture.base.state,person).orElseThrow();
            if(progress.body==null){
                set(person,"routine",CityLifeState.Routine.HOME);
                set(person,"lastRoutineSlot",fixture.base.level.getGameTime()/6_000);
                fixture.base.state.density(1);
                progress.body=fixture.body(person,assigned.bed().offset(1,0,3),false);
                progress.start=progress.body.position();progress.started=fixture.base.level.getGameTime();
                return;
            }
            var body=progress.body;
            helper.assertTrue(fixture.base.level.getEntity(person.id())==body&&body.isAlive(),"The original body remains canonical throughout its native walk");
            if(progress.departing){
                if(body.isSleeping())return;
                helper.assertTrue(!fixture.base.level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED)
                        &&!body.getBrain().hasMemoryValue(MemoryModuleType.HOME),"Ordinary entity ticks wake the departing resident and free the original bed");
                progress.complete=true;return;
            }
            if(!body.isSleeping()){
                progress.walked=Math.max(progress.walked,body.position().distanceTo(progress.start));return;
            }
            helper.assertTrue(fixture.base.level.getGameTime()>progress.started&&body.tickCount>10&&progress.walked>1.25
                    &&body.getSleepingPos().filter(assigned.bed()::equals).isPresent(),
                    "Elapsed native ticks move the resident more than a block before native bedtime positioning; setup is not counted as walking");
            helper.assertTrue(body.getHealth()==20&&person.health()==20,"Ordinary home activity preserves actual health");
            set(person,"routine",CityLifeState.Routine.COMMUTING);set(person,"destination","pending-workplace");
            progress.departing=true;
        });
    }

    @GameTest(template="empty",batch="huntersgates_residence_native_edge",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void residentWalksOffTheNativeBedEdgeBeforeItsStrictSleepAdmission(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_native_edge",240,(fixture,progress)->{
            var person=fixture.person(0,0);var assigned=CityResidenceActivity.assignment(fixture.base.level,fixture.base.state,person).orElseThrow();
            var bed=assigned.bed();
            if(progress.body==null){
                set(person,"routine",CityLifeState.Routine.HOME);
                set(person,"lastRoutineSlot",fixture.base.level.getGameTime()/6_000);
                fixture.base.state.density(1);
                // Declared initial native collision pose reproduces the real
                // failed approach: the body's edge still rests on the bed,
                // inside navigation tolerance but above the admitted floor.
                progress.body=fixture.body(person,new Vec3(bed.getX()+1.26,bed.getY()+9/16.0,bed.getZ()+.65),false);
                progress.start=progress.body.position();progress.started=fixture.base.level.getGameTime();
                helper.assertTrue(progress.body.distanceToSqr(Vec3.atBottomCenterOf(bed.east()))<1
                        &&!fixture.base.level.noCollision(progress.body,progress.body.getBoundingBox().move(0,-.01,0)),
                        "The real bed edge supports this initial body inside native path tolerance");
                progress.body.startSleeping(bed);
                helper.assertTrue(!progress.body.isSleeping()&&progress.body.getSleepingPos().isEmpty()
                        &&progress.body.position().equals(progress.start)&&!fixture.base.level.getBlockState(bed).getValue(BedBlock.OCCUPIED)
                        &&fixture.base.level.getPoiManager().getFreeTickets(bed)==1,
                        "The actual native sleep entry rejects the elevated edge without moving the body or taking its bed reservation");
                return;
            }
            var body=progress.body;
            helper.assertTrue(fixture.base.level.getEntity(person.id())==body&&body.isAlive()
                    &&!body.isNoAi()&&!body.isNoGravity(),"The original native body, AI and gravity own the final bedside approach");
            if(!body.isSleeping()){
                progress.walked=Math.max(progress.walked,new Vec3(body.getX(),progress.start.y,body.getZ()).distanceTo(progress.start));
                return;
            }
            helper.assertTrue(fixture.base.level.getGameTime()>progress.started&&body.tickCount>0&&progress.walked>.05
                    &&body.getSleepingPos().filter(bed::equals).isPresent()&&fixture.base.level.getPoiManager().getFreeTickets(bed)==0
                    &&body.getHealth()==20&&person.health()==20,
                    "Ordinary movement leaves the native bed edge before the unchanged strict guard admits its original bed and POI claim");
            progress.complete=true;
        });
    }

    private static void physical(Villager body){body.tickCount=10;CityLifeService.tickPhysical(body);}
    private static void claimHome(GameTestHelper helper,Residence fixture,Villager body,BlockPos bed){
        helper.assertTrue(fixture.base.level.getPoiManager().take(type->type.is(PoiTypes.HOME),(type,pos)->pos.equals(bed),bed,1)
                .filter(bed::equals).isPresent(),"The fixture acquires the actual existing native bed reservation before publishing HOME");
        body.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(fixture.base.level.dimension(),bed));
    }
    private static void set(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
    private static final class Progress {
        Villager body;Vec3 start;long started;double walked;boolean initialized,departing,complete;
    }
    @FunctionalInterface private interface Step { void run(Residence fixture,Progress progress)throws Exception; }
    private static void whenReady(GameTestHelper helper,String name,int ticks,Step step)throws Exception{
        var fixture=new Residence(helper);var observer=TestHunters.unawakened(helper);
        var forced=new ArrayList<ChunkPos>();var required=new ArrayList<Long>();boolean[] closed={false};var progress=new Progress();
        Runnable cleanup=()->{if(closed[0])return;closed[0]=true;observer.close();fixture.close();
            for(var chunk:forced)fixture.base.level.setChunkForced(chunk.x,chunk.z,false);};
        try{
            var bounds=fixture.apartment.footprint();
            for(int x=Math.floorDiv(bounds.minX(),16)-1;x<=Math.floorDiv(bounds.maxX(),16)+1;x++)
                for(int z=Math.floorDiv(bounds.minZ(),16)-1;z<=Math.floorDiv(bounds.maxZ(),16)+1;z++){
                    var chunk=new ChunkPos(x,z);required.add(chunk.toLong());
                    if(!fixture.base.level.getForcedChunks().contains(chunk.toLong())){fixture.base.level.setChunkForced(x,z,true);forced.add(chunk);}
                }
            observer.player.setPos(Vec3.atBottomCenterOf(fixture.apartment.entrance()));fixture.base.level.addNewPlayer(observer.player);
            long started=System.nanoTime();
            NativeFixtureReadiness.run(helper,name,()->NativeFixtureReadiness.ready(fixture.base.level,required,81)
                    &&ResidentialFixtures.units(fixture.apartment).stream().flatMap(unit->unit.beds().stream())
                        .allMatch(bed->fixture.base.level.getPoiManager().existsAtPosition(PoiTypes.HOME,bed)),ticks,()->{
                if(closed[0])return;
                // Preparation may consume many accelerated native ticks. Set
                // this component's night only after readiness, before motion.
                if(!progress.initialized){fixture.base.level.setDayTime(18_000);progress.initialized=true;}
                try{step.run(fixture,progress);if(progress.complete){cleanup.run();helper.succeed();}}
                catch(Exception error){throw new RuntimeException(error);}
            },cleanup,()->NativeFixtureReadiness.describe(fixture.base.level,required,81,started)
                    +"/body="+(progress.body==null?"unpublished":progress.body.position()+"/sleep="+progress.body.isSleeping()+"/walked="+progress.walked));
        }catch(Exception|Error error){cleanup.run();throw error;}
    }

    static final class Residence implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture base;
        final InfrastructurePlan.Facility apartment;
        final long originalDay;
        Residence(GameTestHelper helper)throws Exception{this(helper,0,0);}
        Residence(GameTestHelper helper,int shiftX,int shiftZ)throws Exception{
            base=new NativeSocietyCityLifeGameTests.Fixture(helper,false);originalDay=base.level.getDayTime();
            try{
                int x=900_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512+shiftX;
                int z=900_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512+shiftZ;
                var box=new InfrastructurePlan.Footprint(x,z,x+31,z+31);
                apartment=new InfrastructurePlan.Facility("f/0/0/apartment/0",new SiteKey(0,0),FacilityKind.APARTMENT,box,80,Direction.NORTH,
                        InfrastructurePlan.RESIDENTIAL_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.APARTMENT,box,80));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
                constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(apartment),List.of(),List.of());
                var checkpoint=InfrastructureSavedData.create(plan);base.state.bind(plan.fingerprint());
                for(int cx=Math.floorDiv(x,16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(z,16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                    base.level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);
                }
                base.active.put(base.level,checkpoint);
                base.state.registerFacility(apartment.id(),apartment.kind().name(),0,0,apartment.address());base.state.density(0);
                for(var person:base.state.civilians())set(person,"routine",CityLifeState.Routine.SHELTERED);
                for(int y=80;y<=96;y++)for(int bz=z;bz<=box.maxZ();bz++)for(int bx=x;bx<=box.maxX();bx++)
                    base.level.setBlock(new BlockPos(bx,y,bz),ModernFacilityTemplates.block(apartment,bx,y,bz),18);
            }catch(Exception|Error error){base.close();throw error;}
        }
        CityLifeState.Civilian person(int unit,int member){return base.state.civilian(CityLifeState.identity("civilian:"+apartment.id()+":"+unit+":"+member));}
        Villager body(CityLifeState.Civilian person,BlockPos position,boolean endpoint){
            return body(person,Vec3.atBottomCenterOf(position),endpoint);
        }
        Villager body(CityLifeState.Civilian person,Vec3 position,boolean endpoint){
            var body=EntityType.VILLAGER.create(base.level);if(body==null)throw new AssertionError("Native villager unavailable");
            body.setUUID(person.id());body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.setPersistenceRequired();body.setNoAi(endpoint);body.setOnGround(true);body.setHealth(person.health());
            body.setPos(position);
            if(!base.level.addFreshEntity(body))throw new AssertionError("Canonical resident body was not admitted");
            return body;
        }
        @Override public void close(){base.close();base.level.setDayTime(originalDay);}
    }
}
