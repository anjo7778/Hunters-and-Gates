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
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored residence components and elapsed native walking/sleeping cases.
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
                // The first physical cleanup cadence after departure is the
                // observation boundary. Native wake/HOME acquisition may occur
                // between cadences; never wait for a later lucky clean poll.
                int cleanupTick=(progress.nativeStart/10+1)*10;
                if(body.tickCount<cleanupTick)return;
                var bedState=fixture.base.level.getBlockState(assigned.bed());
                boolean originalBed=bedState.getBlock() instanceof BedBlock;
                boolean occupied=originalBed&&bedState.getValue(BedBlock.OCCUPIED);
                var homeMemory=body.getBrain().getMemory(MemoryModuleType.HOME);
                var poi=fixture.base.level.getPoiManager();
                boolean nativeHome=poi.existsAtPosition(PoiTypes.HOME,assigned.bed());
                int freeTickets=nativeHome?poi.getFreeTickets(assigned.bed()):-1;
                String diagnostic="/departure_native_tick="+progress.nativeStart+"/cleanup_native_tick="+cleanupTick
                        +"/native_tick="+body.tickCount+"/game_tick="+fixture.base.level.getGameTime()+"/day_tick="+fixture.base.level.getDayTime()
                        +"/sleep="+body.isSleeping()+"/sleep_pos="+body.getSleepingPos()+"/pose="+body.getPose()+"/body="+body.position()
                        +"/bed="+bedState+"/occupied="+occupied+"/home="+homeMemory+"/poi_present="+nativeHome+"/poi_free="+freeTickets
                        +"/body_health="+body.getHealth()+"/person_health="+person.health()+"/routine="+person.routine()
                        +"/destination="+person.destination()+"/trip="+person.trip();
                helper.assertTrue(body.tickCount==cleanupTick,"Observe the first scheduled ordinary residence cleanup without skipping a boundary"+diagnostic);
                helper.assertTrue(!body.isSleeping()&&originalBed&&!occupied&&homeMemory.isEmpty(),
                        "Ordinary entity ticks wake the departing resident and free the original bed"+diagnostic);
                helper.assertTrue(nativeHome&&freeTickets==1&&body.getHealth()==20&&person.health()==20,
                        "The same ordinary cleanup releases the original native bed ticket and preserves actual health"+diagnostic);
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_RESIDENCE_DEPARTURE{}",diagnostic);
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
            progress.nativeStart=body.tickCount;progress.departing=true;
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

    @GameTest(template="empty",batch="huntersgates_residence_native_goal",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void residentReplacesTheObservedRoofPathAndWalksToItsOwnBedOnNativeTicks(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_native_goal",240,(fixture,progress)->{
            var level=fixture.base.level;var person=fixture.person(1,1);
            var assigned=CityResidenceActivity.assignment(level,fixture.base.state,person).orElseThrow();
            var bedside=assigned.bed().east();var foreign=assigned.bed().offset(2,1,1);
            var roof=new BlockPos(foreign.getX(),fixture.apartment.groundY()+16,foreign.getZ());
            if(progress.body==null){
                set(person,"lastRoutineSlot",level.getGameTime()/6_000);fixture.base.state.density(1);
                // Declared nearby initial stance stays inside the real unit.
                // The extra clear cell permits a measured awake approach.
                progress.body=fixture.body(person,bedside.north(3),false);
                var body=progress.body;var start=body.blockPosition();
                helper.assertTrue(assigned.unit().index()==1&&level.noCollision(body,body.getBoundingBox())
                        &&level.getBlockState(start.below()).isFaceSturdy(level,start.below(),Direction.UP),
                        "Unit one's second member starts on its actual clear, supported floor");
                progress.foreign=new WalkTarget(foreign,.5F,0);
                var path=body.getNavigation().createPath(foreign,0);
                helper.assertTrue(path!=null&&!path.isDone()&&path.getTarget().equals(roof)
                        &&body.getNavigation().moveTo(path,.5),
                        "The observed solid partition target produces a real unfinished native roof path");
                body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,progress.foreign);
                // PATH is deliberately absent: the original native sink must
                // start and publish its own shared path on an ordinary tick.
                progress.phase=1;return;
            }
            var body=progress.body;var brain=body.getBrain();var navigation=body.getNavigation();
            helper.assertTrue(level.getEntity(person.id())==body&&body.isAlive()&&!body.isNoAi()&&!body.isNoGravity(),
                    "The same original body, native AI and gravity own this approach");
            if(progress.phase==1){
                if(!nativeWalkRunning(body))return;
                var path=navigation.getPath();
                helper.assertTrue(path!=null&&!path.isDone()&&path.getTarget().equals(roof)
                        &&brain.getMemory(MemoryModuleType.PATH).orElse(null)==path
                        &&brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==progress.foreign,
                        "The original running sink owns the observed foreign request and actual roof path");
                // Ground navigation rejects a new path query until ordinary
                // collision/gravity establishes support. This wait consumes
                // the same gameplay budget and preserves the foreign owner.
                if(!body.onGround())return;
                // Reproduce the receipt's stale cache through a real native
                // path query; leave the running foreign path itself intact.
                var cachedBefore=navigation.getTargetPos();
                var actualBefore=nativePathDescription(path);
                var brainBefore=nativePathDescription(brain.getMemory(MemoryModuleType.PATH).orElse(null));
                var candidate=navigation.createPath(bedside,0);
                var actualAfter=navigation.getPath();var brainAfter=brain.getMemory(MemoryModuleType.PATH).orElse(null);
                String observation="/candidate="+nativePathDescription(candidate)+"/candidate_is_original="+(candidate==path)
                        +"/cached_before="+cachedBefore+"/cached_after="+navigation.getTargetPos()
                        +"/actual_before="+actualBefore+"/actual_after="+nativePathDescription(actualAfter)
                        +"/actual_unchanged="+(actualAfter==path)+"/brain_before="+brainBefore
                        +"/brain_after="+nativePathDescription(brainAfter)+"/brain_is_original="+(brainAfter==path)
                        +"/body="+body.position()+"/on_ground="+body.onGround()+"/native_ticks="+body.tickCount;
                // A matching stale cache may return the original roof path.
                // The required setup is the actual path/cache conflict, not a
                // fresh or reachable result from this native query.
                helper.assertTrue(nativeWalkRunning(body)&&actualAfter==path&&!path.isDone()&&path.getTarget().equals(roof)
                        &&brainAfter==path&&brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==progress.foreign
                        &&bedside.equals(navigation.getTargetPos())&&foreign.distSqr(bedside)==3,
                        "The actual roof path survives a bedside cache query inside the sink's retarget threshold"+observation);
                set(person,"routine",CityLifeState.Routine.HOME);
                progress.start=body.position();progress.started=level.getGameTime();progress.nativeStart=body.tickCount;
                progress.phase=2;return;
            }
            if(!body.isSleeping()){
                progress.walked=Math.max(progress.walked,body.position().distanceTo(progress.start));
                var goal=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);var path=navigation.getPath();
                if(goal!=null&&goal!=progress.foreign&&goal.getTarget().currentBlockPosition().equals(bedside)
                        &&goal.getSpeedModifier()==.65F&&goal.getCloseEnoughDist()==0&&path!=null&&!path.isDone()
                        &&path.getTarget().equals(bedside))progress.reconciled=true;
                return;
            }
            helper.assertTrue(progress.reconciled&&body.tickCount-progress.nativeStart>10&&progress.walked>1.25
                    &&level.getGameTime()>progress.started&&body.getSleepingPos().filter(assigned.bed()::equals).isPresent()
                    &&brain.getMemory(MemoryModuleType.HOME).filter(GlobalPos.of(level.dimension(),assigned.bed())::equals).isPresent()
                    &&level.getBlockState(assigned.bed()).getValue(BedBlock.OCCUPIED)
                    &&level.getPoiManager().getFreeTickets(assigned.bed())==0&&body.getHealth()==20&&person.health()==20,
                    "Ordinary ticks replace the conflicting path, move the awake original resident, then admit only its assigned native bed and POI");
            progress.complete=true;
        });
    }

    @GameTest(template="empty",batch="huntersgates_residence_walk_release",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+80)
    public static void residenceReleaseRetiresOnlyItsOwnNativeWalkingPath(GameTestHelper helper)throws Exception{
        whenReady(helper,"residence_walk_release",40,(fixture,progress)->{
            var person=fixture.person(1,1);set(person,"routine",CityLifeState.Routine.HOME);
            var assigned=CityResidenceActivity.assignment(fixture.base.level,fixture.base.state,person).orElseThrow();
            var body=fixture.body(person,assigned.bed().east().north(3),true);var brain=body.getBrain();var navigation=body.getNavigation();
            physical(body);var owned=navigation.getPath();
            helper.assertTrue(owned!=null&&!owned.isDone()&&brain.hasMemoryValue(MemoryModuleType.WALK_TARGET),
                    "The component begins with the actual residence request and native approach path");
            brain.setMemory(MemoryModuleType.PATH,owned);
            set(person,"routine",CityLifeState.Routine.COMMUTING);set(person,"destination","pending-workplace");physical(body);
            helper.assertTrue(!brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)&&!brain.hasMemoryValue(MemoryModuleType.PATH)
                    &&navigation.getPath()==null,"Residence release clears its own native intent and exact path");
            set(person,"routine",CityLifeState.Routine.HOME);set(person,"destination","");physical(body);
            owned=navigation.getPath();brain.setMemory(MemoryModuleType.PATH,owned);
            navigation.stop();var replacement=navigation.createPath(assigned.bed().offset(-1,0,6),0);
            helper.assertTrue(replacement!=null&&replacement.canReach()&&!replacement.isDone()&&navigation.moveTo(replacement,.65),
                    "A direct replacement duty owns a separate real native path");
            set(person,"routine",CityLifeState.Routine.COMMUTING);set(person,"destination","pending-workplace");physical(body);
            helper.assertTrue(navigation.getPath()==replacement&&!brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)
                    &&!brain.hasMemoryValue(MemoryModuleType.PATH),
                    "The release call preserves a replacement navigation path while removing only its former intent and path memory");
            // This endpoint component tests synchronous release only. A native
            // sink can later stop its own behavior when its target disappears.
            progress.complete=true;
        });
    }

    @GameTest(template="empty",batch="huntersgates_residence_native_handoff",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
    public static void replacementNativeWalkingGoalSurvivesResidenceDepartureOnOrdinaryTicks(GameTestHelper helper)throws Exception{
        var setupSnapshot=new String[1];var installedPath=new Path[1];var initialBrain=new Object[1];
        whenReady(helper,"residence_native_handoff",240,(fixture,progress)->{
            var level=fixture.base.level;var person=fixture.person(1,1);
            var assigned=CityResidenceActivity.assignment(level,fixture.base.state,person).orElseThrow();
            var bedside=assigned.bed().east();var next=assigned.bed().offset(-1,0,6);
            if(progress.body==null){
                set(person,"routine",CityLifeState.Routine.HOME);set(person,"lastRoutineSlot",level.getGameTime()/6_000);
                fixture.base.state.density(1);progress.body=fixture.body(person,bedside.north(3),false);return;
            }
            var body=progress.body;var brain=body.getBrain();var navigation=body.getNavigation();
            helper.assertTrue(level.getEntity(person.id())==body&&body.isAlive()&&!body.isNoAi()&&!body.isNoGravity()&&!body.isSleeping(),
                    "The original awake native body remains the walking owner during the duty handoff");
            java.util.function.Supplier<String> snapshot=()->{
                var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
                var actual=navigation.getPath();var remembered=brain.getMemory(MemoryModuleType.PATH).orElse(null);
                String goal=walk==null?"null":"{class="+walk.getClass().getName()+",identity="+System.identityHashCode(walk)
                        +",target="+walk.getTarget().currentBlockPosition()+",speed="+walk.getSpeedModifier()+",close="+walk.getCloseEnoughDist()+"}";
                return "/game_tick="+level.getGameTime()+"/day_time="+level.getDayTime()+"/native_ticks="+body.tickCount
                        +"/elapsed_native_ticks="+(body.tickCount-progress.nativeStart)+"/body="+body.position()+"/on_ground="+body.onGround()
                        +"/body_health="+body.getHealth()+"/person_health="+person.health()+"/body_uuid="+body.getUUID()
                        +"/goal="+goal+"/expected_goal_identity="+System.identityHashCode(progress.foreign)+"/goal_is_expected="+(walk==progress.foreign)
                        +"/actual="+nativePathDescription(actual)+"/actual_identity="+System.identityHashCode(actual)
                        +"/actual_is_installed="+(actual!=null&&actual==installedPath[0])
                        +"/actual_next="+(actual!=null&&!actual.isDone()?actual.getNextNodePos():"none")
                        +"/brain_path="+nativePathDescription(remembered)+"/brain_path_identity="+System.identityHashCode(remembered)
                        +"/brain_path_is_actual="+(remembered!=null&&remembered==actual)
                        +"/brain_path_same_as_actual="+(remembered!=null&&actual!=null&&remembered.sameAs(actual))
                        +"/brain_path_is_installed="+(remembered!=null&&remembered==installedPath[0])
                        +"/installed_identity="+System.identityHashCode(installedPath[0])+"/cached_target="+navigation.getTargetPos()
                        +"/expected_target="+next+"/expected_target_manhattan="+body.blockPosition().distManhattan(next)
                        +"/brain_identity="+System.identityHashCode(brain)+"/same_brain_as_setup="+(brain==initialBrain[0])
                        +"/activities="+brain.getActiveActivities().stream().map(Object::toString).sorted().toList()
                        +"/running_behaviors="+brain.getRunningBehaviors().stream().map(behavior->behavior.debugString()
                            +"@"+System.identityHashCode(behavior)+":"+behavior.getStatus()).sorted().toList()
                        +"/profession="+net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(body.getVillagerData().getProfession())
                        +"/villager_xp="+body.getVillagerXp()+"/job_site="+brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null)
                        +"/potential_job_site="+brain.getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).orElse(null)
                        +"/native_home="+brain.getMemory(MemoryModuleType.HOME).orElse(null)
                        +"/hurt_by="+brain.hasMemoryValue(MemoryModuleType.HURT_BY)+"/nearest_hostile="+brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE)
                        +"/routine="+person.routine()+"/job="+person.job()+"/workplace="+person.workplace()
                        +"/location="+person.location()+"/destination="+person.destination()+"/trip="+person.trip()+"/home="+person.home();
            };
            if(!progress.departing){
                var goal=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);var path=navigation.getPath();
                if(goal==null||!goal.getTarget().currentBlockPosition().equals(bedside)||path==null||path.isDone()
                        ||!path.getTarget().equals(bedside)||brain.getMemory(MemoryModuleType.PATH).orElse(null)!=path||!nativeWalkRunning(body))return;
                // Let ordinary native support become ready before stopping
                // the proven running approach or querying a ground path.
                if(!body.onGround())return;
                var cachedBefore=navigation.getTargetPos();var actualBefore=nativePathDescription(path);
                var brainBefore=nativePathDescription(brain.getMemory(MemoryModuleType.PATH).orElse(null));
                navigation.stop();var replacement=navigation.createPath(next,0);
                var candidateBefore=nativePathDescription(replacement);
                boolean installAttempted=replacement!=null&&replacement.canReach()&&!replacement.isDone();
                boolean installed=installAttempted&&navigation.moveTo(replacement,.65);
                var actualAfter=navigation.getPath();var brainAfter=brain.getMemory(MemoryModuleType.PATH).orElse(null);
                String observation="/candidate="+candidateBefore+"/candidate_after="+nativePathDescription(replacement)
                        +"/move_to_attempted="+installAttempted+"/move_to_result="+(installAttempted?Boolean.toString(installed):"not_called")
                        +"/cached_before="+cachedBefore+"/cached_after="+navigation.getTargetPos()
                        +"/actual_before="+actualBefore+"/actual_after="+nativePathDescription(actualAfter)
                        +"/actual_is_candidate="+(actualAfter==replacement)+"/brain_before="+brainBefore
                        +"/brain_after="+nativePathDescription(brainAfter)+"/brain_is_original="+(brainAfter==path)
                        +"/body="+body.position()+"/on_ground="+body.onGround()+"/native_ticks="+body.tickCount;
                helper.assertTrue(installed,
                        "The declared next duty uses a reachable native path through the original common hall"+observation);
                progress.foreign=new WalkTarget(next,.65F,0);brain.setMemory(MemoryModuleType.WALK_TARGET,progress.foreign);
                brain.setMemory(MemoryModuleType.PATH,replacement);
                set(person,"routine",CityLifeState.Routine.COMMUTING);set(person,"destination","pending-workplace");
                progress.nativeStart=body.tickCount;progress.start=body.position();progress.departing=true;
                installedPath[0]=replacement;initialBrain[0]=brain;setupSnapshot[0]=snapshot.get();return;
            }
            var path=navigation.getPath();var remembered=brain.getMemory(MemoryModuleType.PATH).orElse(null);
            // Native sink.start publishes its candidate before moveTo keeps
            // an existing sameAs path. The next sink tick adopts that actual
            // path; distinct objects can briefly describe the same route.
            helper.assertTrue(brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==progress.foreign
                    &&path!=null&&!path.isDone()&&path.getTarget().equals(next)&&remembered!=null&&remembered.getTarget().equals(next)
                    &&path.canReach()&&remembered.canReach()&&remembered.sameAs(path),
                    "Ordinary residence cleanup and native Brain ticks retain the complete replacement walking goal"
                            +"/setup={"+setupSnapshot[0]+"}/outcome={"+snapshot.get()+"}");
            progress.walked=Math.max(progress.walked,body.position().distanceTo(progress.start));
            if(body.tickCount-progress.nativeStart<=10||remembered!=path)return;
            helper.assertTrue(progress.walked>.1&&body.getHealth()==20&&person.health()==20,
                    "The replacement goal keeps moving the same healthy body beyond a complete residence callback interval");
            com.mojang.logging.LogUtils.getLogger().info("HG_RESIDENCE_HANDOFF_NATIVE_SUCCESS setup={} outcome={}",setupSnapshot[0],snapshot.get());
            progress.complete=true;
        });
    }

    private static boolean nativeWalkRunning(Villager body){
        return body.getBrain().getRunningBehaviors().stream().anyMatch(behavior->behavior instanceof MoveToTargetSink);
    }

    private static String nativePathDescription(Path path){
        return path==null?"null":"{target="+path.getTarget()+",reachable="+path.canReach()+",done="+path.isDone()
                +",nodes="+path.getNodeCount()+",next="+path.getNextNodeIndex()+"}";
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
        Villager body;Vec3 start;WalkTarget foreign;long started;int phase,nativeStart;double walked;
        boolean initialized,departing,reconciled,complete;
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
                    +"/body="+(progress.body==null?"unpublished":progress.body.position()+"/sleep="+progress.body.isSleeping()+"/walked="+progress.walked
                    +"/native_ticks="+progress.body.tickCount+"/phase="+progress.phase+"/reconciled="+progress.reconciled
                    +"/walk_target="+progress.body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).map(goal->goal.getTarget().currentBlockPosition()).orElse(null)
                    +"/actual_path="+(progress.body.getNavigation().getPath()==null?"none":progress.body.getNavigation().getPath().getTarget())
                    +"/cached_target="+progress.body.getNavigation().getTargetPos()));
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
