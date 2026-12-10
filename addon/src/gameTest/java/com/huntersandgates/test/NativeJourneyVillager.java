package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/** Test-only observation of delegated native mount/dismount calls. No pose,
 * path, AI, gravity, ticket or event outcome is changed. First seating joins
 * one successful owned mount to its actual native passenger-tick position
 * write; native exit still requires its newly completed original receipt. */
final class NativeJourneyVillager extends Villager {
    private boolean observeWorkTransfers;
    void observeWorkTransfers(){observeWorkTransfers=true;}

    private static final int LIMIT=64;
    private final ServerLevel serverLevel;
    private CityLifeState city;
    private final List<Exit> exits=new ArrayList<>();
    // Only joined successful mounts retain possible first-seat authority.
    // Native vehicles may repeatedly try to pick up an ineligible nearby mob;
    // those delegated denials need bounded diagnostics, never a seating slot.
    private final List<Boarding> boardings=new ArrayList<>();
    private final List<Boarding> recentBoardings=new ArrayList<>();
    private long boardingCalls,rejectedBoardings,unqualifiedBoardings;
    private sealed interface NativeMove permits Boarding,Exit {}
    private final List<NativeMove> nativeMoves=new ArrayList<>();
    private Boarding pendingBoarding;
    private int consumedMoves,consumedBoardings;
    private int consumed;
    private boolean observing=true;
    private String observationError="";
    private net.neoforged.neoforge.event.entity.EntityJoinLevelEvent savedLoadEvent;
    private net.minecraft.nbt.CompoundTag savedLoadBody;
    private Vec3 savedLoadPosition;
    private long savedLoadWorldTick=-1;
    private int savedLoadBodyTick;
    void observeActualDiskLoad(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!event.loadedFromDisk()||event.getEntity()!=this||savedLoadEvent!=null||serverLevel==null||!serverLevel.getServer().isSameThread())throw new IllegalStateException("One actual native disk-load event required");
        savedLoadEvent=event;savedLoadPosition=position();savedLoadWorldTick=serverLevel.getGameTime();savedLoadBodyTick=tickCount;savedLoadBody=saveWithoutId(new net.minecraft.nbt.CompoundTag());
    }
    boolean actualDiskLoad(){return savedLoadEvent!=null&&savedLoadEvent.loadedFromDisk()&&!savedLoadEvent.isCanceled();}
    net.minecraft.nbt.CompoundTag diskLoadBody(){return savedLoadBody==null?null:savedLoadBody.copy();}
    Vec3 diskLoadPosition(){return savedLoadPosition;}
    long diskLoadWorldTick(){return savedLoadWorldTick;}
    int diskLoadBodyTick(){return savedLoadBodyTick;}
    private Frame lastFrame;
    private final List<Map<String,Object>> positionWrites=new ArrayList<>();
    private int omittedPositionWrites;

    NativeJourneyVillager(ServerLevel level,CityLifeState city){super(NativeSavedJourneyTypes.forRun(),level);this.serverLevel=level;this.city=city;}
    /** Native EntityType factory for an ordinary disk reopen. Do not read or
     * initialize Society state on an asynchronous entity-loading thread. */
    NativeJourneyVillager(EntityType<? extends Villager> type,net.minecraft.world.level.Level level){
        super(type,level);this.serverLevel=level instanceof ServerLevel server?server:null;this.city=null;this.observing=false;
    }
    void bindLoadedCity(CityLifeState owner){
        if(owner==null||serverLevel==null||!serverLevel.getServer().isSameThread()||city!=null&&city!=owner)
            throw new IllegalStateException("Saved native observation cannot replace its original city owner");
        city=owner;observing=true;
    }
    void stopObserving(){observing=false;pendingBoarding=null;}

    /** Retain the actual caller of a large native position write. This is
     * diagnostic only: movement() still counts it under its original rules.
     * Entity construction may call this override before our fields exist. */
    @Override public void setPos(double x,double y,double z){
        Boarding seat=null;
        if(observing&&pendingBoarding!=null){
            if(nativeSeatCaller()){
                seat=pendingBoarding;pendingBoarding=null;
                try{seat.captureSeatBefore();}catch(RuntimeException failure){seat.error+=" seat before: "+failure;}
            }else if(position().distanceToSqr(new Vec3(x,y,z))>1.5*1.5)
                pendingBoarding.error+=" unrelated oversized write before first seating";
        }
        Map<String,Object> write=null;
        if(observing&&serverLevel!=null&&city!=null&&positionWrites!=null
                &&position().distanceToSqr(new Vec3(x,y,z))>1.5*1.5){
            if(positionWrites.size()>=LIMIT)omittedPositionWrites++;
            else{
                write=new LinkedHashMap<>();positionWrites.add(write);
                write.put("tick",serverLevel.getGameTime());write.put("entity_tick",tickCount);
                write.put("before",vector(position()));write.put("requested",List.of(x,y,z));
                try{
                    write.put("callers",StackWalker.getInstance().walk(frames->frames.skip(1).limit(16)
                            .map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList()));
                    write.put("before_owners",positionOwners());
                }catch(RuntimeException failure){write.put("before_observation_error",failure.toString());}
            }
        }
        try{super.setPos(x,y,z);}finally{
            if(seat!=null){
                try{seat.captureSeatAfter(new Vec3(x,y,z));}catch(RuntimeException failure){seat.error+=" seat after: "+failure;}
                finally{nativeMoves.add(seat);}
            }
            if(write!=null)try{
                write.put("after",vector(position()));write.put("after_owners",positionOwners());
            }catch(RuntimeException failure){write.put("after_observation_error",failure.toString());}
        }
    }

    /** The first actual passenger-tick write is distinct from startRiding:
     * native mounting attaches the edge but does not place the rider yet. */
    private boolean nativeSeatCaller(){
        var frames=StackWalker.getInstance().walk(stream->stream
                .filter(frame->!frame.getClassName().equals(NativeJourneyVillager.class.getName())).limit(5).toList());
        return frames.size()>=5
                &&frames.get(0).getClassName().equals("io.github.foundationgames.automobility.entity.AutomobileEntity")
                &&frames.get(0).getMethodName().equals("positionRider")
                &&frames.get(1).getClassName().equals("net.minecraft.world.entity.Entity")&&frames.get(1).getMethodName().equals("positionRider")
                &&frames.get(2).getClassName().equals("net.minecraft.world.entity.Entity")&&frames.get(2).getMethodName().equals("rideTick")
                &&frames.get(3).getClassName().equals("net.minecraft.world.entity.LivingEntity")&&frames.get(3).getMethodName().equals("rideTick")
                &&frames.get(4).getClassName().equals("net.minecraft.server.level.ServerLevel")&&frames.get(4).getMethodName().equals("tickPassenger");
    }

    @Override public boolean startRiding(Entity vehicle,boolean force){
        if(!observing||serverLevel==null||city==null||boardings==null||vehicle==null||getVehicle()==vehicle)
            return super.startRiding(vehicle,force);
        boardingCalls++;
        Boarding boarding=new Boarding(vehicle);
        try{boarding.captureBefore();}catch(RuntimeException failure){boarding.error="before: "+failure;}
        Consumer<EntityMountEvent> listener=event->{
            if(event.getLevel()==serverLevel&&event.getEntityMounting()==this&&event.getEntityBeingMounted()==vehicle&&event.isMounting()){
                boarding.events++;boarding.event=event;boarding.eventTick=serverLevel.getGameTime();
                boarding.eventPosition=position();boarding.eventVehicle=vehicle.position();
                boarding.eventUnmounted=!isPassenger()&&!vehicle.getPassengers().contains(this);
            }
        };
        boolean listening=false;
        try{NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,EntityMountEvent.class,listener);listening=true;}
        catch(RuntimeException failure){boarding.error+=" event registration: "+failure;}
        try{return boarding.result=super.startRiding(vehicle,force);}finally{
            try{boarding.captureAfter();}catch(RuntimeException failure){boarding.error+=" after: "+failure;}
            finally{
                if(listening)try{NeoForge.EVENT_BUS.unregister(listener);}catch(RuntimeException failure){boarding.error+=" event cleanup: "+failure;}
                if(!boarding.result)rejectedBoardings++;
                if(boarding.mounted){
                    if(boardings.size()>=LIMIT){
                        observationError="Native boarding observation exceeds its explicit64-joined-mount bound";
                        pendingBoarding=null;
                    }else{boardings.add(boarding);pendingBoarding=boarding;}
                }else unqualifiedBoardings++;
                if(recentBoardings.size()==4)recentBoardings.removeFirst();
                recentBoardings.add(boarding);
            }
        }
    }

    private Map<String,Object> positionOwners(){
        var row=new LinkedHashMap<String,Object>();
        var person=city.civilian(getUUID());var transport=TransportService.state(serverLevel.getServer());
        var ticket=person==null||person.trip()==null||transport==null?null:transport.trip(person.trip());
        var registration=ticket==null||ticket.vehicle()==null?null:transport.vehicle(ticket.vehicle());
        var vehicle=getVehicle();
        row.put("actor",getUUID());row.put("same_city",CityLifeService.state(serverLevel.getServer())==city);
        row.put("same_body",serverLevel.getEntity(getUUID())==this);row.put("passenger",isPassenger());
        row.put("alive",isAlive());row.put("removed",isRemoved());row.put("no_ai",isNoAi());
        row.put("no_gravity",isNoGravity());row.put("on_ground",onGround());
        row.put("location",person==null?null:person.location());row.put("destination",person==null?null:person.destination());
        row.put("ticket",ticket);row.put("route",ticket==null?null:transport.route(ticket.currentRoute()));
        row.put("body_trip_marker",getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                ?getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG):null);
        row.put("registered_vehicle",registration==null?null:Map.of("id",registration.id(),"entity",registration.entityId(),
                "status",registration.status(),"trip",registration.trip()==null?"":registration.trip()));
        if(vehicle!=null){
            row.put("native_vehicle",vehicle.getUUID());row.put("vehicle_position",vector(vehicle.position()));
            row.put("vehicle_type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).toString());
            row.put("same_native_vehicle",serverLevel.getEntity(vehicle.getUUID())==vehicle);
            row.put("native_passenger_edge",vehicle.getPassengers().contains(this));
            row.put("vehicle_registration_marker",vehicle.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                    ?vehicle.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG):null);
            row.put("vehicle_trip_marker",vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    ?vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG):null);
        }
        return row;
    }

    @Override public void stopRiding(){
        Entity old=getVehicle();
        if(!observing||old==null){super.stopRiding();return;}
        if(exits.size()>=LIMIT){observationError="Native dismount observation exceeds its explicit64-call bound";super.stopRiding();return;}
        Exit exit=new Exit(old,serverLevel.getGameTime(),position());exits.add(exit);
        try{exit.captureBefore();}catch(RuntimeException failure){exit.error="before: "+failure;}
        Consumer<EntityMountEvent> listener=event->{
            if(event.getLevel()==serverLevel&&event.getEntityMounting()==this&&event.getEntityBeingMounted()==old&&event.isDismounting()){
                exit.events++;exit.event=event;exit.eventPosition=position();exit.eventTick=serverLevel.getGameTime();
                exit.eventPassengerEdge=getVehicle()==old&&old.getPassengers().contains(this);
            }
        };
        boolean listening=false;
        try{NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,EntityMountEvent.class,listener);listening=true;}
        catch(RuntimeException failure){exit.error+=" event registration: "+failure;}
        try{super.stopRiding();}finally{
            try{exit.captureAfter();}catch(RuntimeException failure){exit.error+=" after: "+failure;}
            finally{
                nativeMoves.add(exit);
                if(listening)try{NeoForge.EVENT_BUS.unregister(listener);}catch(RuntimeException failure){exit.error+=" event cleanup: "+failure;}
            }
        }
    }

    /** Called once by each existing native-tick journey observer. The sum of
     * ordinary segments retains both sides of every witnessed native exit;
     * there is no previous-position reset or unobserved-gap allowance. */
    Frame movement(Vec3 previous,long previousTick){
        long now=serverLevel.getGameTime();Vec3 cursor=previous,ordinaryStart=previous;
        double ordinary=0,nativeExit=0,nativeBoarding=0;boolean valid=observationError.isEmpty();int accepted=0,seated=0;
        var rows=new ArrayList<Map<String,Object>>();var seats=new ArrayList<Map<String,Object>>();
        for(;consumedMoves<nativeMoves.size();consumedMoves++){
            var move=nativeMoves.get(consumedMoves);
            if(move instanceof Boarding boarding){
                consumedBoardings++;boarding.accepted=boarding.qualified(previousTick,now);
                if(boarding.accepted){
                    ordinary+=cursor.distanceTo(boarding.seatBefore)+boarding.vehicleTravel;
                    nativeBoarding+=boarding.seatBefore.distanceTo(boarding.seatAfter);
                    cursor=boarding.seatAfter;ordinaryStart=boarding.seatAfter;seated++;
                }else valid=false;
                seats.add(boarding.observation());
            }else if(move instanceof Exit exit){
                consumed++;
                if(exit.detached){
                    boolean joined=exit.qualified(previousTick,now);
                    exit.accepted=joined;
                    if(joined){
                        ordinary+=cursor.distanceTo(exit.before);nativeExit+=exit.before.distanceTo(exit.after);
                        cursor=exit.after;ordinaryStart=exit.after;accepted++;
                    }else valid=false;
                }
                rows.add(exit.observation());
            }
        }
        ordinary+=cursor.distanceTo(position());
        lastFrame=new Frame(valid,ordinary,nativeExit,accepted,ordinaryStart,previous,position(),previousTick,now,List.copyOf(rows),observationError,
                nativeBoarding,seated,List.copyOf(seats));
        return lastFrame;
    }

    record Frame(boolean valid,double ordinaryDistance,double nativeExitDistance,int nativeExits,Vec3 ordinaryStart,
                 Vec3 previous,Vec3 current,long previousTick,long tick,List<Map<String,Object>> exits,String error,
                 double nativeBoardingDistance,int nativeBoardings,List<Map<String,Object>> boardings){}

    Map<String,Object> observation(){
        var row=new LinkedHashMap<String,Object>();row.put("limit",LIMIT);row.put("calls",exits.size());row.put("consumed",consumed);
        row.put("error",observationError);row.put("last_frame",lastFrame);
        row.put("boarding_calls",boardingCalls);row.put("boarding_consumed",consumedBoardings);
        row.put("boarding_retained",boardings.size());row.put("boarding_rejected",rejectedBoardings);
        row.put("boarding_unqualified",unqualifiedBoardings);row.put("boarding_diagnostic_limit",4);
        row.put("recent_native_boardings",recentBoardings.stream().map(Boarding::observation).toList());
        row.put("large_position_writes",positionWrites);row.put("omitted_large_position_writes",omittedPositionWrites);
        row.put("recent_native_calls",exits.subList(Math.max(0,exits.size()-4),exits.size()).stream().map(Exit::observation).toList());return row;
    }

    List<Map<String,Object>> history(){return exits.stream().map(Exit::observation).toList();}
    boolean observedBoarding(UUID trip){return boardings.stream().filter(b->b.accepted&&b.ticket.id().equals(trip)).count()==1;}
    boolean observedArrival(UUID trip){return exits.stream().anyMatch(e->e.accepted&&e.ticket.id().equals(trip));}

    private final class Boarding implements NativeMove {
        final Entity vehicle;final long tick;final int entityTick;final Vec3 before,vehicleBefore;
        CityLifeState.Civilian person;TransportState transport;Trip ticket;Route route;Vehicle registration;
        EntityMountEvent event;int events,seatEntityTick;long eventTick=-1,seatTick=-1;
        Vec3 afterMount,eventPosition,eventVehicle,seatBefore,seatAfter,vehicleAtSeat;
        String originLocation="",error="";boolean beforeOwned,result,eventUnmounted,mounted,seatOwned,accepted;double vehicleTravel;
        Boarding(Entity vehicle){this.vehicle=vehicle;tick=serverLevel.getGameTime();entityTick=tickCount;before=position();vehicleBefore=vehicle.position();}
        void captureBefore(){
            transport=TransportService.state(serverLevel.getServer());person=city.civilian(getUUID());
            ticket=person==null||person.trip()==null||transport==null?null:transport.trip(person.trip());
            route=ticket==null?null:transport.route(ticket.currentRoute());registration=ticket==null||ticket.vehicle()==null?null:transport.vehicle(ticket.vehicle());
            originLocation=person==null?"":person.location();boolean transfer=workTaxiTransfer();
            beforeOwned=owners()&&!isPassenger()&&!vehicle.getPassengers().contains(NativeJourneyVillager.this)
                    &&before.distanceToSqr(vehicleBefore)<=16&&ticket!=null&&ticket.status()==Status.TRAVELLING
                    &&ticket.materialized()&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,getUUID()))
                    &&ticket.purpose()==Purpose.COMMUTE&&(ticket.routes().size()==1&&ticket.leg()==0||transfer)
                    &&route!=null&&route.mode()==Mode.TAXI&&route.status()==ServiceStatus.READY
                    &&(route.origin().equals(ticket.origin())&&route.destination().equals(ticket.destination())||transfer)
                    &&ticket.paid()>0&&ticket.paid()==route.fare()&&ticket.refundable()==ticket.paid()
                    &&registration!=null&&registration.status()==VehicleStatus.TRAVELLING
                    &&registration.id().equals(ticket.vehicle())&&ticket.id().equals(registration.trip())&&nativeVehicle()
                    &&boardings.stream().noneMatch(other->other!=this&&other.mounted&&other.ticket!=null&&other.ticket.id().equals(ticket.id()));
        }
        /** Exactly the original two-leg WALK/TAXI quote for a retained
         * native municipal body. This grants no boarding or arrival: the same
         * actual mount event and first native passenger-seat write must join.
         * Paid fare/refund equality, identity, ticks and vehicle movement keep
         * their original checks in captureBefore/captureSeatBefore. */
        boolean workTaxiTransfer(){
            if(!observeWorkTransfers||ticket==null||route==null||ticket.routes().size()!=2
                    ||ticket.leg()<0||ticket.leg()>1||!CityLifeService.persistedNativeView(NativeJourneyVillager.this)
                    ||!getPersistentData().hasUUID(CityLifeService.ROAD_WORK_BODY))return false;
            var walk=transport.route(ticket.routes().get(1-ticket.leg()));
            if(walk==null||walk.mode()!=Mode.WALK||walk.status()!=ServiceStatus.READY||walk.distance()>192||walk.fare()!=0)return false;
            boolean first=ticket.leg()==0;
            if(!route.origin().equals(first?ticket.origin():walk.destination())
                    ||!route.destination().equals(first?walk.origin():ticket.destination())
                    ||!walk.origin().equals(first?route.destination():ticket.origin())
                    ||!walk.destination().equals(first?ticket.destination():route.origin()))return false;
            String stop=first?route.destination():route.origin();var property=city.property(stop);
            return property!=null&&Set.of("BUS_STOP","BUS_TERMINAL").contains(property.kind())&&!property.locked()&&property.renter()==null
                    &&property.owner().equals(CityLifeState.Owner.publicOwner(property.country()))
                    &&com.huntersandgates.city.infrastructure.InfrastructureServer.isReady(serverLevel,stop);
        }
        boolean owners(){
            return CityLifeService.state(serverLevel.getServer())==city&&city.civilian(getUUID())==person
                    &&TransportService.state(serverLevel.getServer())==transport&&person!=null&&person.health()>0
                    &&serverLevel.getEntity(getUUID())==NativeJourneyVillager.this&&isAlive()&&!isRemoved()&&!isNoGravity()
                    &&getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG);
        }
        boolean nativeVehicle(){
            return !vehicle.isRemoved()&&vehicle.level()==serverLevel&&AutomobilityAdapter.supported(vehicle)
                    &&registration.entityId().equals(vehicle.getUUID())&&serverLevel.getEntity(vehicle.getUUID())==vehicle
                    &&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                    &&registration.id().equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    &&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    &&ticket.id().equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        boolean pendingOwners(){
            return beforeOwned&&owners()&&ticket.equals(transport.trip(ticket.id()))&&route.equals(transport.route(ticket.currentRoute()))
                    &&registration.equals(transport.vehicle(registration.id()))&&nativeVehicle()
                    &&ticket.id().equals(person.trip())&&person.location().equals(originLocation)&&originLocation.equals(ticket.origin())
                    &&person.destination().equals(ticket.destination())&&getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    &&ticket.id().equals(getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        void captureAfter(){
            afterMount=position();
            mounted=result&&pendingOwners()&&getVehicle()==vehicle&&vehicle.getPassengers().contains(NativeJourneyVillager.this)
                    &&events==1&&event!=null&&!event.isCanceled()&&eventTick==tick&&eventUnmounted
                    &&before.equals(eventPosition)&&before.equals(afterMount)&&vehicleBefore.equals(eventVehicle)&&vehicleBefore.equals(vehicle.position());
        }
        void captureSeatBefore(){
            seatTick=serverLevel.getGameTime();seatEntityTick=tickCount;seatBefore=position();vehicleAtSeat=vehicle.position();
            vehicleTravel=vehicleBefore.distanceTo(vehicleAtSeat);
            seatOwned=mounted&&pendingOwners()&&getVehicle()==vehicle&&vehicle.getPassengers().contains(NativeJourneyVillager.this)
                    &&seatTick>=tick&&seatTick-tick<=1&&seatEntityTick==entityTick+1&&vehicleTravel<=1.5;
        }
        void captureSeatAfter(Vec3 requested){
            seatAfter=position();seatOwned=seatOwned&&seatAfter.equals(requested)&&pendingOwners()
                    &&getVehicle()==vehicle&&vehicle.getPassengers().contains(NativeJourneyVillager.this)&&vehicleAtSeat.equals(vehicle.position());
        }
        boolean qualified(long previousTick,long now){
            return error.isEmpty()&&seatOwned&&seatAfter!=null&&now>=previousTick&&now-previousTick<=1
                    &&seatTick>=previousTick&&seatTick<=now&&pendingOwners()
                    &&getVehicle()==vehicle&&vehicle.getPassengers().contains(NativeJourneyVillager.this);
        }
        Map<String,Object> observation(){
            var row=new LinkedHashMap<String,Object>();row.put("tick",tick);row.put("entity_tick",entityTick);row.put("actor",getUUID());row.put("vehicle",vehicle.getUUID());
            row.put("before",vector(before));row.put("vehicle_before",vector(vehicleBefore));row.put("after_mount",afterMount==null?List.of():vector(afterMount));
            row.put("ticket",ticket);row.put("route",route);row.put("registration",registration);row.put("native_events",events);
            row.put("event_tick",eventTick);row.put("event_cancelled",event!=null&&event.isCanceled());row.put("event_unmounted",eventUnmounted);
            row.put("event_position",eventPosition==null?List.of():vector(eventPosition));row.put("mount_returned",result);row.put("joined_mount",mounted);
            row.put("seat_tick",seatTick);row.put("seat_entity_tick",seatEntityTick);row.put("seat_before",seatBefore==null?List.of():vector(seatBefore));
            row.put("seat_after",seatAfter==null?List.of():vector(seatAfter));row.put("vehicle_at_seat",vehicleAtSeat==null?List.of():vector(vehicleAtSeat));
            row.put("ordinary_vehicle_distance",vehicleTravel);row.put("joined_seat",seatOwned);row.put("accepted",accepted);row.put("error",error);return row;
        }
    }

    private final class Exit implements NativeMove {
        final Entity vehicle;final long tick;final Vec3 before;
        Vec3 after,vehicleBefore,eventPosition;Trip ticket,completedReceipt;Route route;Vehicle registration;TransportState transport;
        CityLifeState.Civilian person;UUID primary;long exitCycle;String originLocation="",error="";
        boolean beforeOwned,afterOwned,detached,accepted,eventPassengerEdge;long eventTick=-1;int events;EntityMountEvent event;
        Exit(Entity vehicle,long tick,Vec3 before){this.vehicle=vehicle;this.tick=tick;this.before=before;}

        void captureBefore(){
            exitCycle=TransportService.clock(serverLevel.getServer());transport=TransportService.state(serverLevel.getServer());person=city.civilian(getUUID());
            ticket=person==null||person.trip()==null?null:transport.trip(person.trip());
            route=ticket==null?null:transport.route(ticket.currentRoute());registration=ticket==null||ticket.vehicle()==null?null:transport.vehicle(ticket.vehicle());
            vehicleBefore=vehicle.position();originLocation=person==null?"":person.location();
            primary=vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)?vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG):null;
            beforeOwned=owners()&&isPassenger()&&getVehicle()==vehicle&&vehicle.getPassengers().contains(NativeJourneyVillager.this)
                    &&ticket!=null&&ticket.status()==Status.TRAVELLING&&ticket.materialized()&&ticket.vehicle()!=null
                    &&(ticket.leg()+1==ticket.routes().size()||observeWorkTransfers&&CityLifeService.persistedNativeView(NativeJourneyVillager.this))&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,getUUID()))
                    &&ticket.id().equals(person.trip())&&person.destination().equals(ticket.destination())
                    &&route!=null&&Set.of(Mode.TAXI,Mode.BUS,Mode.CAR).contains(route.mode())&&route.status()==ServiceStatus.READY
                    &&(route.destination().equals(ticket.destination())||observeWorkTransfers&&ticket.leg()+1<ticket.routes().size())&&ticket.paid()>=route.fare()&&ticket.refundable()>=route.fare()
                    &&registration!=null&&registration.status()==VehicleStatus.TRAVELLING&&registration.id().equals(ticket.vehicle())
                    &&registration.entityId().equals(vehicle.getUUID())&&nativeVehicle()
                    &&getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&ticket.id().equals(getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG))
                    &&primarySeat();
        }
        boolean owners(){
            return CityLifeService.state(serverLevel.getServer())==city&&city.civilian(getUUID())==person
                    &&TransportService.state(serverLevel.getServer())==transport&&person!=null&&person.health()>0
                    &&serverLevel.getEntity(getUUID())==NativeJourneyVillager.this&&isAlive()&&!isRemoved()
                    &&getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG);
        }
        boolean nativeVehicle(){
            return !vehicle.isRemoved()&&AutomobilityAdapter.supported(vehicle)&&serverLevel.getEntity(vehicle.getUUID())==vehicle
                    &&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                    &&registration.id().equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    &&primary!=null&&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    &&primary.equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        boolean primarySeat(){
            if(!TransportState.sharedRoad(registration))return ticket.id().equals(registration.trip())&&ticket.id().equals(primary);
            Trip first=transport.trip(primary);
            return registration.trip()==null&&route.mode()==Mode.BUS&&first!=null&&!first.terminal()&&first.materialized()
                    &&registration.id().equals(first.vehicle())&&first.currentRoute().equals(ticket.currentRoute())
                    &&first.departureCycle()==ticket.departureCycle();
        }
        void captureAfter(){
            after=position();detached=getVehicle()!=vehicle&&!vehicle.getPassengers().contains(NativeJourneyVillager.this);
            afterOwned=beforeOwned&&owners()&&detached&&!isPassenger()&&events==1&&event!=null&&!event.isCanceled()
                    &&eventTick==tick&&eventPassengerEdge&&before.equals(eventPosition)
                    &&nativeVehicle()&&ticket.equals(transport.trip(ticket.id()))&&route.equals(transport.route(ticket.currentRoute()))
                    &&registration.equals(transport.vehicle(registration.id()))&&ticket.id().equals(person.trip())
                    &&person.location().equals(originLocation)&&person.destination().equals(ticket.destination())
                    &&getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&ticket.id().equals(getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        boolean qualified(long previousTick,long now){
            if(!error.isEmpty()||!afterOwned||after==null||now<previousTick||now-previousTick>1||tick<previousTick||tick>now||!owners())return false;
            Trip current=transport.trip(ticket.id());completedReceipt=current;
            if(observeWorkTransfers&&ticket.leg()+1<ticket.routes().size()){
                var next=transport.route(ticket.routes().get(ticket.leg()+1));if(next==null||exitCycle<ticket.lastCycle())return false;
                var expected=new Trip(ticket.id(),ticket.actor(),ticket.purpose(),ticket.origin(),ticket.destination(),ticket.routes(),ticket.leg()+1,
                        Status.TRANSFER,ticket.createdCycle(),TransportState.departure(exitCycle,next.interval()),exitCycle,0,ticket.paid(),
                        ticket.refundable()-Math.min(ticket.refundable(),route.fare()),null,ticket.cargo(),false,-1);
                var stop=com.huntersandgates.city.infrastructure.InfrastructureServer.facility(serverLevel,route.destination()).orElse(null);
                var property=city.property(route.destination());
                return expected.equals(current)&&stop!=null&&property!=null
                        &&Set.of("BUS_STOP","BUS_TERMINAL").contains(property.kind())&&!property.locked()&&property.renter()==null
                        &&property.owner().equals(CityLifeState.Owner.publicOwner(property.country()))
                        &&com.huntersandgates.city.infrastructure.InfrastructureServer.isReady(serverLevel,stop.id())
                        &&after.distanceToSqr(Vec3.atBottomCenterOf(stop.entrance()))<=16
                        &&person.location().equals(originLocation)&&person.destination().equals(ticket.destination())&&ticket.id().equals(person.trip())
                        &&getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)&&ticket.id().equals(getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
            }
            if(current==null||current.status()!=Status.ARRIVED||current.completedCycle()!=exitCycle||exitCycle<ticket.lastCycle())return false;
            long cycle=current.completedCycle();
            Trip expected=new Trip(ticket.id(),ticket.actor(),ticket.purpose(),ticket.origin(),ticket.destination(),ticket.routes(),ticket.leg(),
                    Status.ARRIVED,ticket.createdCycle(),ticket.departureCycle(),cycle,route.duration(),ticket.paid(),
                    ticket.refundable()-Math.min(ticket.refundable(),route.fare()),null,ticket.cargo(),false,cycle);
            return expected.equals(current)&&route.equals(transport.route(ticket.currentRoute()))
                    &&person.location().equals(ticket.destination())&&!ticket.id().equals(person.trip())
                    &&(!getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)||!ticket.id().equals(getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG)));
        }
        Map<String,Object> observation(){
            var row=new LinkedHashMap<String,Object>();row.put("tick",tick);row.put("actor",getUUID());row.put("vehicle",vehicle.getUUID());
            row.put("vehicle_type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).toString());
            row.put("before",vector(before));row.put("after",after==null?List.of():vector(after));row.put("vehicle_before",vehicleBefore==null?List.of():vector(vehicleBefore));
            row.put("before_ticket",ticket);row.put("before_route",route);row.put("exit_transport_cycle",exitCycle);
            row.put("before_registration",registration==null?Map.of():Map.of("id",registration.id(),"entity",registration.entityId(),
                    "model",registration.model(),"status",registration.status(),"trip",registration.trip()==null?"":registration.trip(),"owner",registration.owner()));row.put("primary_marker",primary);
            row.put("event_tick",eventTick);row.put("event_position",eventPosition==null?List.of():vector(eventPosition));row.put("event_passenger_edge",eventPassengerEdge);row.put("completed_receipt",completedReceipt);
            row.put("native_events",events);row.put("event_cancelled",event!=null&&event.isCanceled());row.put("native_detached",detached);
            row.put("before_owned",beforeOwned);row.put("after_owned_before_settlement",afterOwned);row.put("accepted_completed_join",accepted&&ticket.leg()+1==ticket.routes().size());row.put("accepted_transfer_join",accepted&&ticket.leg()+1<ticket.routes().size());row.put("error",error);return row;
        }
    }
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
}
