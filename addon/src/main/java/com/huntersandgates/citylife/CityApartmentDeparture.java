package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates.ApartmentStairFlight;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.Trip;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Native walking departure from the regular apartment's upper floors.
 * This retains only local waypoint intent. The original ticket, road progress,
 * arrival witness, Brain and native path follower remain their existing owners. */
final class CityApartmentDeparture {
    // A villager's half width is about .3. Within this radius its complete
    // foot box fits on the single full landing cell, clear of the stair edge.
    private static final double LANDING_RADIUS=.125;
    private static final Map<Villager,Departure> ACTIVE=new WeakHashMap<>();
    private enum Stage { UPPER, LOWER, EXIT }
    private static final class Departure {
        final CityLifeState state;
        final TransportState transport;
        final String planFingerprint;
        final InfrastructurePlan.Facility origin;
        final Trip ticket;
        final Route route;
        ApartmentStairFlight flight;
        Stage stage=Stage.UPPER;
        Path selected;
        Departure(CityLifeState state,TransportState transport,InfrastructurePlan plan,InfrastructurePlan.Facility origin,Trip ticket,Route route,ApartmentStairFlight flight){
            this.state=state;this.transport=transport;this.planFingerprint=plan.fingerprint();this.origin=origin;this.ticket=ticket;this.route=route;this.flight=flight;
        }
        // Growth appends reservations through a new immutable plan while its
        // baseline fingerprint and original apartment remain unchanged. A new
        // origin layout or baseline must not inherit an in-flight stair stage.
        boolean sameOrigin(InfrastructurePlan current,InfrastructurePlan.Facility currentOrigin){
            return planFingerprint.equals(current.fingerprint())&&origin.equals(currentOrigin);
        }
        // holdObserved replaces this immutable record as game seconds pass.
        // Retain the stage across those snapshots, never across a new owner,
        // itinerary, leg or booking. No elapsed time is written by this helper.
        boolean sameLeg(Trip current){
            return ticket.id().equals(current.id())&&ticket.actor().equals(current.actor())
                    &&ticket.purpose()==current.purpose()&&ticket.origin().equals(current.origin())
                    &&ticket.destination().equals(current.destination())&&ticket.routes().equals(current.routes())
                    &&ticket.leg()==current.leg()&&ticket.createdCycle()==current.createdCycle()
                    &&ticket.departureCycle()==current.departureCycle()&&ticket.paid()==current.paid()
                    &&ticket.refundable()==current.refundable()&&java.util.Objects.equals(ticket.vehicle(),current.vehicle())
                    &&ticket.cargo().equals(current.cargo());
        }
        BlockPos goal(){return stage==Stage.EXIT?origin.entrance():stage==Stage.UPPER?flight.upper():flight.lower();}
        void advance(){
            selected=null;
            if(stage==Stage.UPPER)stage=Stage.LOWER;
            else if(flight.upperFloor()>1){flight=ModernFacilityTemplates.apartmentStairFlight(origin,flight.upperFloor()-1).orElseThrow();stage=Stage.UPPER;}
            else stage=Stage.EXIT;
        }
    }
    private CityApartmentDeparture(){}

