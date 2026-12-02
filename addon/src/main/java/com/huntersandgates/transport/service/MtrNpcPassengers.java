package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.TransportHunterBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleRidingEntity;
import org.mtr.core.operation.UpdateVehicleRidingEntities;
import org.mtr.core.simulation.Simulator;
import org.mtr.core.tool.Vector;

/** Native MTR owns the fleet, timetable, position and riding registry. This
 * adapter only places the existing NPC view at its native car's passenger
 * position. It never advances a vehicle or invents a second travel clock. */
public final class MtrNpcPassengers {
    public static final String RIDING = "huntersgates:mtr_passenger";
    private static final int MAX_VISIBLE = 64, MAX_BOARDING_WORK = 16, SEATS = 8;
    private static final Map<ServerLevel, Work> WORK = new WeakHashMap<>();
    private static final class Work {
        int cursor;
        Map<Long,Vehicle> fleet = Map.of();
        final Set<UUID> visible = new LinkedHashSet<>();
    }
    public record Pose(Vec3 position, float yaw) {}
    private MtrNpcPassengers() {}

    public static void tick(ServerLevel level, TransportState state, Simulator simulator,
                            RailInfrastructurePlan plan, Map<Long,Vehicle> fleet) {
        Work work = WORK.computeIfAbsent(level, ignored -> new Work());
        work.fleet = fleet;
        for (UUID id : List.copyOf(work.visible)) {
            Trip trip = state.trip(id);
            if (trip == null || trip.terminal() || !nativeNpc(state, trip)) {
                if(trip!=null)cleanupView(level,trip);
                work.visible.remove(id); continue;
            }
            advance(level, state, simulator, plan, work, trip);
        }
        if (level.getGameTime() % 10 != 0) return;
        List<Trip> waiting = state.trips().stream().filter(t -> !t.terminal() && nativeNpc(state,t) && !work.visible.contains(t.id())).toList();
        if (waiting.isEmpty()) { work.cursor = 0; return; }
        work.cursor = Math.floorMod(work.cursor, waiting.size());
        int count = Math.min(MAX_BOARDING_WORK, waiting.size());
        for (int n = 0; n < count; n++) advance(level,state,simulator,plan,work,waiting.get((work.cursor+n)%waiting.size()));
        work.cursor = (work.cursor+count)%waiting.size();
    }
    private static boolean nativeNpc(TransportState state, Trip trip) {
        Route route = state.route(trip.currentRoute());
        return (trip.actor().kind()==ActorKind.CIVILIAN || trip.actor().kind()==ActorKind.HUNTER)
                && trip.purpose()!=Purpose.FREIGHT && route!=null && MtrJourneyServer.nativeMode(route.mode());
    }
    private static boolean valid(ServerLevel level, Trip trip) {
        if (trip.actor().kind()==ActorKind.HUNTER) {
            if(!trip.materialized())return TransportHunterBridge.assignmentActive(level.getServer(),trip.id());
            var city=CityLifeService.state(level.getServer());var journey=city==null?null:city.hunterJourney(trip.actor().id());
            var profile=SocietyServices.nativeData(level.getServer()).getHunterProfile(trip.actor().id());
            // An operation may end during flight. Its living traveler stays in
            // the native cabin until the booked safe disembarking platform.
            return journey!=null&&!journey.terminal()&&trip.id().equals(journey.trip())&&profile!=null
                    &&profile.status==com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
        }
        var life=CityLifeService.state(level.getServer());var person=life==null?null:life.civilian(trip.actor().id());
        return person!=null&&person.health()>0&&trip.id().equals(person.trip());
    }
    private static void advance(ServerLevel level, TransportState state, Simulator simulator,
                                RailInfrastructurePlan plan, Work work, Trip trip) {
        Route route=state.route(trip.currentRoute()); if(route==null)return;
        long now=TransportService.clock(level.getServer());
        if(!valid(level,trip)){
            cleanupView(level,trip);
            if(trip.materialized()){
                var record=state.vehicle(trip.vehicle());Vehicle vehicle=record==null?null:work.fleet.get(MtrJourneyServer.nativeVehicleId(record.nativeData()));
                if(vehicle!=null)rider(simulator,vehicle,trip.actor().id(),null);
                state.dematerialize(trip.id(),trip.vehicle(),now);
            }
            work.visible.remove(trip.id());return;
        }
        if(!trip.materialized()){
            var origin=plan.stop(route.origin()).orElse(null);var destination=plan.stop(route.destination()).orElse(null);
            if(origin==null||destination==null||!state.available(route)||now<trip.departureCycle()
                    ||!InfrastructureServer.isReady(level,origin.id()))return;
            Platform platform=platform(simulator,origin), next=platform(simulator,destination);
            if(platform==null||next==null)return;
            boolean observed=nearby(level,Vec3.atBottomCenterOf(origin.boarding()))
                    || !(trip.actor().kind()==ActorKind.CIVILIAN?CityLifeService.mayAdvanceOffscreen(level.getServer(),trip.id())
                    :TransportHunterBridge.mayAdvanceOffscreen(level.getServer(),trip.id()));
            Mob body=observed?prepare(level,trip,origin.boarding()):null;
            // A visible person must actually walk to the boarding platform.
            if(observed&&(body==null||body.isPassenger()||body.distanceToSqr(Vec3.atBottomCenterOf(origin.boarding()))>9))return;
            String link=route.roadEdges().stream().filter(s->s.startsWith("mtr/")).findFirst().orElse("");
            long nativeRoute=MtrNativeAdapter.stableId("route/"+link);
            for(Vehicle vehicle:work.fleet.values()){
                if(vehicle.vehicleExtraData.getThisPlatformId()!=platform.getId()||vehicle.vehicleExtraData.getDoorMultiplier()<=0
                        ||vehicle.vehicleExtraData.getNextPlatformId()!=next.getId()
                        ||vehicle.vehicleExtraData.getThisRouteId()!=nativeRoute&&vehicle.vehicleExtraData.getNextRouteId()!=nativeRoute
                        ||!PrivateAirService.mayBoard(state,trip,vehicle.getId(),trip.actor().id()))continue;
                VehicleRidingEntity seat=seat(vehicle,trip.actor().id());
                Pose pose=seat==null?null:pose(vehicle,seat);
                if(pose==null||pose.position().distanceToSqr(Vec3.atBottomCenterOf(origin.boarding()))>48*48)continue;
                UUID fleetId=MtrJourneyServer.ensureFleetRecord(level,state,route,origin,vehicle);
                if(fleetId==null||!state.materialize(trip.id(),fleetId,now))return;
                if(!rider(simulator,vehicle,trip.actor().id(),seat)){
                    state.dematerialize(trip.id(),fleetId,now);return;
                }
                trip=state.trip(trip.id());break;
            }
            if(!trip.materialized())return;
        }
        var record=state.vehicle(trip.vehicle());Vehicle vehicle=record==null?null:work.fleet.get(MtrJourneyServer.nativeVehicleId(record.nativeData()));
        if(vehicle==null){
            // Missing native fleet data cannot authorize a fabricated arrival,
            // replacement vehicle, or an airborne passenger's forced fall.
            // Preserve its binding and last view until the native owner returns.
            return;
        }
        VehicleRidingEntity[] riding={null};UUID actor=trip.actor().id();
        vehicle.vehicleExtraData.iterateRidingEntities(r->{if(r.uuid.equals(actor))riding[0]=r;});
        if(riding[0]==null||!simulator.isRiding(actor,vehicle.getId())){
            // MTR's UUID-to-vehicle lookup is transient. A persisted, paid NPC
            // ticket already bound to this exact native fleet restores that
            // lookup after reopen; it does not buy or board another vehicle.
            VehicleRidingEntity restored=riding[0]==null?seat(vehicle,actor):riding[0];
            if(restored==null||!rider(simulator,vehicle,actor,restored))return;
            riding[0]=restored;
        }
        Pose pose=pose(vehicle,riding[0]);if(pose==null)return;
        var destination=plan.stop(route.destination()).orElse(null);Platform target=destination==null?null:platform(simulator,destination);
        boolean arrival=target!=null&&vehicle.vehicleExtraData.getThisPlatformId()==target.getId()
                &&vehicle.vehicleExtraData.getDoorMultiplier()>0&&InfrastructureServer.isReady(level,destination.id());
        if(arrival){
            Vec3 exit=Vec3.atBottomCenterOf(destination.boarding());
            if(nearby(level,exit)&&!safeExit(level,exit))return;
            if(!state.arrivePhysical(trip.id(),record.id(),now))return;
            rider(simulator,vehicle,actor,null);
            project(level,trip,exit,0,nearby(level,exit),true);work.visible.remove(trip.id());SocietyServices.changed(level.getServer());return;
        }
        boolean observed=nearby(level,pose.position())&&level.hasChunkAt(BlockPos.containing(pose.position()));
        if(observed&&work.visible.size()>=MAX_VISIBLE&&!work.visible.contains(trip.id()))observed=false;
        Mob body=project(level,trip,pose.position(),pose.yaw(),observed,false);
        if(body!=null)work.visible.add(trip.id());else work.visible.remove(trip.id());
    }
    private static Mob prepare(ServerLevel level,Trip trip,BlockPos boarding){
        return trip.actor().kind()==ActorKind.CIVILIAN?CityLifeService.prepareTransitPassenger(level,trip.actor().id(),trip.id(),boarding)
                :TransportHunterBridge.prepareTransitPassenger(level,trip.actor().id(),trip.id(),boarding);
    }
    private static Mob project(ServerLevel level,Trip trip,Vec3 position,float yaw,boolean observed,boolean arrived){
        Mob body=trip.actor().kind()==ActorKind.CIVILIAN
                ?CityLifeService.nativeTransitPosition(level,trip.actor().id(),trip.id(),position,observed,arrived)
                :TransportHunterBridge.nativeTransitPosition(level,trip.actor().id(),trip.id(),position,observed,arrived);
        if(body==null)return null;
        if(arrived){restore(body);body.moveTo(position.x,position.y,position.z,body.getYRot(),body.getXRot());return body;}
        CompoundTag tag=body.getPersistentData();
        if(!tag.contains(RIDING)){
            var original=new CompoundTag();original.putBoolean("no_ai",body.isNoAi());original.putBoolean("no_gravity",body.isNoGravity());
            original.putBoolean("no_physics",body.noPhysics);tag.put(RIDING,original);
        }
        body.getNavigation().stop();body.setNoAi(true);body.setNoGravity(true);body.noPhysics=true;body.fallDistance=0;
        body.setDeltaMovement(Vec3.ZERO);body.moveTo(position.x,position.y,position.z,yaw,0);
        return body;
    }
    private static void cleanupView(ServerLevel level,Trip trip){
        Mob body=trip.actor().kind()==ActorKind.CIVILIAN?CityLifeService.transitBody(level,trip.actor().id())
                :TransportHunterBridge.transitBody(level,trip.actor().id());
        if(body!=null)restore(body);
    }
    public static void restore(Mob body){
        var data=body.getPersistentData();if(!data.contains(RIDING))return;
        var prior=data.getCompound(RIDING);body.setNoAi(prior.getBoolean("no_ai"));body.setNoGravity(prior.getBoolean("no_gravity"));
        body.noPhysics=prior.getBoolean("no_physics");body.fallDistance=0;data.remove(RIDING);
    }
    private static VehicleRidingEntity seat(Vehicle vehicle,UUID identity){
        boolean[] used=new boolean[SEATS];VehicleRidingEntity[] existing={null};
        vehicle.vehicleExtraData.iterateRidingEntities(r->{
            if(r.uuid.equals(identity))existing[0]=r;
            for(int i=0;i<SEATS;i++)if(Math.abs(r.getX()-seatX(i))<.3&&Math.abs(r.getZ()-seatZ(i))<.3)used[i]=true;
        });
        if(existing[0]!=null)return existing[0];
        for(int i=0;i<SEATS;i++)if(!used[i]){
            double floor=switch(vehicle.getTransportMode()){case AIRPLANE->3;case BOAT->.5;default->1;};
            return new VehicleRidingEntity(identity,0,seatX(i),floor,seatZ(i),false,false,false,false,false,false,false);
        }
        return null;
    }
    private static double seatX(int i){return(i%2==0?-.4:.4);}
    private static double seatZ(int i){return(i/2-1.5)*.8;}
    /** Same native bogie and car offsets used by the selected MTR renderer,
     * evaluated without loading any client classes on a dedicated server. */
    public static Pose pose(Vehicle vehicle,VehicleRidingEntity seat){
        var cars=vehicle.getVehicleCarsAndPositions();int index=(int)seat.getRidingCar();if(index<0||index>=cars.size())return null;
        var car=cars.get(index);var bogies=car.right();if(bogies.isEmpty()||bogies.size()>2)return null;
        var first=bogies.get(0);Vector a=Vector.getAverage(first.positionAndTiltAngle1().position(),first.positionAndTiltAngle2().position());
        Vector b=bogies.size()==1?first.positionAndTiltAngle2().position():Vector.getAverage(bogies.get(1).positionAndTiltAngle1().position(),bogies.get(1).positionAndTiltAngle2().position());
        Vector start=bogies.size()==1?first.positionAndTiltAngle1().position():a;
        double dx=b.x()-start.x(),dy=b.y()-start.y(),dz=b.z()-start.z();
        double yaw=Math.atan2(dx,dz),pitch=vehicle.getTransportMode().hasPitchAscending||vehicle.getTransportMode().hasPitchDescending?Math.atan2(dy,Math.hypot(dx,dz)):0;
        double sign=vehicle.getReversed()?-1:1;
        double roll=averageAngle(first.positionAndTiltAngle1().tiltAngle()*sign,first.positionAndTiltAngle2().tiltAngle()*sign);
        if(bogies.size()==2){var second=bogies.get(1);roll=averageAngle(roll,averageAngle(second.positionAndTiltAngle1().tiltAngle()*sign,second.positionAndTiltAngle2().tiltAngle()*sign));}
        Vector middle=bogies.size()==1?a:Vector.getAverage(a,b);
        double offset=(car.left().getBogie1Position()+car.left().getBogie2Position())/2;
        Vector centre=new Vector(0,0,-offset).rotateZ(roll).rotateX(pitch).rotateY(yaw).add(middle);
        Vector position=new Vector(seat.getX(),seat.getY(),seat.getZ()).rotateZ(roll).rotateX(pitch).rotateY(yaw).add(centre);
        if(!Double.isFinite(position.x())||!Double.isFinite(position.y())||!Double.isFinite(position.z()))return null;
        return new Pose(new Vec3(position.x(),position.y(),position.z()),(float)-Math.toDegrees(yaw));
    }
    private static double averageAngle(double a,double b){return a+Math.atan2(Math.sin(b-a),Math.cos(b-a))/2;}
    private static boolean rider(Simulator simulator,Vehicle vehicle,UUID id,VehicleRidingEntity seat){
        var request=new UpdateVehicleRidingEntities(vehicle.vehicleExtraData.getSidingId(),vehicle.getId());
        request.add(seat==null?new VehicleRidingEntity(id,-1,0,0,0,false,false,false,false,false,false,false):seat);
        return request.update(simulator)!=null&&simulator.isRiding(id,vehicle.getId())==(seat!=null);
    }
    private static Platform platform(Simulator simulator,RailInfrastructurePlan.Stop stop){return simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).findFirst().orElse(null);}
    private static boolean nearby(ServerLevel level,Vec3 point){return level.players().stream().anyMatch(p->!p.isSpectator()&&p.distanceToSqr(point)<96*96);}
    private static boolean safeExit(ServerLevel level,Vec3 point){BlockPos pos=BlockPos.containing(point);return level.hasChunkAt(pos)
            &&!level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty()
            &&level.noCollision(new AABB(point.x-.3,point.y,point.z-.3,point.x+.3,point.y+1.95,point.z+.3));}
    public static void stopped(ServerLevel level){WORK.remove(level);}
}
