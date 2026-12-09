package com.huntersandgates.test.city;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import io.github.foundationgames.automobility.entity.AutomobileEntity;

/** Read-only observation of an actual original-owner regional shipment.
 * This probe never advances cargo, supplies an arrival Boolean, materializes
 * an actor, moves an entity, or edits an account. Its observations are native
 * server ticks, not asserted filesystem write timestamps. */
final class NativeRegionalFoodJourney {
    record ReceiverResume(UUID entity,Vec3 previous,double travelled,double maximumStep,int observations) {}
    private static final int MAX_OBSERVED_TICKS=4000;
    private static final double PEDESTRIAN_RADIUS=1.8;
    final FoodEconomy.CitySupplyManifest manifest;
    final UUID driver,receiver;
    final BusinessFreightManifest freight;
    private final ServerLevel level;
    private final FoodSavedData foodOwner;
    private final CityLifeState city;
    private final FoodDistrictPlan.Site supplier;
    private final InfrastructurePlan.Facility origin,destination,store;
    private final Path dataDirectory;
    private final Set<ChunkPos> frozenScene;
    private final Track driverTrack,receiverTrack;
    private Track truckTrack;
    private com.huntersandgates.transport.service.RoadVehicleRoute.Path nativeRoad;
    private UUID vehicle,entity;
    private long begun,firstTerminal=-1,driverReturned=-1,truckStarted=-1,truckArrived=-1;
    private long receiverAtTerminal=-1,receiverAtStore=-1,readyPrimary=-1,receivedPrimary=-1,paidPrimary=-1,retiredPrimary=-1;
    private long paidFare=-1;
    private int observedTicks,walkGuardObservations,roadGuardObservations;
    private double roadDistance;
    private boolean completed;
    private JsonObject loadingHandoff,arrivalHandoff;

