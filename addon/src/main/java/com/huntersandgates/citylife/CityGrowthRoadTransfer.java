package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.mixin.CityHunterPresenceInvoker;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** One same-call native dismount at an original road stop before a saved
 * growth walking leg. No persistent owner, position estimate or final-lot
 * arrival is introduced; the original ticket and original body continue. */
public final class CityGrowthRoadTransfer {
    private final ServerLevel level;
    private final CityLifeState city;
    private final TransportState transport;
    private final Trip ticket;
    private final Route route,next;
    private final Vehicle registration;
    private final Entity vehicle;
    private final Mob body;
    private final UUID primary;
    private final CityLifeState.Civilian person;
    private final CityLifeState.HunterJourney journey;
    private final SocietyHunterProfile profile;
    private final String location;
    private Vec3 nativeExit;
    private boolean completed;

    private CityGrowthRoadTransfer(ServerLevel level,CityLifeState city,TransportState transport,Trip ticket,
                                  Route route,Route next,Vehicle registration,Entity vehicle,Mob body,UUID primary,
                                  CityLifeState.Civilian person,CityLifeState.HunterJourney journey,SocietyHunterProfile profile){
        this.level=level;this.city=city;this.transport=transport;this.ticket=ticket;this.route=route;this.next=next;
        this.registration=registration;this.vehicle=vehicle;this.body=body;this.primary=primary;
        this.person=person;this.journey=journey;this.profile=profile;this.location=person==null?null:person.location;
    }

    /** Cheap structural dispatch only; preparation checks all live owners. */
    public static boolean follows(TransportState state,Trip ticket){
        if(state==null||ticket==null||ticket.terminal()||ticket.leg()+1>=ticket.routes().size()
                ||ticket.actor().kind()!=ActorKind.CIVILIAN&&ticket.actor().kind()!=ActorKind.HUNTER)return false;
        var current=state.route(ticket.currentRoute());var next=state.route(ticket.routes().get(ticket.leg()+1));
        return current!=null&&(current.mode()==Mode.TAXI||current.mode()==Mode.BUS||current.mode()==Mode.CAR)
                &&TransportState.growthWalk(next)&&current.destination().equals(next.origin());
    }

