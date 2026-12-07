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

/** Test-only observation of exactly one delegated native stopRiding call.
 * No pose, path, AI, gravity, ticket or event outcome is changed. The actual
 * native exit is separated from ordinary movement only after its old physical
 * seat and newly completed original receipt are independently joined. */
final class NativeJourneyVillager extends Villager {
    private static final int LIMIT=64;
    private final ServerLevel serverLevel;
    private final CityLifeState city;
    private final List<Exit> exits=new ArrayList<>();
    private int consumed;
    private boolean observing=true;
    private String observationError="";
    private Frame lastFrame;

    NativeJourneyVillager(ServerLevel level,CityLifeState city){super(EntityType.VILLAGER,level);this.serverLevel=level;this.city=city;}
    void stopObserving(){observing=false;}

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
            finally{if(listening)try{NeoForge.EVENT_BUS.unregister(listener);}catch(RuntimeException failure){exit.error+=" event cleanup: "+failure;}}
        }
    }

    /** Called once by each existing native-tick journey observer. The sum of
     * ordinary segments retains both sides of every witnessed native exit;
     * there is no previous-position reset or unobserved-gap allowance. */
    Frame movement(Vec3 previous,long previousTick){
        long now=serverLevel.getGameTime();Vec3 cursor=previous,ordinaryStart=previous;
        double ordinary=0,nativeExit=0;boolean valid=observationError.isEmpty();int accepted=0;
        var rows=new ArrayList<Map<String,Object>>();
        for(;consumed<exits.size();consumed++){
            Exit exit=exits.get(consumed);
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
        ordinary+=cursor.distanceTo(position());
        lastFrame=new Frame(valid,ordinary,nativeExit,accepted,ordinaryStart,previous,position(),previousTick,now,List.copyOf(rows),observationError);
        return lastFrame;
    }

    record Frame(boolean valid,double ordinaryDistance,double nativeExitDistance,int nativeExits,Vec3 ordinaryStart,
                 Vec3 previous,Vec3 current,long previousTick,long tick,List<Map<String,Object>> exits,String error){}

    Map<String,Object> observation(){
        var row=new LinkedHashMap<String,Object>();row.put("limit",LIMIT);row.put("calls",exits.size());row.put("consumed",consumed);
        row.put("error",observationError);row.put("last_frame",lastFrame);
        row.put("recent_native_calls",exits.subList(Math.max(0,exits.size()-4),exits.size()).stream().map(Exit::observation).toList());return row;
    }

    List<Map<String,Object>> history(){return exits.stream().map(Exit::observation).toList();}
    boolean observedArrival(UUID trip){return exits.stream().anyMatch(e->e.accepted&&e.ticket.id().equals(trip));}

    private final class Exit {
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
                    &&ticket.leg()+1==ticket.routes().size()&&ticket.actor().equals(new Actor(ActorKind.CIVILIAN,getUUID()))
                    &&ticket.id().equals(person.trip())&&person.destination().equals(ticket.destination())
                    &&route!=null&&Set.of(Mode.TAXI,Mode.BUS,Mode.CAR).contains(route.mode())&&route.status()==ServiceStatus.READY
                    &&route.destination().equals(ticket.destination())&&ticket.paid()>=route.fare()&&ticket.refundable()>=route.fare()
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
            row.put("before_owned",beforeOwned);row.put("after_owned_before_settlement",afterOwned);row.put("accepted_completed_join",accepted);row.put("error",error);return row;
        }
    }
    private static List<Double> vector(Vec3 point){return List.of(point.x,point.y,point.z);}
}
