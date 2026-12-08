package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportCodec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reuses the finite paid construction fixture and original commissioning owner.
 * The arrived logical checkpoint and native HOME/WALK_TARGET are declared setup,
 * not proof of travel. Actual native Pre and SleepInBed admission own the result;
 * no helper, later pose, Brain, activity, physics or clock writes are used. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyHousingHomeOwnershipGameTests {
    private NativeSocietyHousingHomeOwnershipGameTests() {}
    @GameTest(template="empty",batch="huntersgates_housing_home_matched",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void arrivedHouseholdReleasesOnlyItsOldHomeAndMatchingWalkTarget(GameTestHelper h)throws Exception{new Probe(h,Mode.ARRIVED_MATCHED).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_unrelated",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void settledCommutingHouseholdPreservesAnUnrelatedNativeWalkTarget(GameTestHelper h)throws Exception{new Probe(h,Mode.ARRIVED_UNRELATED).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_sleep",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void settledCommutingHouseholdCannotSleepAtItsOldApartment(GameTestHelper h)throws Exception{new Probe(h,Mode.ARRIVED_SLEEP).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_unarrived",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void unarrivedHouseholdRetainsOriginalNativeHomeTicketAndSleep(GameTestHelper h)throws Exception{new Probe(h,Mode.UNARRIVED).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_ordinary",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void ordinaryApartmentResidentRetainsOriginalNativeHomeTicketAndSleep(GameTestHelper h)throws Exception{new Probe(h,Mode.ORDINARY).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_stale_deed",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void staleHouseDeedRetainsOriginalNativeHomeTicketAndSleep(GameTestHelper h)throws Exception{new Probe(h,Mode.STALE_DEED).start();}

    @GameTest(template="empty",batch="huntersgates_housing_home_occupied",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void migratedHouseholdReleasesStaleFormerHomeAndDeniesSleep(GameTestHelper h)throws Exception{new Probe(h,Mode.OCCUPIED_MATCHED).start();}
    @GameTest(template="empty",batch="huntersgates_housing_home_occupied_open",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+41)
    public static void migratedHouseholdRetainsHomeWhenFormerApartmentAllowsAccess(GameTestHelper h)throws Exception{new Probe(h,Mode.OCCUPIED_OPEN).start();}

    private enum Mode { ARRIVED_MATCHED, ARRIVED_UNRELATED, ARRIVED_SLEEP, UNARRIVED, ORDINARY, STALE_DEED, OCCUPIED_MATCHED, OCCUPIED_OPEN;
        boolean eligible(){return this==ARRIVED_MATCHED||this==ARRIVED_UNRELATED||this==ARRIVED_SLEEP||this==OCCUPIED_MATCHED;}
        boolean occupied(){return this==OCCUPIED_MATCHED||this==OCCUPIED_OPEN;}
    }
    private record Snapshot(GlobalPos home,WalkTarget walk,int freeTickets,Vec3 position,String city,String transport,
                            Routine routine,String location,String destination,UUID trip,long totalGold) {}
    private static final class ObservedVillager extends Villager {
        final Probe probe;int sleepCalls;BlockPos entered;Vec3 beforeSleep,afterSleep;boolean nativeSleeping;
        ObservedVillager(Probe probe){super(EntityType.VILLAGER,probe.level);this.probe=probe;}
        @Override public void tick(){
            probe.nativeTickCalls++;
            if(probe.nativeTickCalls==1)probe.observeNativeBoundary("first_actual_villager_tick");
            // ServerLevel has already fired the real EntityTickEvent.Pre. Take
            // the snapshot before vanilla Brain behavior can replace memories.
            if(probe.beforePre!=null&&probe.afterPre==null){
                probe.afterPre=probe.snapshot();probe.observe("after_actual_pre_before_native_ai",probe.afterPre);
                if(!probe.mode.eligible())probe.tryNativeSleep();
            }
            super.tick();
        }
        @Override public void remove(Entity.RemovalReason reason){
            try{
                if(probe!=null&&!probe.closed)probe.observeNativeRemoval(this,reason);
            }catch(RuntimeException failure){
                if(probe!=null)probe.nativeRemovalDiagnosticFailure=failure.getClass().getName();
            }finally{super.remove(reason);}
        }
        @Override public void startSleeping(BlockPos position){
            sleepCalls++;entered=position.immutable();beforeSleep=position();super.startSleeping(position);
            afterSleep=position();nativeSleeping=isSleeping()&&getSleepingPos().filter(position::equals).isPresent();
        }
    }
    private static final class Probe implements AutoCloseable {
        final GameTestHelper h;final Mode mode;final AutoCloseable authored;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility target,origin;final DevelopmentProject project;final Civilian person;
        final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final List<Map<String,Object>> frames=new ArrayList<>();final long setupStarted=System.nanoTime();
        final List<Map<String,Object>> nativeBoundaries=new ArrayList<>(),nativeRemovals=new ArrayList<>();
        long preEventsSeen,matchingPreEvents,nativeTickCalls,nativeRemoveCalls;
        String nativeRemovalDiagnosticFailure="";
        final Consumer<EntityTickEvent.Pre> beforeListener=this::beforeNative;
        BlockPos bed;ObservedVillager body;TestHunters observer;WalkTarget declaredWalk;GlobalPos declaredHome;
        Snapshot beforePre,afterPre,beforeSleep,afterSleep;boolean listening,closed,passed,sleepAttempted,sleepStarted;
        int firstNativeTick=-1;Routine declaredRoutine;

        Probe(GameTestHelper h,Mode mode)throws Exception{
            this.h=h;this.mode=mode;
            var type=Class.forName(NativeSocietyHousingConstructionGameTests.class.getName()+"$Fixture");
            var make=type.getDeclaredConstructor(GameTestHelper.class,boolean.class);make.setAccessible(true);
            authored=(AutoCloseable)make.newInstance(h,true);
            level=(ServerLevel)read(authored,"level");state=(CityLifeState)read(authored,"state");
            target=(InfrastructurePlan.Facility)read(authored,"target");project=(DevelopmentProject)read(authored,"project");
            try{
                long gold=state.totalGold();CityDevelopment.advance(level,state,4);CityDevelopment.advance(level,state,4);
                h.assertTrue(project.commissioned()&&project.worker()==null&&project.escrow()==0
                        &&InfrastructureServer.isReady(level,target.id())&&state.housing().purchased()
                        &&!state.housing().occupied()&&state.housing().heldGold()==0&&state.totalGold()==gold,
                        "Original complete paid fixture commissions the HOUSE and settles its exact household deed once");
                origin=InfrastructureServer.facility(level,state.housing().origin()).orElseThrow();
                person=mode==Mode.ORDINARY?state.civilians().stream().filter(c->c.home().equals(origin.id())
                        &&!state.housing().members().contains(c.id())&&c.job()!=Job.ENGINEER).findFirst().orElseThrow():
                        state.housing().members().stream().map(state::civilian).filter(c->c.job()!=Job.ENGINEER).findFirst().orElseThrow();
                var box=origin.footprint();
                for(var p:BlockPos.betweenClosed(box.minX(),origin.minimumY(),box.minZ(),box.maxX(),origin.maximumY(),box.maxZ())){
                    var block=level.getBlockState(p);
                    if(block.getBlock() instanceof BedBlock&&block.getValue(BedBlock.PART)==BedPart.HEAD
                            &&origin.usableBounds().contains(Vec3.atBottomCenterOf(p))){bed=p.immutable();break;}
                }
                h.assertTrue(bed!=null&&origin.kind()==FacilityKind.APARTMENT,"The exact old apartment contains an original native bed head");
                if(mode==Mode.STALE_DEED){var property=state.property(target.id());field(property,"version",property.version()+1);}
                var center=new ChunkPos(bed);
                for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                    level.getChunk(x,z);long key=ChunkPos.asLong(x,z);chunks.add(key);
                    if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}
                }
                // The authored HOUSE is the arrived mover's logical location.
                // Retain its existing entrance chunk while the original body
                // exercises native HOME admission beside the old apartment bed.
                long targetChunk=new ChunkPos(target.entrance()).toLong();
                if(!level.getForcedChunks().contains(targetChunk)){
                    level.setChunkForced(ChunkPos.getX(targetChunk),ChunkPos.getZ(targetChunk),true);forced.add(targetChunk);
                }
                observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(origin.entrance()));level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"housing_home_"+mode,()->NativeFixtureReadiness.ready(level,chunks,bed.getY())
                        &&level.hasChunkAt(target.entrance())
                        &&level.getPoiManager().getType(bed).filter(t->t.is(PoiTypes.HOME)).isPresent(),40,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostic);}
        void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){publish();return;}
            if(afterPre==null)return;
            h.assertTrue(body.isAlive()&&!body.isRemoved()&&level.getEntity(person.id())==body&&!body.isNoAi()&&!body.isNoGravity()
                    &&firstNativeTick>0,"The original ordinary-AI body crosses a real native EntityTickEvent.Pre");
            h.assertTrue(declaredHome.equals(beforePre.home())&&beforePre.walk()==declaredWalk&&beforePre.freeTickets()==0,
                    "The real pre-event still owns the original HOME, exact captured WALK_TARGET and one acquired POI ticket");
            h.assertTrue(beforePre.city().equals(afterPre.city())&&beforePre.transport().equals(afterPre.transport())
                    &&beforePre.totalGold()==afterPre.totalGold()&&beforePre.position().equals(afterPre.position()),
                    "HOME admission preserves the entire original household, property, money and transport owners without moving the body");
            if(mode.eligible()){
                h.assertTrue(beforePre.location().equals(target.id())&&beforePre.destination().isEmpty()&&beforePre.trip()==null
                        &&(beforePre.routine()==Routine.HOME||beforePre.routine()==Routine.COMMUTING),
                        "Only an actually observed settled original mover is eligible at the event boundary");
                h.assertTrue(afterPre.home()==null&&afterPre.freeTickets()==1,
                        "The first native Pre releases the arrived mover's original apartment HOME and actual owned POI ticket");
                h.assertTrue(mode==Mode.ARRIVED_UNRELATED?afterPre.walk()==declaredWalk:afterPre.walk()==null,
                        "Only the captured BlockPosTracker pointing exactly to that HOME is retired; an unrelated target stays identical");
                h.assertTrue(body.sleepCalls==0&&body.position().distanceTo(afterPre.position())<=1.5,
                        "The eligible mover keeps ordinary native movement without sleep entry or a position exemption");
            }else{
                h.assertTrue(declaredHome.equals(afterPre.home())&&afterPre.walk()==declaredWalk&&afterPre.freeTickets()==0,
                        "Unarrived, ordinary and invalid-deed controls retain their own exact HOME, walk target and POI ticket");
                h.assertTrue(sleepAttempted&&sleepStarted&&body.sleepCalls==1&&body.nativeSleeping&&bed.equals(body.entered)
                        &&body.afterSleep.equals(new Vec3(bed.getX()+.5,bed.getY()+.6875,bed.getZ()+.5))
                        &&beforeSleep.city().equals(afterSleep.city())&&beforeSleep.transport().equals(afterSleep.transport())
                        &&declaredHome.equals(afterSleep.home())&&afterSleep.freeTickets()==0,
                        "The unchanged native SleepInBed behavior admits the control's own bed with native alignment and unchanged owners");
            }
            passed=true;close();h.succeed();
        }
        void publish()throws ReflectiveOperationException{
            if(mode.occupied()){
                // Declare logical arrivals for the finite component, then use the
                // real occupancy owner; this does not claim a physical journey.
                long gold=state.totalGold();var members=Set.copyOf(state.housing().members());
                for(var id:members){var member=state.civilian(id);field(member,"location",target.id());
                    field(member,"destination","");field(member,"trip",null);}
                var complete=CityLifeState.class.getDeclaredMethod("completeHousingOccupancy",long.class,Set.class);
                complete.setAccessible(true);
                // The authored fixture reserves at cycle 3 and commissions at 4.
                // Use that existing transaction cycle without changing any clock.
                h.assertTrue((Boolean)complete.invoke(state,4L,members)
                        &&state.housing().occupied()&&person.home().equals(target.id())&&state.totalGold()==gold,
                        "Actual saved occupancy owner migrates the declared original household and conserves funds");
                var former=state.property(origin.id());
                h.assertTrue(!former.mayEnter(person.id(),CityLifeService.cycle(level.getServer())),
                        "The original former apartment no longer permits the migrated member");
                // Declared positive access control: an open property is not a
                // forbidden former home, even after the original guest release.
                if(mode==Mode.OCCUPIED_OPEN){field(former,"locked",false);
                    h.assertTrue(former.mayEnter(person.id(),CityLifeService.cycle(level.getServer())),"Open former property permits this resident");}
            }
            boolean arrived=mode!=Mode.UNARRIVED&&mode!=Mode.ORDINARY;
            declaredRoutine=mode==Mode.ARRIVED_UNRELATED||mode==Mode.ARRIVED_SLEEP?Routine.COMMUTING:Routine.HOME;
            field(person,"location",arrived?target.id():origin.id());field(person,"destination","");field(person,"trip",null);
            field(person,"routine",declaredRoutine);field(person,"lastRoutineSlot",level.getGameTime()/6000);
            body=new ObservedVillager(this);body.setUUID(person.id());body.setPersistenceRequired();
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            BlockPos feet=null;
            for(var candidate:List.of(bed.east(),bed.west(),bed.south(),bed.north(),bed.north().east(),bed.north().west()))
                if((Boolean)safe.invoke(null,level,candidate,body)&&bed.closerToCenterThan(Vec3.atBottomCenterOf(candidate),2)){feet=candidate;break;}
            h.assertTrue(feet!=null,"The original apartment supplies loaded collision-safe attendance beside its real bed");
            body.setPos(Vec3.atBottomCenterOf(feet));state.density(1);
            var location=InfrastructureServer.facility(level,person.location()).orElseThrow();
            h.assertTrue(level.hasChunkAt(target.entrance())&&level.hasChunkAt(location.entrance())
                    &&level.players().stream().anyMatch(p->!p.isSpectator()&&p.distanceToSqr(body.position())<=64*64),
                    "The original logical destination is loaded and the published body has actual native nearby-player visibility");
            h.assertTrue(level.addFreshEntity(body)&&!body.isRemoved()&&!body.isNoAi()&&!body.isNoGravity(),
                    "The same original civilian publishes once with ordinary native AI, collision and gravity");
            h.assertTrue(level.getPoiManager().getFreeTickets(bed)==1,"The original native HOME has one unclaimed ticket");
            var claimed=level.getPoiManager().take(t->t.is(PoiTypes.HOME),(type,pos)->pos.equals(bed),bed,1);
            h.assertTrue(claimed.filter(bed::equals).isPresent()&&level.getPoiManager().getFreeTickets(bed)==0,
                    "The fixture actually acquires the exact original native HOME POI ticket once");
            // Join sets the original profession and may rebuild Brain. These
            // explicit native behavior inputs finish the initial setup frame.
            declaredHome=GlobalPos.of(level.dimension(),bed);
            declaredWalk=new WalkTarget(mode==Mode.ARRIVED_UNRELATED?bed.above():bed,.5F,1);
            body.getBrain().setMemory(MemoryModuleType.HOME,declaredHome);
            body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,declaredWalk);
            body.getBrain().setActiveActivityIfPossible(Activity.REST);
            h.assertTrue(declaredWalk.getTarget() instanceof BlockPosTracker
                    &&declaredWalk.getTarget().currentBlockPosition().equals(mode==Mode.ARRIVED_UNRELATED?bed.above():bed)
                    &&body.getBrain().getMemory(MemoryModuleType.LAST_WOKEN).isEmpty()
                    &&!level.getBlockState(bed).getValue(BedBlock.OCCUPIED),
                    "The declared native HOME and exact WalkTarget, rather than a projected Path endpoint, own the comparison");
            observe("published",snapshot());
            observeNativeBoundary("published_before_listener_registration");
            if(mode==Mode.ARRIVED_SLEEP||mode==Mode.OCCUPIED_MATCHED){
                tryNativeSleep();
                h.assertTrue(!sleepStarted&&body.sleepCalls==0&&!body.isSleeping()
                        &&beforeSleep.position().equals(afterSleep.position())&&beforeSleep.city().equals(afterSleep.city())
                        &&beforeSleep.transport().equals(afterSleep.transport())&&declaredHome.equals(afterSleep.home())
                        &&afterSleep.walk()==declaredWalk&&afterSleep.freeTickets()==0,
                        "Actual native SleepInBed admission refuses the settled COMMUTING mover without alignment or ownership mutation");
            }
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityTickEvent.Pre.class,beforeListener);listening=true;
            observeNativeBoundary("listener_registered");
        }
        void beforeNative(EntityTickEvent.Pre event){
            preEventsSeen++;
            if(event.getEntity()!=body)return;
            matchingPreEvents++;
            if(beforePre!=null)return;
            observeNativeBoundary("first_matching_native_pre");
            firstNativeTick=body.tickCount;beforePre=snapshot();observe("before_actual_pre",beforePre);
        }
        void tryNativeSleep(){
            sleepAttempted=true;beforeSleep=snapshot();observe("before_native_sleep",beforeSleep);
            sleepStarted=new SleepInBed().tryStart(level,body,level.getGameTime());
            afterSleep=snapshot();observe("after_native_sleep",afterSleep);
        }
        Snapshot snapshot(){return new Snapshot(body.getBrain().getMemory(MemoryModuleType.HOME).orElse(null),
                body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null),level.getPoiManager().getFreeTickets(bed),body.position(),
                CityLifeCodec.encode(state),TransportCodec.encode(SocietyServices.state(level.getServer()).transport()).toString(),
                person.routine(),person.location(),person.destination(),person.trip(),state.totalGold());}
        void observe(String stage,Snapshot value){
            if(frames.size()>=8)return;var frame=new LinkedHashMap<String,Object>();frame.put("stage",stage);frame.put("game_tick",level.getGameTime());
            frame.put("entity_tick",body.tickCount);frame.put("position",List.of(value.position().x,value.position().y,value.position().z));
            frame.put("home",value.home()==null?"":value.home().toString());frame.put("walk_target",value.walk()==null?"":value.walk().getTarget().toString());
            frame.put("same_captured_walk_target",value.walk()==declaredWalk);frame.put("free_home_tickets",value.freeTickets());
            frame.put("routine",value.routine().name());frame.put("location",value.location());frame.put("destination",value.destination());frame.put("trip",Objects.toString(value.trip(),""));
            frame.put("city_owner_sha256",sha(value.city()));frame.put("transport_owner_sha256",sha(value.transport()));frame.put("total_gold",value.totalGold());
            frame.put("sleep_calls",body.sleepCalls);frame.put("sleeping",body.isSleeping());frames.add(frame);
        }
        Map<String,Object> nativeBoundary(String stage){
            var value=new LinkedHashMap<String,Object>();
            var registered=person==null?null:level.getEntity(person.id());
            value.put("stage",stage);value.put("game_tick",level.getGameTime());
            value.put("listening",listening);value.put("listener_identity",System.identityHashCode(beforeListener));
            value.put("pre_events_seen",preEventsSeen);value.put("matching_pre_events",matchingPreEvents);
            value.put("native_tick_calls",nativeTickCalls);value.put("first_native_tick",firstNativeTick);
            value.put("before_pre_captured",beforePre!=null);value.put("after_pre_captured",afterPre!=null);
            value.put("body_present",body!=null);value.put("registered_present",registered!=null);
            value.put("registered_is_original",body!=null&&registered==body);
            value.put("registered_identity",registered==null?0:System.identityHashCode(registered));
            value.put("registered_class",registered==null?"":registered.getClass().getName());
            if(body!=null){
                value.put("body_identity",System.identityHashCode(body));value.put("body_uuid",body.getUUID().toString());
                value.put("entity_tick",body.tickCount);value.put("alive",body.isAlive());value.put("removed",body.isRemoved());
                value.put("removal_reason",Objects.toString(body.getRemovalReason(),""));
                value.put("position",List.of(body.getX(),body.getY(),body.getZ()));
                value.put("no_ai",body.isNoAi());value.put("no_gravity",body.isNoGravity());value.put("passenger",body.isPassenger());
                value.put("civilian_marker",body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG));
                value.put("home",body.getBrain().getMemory(MemoryModuleType.HOME).map(Object::toString).orElse(""));
                value.put("same_captured_walk_target",body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==declaredWalk);
                value.put("native_sleep_calls",body.sleepCalls);value.put("loaded",level.hasChunkAt(body.blockPosition()));
                value.put("entity_ticking_position",level.isPositionEntityTicking(body.blockPosition()));
            }
            value.put("native_nearby_non_spectator",body!=null&&level.players().stream()
                    .anyMatch(p->!p.isSpectator()&&p.distanceToSqr(body.position())<=64*64));
            if(observer!=null){
                value.put("observer_uuid",observer.player.getUUID().toString());
                value.put("observer_in_native_player_list",level.players().contains(observer.player));
                value.put("observer_alive",observer.player.isAlive());value.put("observer_removed",observer.player.isRemoved());
                value.put("observer_spectator",observer.player.isSpectator());
                value.put("observer_position",List.of(observer.player.getX(),observer.player.getY(),observer.player.getZ()));
                if(body!=null)value.put("observer_distance_squared",observer.player.distanceToSqr(body.position()));
            }
            if(target!=null){
                var entry=target.entrance();value.put("target_entrance",List.of(entry.getX(),entry.getY(),entry.getZ()));
                value.put("target_chunk_loaded",level.hasChunkAt(entry));
                value.put("target_chunk_forced",level.getForcedChunks().contains(new ChunkPos(entry).toLong()));
            }
            if(person!=null){value.put("routine",person.routine().name());value.put("location",person.location());
                value.put("destination",person.destination());value.put("trip",Objects.toString(person.trip(),""));
                var location=InfrastructureServer.facility(level,person.location()).orElse(null);
                value.put("logical_location_found",location!=null);
                if(location!=null){var entry=location.entrance();
                    value.put("logical_destination_entrance",List.of(entry.getX(),entry.getY(),entry.getZ()));
                    value.put("logical_destination_chunk_loaded",level.hasChunkAt(entry));}
            }
            return value;
        }
        void observeNativeBoundary(String stage){if(nativeBoundaries.size()<12)nativeBoundaries.add(nativeBoundary(stage));}
        void observeNativeRemoval(ObservedVillager removed,Entity.RemovalReason reason){
            nativeRemoveCalls++;
            if(nativeRemovals.size()>=2)return;
            var value=nativeBoundary("before_native_remove");
            value.put("requested_removal_reason",Objects.toString(reason,""));
            value.put("callback_body_is_original",removed==body);
            value.put("callback_body_identity",System.identityHashCode(removed));
            value.put("callback_body_uuid",removed.getUUID().toString());
            value.put("caller_stack",StackWalker.getInstance().walk(stack->stack.limit(16).map(StackWalker.StackFrame::toString).toList()));
            nativeRemovals.add(value);
        }
        String diagnostic(){return "mode="+mode+"/first_native_tick="+firstNativeTick+"/home="+(body==null?"none":body.getBrain().getMemory(MemoryModuleType.HOME))
                +"/body_ticks="+(body==null?-1:body.tickCount)+"/native_tick_calls="+nativeTickCalls
                +"/body_alive="+(body!=null&&body.isAlive())+"/body_removed="+(body!=null&&body.isRemoved())
                +"/same_lookup="+(body!=null&&level.getEntity(body.getUUID())==body)
                +"/listening="+listening+"/pre_events="+preEventsSeen+"/matching_pre_events="+matchingPreEvents
                +"/before_pre="+(beforePre!=null)+"/after_pre="+(afterPre!=null)
                +"/"+NativeFixtureReadiness.describe(level,chunks,bed==null?81:bed.getY(),setupStarted);}
        @Override public void close(){
            if(closed)return;observeNativeBoundary("cleanup_before_native_mutation");closed=true;if(listening)NeoForge.EVENT_BUS.unregister(beforeListener);
            try{
                var result=new LinkedHashMap<String,Object>();result.put("passed",passed);result.put("mode",mode.name());
                result.put("scope",mode.occupied()?"Original finite paid HOUSE commissioning fixture; declared logical arrival and actual saved occupancy transaction, not a physical journey. Actual native Pre and SleepInBed, real HOME POI ticket and same body.":"Original finite paid HOUSE commissioning fixture; declared post-arrival logical checkpoint only. Actual native Pre and SleepInBed, real HOME POI ticket and original same-body ownership; no household journey or occupancy claim.");
                result.put("person",person==null?"":person.id().toString());result.put("declared_routine",declaredRoutine);
                result.put("house",target.id());result.put("bed",bed==null?"":bed.toShortString());result.put("sleep_started",sleepStarted);
                result.put("frames",frames);result.put("diagnostic",diagnostic());
                result.put("native_boundary_observation_limit",12);result.put("native_boundaries",nativeBoundaries);
                result.put("final_native_boundary",nativeBoundary("receipt_before_native_cleanup"));
                result.put("native_remove_calls",nativeRemoveCalls);result.put("native_removal_observation_limit",2);
                result.put("native_removal_stack_limit",16);result.put("native_removals",nativeRemovals);
                result.put("native_removal_diagnostic_failure",nativeRemovalDiagnosticFailure);
                var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("housing-journey-evidence/home-ownership-"+mode.name().toLowerCase(Locale.ROOT)+".json");
                Files.createDirectories(file.getParent());Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(result));
            }catch(Exception failure){if(passed)throw new IllegalStateException("HOME ownership controls require their receipt",failure);}
            finally{
                if(body!=null){if(body.getBrain().getMemory(MemoryModuleType.HOME).filter(p->p.pos().equals(bed)).isPresent())body.releasePoi(MemoryModuleType.HOME);body.discard();}
                if(observer!=null)observer.close();
                for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                try{authored.close();}catch(Exception failure){throw new IllegalStateException(failure);}
            }
        }
    }
    private static Object read(Object value,String name)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(value);}
    private static void field(Object value,String name,Object next)throws ReflectiveOperationException{var field=value.getClass().getDeclaredField(name);field.setAccessible(true);field.set(value,next);}
    private static String sha(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception failure){throw new IllegalStateException(failure);}}
}