    /** A previous ordinary leg may have reached this transfer while distant.
     * Only its untouched next-leg receipt selects the saved real entrance.
     * Once native walking is observed, its persisted body position wins. */
    public static Vec3 unobservedOrigin(ServerLevel level,TransportState state,Trip ticket){
        if(state==null||ticket==null||!ticket.equals(state.trip(ticket.id()))||ticket.status()!=Status.TRANSFER
                ||ticket.elapsed()!=0||ticket.materialized()||ticket.leg()<1)return null;
        var current=state.route(ticket.currentRoute());var previous=state.route(ticket.routes().get(ticket.leg()-1));
        if(!TransportState.growthWalk(current)||previous==null||!previous.destination().equals(current.origin()))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);if(plan==null)return null;
        var from=plan.growthReservation(current.origin()).orElse(null);var to=plan.growthReservation(current.destination()).orElse(null);
        if((from==null)==(to==null))return null;
        var reservation=from==null?to:from;
        if(!reservation.anchor().equals(from==null?current.origin():current.destination())
                ||!current.roadEdges().getFirst().equals("growth/"+reservation.fingerprint()))return null;
        var origin=plan.facility(current.origin()).orElse(null);
        return origin==null?null:Vec3.atBottomCenterOf(origin.entrance());
    }

    public static CityGrowthRoadTransfer prepare(ServerLevel level,TransportState state,Trip ticket,Entity vehicle,Entity passenger){
        CountryServer.requireThread(level.getServer());
        if(!level.dimension().equals(Level.OVERWORLD)||state!=TransportService.state(level.getServer())
                ||!follows(state,ticket)||!ticket.equals(state.trip(ticket.id()))||!ticket.materialized()
                ||!(passenger instanceof Mob body)||vehicle==null
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).equals(ResourceLocation.parse("automobility:automobile")))return null;
        var city=CityLifeService.state(level.getServer());var route=state.route(ticket.currentRoute());
        var next=state.route(ticket.routes().get(ticket.leg()+1));var registration=state.vehicle(ticket.vehicle());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var reservation=plan==null?null:plan.growthReservation(next.destination()).orElse(null);
        if(city==null||registration==null||reservation==null||!reservation.anchor().equals(route.destination())
                ||!next.roadEdges().getFirst().equals("growth/"+reservation.fingerprint())
                ||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ||!InfrastructureServer.isReady(level,route.destination())||!InfrastructureServer.isReady(level,next.destination())
                ||!seat(state,ticket,registration)||!registration.entityId().equals(vehicle.getUUID())
                ||body.getVehicle()!=vehicle||!vehicle.getPassengers().contains(body)
                ||!vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG))return null;
        UUID primary=vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG);
        var first=state.trip(primary);
        if(TransportState.sharedRoad(registration)){
            if(first==null||!seat(state,first,registration)||!first.currentRoute().equals(ticket.currentRoute())
                    ||first.departureCycle()!=ticket.departureCycle())return null;
        }else if(!primary.equals(ticket.id()))return null;
        var person=ticket.actor().kind()==ActorKind.CIVILIAN?city.civilian(ticket.actor().id()):null;
        var journey=ticket.actor().kind()==ActorKind.HUNTER?city.hunterJourney(ticket.actor().id()):null;
        var profile=journey==null?null:SocietyServices.nativeData(level.getServer()).getHunterProfile(ticket.actor().id());
        var result=new CityGrowthRoadTransfer(level,city,state,ticket,route,next,registration,vehicle,body,primary,person,journey,profile);
        return result.pending()?result:null;
    }
    private static boolean seat(TransportState state,Trip ticket,Vehicle vehicle){
        return ticket!=null&&!ticket.terminal()&&ticket.materialized()&&vehicle.id().equals(ticket.vehicle())
                &&vehicle.status()==VehicleStatus.TRAVELLING&&(TransportState.sharedRoad(vehicle)||ticket.id().equals(vehicle.trip()));
    }
    private boolean owners(){
        if(completed||CityLifeService.state(level.getServer())!=city||TransportService.state(level.getServer())!=transport
                ||body.level()!=level||vehicle.level()!=level||!body.isAlive()||body.isRemoved()||vehicle.isRemoved()
                ||level.getEntity(body.getUUID())!=body||level.getEntity(registration.entityId())!=vehicle
                ||!body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                ||!ticket.id().equals(body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG))
                ||!vehicle.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                ||!registration.id().equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                ||!vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                ||!primary.equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG)))return false;
        if(person!=null)return body instanceof Villager&&city.civilian(person.id)==person&&person.health>0
                &&ticket.actor().id().equals(person.id)&&body.getUUID().equals(person.id)
                &&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)&&ticket.id().equals(person.trip)
                &&ticket.destination().equals(person.destination)&&location.equals(person.location);
        return body instanceof HunterEntity hunter&&journey!=null&&profile!=null
                &&city.hunterJourney(ticket.actor().id())==journey&&journey.stage==CityLifeState.JourneyStage.TRAVELLING
                &&ticket.id().equals(journey.trip)&&ticket.destination().equals(journey.destination)
                &&SocietyServices.nativeData(level.getServer()).getHunterProfile(ticket.actor().id())==profile
                &&profile.status==HunterLifeStatus.ACTIVE&&HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),hunter)==profile
                &&body.getUUID().equals(profile.presenceEntityId)&&body.getUUID().equals(journey.view);
    }
    private boolean pending(){
        return owners()&&ticket.equals(transport.trip(ticket.id()))&&route.equals(transport.route(ticket.currentRoute()))
                &&next.equals(transport.route(next.id()))&&transport.available(next)&&registration.equals(transport.vehicle(registration.id()));
    }
    private boolean detached(){
        return nativeExit!=null&&!body.isPassenger()&&!vehicle.getPassengers().contains(body)&&body.position().equals(nativeExit)
                &&level.hasChunkAt(body.blockPosition());
    }
    private boolean attendedEntrance(){
        if(route.mode()!=Mode.TAXI)return true;
        var stop=InfrastructureServer.facility(level,route.destination()).orElse(null);
        return stop!=null&&nativeExit!=null&&nativeExit.distanceToSqr(Vec3.atBottomCenterOf(stop.entrance()))<=16;
    }
    /** Native EntityMountEvent cancellation leaves the original paid seat
     * available for the existing vehicle owner's ordinary boarding retry. */
    public boolean dismount(){
        CountryServer.requireThread(level.getServer());
        if(nativeExit!=null||!pending()||body.getVehicle()!=vehicle||!vehicle.getPassengers().contains(body))return false;
        body.stopRiding();
        if(body.isPassenger()||vehicle.getPassengers().contains(body))return false;
        nativeExit=body.position();return readyToComplete();
    }
    public boolean readyToComplete(){CountryServer.requireThread(level.getServer());return pending()&&detached()&&attendedEntrance();}
    /** Join only the exact existing completeLeg receipt after all native
     * dismount callbacks have passed. No native callback occurs in this join. */
    public boolean complete(long cycle){
        CountryServer.requireThread(level.getServer());
        var expected=new Trip(ticket.id(),ticket.actor(),ticket.purpose(),ticket.origin(),ticket.destination(),ticket.routes(),ticket.leg()+1,
                Status.TRANSFER,ticket.createdCycle(),TransportState.departure(cycle,next.interval()),cycle,0,ticket.paid(),
                ticket.refundable()-Math.min(ticket.refundable(),route.fare()),null,ticket.cargo(),false,-1);
        var currentVehicle=transport.vehicle(registration.id());
        if(!owners()||!detached()||!attendedEntrance()||!expected.equals(transport.trip(ticket.id()))
                ||!route.equals(transport.route(route.id()))||!next.equals(transport.route(next.id()))||currentVehicle==null
                ||!registration.entityId().equals(currentVehicle.entityId())||!registration.model().equals(currentVehicle.model()))return false;
        completed=true;body.setNoAi(false);
        if(person!=null){
            person.location=route.destination();
            CityLifeService.nativeTransitPosition(level,person.id,ticket.id(),nativeExit,true,false);
        }else{
            profile.presenceEntityId=body.getUUID();journey.view=body.getUUID();
            CityHunterPresenceInvoker.hg$save(profile,(HunterEntity)body,level.getGameTime());
            city.changed();SocietyServices.changed(level.getServer());
        }
        // Record this actual local body observation without elapsed credit.
        // A save before the next AI tick must retain its native exit rather
        // than reopen it as an unobserved distant transfer at the entrance.
        transport.observeWalking(ticket.actor(),ticket.id(),0,cycle);
        return true;
    }
}