    NativeRegionalFoodJourney(ServerLevel level,FoodEconomy.CitySupplyManifest manifest,UUID receiver,
            FoodDistrictPlan.Site supplier,InfrastructurePlan.Facility origin,
            InfrastructurePlan.Facility destination,InfrastructurePlan.Facility store,Set<ChunkPos> frozenScene){
        this(level,manifest,receiver,supplier,origin,destination,store,frozenScene,null,null);
    }
    NativeRegionalFoodJourney(ServerLevel level,FoodEconomy.CitySupplyManifest manifest,UUID receiver,
            FoodDistrictPlan.Site supplier,InfrastructurePlan.Facility origin,
            InfrastructurePlan.Facility destination,InfrastructurePlan.Facility store,Set<ChunkPos> frozenScene,JsonObject restored,ReceiverResume receiverResume){
        this.level=level;this.manifest=manifest;this.receiver=receiver;this.supplier=supplier;
        this.origin=origin;this.destination=destination;this.store=store;this.frozenScene=Set.copyOf(frozenScene);
        require(this.frozenScene.size()==144,"Regional journey lacks its frozen144-chunk scene");
        foodOwner=FoodRuntime.data(level.getServer());city=CityLifeService.state(level.getServer());
        dataDirectory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        freight=BusinessFreightManifest.from(manifest,origin.id(),destination.id());
        var shipment=shipment();require(shipment!=null,"Original reserved Food shipment is absent at observation start");
        driver=shipment.courier();begun=level.getGameTime();
        var attached=foodOwner.economy().regionalShipment(manifest.sequence()).orElseThrow();
        require(attached.manifest().equals(manifest)&&attached.driver().equals(driver)&&attached.receiver().equals(receiver)
                        &&attached.route().originParking().equals(origin.id())&&attached.route().destinationParking().equals(destination.id()),
                "The native owner did not reserve this exact shipment and original employee for the declared route");
        var source=foodOwner.economy().business(manifest.source());
        var employee=city.civilian(receiver);var business=city.business(store.id());
        require(source!=null&&source.workers().stream().anyMatch(w->w.id().equals(driver)&&w.role()==FoodEconomy.WorkerRole.DRIVER)
                        &&employee!=null&&business!=null&&business.employees().contains(receiver)
                        &&store.id().equals(employee.workplace()),
                "The two physical workers must belong to the original supplier and original destination business");
        var driverBody=driverBody();var receiverBody=receiverBody();
        if(restored==null){
            require(near(driverBody.position(),Vec3.atBottomCenterOf(supplier.loadingDock())),
                    "The original Food courier did not begin at its actual loading dock");
            require(receiverBody.position().distanceToSqr(Vec3.atBottomCenterOf(store.entrance()))<=16,
                    "The original CityLife receiver did not begin at its actual store");
            driverTrack=new Track(driverBody);receiverTrack=new Track(receiverBody);
        }else{
            require(restored.get("shipment").getAsString().equals(manifest.shipmentId())
                            &&restored.get("courier").getAsString().equals(driver.toString())
                            &&restored.get("receiver").getAsString().equals(receiver.toString())
                            &&!restored.get("complete").getAsBoolean(),"Cold observation does not name the original unfinished shipment");
            driverTrack=new Track(driverBody,restored.getAsJsonObject("driver_motion"));
            require(receiverResume!=null&&receiverResume.entity().equals(receiver),"Cold receiver continuity lacks its original publication observation");
            receiverTrack=new Track(receiverBody,restored.getAsJsonObject("receiver_motion"),receiverResume);
            var ticks=restored.getAsJsonObject("ticks");begun=ticks.get("admitted").getAsLong();
            firstTerminal=ticks.get("origin_terminal").getAsLong();driverReturned=ticks.get("driver_returned").getAsLong();
            truckStarted=ticks.get("truck_started").getAsLong();truckArrived=ticks.get("truck_arrived").getAsLong();
            receiverAtTerminal=ticks.get("receiver_terminal").getAsLong();receiverAtStore=ticks.get("receiver_store").getAsLong();
            readyPrimary=ticks.get("ready_primary_observed").getAsLong();receivedPrimary=ticks.get("receiver_primary_observed").getAsLong();
            paidPrimary=ticks.get("source_ack_primary_observed").getAsLong();
            retiredPrimary=ticks.get("ticket_retirement_primary_observed").getAsLong();
            paidFare=restored.get("fare").getAsLong();roadDistance=restored.get("road_distance").getAsDouble();
            observedTicks=restored.get("observed_ticks").getAsInt()+Math.max(0,receiverResume.observations()-1);
            walkGuardObservations=restored.getAsJsonObject("walk_search_guard").get("observations").getAsInt();
            roadGuardObservations=restored.getAsJsonObject("road_search_guard").get("observations").getAsInt();
            var handoffs=restored.getAsJsonObject("handoffs");
            loadingHandoff=handoffs.getAsJsonObject("loading").deepCopy();
            if(!handoffs.get("arrival").isJsonNull())arrivalHandoff=handoffs.getAsJsonObject("arrival").deepCopy();
            vehicle=UUID.fromString(restored.get("vehicle").getAsString());entity=UUID.fromString(restored.get("entity").getAsString());
            var body=level.getEntity(entity);require(body instanceof AutomobileEntity,"Original saved freight body is absent after process reopen");
            truckTrack=new Track(body,restored.getAsJsonObject("truck_motion"));
        }
    }

    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private static boolean near(Vec3 a,Vec3 b){return a.distanceToSqr(b)<=PEDESTRIAN_RADIUS*PEDESTRIAN_RADIUS;}
    void observeHandoff(TransportState.Trip trip,UUID vehicleId,String leg){
        if(!freight.matches(trip))return;
        require(leg.equals("loading")||leg.equals("arrival"),"Unknown original carrier observation");
        if(leg.equals("loading")&&loadingHandoff!=null||leg.equals("arrival")&&arrivalHandoff!=null)return;
        var transport=TransportService.state(level.getServer());var registration=transport.vehicle(vehicleId);
        require(registration!=null&&trip.equals(transport.trip(trip.id()))&&trip.materialized()
                        &&vehicleId.equals(trip.vehicle())&&trip.id().equals(registration.trip()),
                "Successful original handoff lost its current materialized ticket or registered carrier");
        Entity actual=level.getEntity(registration.entityId());
        require(actual instanceof AutomobileEntity&&actual.isAlive()&&!actual.isRemoved()&&!actual.isNoGravity()
                        &&!actual.isPassenger()&&actual.getPassengers().isEmpty(),"Successful handoff lacks its original cargo-only native body");
        var body=(AutomobileEntity)actual;var terminal=leg.equals("loading")?origin:destination;var berth=terminal.nativeEndpoint().berth();
        var point=new Vec3(berth.x()+.5,berth.y(),berth.z()+.5);
        double speed=body.getHSpeed();require(Math.abs(speed)<.08&&body.distanceToSqr(point)<=16,
                "The original handoff did not occur on a stopped body at its actual terminal berth");
        var live=body.getPersistentData();long generation=live.getLong("huntersgates_generation");
        require(generation>0&&live.hasUUID(AutomobilityAdapter.VEHICLE_TAG)&&live.hasUUID(AutomobilityAdapter.TRIP_TAG)
                        &&vehicleId.equals(live.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                        &&trip.id().equals(live.getUUID(AutomobilityAdapter.TRIP_TAG)),"Original handoff lacks native trip/vehicle generation authority");
        try{
            var saved=net.minecraft.nbt.TagParser.parseTag(registration.nativeData()).getCompound("NeoForgeData");
            require(saved.getLong("huntersgates_generation")==generation&&saved.hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                            &&saved.hasUUID(AutomobilityAdapter.TRIP_TAG)&&vehicleId.equals(saved.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                            &&trip.id().equals(saved.getUUID(AutomobilityAdapter.TRIP_TAG)),"Live and registered original native handoff custody disagree");
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException malformed){throw new IllegalStateException("Original native handoff body receipt is malformed",malformed);}
        var row=new JsonObject();row.addProperty("leg",leg);row.addProperty("tick",level.getGameTime());
        row.addProperty("ticket",trip.id().toString());row.addProperty("cargo",trip.cargo());row.addProperty("vehicle",vehicleId.toString());
        row.addProperty("entity",body.getUUID().toString());row.addProperty("generation",generation);row.addProperty("native_registered_generation",generation);
        row.addProperty("h_speed",speed);row.addProperty("horizontal_velocity",Math.sqrt(body.getDeltaMovement().horizontalDistanceSqr()));
        row.addProperty("berth_distance",body.position().distanceTo(point));row.addProperty("terminal",terminal.id());
        var position=new JsonArray();coordinates(body.position()).forEach(position::add);row.add("position",position);
        var terminalPosition=new JsonArray();coordinates(point).forEach(terminalPosition::add);row.add("berth",terminalPosition);
        if(leg.equals("loading"))loadingHandoff=row;else arrivalHandoff=row;
    }
    private FoodEconomy.ShipmentView shipment(){
        return foodOwner.economy().shipments().stream().filter(s->s.id().equals(manifest.shipmentId())).findFirst().orElse(null);
    }
    private Villager driverBody(){
        Entity body=level.getEntity(driver);
        require(body instanceof Villager&&body.isAlive()&&FoodWorldActors.isFoodActor(body)
                        &&manifest.source().equals(FoodWorldActors.businessId(body))&&!body.isPassenger(),
                "Original Food courier body disappeared, changed owner or boarded a vehicle");
        return (Villager)body;
    }
    private Villager receiverBody(){
        var body=CityLifeService.transitBody(level,receiver);
        require(body!=null&&body.isAlive()&&!body.isPassenger(),
                "Original CityLife employee body disappeared or became a passenger");
        return body;
    }

    void observe(){
        require(!completed&&++observedTicks<=MAX_OBSERVED_TICKS,"Native regional shipment exceeded its bounded observation window");
        require(FoodRuntime.data(level.getServer())==foodOwner
                        &&SocietyServices.publishedCityState(level.getServer()).orElseThrow()==city,
                "A regional leg replaced an original cached owner");
        long now=level.getGameTime();var driverBody=driverBody();var receiverBody=receiverBody();
        NativeRegionalFoodScenePlanner.requireLoadedWalk(level,frozenScene,driverBody);
        NativeRegionalFoodScenePlanner.requireLoadedWalk(level,frozenScene,receiverBody);walkGuardObservations++;
        driverTrack.observe(driverBody,1);receiverTrack.observe(receiverBody,1);
        if(firstTerminal<0&&near(driverBody.position(),origin.servicePosition())){
            require(driverTrack.travelled>=Vec3.atBottomCenterOf(supplier.loadingDock()).distanceTo(origin.servicePosition())-4,
                    "Origin terminal custody lacks the physical first mile");
            firstTerminal=now;
        }
        if(firstTerminal>=0&&driverReturned<0&&now>firstTerminal
                &&near(driverBody.position(),Vec3.atBottomCenterOf(supplier.loadingDock())))driverReturned=now;
        var transport=TransportService.state(level.getServer());
        long matching=transport.trips().stream().map(t->BusinessFreightManifest.parse(t.cargo()))
                .filter(m->m!=null&&m.sequence()==manifest.sequence()).count();
        require(matching<=1,"The original Food sequence acquired duplicate paid freight tickets");
        var trip=transport.trip(freight.tripId());
        if(trip!=null){
            require(freight.matches(trip)&&trip.origin().equals(origin.id())&&trip.destination().equals(destination.id()),
                    "The regional ticket no longer names the exact original Food manifest and terminals");
            if(paidFare<0)paidFare=trip.paid();
            require(trip.paid()==paidFare,"An exact regional ticket retry changed the paid fare");
            if(trip.materialized())observeTruck(now,trip,transport);
            if(trip.status()==TransportState.Status.ARRIVED&&truckArrived<0){
                require(truckTrack!=null&&firstTerminal>=0&&truckTrack.travelled>=roadDistance-12,
                        "Ticket arrival lacks actual original truck motion along its native route");
                require(nearTruckDestination(),"An original freight ticket arrived away from its measured destination berth");
                truckArrived=now;
            }
        }
        if(truckArrived>=0&&receiverAtTerminal<0&&near(receiverBody.position(),destination.servicePosition())){
            require(receiverTrack.travelled>=receiverTrack.start.distanceTo(destination.servicePosition())-4,
                    "Destination custody lacks the original employee's actual walk to parking");
            receiverAtTerminal=now;
        }
        if(receiverAtTerminal>=0&&receiverAtStore<0&&now>receiverAtTerminal
                &&near(receiverBody.position(),Vec3.atBottomCenterOf(store.entrance())))receiverAtStore=now;
        var source=shipment();
        if(source!=null)require(source.courier().equals(driver)&&source.commodity().equals(manifest.commodity())
                        &&source.quantity()==manifest.quantity()&&source.escrow()==0,
                "Regional custody changed or duplicated the original Food cargo");
        var received=receiverEvidence(city);
        require(received!=CitySupplyRecovery.Receiver.CONFLICT,"Original receiving receipt conflicts with this exact typed manifest");
        if(received==CitySupplyRecovery.Receiver.APPLIED)
            require(receiverAtStore>=0&&truckArrived>=0&&driverReturned>=0,
                    "The original store accepted cargo before the measured handoffs and physical return");
        if(now%20==0)observePrimaries(now);
        completed=loadingHandoff!=null&&arrivalHandoff!=null&&readyPrimary>=0&&paidPrimary>=0&&receivedPrimary>=0&&driverReturned>=0&&retiredPrimary>=0;
    }

    private void observeTruck(long now,TransportState.Trip trip,TransportState transport){
        require(firstTerminal>=0,"Original truck acquired cargo before the Food driver reached origin parking");
        var registration=transport.vehicle(trip.vehicle());
        require(registration!=null&&registration.trip()!=null&&registration.trip().equals(trip.id()),
                "The paid ticket has no matching original native vehicle registration");
        Entity body=level.getEntity(registration.entityId());
        require(body instanceof AutomobileEntity&&!body.isNoGravity()&&body.getPassengers().isEmpty()
                        &&frozenScene.contains(new ChunkPos(body.blockPosition())),
                "Regional freight must use the actual gravity-enabled cargo-only Automobility body");
        var currentRoute=transport.route(trip.currentRoute());
        // Geometry observation remains available during the declared parking
        // closure; this does not grant the original ticket permission to move.
        if(nativeRoad==null&&currentRoute!=null)nativeRoad=com.huntersandgates.transport.service.NativeRoadNavigation
                .restore(level,currentRoute.roadEdges()).orElse(null);
        require(nativeRoad!=null&&nativeRoad.nativeObserved()&&currentRoute!=null&&nativeRoad.references().equals(currentRoute.roadEdges())
                        &&frozenScene.containsAll(NativeRegionalFoodScenePlanner.roadSearchCoverage(nativeRoad)),
                "Original native carrier route escaped its frozen loaded-ahead scene");
        NativeRegionalFoodScenePlanner.requireLoadedRoad(level,frozenScene,nativeRoad,(AutomobileEntity)body);roadGuardObservations++;
        if(truckTrack==null){
            vehicle=registration.id();entity=body.getUUID();truckTrack=new Track(body);truckStarted=now;
            var route=transport.route(trip.currentRoute());
            require(route!=null&&route.mode()==TransportState.Mode.FREIGHT_ROAD&&route.status()==TransportState.ServiceStatus.READY,
                    "Original truck did not enter its authenticated native road route");roadDistance=route.distance();
        }else{
            require(vehicle.equals(registration.id())&&entity.equals(body.getUUID()),"Regional cargo switched native vehicles");
            truckTrack.observe(body,2);
        }
    }
    private boolean nearTruckDestination(){
        Entity body=entity==null?null:level.getEntity(entity);if(body==null)return false;
        var berth=destination.nativeEndpoint().berth();
        return body.position().distanceToSqr(new Vec3(berth.x()+.5,berth.surface16()/16.0,berth.z()+.5))<=4*4;
    }
    private void observePrimaries(long now){
        var diskFood=FoodSavedData.readPrimary(dataDirectory,level.registryAccess()).orElse(null);
        if(diskFood!=null){
            var evidence=diskFood.economy().citySupplyEvidence(manifest);
            if(evidence==CitySupplyRecovery.Source.READY&&readyPrimary<0)readyPrimary=now;
            if(evidence==CitySupplyRecovery.Source.RETIRED&&paidPrimary<0){
                require(receiverAtStore>=0,"Original Food primary acknowledged cargo before physical receiver return");paidPrimary=now;
            }
        }
        var snapshot=new Snapshot();
        PrimarySavedDataCheckpoint.read(dataDirectory.resolve("hunter_society.dat"),768L*1024*1024)
                .ifPresent(root->SocietyServicesStorage.read(snapshot,root));
        var services=snapshot.quarantine==null?snapshot.services:null;
        var diskCity=services==null?null:services.cityLife();
        if(diskCity!=null&&receiverEvidence(diskCity)
                ==CitySupplyRecovery.Receiver.APPLIED&&receivedPrimary<0){
            require(receiverAtStore>=0,"Original Society primary accepted unreturned regional cargo");receivedPrimary=now;
        }
        if(paidPrimary>=0&&receivedPrimary>=0&&diskFood!=null&&services!=null
                &&foodOwner.economy().regionalShipment(manifest.sequence()).isEmpty()
                &&diskFood.economy().regionalShipment(manifest.sequence()).isEmpty()
                &&TransportService.trip(level.getServer(),freight.tripId())==null&&services.transport().trip(freight.tripId())==null
                &&retiredPrimary<0)retiredPrimary=now;
    }
    private CitySupplyRecovery.Receiver receiverEvidence(CityLifeState owner){
        var foodReceipt=CitySupplyCoordinator.receipt(manifest);
        return foodReceipt!=null?CitySupplyCoordinator.receiverEvidence(owner,foodReceipt)
                :FiniteGoodsSupplyCoordinator.receiverEvidence(owner,FoodFiniteGoodsSource.receipt(manifest));
    }
    boolean complete(){return completed;}
    boolean driving(){return truckTrack!=null&&truckArrived<0;}
    boolean driverSettledAtDock(){
        var attachment=foodOwner.economy().regionalShipment(manifest.sequence()).orElse(null);var body=driverBody();
        return driverReturned>=0&&attachment!=null&&attachment.driverLeg()==com.huntersandgates.food.economy.RegionalShipment.DriverLeg.HOME
                &&near(body.position(),Vec3.atBottomCenterOf(supplier.loadingDock()))&&body.getDeltaMovement().horizontalDistanceSqr()<1e-10;
    }
    UUID vehicle(){return vehicle;}
    UUID entity(){return entity;}
    double truckTravelled(){return truckTrack==null?0:truckTrack.travelled;}
    Map<String,Object> receipt(){
        var row=new LinkedHashMap<String,Object>();
        row.put("shipment",manifest.shipmentId());row.put("sequence",manifest.sequence());row.put("source",manifest.source());
        row.put("destination",manifest.destination());row.put("commodity",manifest.commodity());row.put("quantity",manifest.quantity());
        row.put("intake_contract",CitySupplyCoordinator.receipt(manifest)!=null?"food":"finite_goods_v1");
        row.put("position",Map.of("dimension",manifest.position().dimension(),"x",manifest.position().x(),"y",manifest.position().y(),"z",manifest.position().z()));
        row.put("invoice",manifest.payment());row.put("ticket",freight.tripId().toString());row.put("fare",paidFare);
        row.put("courier",driver.toString());row.put("receiver",receiver.toString());row.put("vehicle",vehicle==null?null:vehicle.toString());
        row.put("entity",entity==null?null:entity.toString());row.put("road_distance",roadDistance);
        row.put("observed_ticks",observedTicks);
        row.put("walk_search_guard",Map.of("observations",walkGuardObservations,"body_search_radius",40,"target_search_radius",8,
                "scene_chunks",frozenScene.size(),"adaptive_loading",false));
        row.put("road_search_guard",Map.of("observations",roadGuardObservations,"loaded_ahead_radius",4,
                "scene_chunks",frozenScene.size(),"adaptive_loading",false));
        row.put("driver_motion",driverTrack.receipt());row.put("receiver_motion",receiverTrack.receipt());
        row.put("truck_motion",truckTrack==null?null:truckTrack.receipt());
        var handoffs=new LinkedHashMap<String,Object>();handoffs.put("loading",loadingHandoff);handoffs.put("arrival",arrivalHandoff);row.put("handoffs",handoffs);
        var ticks=new LinkedHashMap<String,Long>();ticks.put("admitted",begun);ticks.put("origin_terminal",firstTerminal);ticks.put("driver_returned",driverReturned);
        ticks.put("truck_started",truckStarted);ticks.put("truck_arrived",truckArrived);ticks.put("receiver_terminal",receiverAtTerminal);
        ticks.put("receiver_store",receiverAtStore);ticks.put("ready_primary_observed",readyPrimary);ticks.put("receiver_primary_observed",receivedPrimary);
        ticks.put("source_ack_primary_observed",paidPrimary);ticks.put("ticket_retirement_primary_observed",retiredPrimary);row.put("ticks",ticks);
        row.put("complete",completed);return row;
    }
    private static final class Track{
        final UUID id;final Vec3 start;Vec3 previous;double travelled,maximumStep;int observations;
        Track(Entity body){id=body.getUUID();start=previous=body.position();}
        Track(Entity body,JsonObject prior){this(body,prior,null);}
        Track(Entity body,JsonObject prior,ReceiverResume resume){
            id=UUID.fromString(prior.get("entity").getAsString());start=vector(prior.getAsJsonArray("start"));
            previous=vector(prior.getAsJsonArray("end"));travelled=prior.get("travelled").getAsDouble();
            maximumStep=prior.get("maximum_step").getAsDouble();observations=prior.get("observations").getAsInt();
            if(resume!=null){
                require(id.equals(resume.entity())&&resume.travelled()>=0&&resume.maximumStep()<1&&resume.observations()>0,
                        "Original receiver publication has invalid native motion evidence");
                // Original CityLife views are transient and restore at the
                // center of the saved integer cell. That observed publication
                // is not physical travel and earns no arrival distance credit.
                previous=resume.previous();travelled+=resume.travelled();
                maximumStep=Math.max(maximumStep,resume.maximumStep());observations+=Math.max(0,resume.observations()-1);
            }
            require(id.equals(body.getUUID())&&body.position().distanceTo(previous)<1,
                    "Saved native worker or vehicle moved discontinuously across process reopen");
        }
        void observe(Entity body,double maximum){
            require(body.getUUID().equals(id),"The native entity identity changed during a measured leg");
            double step=body.position().distanceTo(previous);require(step<maximum,"Native movement was discontinuous");
            travelled+=step;maximumStep=Math.max(maximumStep,step);previous=body.position();observations++;
        }
        Map<String,Object> receipt(){return Map.of("entity",id.toString(),"observations",observations,"travelled",travelled,
                "maximum_step",maximumStep,"start",coordinates(start),"end",coordinates(previous));}
    }
    private static List<Double> coordinates(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static Vec3 vector(JsonArray p){return new Vec3(p.get(0).getAsDouble(),p.get(1).getAsDouble(),p.get(2).getAsDouble());}
    private static final class Snapshot implements SocietyServicesCarrier{
        SocietyServicesState services;Tag quarantine;
        public SocietyServicesState hg$getServices(){return services;}
        public void hg$setServices(SocietyServicesState value){services=value;}
        public Tag hg$getQuarantinedServices(){return quarantine;}
        public void hg$setQuarantinedServices(Tag value){quarantine=value;}
    }
}
