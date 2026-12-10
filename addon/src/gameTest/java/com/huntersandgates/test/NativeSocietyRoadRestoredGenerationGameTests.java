package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.HunterCityTravel;
import com.huntersandgates.citylife.TransportHunterBridge;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** A declared native stored-generation checkpoint, not an elapsed-stall or
 * process-restart claim. Original owners pay, restore, board, drive and arrive. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadRestoredGenerationGameTests {
    private NativeSocietyRoadRestoredGenerationGameTests(){}
    private static final int STEP_TICKS=600,DECLARED_STUCK=1_001;

    @GameTest(template="empty",batch="huntersgates_native_restored_hunter_taxi",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STEP_TICKS+1)
    public static void restoredNativeTaxiCarriesItsOriginalHunterAfterAnExpiredPriorGenerationStall(GameTestHelper h)throws Exception{run(h,false);}
    @GameTest(template="empty",batch="huntersgates_native_restored_hunter_income",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STEP_TICKS+1)
    public static void restoredNativeTaxiPreservesExactOriginalAccountsAcrossRealNativeMarketIncome(GameTestHelper h)throws Exception{run(h,true);}
    @GameTest(template="empty",batch="huntersgates_native_hunter_seat_ownership",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+STEP_TICKS+1)
    public static void nativeHunterTaxiRejectsUnassignedMobPickupBeforeItsExactPaidPassengerTravels(GameTestHelper h)throws Exception{run(h,false,true);}
    private static void run(GameTestHelper h,boolean nativeIncomeStimulus)throws Exception{run(h,nativeIncomeStimulus,false);}
    private static void run(GameTestHelper h,boolean nativeIncomeStimulus,boolean seatFaults)throws Exception{
        var run=new Restored(h,nativeIncomeStimulus,seatFaults);
        NativeFixtureReadiness.run(h,"restored_native_hunter_taxi",
                ()->NativeFixtureReadiness.ready(run.j.level,run.j.chunks,run.j.source.groundY()+1)
                        &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(run.j.level.getServer())
                        &&run.j.society.data.isWorldAgeInitialized(),STEP_TICKS,
                ()->{try{run.step();}catch(Exception failure){throw new IllegalStateException(failure);}},run::close,run::diagnostic);
    }

    private static final class Restored implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMunicipalJourneyGameTests.Journey j;final TransportState transport;
        final List<Map<String,Object>> first=new ArrayList<>(),milestones=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();final List<Runnable> cleanup=new ArrayList<>();
        SocietyHunterProfile profile;HunterEntity hunter;Entity gate;AutomobileEntity auto;Trip ticket;
        final boolean nativeIncomeStimulus,seatFaults;int deniedUnassignedMounts;NativeSocietyPaidHunterIncomeObservation income;
        UUID guildId,viewId,vehicleId,entityId;String declaredNative="";
        Vec3 initial,previous;long started=-1,previousTick,arrived=-1,walletBefore,pool,cityGold,inflow,outflow,settledBaseline;
        double travelled,largestStep;int movingTicks,restoredStuck=-1;boolean progressed,passed,closed;

        Restored(GameTestHelper h,boolean nativeIncomeStimulus,boolean seatFaults)throws Exception{
            this.seatFaults=seatFaults;this.nativeIncomeStimulus=nativeIncomeStimulus;this.h=h;j=new NativeSocietyMunicipalJourneyGameTests.Journey(h,false,true,"road-restored-generation-fixture.json");
            cleanup.add(j::close);transport=TransportService.state(j.level.getServer());
        }

        void publish()throws Exception{
            var level=j.level;var server=level.getServer();
            var guilds=GuildSavedData.get(level);var guild=guilds.createGuild("HG restored taxi "+UUID.randomUUID(),UUID.randomUUID(),"HG fixture");
            guildId=guild.id;cleanup.add(()->{guilds.deleteGuild(guildId);guilds.markDirty();});
            profile=new SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG restored traveler","E","Fighter");
            profile.marketGold=1_000;profile.level=1;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=200;
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(profile);
            j.society.data.putHunterProfile(profile);
            cleanup.add(()->{Entity body=profile.presenceEntityId==null?null:level.getEntity(profile.presenceEntityId);if(body!=null)body.discard();j.society.data.allHunterProfiles().remove(profile);});
            var roster=new GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass);roster.status="hs_gate_raid";guild.hunters.add(roster);
            h.assertTrue(HunterPresenceManager.anchorProfileAt(server,profile,j.source.entrance(),UUID.randomUUID()),
                    "The existing native presence owner anchors the original Hunter at the declared departure facility");
            hunter=(HunterEntity)level.getEntity(profile.presenceEntityId);viewId=profile.presenceEntityId;
            h.assertTrue(hunter!=null&&hunter.isAlive()&&HunterPresenceManager.profileFor(j.society.data,hunter)==profile,
                    "The paid traveler has one actual native Hunter view and its original profile identity");
            gate=SololevelingModEntities.DATAPACK_GATE.get().create(level);h.assertTrue(gate!=null,"The original native gate factory exists");
            cleanup.add(gate::discard);gate.setPos(Vec3.atBottomCenterOf(j.civic.entrance()).add(12,0,0));gate.setNoGravity(true);
            // The original Hunter travel fixture's committed gate record supplies
            // intent; no generated dungeon, combat result or elapsed raid is claimed.
            GateEntryManager.occupyForNpcGuild(gate,guild,List.of(roster),level.getGameTime());
            gate.getPersistentData().putBoolean("hs_live_npc_raid",true);
            gate.getPersistentData().putLong("hs_live_npc_raid_started",level.getGameTime());
            gate.getPersistentData().putLong("hs_live_npc_raid_due",level.getGameTime()+2_000);
            profile.operationalState=HunterOperationalState.RAIDING;walletBefore=profile.marketGold;
            var before=money();pool=(long)invokeInstance(before,"total");settledBaseline=(long)invokeInstance(before,"settledCountryZero");
            cityGold=j.state.totalGold();inflow=j.state.externalInflow();outflow=j.state.externalOutflow();
            HunterCityTravel.guildRaidStarted(level,gate,j.society.data);
            var journey=j.state.hunterJourney(profile.hunterId);ticket=journey==null||journey.trip()==null?null:transport.trip(journey.trip());
            h.assertTrue(ticket!=null&&ticket.actor().kind()==ActorKind.HUNTER&&ticket.actor().id().equals(profile.hunterId)
                            &&ticket.purpose()==Purpose.GATE&&ticket.routes().size()==1&&ticket.paid()>0&&!ticket.materialized()
                            &&transport.route(ticket.currentRoute()).mode()==Mode.TAXI
                            &&ticket.origin().equals(j.source.id())&&ticket.destination().equals(j.civic.id())
                            &&TransportHunterBridge.assignmentActive(server,ticket.id())&&profile.marketGold==walletBefore-ticket.paid()
                            &&GateEntryManager.occupiedHunterIds(gate).equals(List.of(profile.hunterId)),
                    "Original native guild intent and wallet owners admit and pay this exact active Hunter taxi assignment");
            income=new NativeSocietyPaidHunterIncomeObservation(server,j.society.data,profile,walletBefore-ticket.paid(),true);cleanup.add(income::close);
            if(nativeIncomeStimulus){
                com.nexshey.huntersociety.market.HunterMarketManager.runDaily(server,j.society.data.getSimulationCycle());
                h.assertTrue(income.problem()==null&&income.events()==1&&income.credited()>0,"Actual original current-cycle income occurs after the unchanged original taxi fare debit: problem="+income.problem()+", events="+income.events()+", income="+income.credited());
            }
            h.assertTrue(TransportService.clock(server)>=ticket.departureCycle()
                            &&transport.route(ticket.currentRoute()).status()==ServiceStatus.READY&&transport.available(transport.route(ticket.currentRoute())),
                    "The original real transport clock has reached this registered ready route's departure before restoration begins");
            var nativePath=TransportService.roadPath(level,transport.route(ticket.currentRoute()));
            h.assertTrue(nativePath!=null&&nativePath.fingerprint().equals(j.path.fingerprint())&&nativePath.distance()>32,
                    "The paid assignment uses the existing fully constructed original source-to-civic road");
            String run=ticket.id()+":"+ticket.leg();vehicleId=UUID.nameUUIDFromBytes(("fleet:"+run).getBytes(StandardCharsets.UTF_8));
            entityId=UUID.nameUUIDFromBytes(("native:"+vehicleId).getBytes(StandardCharsets.UTF_8));
            h.assertTrue(transport.vehicle(vehicleId)==null&&level.getEntity(entityId)==null
                            &&transport.vehicles().stream().noneMatch(v->v.entityId().equals(entityId)),
                    "The declared stored checkpoint has one original fleet identity and no competing native body or registration");
            var start=j.path.sample(0,2);var ahead=j.path.sample(4,2);initial=new Vec3(start.x(),start.y(),start.z());
            float yaw=(float)Math.toDegrees(Math.atan2(-(ahead.x()-start.x()),ahead.z()-start.z()));
            var stored=AutomobilityAdapter.create(level,entityId,"huntersgates:city_taxi",initial,yaw,true);
            try{
                stored.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,vehicleId);
                stored.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
                stored.getPersistentData().putLong("huntersgates_generation",1);
                stored.getPersistentData().putInt("huntersgates_stuck",DECLARED_STUCK);
                stored.getPersistentData().putDouble("huntersgates_progress",0);
                declaredNative=AutomobilityAdapter.capture(stored).toString();
            }finally{stored.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);}
            var checkpoint=TagParser.parseTag(declaredNative);
            h.assertTrue(level.getEntity(entityId)==null&&checkpoint.getCompound("NeoForgeData").getInt("huntersgates_stuck")==DECLARED_STUCK
                            &&checkpoint.getCompound("NeoForgeData").getLong("huntersgates_generation")==1,
                    "The explicit prior-generation native capture contains its declared expired stall count and has no published duplicate body");
            transport.registerVehicle(new Vehicle(vehicleId,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_taxi",j.source.id(),
                    VehicleStatus.STORED,entityId,null,null,-1,0,true,Set.of(),0,100,declaredNative));
            h.assertTrue(transport.vehicle(vehicleId).status()==VehicleStatus.STORED&&transport.vehicle(vehicleId).trip()==null
                            &&transport.vehicle(vehicleId).nativeData().equals(declaredNative)
                            &&transport.vehicles().stream().filter(v->v.entityId().equals(entityId)).count()==1,
                    "The original registration owns exactly one stored native checkpoint before the ordinary begin transaction");
            auto=(AutomobileEntity)invoke(RoadTrafficServer.class,"begin",new Class<?>[]{ServerLevel.class,TransportState.class,Trip.class},level,transport,ticket);
            h.assertTrue(auto!=null&&level.getEntity(entityId)==auto&&auto.getPersistentData().getLong("huntersgates_generation")==2,
                    "The actual original begin path restores and publishes the next generation of this exact stored taxi");
            cleanup.add(()->{Entity current=level.getEntity(entityId);if(current instanceof AutomobileEntity car&&!car.isRemoved())car.destroyAutomobile(false,Entity.RemovalReason.DISCARDED);});
            restoredStuck=auto.getPersistentData().getInt("huntersgates_stuck");
            if(seatFaults){
                ticket=transport.trip(ticket.id());
                var unknown=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
                h.assertTrue(unknown!=null,"The native Hunter factory supplies the declared unrelated pickup body");
                unknown.setPos(initial.add(0,0,3));cleanup.add(unknown::discard);
                h.assertTrue(level.addFreshEntity(unknown)&&level.getEntity(unknown.getUUID())==unknown
                        &&!unknown.isNoAi()&&!unknown.isNoGravity(),"The unrelated original native body retains ordinary physics and AI");
                unknown.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,ticket.id());
                var pose=unknown.position();
                for(int attempt=0;attempt<65;attempt++){
                    h.assertTrue(!unknown.startRiding(auto)&&!unknown.isPassenger()&&!auto.getPassengers().contains(unknown)
                            &&unknown.position().equals(pose),"A forged trip marker cannot give an unrelated Hunter this finite original taxi seat");
                    deniedUnassignedMounts++;
                }
                boolean had=hunter.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG);
                UUID marker=had?hunter.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG):null;
                try{
                    hunter.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,UUID.randomUUID());
                    h.assertTrue(!hunter.startRiding(auto)&&!hunter.isPassenger(),"Even the original paid rider needs its exact current native trip marker");
                }finally{
                    if(had)hunter.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,marker);
                    else hunter.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
                    unknown.discard();
                }
                h.assertTrue(auto.getPassengers().isEmpty()&&transport.trip(ticket.id()).equals(ticket)
                        &&profile.marketGold==walletBefore-ticket.paid(),"Denied native pickups alter no paid assignment, vehicle seat or original wallet");
            }
            h.assertTrue(TransportHunterBridge.materializePassenger(level,profile.hunterId,ticket.id(),auto)
                            &&level.getEntity(viewId)==hunter&&hunter.getVehicle()==auto&&auto.getPassengers().contains(hunter)
                            &&!TransportHunterBridge.mayAdvanceOffscreen(server,ticket.id()),
                    "The original native passenger owner boards the same real Hunter into the restored taxi");
            ticket=transport.trip(ticket.id());started=level.getGameTime();previousTick=started;previous=auto.position();
            accounts();milestones.add(capture("original_restoration_and_boarding"));
        }

        void step()throws Exception{
            if(closed)return;if(started<0){publish();return;}
            long now=j.level.getGameTime();var current=transport.trip(ticket.id());
            h.assertTrue(now==previousTick+1,"Every observation follows exactly one actual native game tick");
            double step=auto.position().distanceTo(previous);travelled+=step;largestStep=Math.max(largestStep,step);if(step>.01)movingTicks++;
            capture("ordinary_tick");
            h.assertTrue(current!=null&&current.id().equals(ticket.id())&&current.actor().equals(ticket.actor())&&current.paid()==ticket.paid()
                            &&j.level.getEntity(viewId)==hunter&&hunter.isAlive()&&!hunter.isRemoved()
                            &&profile.presenceEntityId.equals(viewId)&&HunterPresenceManager.profileFor(j.society.data,hunter)==profile
                            &&auto.getPersistentData().getLong("huntersgates_generation")==2&&step<=1.5,
                    "The same actual restored generation, native Hunter identity and paid ticket survive bounded ordinary vehicle movement");
            accounts();
            if(current.status()!=Status.ARRIVED){
                h.assertTrue(current.materialized()&&!current.terminal()&&current.refundable()==ticket.paid()&&vehicleId.equals(current.vehicle())
                                &&j.level.getEntity(entityId)==auto&&!auto.isRemoved()&&hunter.getVehicle()==auto&&auto.getPassengers().contains(hunter)
                                &&TransportHunterBridge.assignmentActive(j.level.getServer(),ticket.id())
                                &&!TransportHunterBridge.mayAdvanceOffscreen(j.level.getServer(),ticket.id())
                                &&transport.passengers(vehicleId).size()==1&&transport.passengers(vehicleId).getFirst().actor().kind()==ActorKind.HUNTER,
                        "A visible-civilian retention rule cannot replace this original Hunter, restored car or fully refundable assignment");
                if(!progressed&&initial.distanceTo(auto.position())>4&&travelled>4&&movingTicks>=5){
                    progressed=true;milestones.add(capture("same_native_generation_drives_beyond_four_metres"));
                }
            }else{
                double remaining=j.path.distance()-j.path.project(auto.getX(),auto.getZ(),0);
                double displacement=initial.distanceTo(auto.position()),parking=AutomobilityAdapter.parkingApproach(auto);
                Vec3 endpoint=Vec3.atBottomCenterOf(j.civic.entrance());
                double endpointDistance=auto.position().distanceTo(endpoint),hunterDistanceSquared=hunter.position().distanceToSqr(endpoint);
                boolean passenger=hunter.isPassenger(),tripMarker=hunter.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG);
                var operands=capture("native_arrival_operands");
                operands.put("progressed",progressed);operands.put("initial_to_final_displacement",displacement);
                operands.put("travel_distance_tolerance",1.0e-6);operands.put("projected_remaining",remaining);
                operands.put("original_endpoint",vector(endpoint));operands.put("actual_endpoint_distance",endpointDistance);
                operands.put("parking_approach",parking);operands.put("endpoint_distance_limit",parking+2);
                operands.put("refundable",current.refundable());operands.put("materialized",current.materialized());
                operands.put("vehicle_removed",auto.isRemoved());operands.put("hunter_alive",hunter.isAlive());
                operands.put("hunter_is_passenger",passenger);operands.put("hunter_has_trip_marker",tripMarker);
                operands.put("hunter_endpoint_distance_squared",hunterDistanceSquared);operands.put("hunter_endpoint_distance_squared_limit",36);
                milestones.add(operands);
                h.assertTrue(progressed&&travelled+1.0e-6>=displacement&&remaining<=parking+2&&endpointDistance<=parking+2
                                &&current.refundable()==0&&!current.materialized()&&auto.isRemoved()&&!hunter.isPassenger()
                                &&!tripMarker&&hunterDistanceSquared<=36,
                        "Actual native driving reaches the original endpoint and the original arrival owner settles once while retaining the same living Hunter");
                arrived=now;milestones.add(capture("original_native_arrival"));passed=true;close();h.succeed();return;
            }
            previous=auto.position();previousTick=now;
        }

        void accounts()throws Exception{
            var account=money();long total=(long)invokeInstance(account,"total"),settled=(long)invokeInstance(account,"settledCountryZero");
            h.assertTrue(income.problem()==null,"Exact original native market observation: "+income.problem());
            h.assertTrue(total==Math.addExact(pool,income.totalCredited())&&profile.marketGold==income.balance()
                            &&j.state.totalGold()==cityGold+settled-settledBaseline
                            &&j.state.externalInflow()==inflow+settled-settledBaseline&&j.state.externalOutflow()==outflow,
                    "The original Hunter wallet, fare escrow, native transport revenue and city accounts conserve the original money without another fare or refund");
        }
        Object money()throws Exception{return invokeInstance(j,"moneyBoundary");}
        Map<String,Object> capture(String stage){
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",j.level.getGameTime());
            row.put("vehicle",auto==null?List.of():vector(auto.position()));row.put("native_stuck",auto==null?-1:auto.getPersistentData().getInt("huntersgates_stuck"));
            row.put("generation",auto==null?-1:auto.getPersistentData().getLong("huntersgates_generation"));row.put("vehicle_alive",auto!=null&&!auto.isRemoved());
            row.put("original_vehicle_lookup",auto!=null&&j.level.getEntity(entityId)==auto);row.put("hunter",hunter==null?List.of():vector(hunter.position()));
            row.put("original_hunter_lookup",hunter!=null&&j.level.getEntity(viewId)==hunter);row.put("original_native_seat",hunter!=null&&auto!=null&&hunter.getVehicle()==auto);
            row.put("hunter_removed",hunter!=null&&hunter.isRemoved());row.put("wallet",profile==null?-1:profile.marketGold);
            row.put("observed_native_income",income==null?0:income.credited());row.put("observed_all_profiles_income",income==null?0:income.totalCredited());row.put("native_income_events",income==null?0:income.events());row.put("income_observation_failure",income==null?null:income.problem());
            row.put("ticket",ticket==null?null:transport.trip(ticket.id()));row.put("travelled",travelled);row.put("moving_ticks",movingTicks);
            if(first.size()<8)first.add(row);tail.addLast(row);while(tail.size()>32)tail.removeFirst();return row;
        }
        String diagnostic(){return "started="+started+",arrived="+arrived+",restored_stuck="+restoredStuck+",travelled="+travelled+",moving_ticks="+movingTicks
                +",vehicle="+(auto==null?"absent":auto.position())+",removed="+(auto!=null&&auto.isRemoved())+",ticket="+(ticket==null?null:transport.trip(ticket.id()));}
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException error=null;
            try{
                capture(passed?"passed_before_cleanup":"failed_before_cleanup");var report=new LinkedHashMap<String,Object>();
                report.put("passed",passed);report.put("scope","Declared native stored taxi generation1 with STUCK1001; actual original paid Hunter assignment, restoration, native boarding, driving and arrival. Prior elapsed stall and a separate process restart are not claimed.");
                report.put("step_tick_limit",STEP_TICKS);report.put("declared_prior_stuck",DECLARED_STUCK);report.put("declared_native_checkpoint",declaredNative);
                report.put("denied_unassigned_mounts",deniedUnassignedMounts);report.put("seat_fault_control",seatFaults);
                report.put("original_restored_stuck",restoredStuck);report.put("vehicle_id",vehicleId);report.put("native_entity_id",entityId);report.put("hunter_view_id",viewId);
                report.put("route_distance",j.path.distance());report.put("started",started);report.put("arrived",arrived);report.put("travelled",travelled);
                report.put("largest_vehicle_step",largestStep);report.put("moving_ticks",movingTicks);report.put("passed_four_metre_milestone",progressed);
                report.put("first",first);report.put("tail",tail);report.put("milestones",milestones);report.put("diagnostic",diagnostic());
                var folder=Path.of("native-arrival-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve(seatFaults?"hunter-taxi-seat-ownership.json":nativeIncomeStimulus?"restored-hunter-taxi-native-income.json":"restored-hunter-taxi-generation.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception problem){if(passed)error=new IllegalStateException("Successful restored native travel requires its receipt",problem);}
            for(int i=cleanup.size()-1;i>=0;i--)try{cleanup.get(i).run();}catch(RuntimeException failure){if(error==null)error=failure;else error.addSuppressed(failure);}
            if(error!=null)throw error;
        }
    }
    private static List<Double> vector(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static Object invokeInstance(Object target,String name)throws Exception{var method=target.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(target);}
    private static Object invoke(Class<?> type,String name,Class<?>[] signature,Object...args)throws Exception{var method=type.getDeclaredMethod(name,signature);method.setAccessible(true);return method.invoke(null,args);}
}