    /** True holds the existing walking leg before road projection. No saved
     * progress or arrival is written while the real body traverses stairs. */
    static boolean approach(ServerLevel level,Villager body,Civilian person,TransportState transport,Trip ticket,Route route){
        if(!level.getServer().isSameThread())return false;
        if(level!=level.getServer().overworld()
                ||body.level()!=level||level.getEntity(person.id())!=body||!body.getUUID().equals(person.id())
                ||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)||!body.isAlive()||body.isRemoved()
                ||body.isPassenger()||body.isNoGravity()||person.trip()==null||transport.trip(person.trip())!=ticket
                ||ticket.terminal()||ticket.materialized()||ticket.actor().kind()!=ActorKind.CIVILIAN
                ||!ticket.actor().id().equals(person.id())||route.mode()!=Mode.WALK||!route.id().equals(ticket.currentRoute())
                ||transport.route(route.id())!=route){
            invalidate(body);return false;
        }
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        var origin=plan==null?null:plan.facility(route.origin()).orElse(null);
        if(state==null||state.civilian(person.id())!=person||state.reconstructionCommit||!MunicipalPowerService.bound(state,plan)
                ||origin==null||origin.kind()!=FacilityKind.APARTMENT||!InfrastructurePlan.TEMPLATE_POLICY.equals(origin.templateId())
                ||!InfrastructureServer.isReady(level,origin.id())||!origin.footprint().contains(body.getBlockX(),body.getBlockZ())){
            invalidate(body);return false;
        }
        var departure=ACTIVE.get(body);
        if(departure!=null&&(departure.state!=state||departure.transport!=transport||!departure.sameOrigin(plan,origin)
                ||!departure.sameLeg(ticket)||!departure.route.equals(route))){invalidate(body);departure=null;}
        if(departure==null){
            // Existing ground-floor departures keep their original road
            // behavior. Admit only a real grounded upper-floor initial stance.
            double height=body.getY()-(origin.groundY()+1);int floor=(int)Math.round(height/5);
            var flight=ModernFacilityTemplates.apartmentStairFlight(origin,floor).orElse(null);
            if(flight==null||!body.onGround()||body.isSleeping()||Math.abs(height-floor*5)>.01
                    ||!loadedApproach(level,body,body.blockPosition())
                    ||!standingClear(level,body,body.getBoundingBox(),origin.groundY()+1+floor*5))return false;
            departure=new Departure(state,transport,plan,origin,ticket,route,flight);ACTIVE.put(body,departure);
        }
        // Existing dispatch/repair/development duties run before walking.
        // Do not use transit targeting while native sleep or emergency AI owns
        // the body; no Brain memory, activity or target is cleared here.
        var brain=body.getBrain();
        if(body.isSleeping()||VillagerPanicTrigger.isHurt(body)||VillagerPanicTrigger.hasHostile(body)
                ||brain.isActive(Activity.PANIC)||brain.isActive(Activity.PRE_RAID)
                ||brain.isActive(Activity.RAID)||brain.isActive(Activity.HIDE))return true;
        BlockPos goal=departure.goal();
        if(!loadedApproach(level,body,goal)||!landingClear(level,body,goal)
                ||departure.stage!=Stage.EXIT&&!flightIntact(level,departure)){
            stopSelected(body,departure);return true;
        }
        if(atLanding(level,body,goal)){
            if(departure.stage==Stage.EXIT){ACTIVE.remove(body);return false;}
            departure.advance();goal=departure.goal();
            if(!loadedApproach(level,body,goal)||!landingClear(level,body,goal)
                    ||departure.stage!=Stage.EXIT&&!flightIntact(level,departure))return true;
        }
        // Precise native centering keeps approaching until a full landing is
        // actually reached. A changed floor index alone never ends descent.
        var before=body.getNavigation().getPath();
        HunterCityTravel.navigateTransit(level,body,goal,LANDING_RADIUS);
        var path=body.getNavigation().getPath();
        // A foreign same-goal path does not become ours merely by observation.
        if(path!=null&&path.getTarget().equals(goal)&&(path!=before||path==departure.selected))departure.selected=path;
        return true;
    }

    private static boolean atLanding(ServerLevel level,Villager body,BlockPos goal){
        return body.onGround()&&Math.abs(body.getY()-goal.getY())<.01
                &&body.distanceToSqr(Vec3.atBottomCenterOf(goal))<=LANDING_RADIUS*LANDING_RADIUS
                &&standingClear(level,body,body.getBoundingBox(),goal.getY());
    }
    private static boolean landingClear(ServerLevel level,Villager body,BlockPos goal){
        return standingClear(level,body,body.getBoundingBox().move(Vec3.atBottomCenterOf(goal).subtract(body.position())),goal.getY());
    }
    private static boolean standingClear(ServerLevel level,Villager body,AABB box,int feetY){
        for(int x=(int)Math.floor(box.minX);x<Math.ceil(box.maxX);x++)for(int z=(int)Math.floor(box.minZ);z<Math.ceil(box.maxZ);z++){
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);if(chunk==null)return false;
            var support=new BlockPos(x,feetY-1,z);var state=chunk.getBlockState(support);
            if(!state.isFaceSturdy(level,support,Direction.UP)||!state.getFluidState().isEmpty())return false;
        }
        return level.noCollision(body,box)&&!level.containsAnyLiquid(box)
                &&level.getEntities(body,box,entity->entity instanceof LivingEntity&&entity.isAlive()).isEmpty();
    }
    private static boolean flightIntact(ServerLevel level,Departure departure){
        for(var cell:departure.flight.steps()){
            var chunk=level.getChunkSource().getChunkNow(cell.getX()>>4,cell.getZ()>>4);if(chunk==null)return false;
            var expected=ModernFacilityTemplates.block(departure.origin,cell.getX(),cell.getY(),cell.getZ());
            if(expected==null||!DevelopmentBlueprint.matchesInstalled(chunk.getBlockState(cell),expected))return false;
        }
        return true;
    }
    private static boolean loadedApproach(ServerLevel level,Villager body,BlockPos goal){
        int minX=Math.min(body.getBlockX(),goal.getX())-8,maxX=Math.max(body.getBlockX(),goal.getX())+8;
        int minZ=Math.min(body.getBlockZ(),goal.getZ())-8,maxZ=Math.max(body.getBlockZ(),goal.getZ())+8;
        if(maxX-minX>256||maxZ-minZ>256)return false;
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
            if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    private static void stopSelected(Villager body,Departure departure){
        if(departure.selected!=null&&body.getNavigation().getPath()==departure.selected)body.getNavigation().stop();
        departure.selected=null;
    }
    private static void invalidate(Villager body){
        var departure=ACTIVE.remove(body);if(departure!=null)stopSelected(body,departure);
    }
    static void stopped(MinecraftServer server){ACTIVE.keySet().removeIf(body->body.level().getServer()==server);}
}
