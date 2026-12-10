package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Temporary diagnostic branch only. The original full-house case is unchanged.
 * A finite paid construction checkpoint and the captured upstairs initial
 * pose/HOME/REST are declared inputs, not a native construction or natural
 * upstairs-arrival claim. Only original walking calls and subsequent ordinary
 * native movement can complete this component. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyUpperApartmentWalkDiagnosticGameTests {
    private static final int OCCUPANCY_TICKS = 2_400;
    private static final UUID CLERK = UUID.fromString("68bce08c-a57e-3942-bed4-88067a10c226");
    private static final String CAPTURE_SHA = "c0e65603f937d69f99462b3647319a09e173276493c742fef6432af6b8799266";
    private NativeSocietyUpperApartmentWalkDiagnosticGameTests() {}

    @GameTest(template="empty", batch="huntersgates_captured_upper_apartment_walk_diagnostic",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+OCCUPANCY_TICKS+2)
    public static void capturedUpperApartmentResidentUsesOriginalWalkingAndNativeArrival(GameTestHelper helper) throws Exception {
        new Probe(helper).start();
    }

    private static final class Probe implements AutoCloseable {
        final GameTestHelper helper;
        final long setupStarted=System.nanoTime();
        Object geometry;
        NativeSocietyCityLifeGameTests.Fixture society;
        ServerLevel level;
        CityLifeState state;
        InfrastructurePlan plan;
        InfrastructurePlan.Facility apartment,target;
        Household family;
        Set<Long> chunks;
        BlockPos oldBed;
        Set<UUID> oldGuests;
        long oldGuestVersion,started=-1,lastQueryScan=-20;
        final Map<UUID,NativeJourneyVillager> bodies=new LinkedHashMap<>();
        final Map<UUID,Vec3> initial=new LinkedHashMap<>(),previous=new LinkedHashMap<>();
        final Map<UUID,Double> travelled=new LinkedHashMap<>();
        final Map<UUID,UUID> tickets=new LinkedHashMap<>();
        final Map<UUID,NativeWalkNavigationObservation.Session> observations=new LinkedHashMap<>();
        final Map<String,Object> setup=new LinkedHashMap<>();
        final List<Map<String,Object>> firstFrames=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> lastFrames=new ArrayDeque<>();
        long frameCount,framesEvicted;
        JsonObject firstGroundedUpperQuery;
        boolean closed,passed;

        @SuppressWarnings("unchecked") Probe(GameTestHelper helper) throws Exception {
            this.helper=helper;
            try {
                // Reuse the exact authored templates, original road owners,
                // viewer placement, finite prior-shop setup and owner cleanup.
                // Its original start(), step() and publish() are never called.
                var type=Class.forName(NativeSocietyHousingJourneyGameTests.class.getName()+"$Journey");
                var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);
                geometry=constructor.newInstance(helper);
                society=(NativeSocietyCityLifeGameTests.Fixture)read(geometry,"society");
                level=society.level;state=society.state;plan=(InfrastructurePlan)read(geometry,"plan");
                apartment=(InfrastructurePlan.Facility)read(geometry,"apartment");
                target=(InfrastructurePlan.Facility)read(geometry,"target");
                family=(Household)read(geometry,"household");chunks=(Set<Long>)read(geometry,"chunks");
                oldBed=new BlockPos(apartment.footprint().minX()+5,apartment.groundY()+6,apartment.footprint().minZ()+7);
                oldGuests=Set.copyOf(state.property(apartment.id()).guests());oldGuestVersion=state.property(apartment.id()).version();
                helper.assertTrue(family.members().size()==2&&family.members().contains(CLERK)
                        &&state.civilian(CLERK).job()==Job.CLERK&&apartment.templateId().equals(InfrastructurePlan.TEMPLATE_POLICY)
                        &&apartment.groundY()==71&&apartment.footprint().width()==32&&apartment.footprint().depth()==32,
                        "The diagnostic keeps the captured original clerk, two-member household and original apartment template");
                setup.put("captured_receipt_sha256",CAPTURE_SHA);
                setup.put("captured_absolute_position",List.of(1450203.5961957658,77.0,1459354.533657144));
                setup.put("declared_relative_position",List.of(3.59619576577,6.0,10.53365714406));
                setup.put("original_full_journey_started",false);
                setup.put("original_house_and_stair_holders_unchanged",true);
                setup.put("helper_cleanup_receipts_scope","Original Journey helper setup/cleanup snapshots only; no original HOUSE test was executed in this diagnostic.");
                var road=(Map<String,Object>)invoke(geometry,"walkingNavigationDeclaration");
                helper.assertTrue(((Number)road.get("road_path_distance")).intValue()==65
                        &&((Number)road.get("road_path_point_count")).intValue()==6&&((Number)road.get("road_path_points_omitted")).intValue()==0,
                        "The original seven-template owners retain the exact six-point65-block household road geometry");
                setup.put("road_and_templates",road);
            } catch(Exception|Error failure) { close(); throw failure; }
        }

        void start() {
            NativeFixtureReadiness.run(helper,"captured_upper_apartment_walk_diagnostic",
                    ()->NativeFixtureReadiness.ready(level,chunks,oldBed.getY())
                            &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())
                            &&society.data.isWorldAgeInitialized()
                            &&level.getPoiManager().getType(oldBed).filter(t->t.is(PoiTypes.HOME)).isPresent(),
                    OCCUPANCY_TICKS+1,()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},
                    this::close,this::diagnostic);
        }

        @SuppressWarnings("unchecked") private void begin() throws Exception {
            // The existing helper creates the real prior SHOP, funded demand,
            // 12,000-gold hold and the complete finite original HOUSE stock.
            invoke(geometry,"createDemand");
            var project=(DevelopmentProject)read(geometry,"project");
            var stock=(BarrelBlockEntity)read(geometry,"sourceStock");
            var company=(Business)read(geometry,"company");
            var steps=(List<DevelopmentBlueprint.Step>)read(geometry,"steps");
            long money=state.totalGold(),cash=company.cash(),escrow=project.escrow();
            helper.assertTrue(project.cursor()==0&&project.worker()==null&&escrow==steps.size()
                    &&state.housing().heldGold()==12_000&&!state.housing().purchased(),
                    "Declared completed-house setup starts from the original funded zero-prefix receipt and finite source stock");
            // Same finite-prefix protocol as HousingConstruction.Fixture:
            // consume one actual input, use the original writer, transfer the
            // existing escrow coin. This is declared history, not native work.
            for(int i=0;i<steps.size();i++) {
                var next=steps.get(i);ItemStack input=ItemStack.EMPTY;
                for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(next.item())){input=stock.removeItem(slot,1);break;}
                helper.assertTrue(input.is(next.item())&&input.getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(level,target,next),
                        "The declared paid checkpoint consumes each finite native input through the unchanged original writer");
                field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
            }
            stock.setChanged();
            helper.assertTrue(stock.isEmpty()&&state.totalGold()==money&&project.escrow()==0
                    &&company.cash()==cash+escrow&&!project.commissioned(),
                    "Declared history conserves every original input and existing labor coin before real commissioning");
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            helper.assertTrue(project.commissioned()&&InfrastructureServer.isReady(level,target.id())
                    &&state.housing().purchased()&&!state.housing().occupied()&&state.housing().heldGold()==0
                    &&state.totalGold()==money&&state.housing().members().equals(family.members())
                    &&CityLifeCodec.decode(CityLifeCodec.encode(state)).housing().purchased(),
                    "The original commissioning and deed owners settle the finite checkpoint while actual occupancy remains unproved");
            originalHomeIntact();
            setup.put("paid_construction_checkpoint",Map.of("declared_not_native_work",true,"steps",steps.size(),
                    "native_cells",steps.stream().mapToInt(s->s.cells().size()).sum(),"source_empty",stock.isEmpty(),
                    "labor_escrow_before",escrow,"labor_escrow_after",project.escrow(),"provider_cash_before",cash,
                    "provider_cash_after",company.cash(),"city_money_before",money,"city_money_after",state.totalGold()));
            setup.put("commissioned_and_purchased",true);setup.put("occupied_at_publication",false);
            int offset=0;
            for(var id:family.members()) {
                var feet=id.equals(CLERK)?new Vec3(apartment.footprint().minX()+3.59619576577,apartment.groundY()+6,
                        apartment.footprint().minZ()+10.53365714406):Vec3.atBottomCenterOf(apartment.entrance().offset(0,0,offset));
                offset++;
                var body=new NativeJourneyVillager(level,state);body.setUUID(id);body.setPersistenceRequired();
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                var box=body.getBoundingBox().move(feet.subtract(body.position()));boolean support=true,loaded=true;
                for(int x=(int)Math.floor(box.minX);x<Math.ceil(box.maxX);x++)for(int z=(int)Math.floor(box.minZ);z<Math.ceil(box.maxZ);z++) {
                    var at=new BlockPos(x,(int)feet.y-1,z);
                    loaded&=level.getChunkSource().getChunkNow(x>>4,z>>4)!=null;
                    if(loaded)support&=level.getBlockState(at).isFaceSturdy(level,at,Direction.UP)&&level.getFluidState(at).isEmpty();
                }
                helper.assertTrue(loaded&&support&&level.noCollision(body,box)&&!level.containsAnyLiquid(box),
                        "Each one-time declared publication has actual loaded original full support and clear native body volume");
                body.setPos(feet);
                helper.assertTrue(level.addFreshEntity(body)&&level.getEntity(id)==body&&!body.isNoAi()&&!body.isNoGravity(),
                        "The same original identity publishes exactly once with ordinary native AI and gravity");
                bodies.put(id,body);initial.put(id,feet);previous.put(id,feet);travelled.put(id,0D);
                var declaration=new LinkedHashMap<>((Map<String,Object>)invoke(geometry,"walkingNavigationDeclaration"));
                declaration.put("one_time_declared_initial_position",vector(feet));declaration.put("captured_upper_floor",id.equals(CLERK));
                observations.put(id,NativeWalkNavigationObservation.register(body,()->activeWalk(id),()->ticketContext(id),declaration));
            }
            var clerk=bodies.get(CLERK);
            // Same native POI claim protocol as the existing WorksiteSleep
            // component. The join callback may rebuild Brain, so declare the
            // captured HOME/REST after join, in the sole setup frame, before
            // any native entity tick. There are no later Brain writes.
            helper.assertTrue(clerk.tickCount==0&&level.getBlockState(oldBed).getBlock() instanceof BedBlock
                    &&!level.getBlockState(oldBed).getValue(BedBlock.OCCUPIED)&&level.getPoiManager().getFreeTickets(oldBed)==1,
                    "The captured old HOME is the real unoccupied original upper-floor bed with one free native ticket");
            var claimed=level.getPoiManager().take(t->t.is(PoiTypes.HOME),(type,pos)->pos.equals(oldBed),oldBed,1);
            helper.assertTrue(claimed.filter(oldBed::equals).isPresent()&&level.getPoiManager().getFreeTickets(oldBed)==0,
                    "The component claims only its exact initial old-HOME native POI ticket");
            clerk.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),oldBed));
            clerk.getBrain().setActiveActivityIfPossible(Activity.REST);
            helper.assertTrue(clerk.getBrain().isActive(Activity.REST)&&!clerk.isSleeping()
                    &&clerk.position().equals(initial.get(CLERK)),
                    "Initial captured HOME/REST does not move or sleep the declared standing upstairs body");
            setup.put("native_home_initialization",Map.of("declared_input",true,"before_first_native_tick",clerk.tickCount==0,
                    "bed",block(oldBed),"native_poi_reserved",true,"activity",Activity.REST.toString(),"sleeping",clerk.isSleeping(),
                    "position",vector(clerk.position()),"on_ground_before_native_tick",clerk.onGround()));
            state.density(2);started=level.getGameTime();observe("declared_checkpoint_and_one_time_publication");
        }

        private void step() throws Exception {
            if(closed)return;
            if(started<0){begin();return;}
            observe("native_walk");captureUpperQuery();
            long elapsed=level.getGameTime()-started;
            helper.assertTrue(elapsed<OCCUPANCY_TICKS,"Captured upstairs original walking must complete within the unchanged2,400-tick occupancy bound: "+diagnostic());
            boolean occupied=state.housing().occupied();
            for(var id:family.members()) {
                var body=bodies.get(id);var person=state.civilian(id);
                helper.assertTrue(level.getEntity(id)==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()
                        &&!body.isNoAi()&&!body.isNoGravity(),"The component retains each same ordinary native body without ride or replacement");
                double distance=body.position().distanceTo(previous.get(id));previous.put(id,body.position());
                travelled.put(id,travelled.get(id)+distance);
                helper.assertTrue(distance<=1.5,"Every actual resident tick keeps the original1.5-block native movement bound: "+distance);
                // The captured move owns this guard only until the original
                // all-member occupancy witness commits. Ordinary routines may
                // already book a later trip from the new home in that pass.
                if(!occupied&&person.trip()!=null) {
                    var ticket=transport().trip(person.trip());var route=ticket==null?null:transport().route(ticket.currentRoute());
                    helper.assertTrue(ticket!=null&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,id))
                            &&route!=null&&route.mode()==Mode.WALK&&route.fare()==0&&ticket.paid()==0&&ticket.refundable()==0&&!ticket.materialized(),
                            "Only the normal original owner's real zero-fare unmaterialized WALK ticket may carry this household");
                    var prior=tickets.putIfAbsent(id,ticket.id());
                    helper.assertTrue(prior==null||prior.equals(ticket.id()),"The original walking ticket is not replaced by a fixture retry");
                }
            }
            if(!occupied){originalHomeIntact();return;}
            helper.assertTrue(firstGroundedUpperQuery!=null,"Qualification requires an observed original grounded WALK query from the captured upper floor");
            var moved=state.households().stream().filter(h->h.id().equals(family.id())).findFirst().orElseThrow();
            var remaining=new HashSet<>(oldGuests);remaining.removeAll(family.members());
            helper.assertTrue(moved.members().equals(family.members())&&moved.home().equals(target.id())
                    &&state.property(apartment.id()).guests().equals(remaining)&&state.property(apartment.id()).version()==oldGuestVersion+1,
                    "Only the original all-member physical witness commits the household and old guest permissions");
            for(var id:family.members()) {
                var body=bodies.get(id);var person=state.civilian(id);var ticket=transport().trip(tickets.get(id));
                helper.assertTrue(ticket!=null&&ticket.status()==Status.ARRIVED
                        &&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,id))&&ticket.origin().equals(apartment.id())
                        &&ticket.destination().equals(target.id())&&ticket.paid()==0&&ticket.refundable()==0&&!ticket.materialized()
                        &&person.location().equals(target.id())&&person.home().equals(target.id())&&body.onGround()
                        &&target.usableBounds().contains(body.position())&&travelled.get(id)>16,
                        "Each original same-UUID resident must complete its actual ticket and physically enter the original house");
            }
            passed=true;observe("actual_native_walk_and_all_member_occupancy");close();helper.succeed();
        }

        private void originalHomeIntact() {
            helper.assertTrue(state.households().stream().filter(h->h.id().equals(family.id())).findFirst().orElseThrow().equals(family)
                    &&family.members().stream().allMatch(id->state.civilian(id).home().equals(apartment.id()))
                    &&state.property(apartment.id()).guests().equals(oldGuests)&&state.property(apartment.id()).version()==oldGuestVersion,
                    "The original saved home and every old apartment permission survive until real all-member occupancy");
        }
        private TransportState transport(){return society.carrier.hg$getServices().transport();}
        private boolean activeWalk(UUID id){
            var services=society.carrier.hg$getServices();var person=state.civilian(id);
            var transport=services==null?null:services.transport();var ticket=person==null||person.trip()==null||transport==null?null:transport.trip(person.trip());
            var route=ticket==null?null:transport.route(ticket.currentRoute());
            return services!=null&&services.cityLife()==state&&ticket!=null&&!ticket.terminal()
                    &&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,id))&&route!=null&&route.mode()==Mode.WALK;
        }
        private Map<String,Object> ticketContext(UUID id){
            var person=state.civilian(id);var transport=transport();var trip=person.trip()==null?null:transport.trip(person.trip());
            var route=trip==null?null:transport.route(trip.currentRoute());var row=new LinkedHashMap<String,Object>();
            row.put("same_city_state",society.carrier.hg$getServices().cityLife()==state);row.put("same_plan",InfrastructureServer.planFor(level).orElse(null)==plan);
            row.put("home",person.home());row.put("location",person.location());row.put("destination",person.destination());row.put("routine",person.routine());
            row.put("gold",person.gold());row.put("health",person.health());
            if(trip==null)row.put("ticket",null);
            else{var ticket=new LinkedHashMap<String,Object>();ticket.put("id",trip.id());ticket.put("actor",trip.actor());ticket.put("status",trip.status());
                ticket.put("origin",trip.origin());ticket.put("destination",trip.destination());ticket.put("elapsed",trip.elapsed());ticket.put("departure_cycle",trip.departureCycle());
                ticket.put("paid",trip.paid());ticket.put("materialized",trip.materialized());ticket.put("route",route);row.put("ticket",ticket);}
            return row;
        }
        private void captureUpperQuery(){
            if(firstGroundedUpperQuery!=null||!closed&&level.getGameTime()-lastQueryScan<10)return;
            lastQueryScan=level.getGameTime();var session=observations.get(CLERK);if(session==null)return;
            var snapshot=session.snapshot();
            for(var part:List.of("first","last"))for(var value:(List<?>)snapshot.get(part))if(value instanceof JsonObject row
                    &&row.get("method").getAsString().equals("createPath(Set,int,boolean,int,float)")
                    &&row.get("phase").getAsString().equals("return")&&row.get("on_ground").getAsBoolean()
                    &&Math.abs(row.getAsJsonArray("position").get(1).getAsDouble()-(apartment.groundY()+6))<.01
                    &&originalWalkCaller(row)){
                firstGroundedUpperQuery=row.deepCopy();return;
            }
        }
        private static boolean originalWalkCaller(JsonObject row){
            for(var caller:row.getAsJsonArray("callers"))if(caller.getAsString().startsWith("com.huntersandgates.citylife.CityLifeService.walkPhysical:"))return true;
            return false;
        }
        private void observe(String stage){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",level.getGameTime());row.put("elapsed",started<0?-1:level.getGameTime()-started);
            row.put("occupied",state.housing()!=null&&state.housing().occupied());var residents=new ArrayList<Map<String,Object>>();
            for(var entry:bodies.entrySet()){
                var body=entry.getValue();var path=body.getNavigation().getPath();var person=state.civilian(entry.getKey());
                var member=new LinkedHashMap<String,Object>();member.put("actor",entry.getKey());member.put("body_identity",System.identityHashCode(body));
                member.put("position",vector(body.position()));member.put("velocity",vector(body.getDeltaMovement()));member.put("on_ground",body.onGround());
                member.put("entity_tick",body.tickCount);member.put("health",body.getHealth());member.put("sleeping",body.isSleeping());
                member.put("native_home",body.getBrain().getMemory(MemoryModuleType.HOME).map(p->Map.of("dimension",p.dimension().location().toString(),"block",block(p.pos()))).orElse(null));
                member.put("native_activity",body.getBrain().getActiveActivities().stream().map(Object::toString).sorted().limit(16).toList());
                member.put("navigation",path==null?null:Map.of("identity",System.identityHashCode(path),"target",block(path.getTarget()),
                        "reachable",path.canReach(),"done",path.isDone(),"index",path.getNextNodeIndex(),"nodes",path.getNodeCount()));
                member.put("ticket_context",ticketContext(entry.getKey()));member.put("travelled",travelled.get(entry.getKey()));
                member.put("inside_target",target.usableBounds().contains(body.position()));residents.add(member);
            }
            row.put("residents",residents);frameCount++;
            if(firstFrames.size()<8)firstFrames.add(row);else{if(lastFrames.size()>=64){lastFrames.removeFirst();framesEvicted++;}lastFrames.addLast(row);}
        }
        String diagnostic(){return "elapsed="+(started<0?-1:level.getGameTime()-started)+"/clerk="+(bodies.containsKey(CLERK)?bodies.get(CLERK).position():"unpublished")
                +"/upper_grounded_query="+(firstGroundedUpperQuery!=null)+"/occupied="+(state!=null&&state.housing()!=null&&state.housing().occupied());}
        @Override public void close(){
            if(closed)return;closed=true;var failures=new ArrayList<Throwable>();
            try{
                if(level!=null){
                    captureUpperQuery();var proof=new LinkedHashMap<String,Object>();proof.put("schema",1);proof.put("status","diagnostic_only");proof.put("passed",passed);
                    proof.put("scope","Captured upstairs movement component with explicitly declared finite paid construction and initial pose/HOME/REST. No natural construction, original full-house-case or full-profile acceptance credit.");
                    proof.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));proof.put("setup",setup);proof.put("original_household",family);
                    proof.put("occupancy_tick_limit",OCCUPANCY_TICKS);proof.put("started_tick",started);proof.put("final_tick",level.getGameTime());proof.put("diagnostic",diagnostic());
                    var arrivals=new ArrayList<Map<String,Object>>();
                    for(var entry:tickets.entrySet()){
                        var row=new LinkedHashMap<String,Object>();row.put("actor",entry.getKey());row.put("captured_ticket_id",entry.getValue());
                        row.put("stored_original_ticket",transport().trip(entry.getValue()));arrivals.add(row);
                    }
                    proof.put("original_arrival_tickets",arrivals);
                    proof.put("first_grounded_upper_original_query",firstGroundedUpperQuery);proof.put("observations",observations.values().stream().map(NativeWalkNavigationObservation.Session::snapshot).toList());
                    proof.put("frames_observed",frameCount);proof.put("frames_retained",firstFrames.size()+lastFrames.size());proof.put("frames_evicted",framesEvicted);
                    proof.put("frame_limits",Map.of("first",8,"last",64,"residents",2));proof.put("first_frames",firstFrames);proof.put("last_frames",List.copyOf(lastFrames));
                    var folder=Path.of("housing-journey-evidence");Files.createDirectories(folder);
                    Files.writeString(folder.resolve("captured-upper-apartment-walk.json"),new GsonBuilder().create().toJson(proof));
                }
            }catch(Exception|Error failure){failures.add(failure);}
            finally{
                observations.values().forEach(NativeWalkNavigationObservation.Session::close);
                for(var body:bodies.values())try{
                    body.stopObserving();
                    for(var memory:List.of(MemoryModuleType.HOME,MemoryModuleType.JOB_SITE,MemoryModuleType.POTENTIAL_JOB_SITE,MemoryModuleType.MEETING_POINT))body.releasePoi(memory);
                    body.discard();
                }catch(RuntimeException|Error failure){failures.add(failure);}
                if(geometry instanceof AutoCloseable owner)try{owner.close();}catch(Exception|Error failure){failures.add(failure);}
            }
            if(!failures.isEmpty()){var failure=new IllegalStateException("Captured upstairs diagnostic receipt or original-owner cleanup failed");failures.forEach(failure::addSuppressed);throw failure;}
        }
    }
    private static List<Double> vector(Vec3 v){return List.of(v.x,v.y,v.z);}
    private static List<Integer> block(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static Object read(Object target,String name)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    private static Object invoke(Object target,String name)throws Exception{
        var method=target.getClass().getDeclaredMethod(name);method.setAccessible(true);
        try{return method.invoke(target);}catch(InvocationTargetException failure){if(failure.getCause() instanceof Exception cause)throw cause;if(failure.getCause() instanceof Error cause)throw cause;throw failure;}
    }
}
