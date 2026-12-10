package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import com.huntersandgates.citylife.CityLifeState.Job;
import com.huntersandgates.citylife.CityLifeState.Owner;
import com.huntersandgates.citylife.CityLifeState.RepairJob;
import com.huntersandgates.citylife.CityLifeState.Routine;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** Temporary native loading for an actually observed, already commissioned
 * operating district. This extends the earlier loaded-only utility behavior:
 * a customer at an original consumer can keep its distant source and public
 * workshop ticking. Native furnaces, workers and inventory still do all work.
 *
 * Each original 32-by-32 owner plus its two-block writable margin occupies at
 * most four-by-four chunks. Two owners in at most four cities therefore own
 * at most 128 level-31 ticket centers. Vanilla also propagates each footprint
 * through a two-chunk FULL halo (at most 512 FULL positions across those eight
 * owners), with its ordinary generation-status dependencies. No distant site
 * or future facility is admitted by these tickets; ready receipts must already
 * exist. No forced-chunk save flag, resource, clock or population is written. */
public final class MunicipalUtilityLoading {
    public static final int MAX_CITIES=4,MAX_CHUNKS_PER_CITY=32,MAX_CHUNKS=MAX_CITIES*MAX_CHUNKS_PER_CITY;
    public static final int DEMAND_RADIUS=96,REFRESH_TICKS=20,TIMEOUT_TICKS=60;
    private static final int MARGIN=2,TICKET_DISTANCE=2;
    private static final TicketType<String> TICKET=TicketType.create("huntersgates_municipal_utility",Comparator.<String>naturalOrder(),TIMEOUT_TICKS);
    private static final Map<ServerLevel,Session> ACTIVE=new WeakHashMap<>();

    /** Immutable observation of the last selected native ticket requests.
     * Requests may have expired if service advancement stopped. They do not
     * prove chunk availability; consumers still inspect native ticking state. */
    public record Lease(String source,String supplier,Set<Long> chunks){
        public Lease{chunks=Set.copyOf(chunks);}
    }
    private record Candidate(Lease lease,double distance){}
    private static final class Session {
        final CityLifeState state;
        final InfrastructurePlan plan;
        final Map<String,Lease> leases=new LinkedHashMap<>();
        long refreshed=Long.MIN_VALUE;
        Session(CityLifeState state,InfrastructurePlan plan){this.state=state;this.plan=plan;}
    }
    private MunicipalUtilityLoading(){}

    /** Last selected requests, not a live native ticket-manager snapshot. */
    public static List<Lease> leases(ServerLevel level){
        requireThread(level.getServer());
        var session=ACTIVE.get(level);return session==null?List.of():List.copyOf(session.leases.values());
    }

    private static void requireThread(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Municipal native loading belongs to the server thread");
    }
    private static boolean current(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        return state!=null&&plan!=null&&level==level.getServer().overworld()&&MunicipalPowerService.bound(state,plan)
                &&CityLifeService.state(level.getServer())==state&&InfrastructureServer.planFor(level).orElse(null)==plan;
    }
    private static boolean publicOwner(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility){
        var property=state.property(facility.id());
        return property!=null&&property.kind.equals(facility.kind().name())&&property.country==facility.countryId()
                &&property.city==facility.cityId()&&property.owner.equals(Owner.publicOwner(facility.countryId()))
                &&!property.locked&&property.renter==null&&InfrastructureServer.isReady(level,facility.id());
    }
    private static boolean present(ServerLevel level,ServerPlayer player){
        return player.serverLevel()==level&&player.isAlive()&&!player.isRemoved()&&!player.isSpectator();
    }
    private static double distance(List<ServerPlayer> players,InfrastructurePlan.Facility facility){
        double nearest=Double.POSITIVE_INFINITY;
        for(var player:players)nearest=Math.min(nearest,facility.usableBounds().distanceToSqr(player.position()));
        return nearest;
    }
    private static double demandDistance(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                         InfrastructurePlan.Facility source,InfrastructurePlan.Facility supplier,List<ServerPlayer> players){
        double nearest=distance(players,supplier);
        for(var facility:plan.powerGridAt(source.site()))if(facility.municipalOperatingUtilities()&&InfrastructureServer.isReady(level,facility.id()))
            nearest=Math.min(nearest,distance(players,facility));
        return nearest<=DEMAND_RADIUS*DEMAND_RADIUS?nearest:Math.min(nearest,engineerDistance(level,state,source,supplier,players));
    }

    private static boolean inside(InfrastructurePlan.Facility facility,Vec3 position){
        var box=facility.footprint();
        // The original entrance is on the footprint edge. Local work keeps its
        // stricter usable-room, stance and line-of-sight checks after arrival.
        return position.x>=box.minX()&&position.x<box.maxX()+1&&position.z>=box.minZ()&&position.z<box.maxZ()+1
                &&position.y>=facility.minimumY()&&position.y<facility.maximumY()+1;
    }

    /** Scope for retiring an unattended settled view before its original work
     * callback. Other employees, scenes and all active trips keep their owners. */
    static boolean settledDuty(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian worker){
        if(!current(level,state,plan)||state.reconstructionCommit||worker==null||state.civilian(worker.id)!=worker
                ||worker.job!=Job.ENGINEER||worker.trip!=null||!worker.destination.isEmpty()||worker.routine!=Routine.WORKING)return false;
        var location=plan.facility(worker.location).orElse(null);
        if(location==null||!(location.kind()==FacilityKind.GOVERNMENT&&location.municipalOperatingUtilities()
                ||location.kind()==FacilityKind.WORKSHOP&&location.municipalOperatingSupplier()))return false;
        var supplier=plan.repairSupplierAt(location.site()).orElse(null);
        if(supplier==null||!supplier.municipalOperatingSupplier())return false;
        var source=plan.powerGridAt(location.site()).stream()
                .filter(f->f.kind()==FacilityKind.GOVERNMENT&&f.municipalOperatingUtilities()).findFirst().orElse(null);
        if(source==null||location!=source&&location!=supplier)return false;
        var plant=state.plantOperations.get(source.id());
        if(plant!=null&&worker.id.equals(plant.worker)&&!plant.writing&&plant.phase!=MunicipalPlantCustody.Phase.HOLD)return true;
        for(var job:state.repairs.values()){
            if(job.writing||!worker.id.equals(job.repairWorker)
                    &&(job.repairCargo==null||!worker.id.equals(job.repairCargo.carrier())))continue;
            var target=plan.facility(job.facility).orElse(null);
            if(target!=null&&target.site().equals(source.site())
                    &&(target.municipalOperatingUtilities()||target==supplier))return true;
        }
        return false;
    }

    /** Read-only permission to show an already assigned original employee at
     * its actual leased worksite. This does not admit a job, perform work or
     * change travel. Recent requests alone are insufficient: current customer
     * demand and original native entity readiness must both still exist. */
    static boolean workPresence(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian worker,Vec3 position){
        requireThread(level.getServer());
        var session=ACTIVE.get(level);long now=level.getGameTime();
        if(!current(level,state,plan)||session==null||session.state!=state||session.plan!=plan
                ||session.refreshed>now||now-session.refreshed>=TIMEOUT_TICKS||position==null
                ||worker==null||state.civilian(worker.id)!=worker||state.density()==0||worker.job!=Job.ENGINEER
                ||worker.health<16||worker.recoveryUntil>=0||worker.routine!=Routine.WORKING
                ||worker.trip!=null||!worker.destination.isEmpty()||!CityRepairCrew.incidentFree(state,worker)
                ||CityDevelopment.assigned(state,worker))return false;
        var point=BlockPos.containing(position);long chunk=new ChunkPos(point).toLong();
        if(!level.getWorldBorder().isWithinBounds(point)||!level.areEntitiesLoaded(chunk)||!level.isPositionEntityTicking(point))return false;
        var players=level.players().stream().filter(player->present(level,player)).toList();
        if(players.isEmpty())return false;
        for(var lease:session.leases.values()){
            if(!lease.chunks().contains(chunk)||!worker.workplace.equals(lease.supplier())
                    ||!worker.location.equals(lease.source())&&!worker.location.equals(lease.supplier()))continue;
            var source=plan.facility(lease.source()).orElse(null);var supplier=plan.facility(lease.supplier()).orElse(null);
            if(source==null||supplier==null||source.kind()!=FacilityKind.GOVERNMENT||!source.municipalOperatingUtilities()
                    ||supplier.kind()!=FacilityKind.WORKSHOP||!supplier.municipalOperatingSupplier()
                    ||!supplier.site().equals(source.site())||plan.repairSupplierAt(source.site()).orElse(null)!=supplier
                    ||!publicOwner(level,state,source)||!publicOwner(level,state,supplier)
                    ||worker.country!=source.countryId()||worker.city!=source.cityId())continue;
            var company=state.business(supplier.id());var endpoint=worker.location.equals(source.id())?source:supplier;
            if(company==null||company.job!=Job.ENGINEER||company.country!=supplier.countryId()
                    ||!company.facility.equals(supplier.id())||!company.employees.contains(worker.id)||!inside(endpoint,position)
                    ||demandDistance(level,state,plan,source,supplier,players)>DEMAND_RADIUS*DEMAND_RADIUS)continue;
            if(assignedAt(level,state,plan,worker,lease,endpoint))return true;
        }
        return false;
    }

    /** An original funded public-duty commute retains customer demand between
     * its leased endpoints. This read grants no movement, arrival or inventory
     * mutation; the native passenger and vehicle owners still perform travel. */
    static boolean transitDemand(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian worker,java.util.UUID tripId){
        requireThread(level.getServer());
        var session=ACTIVE.get(level);long now=level.getGameTime();
        if(!current(level,state,plan)||session==null||session.state!=state||session.plan!=plan
                ||session.refreshed>now||now-session.refreshed>=TIMEOUT_TICKS||state.reconstructionCommit
                ||worker==null||state.civilian(worker.id)!=worker||state.density()==0||worker.job!=Job.ENGINEER
                ||worker.health<16||worker.recoveryUntil>=0||worker.routine!=Routine.COMMUTING
                ||tripId==null||!tripId.equals(worker.trip)||!CityRepairCrew.incidentFree(state,worker)
                ||CityDevelopment.assigned(state,worker))return false;
        var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(tripId);
        var route=trip==null?null:transport.route(trip.currentRoute());
        if(trip==null||trip.terminal()||trip.purpose()!=com.huntersandgates.transport.service.TransportState.Purpose.COMMUTE
                ||trip.paid()<=0||trip.actor().kind()!=ActorKind.CIVILIAN||!trip.actor().id().equals(worker.id)
                ||route==null||!transport.available(route)||!worker.location.equals(trip.origin())
                ||!worker.destination.equals(trip.destination()))return false;
        var players=level.players().stream().filter(player->present(level,player)).toList();
        if(players.isEmpty())return false;
        for(var lease:session.leases.values()){
            if(!worker.workplace.equals(lease.supplier())
                    ||!(trip.origin().equals(lease.source())&&trip.destination().equals(lease.supplier())
                        ||trip.origin().equals(lease.supplier())&&trip.destination().equals(lease.source()))
                    ||!route.origin().equals(trip.origin())||!route.destination().equals(trip.destination()))continue;
            var source=plan.facility(lease.source()).orElse(null);var supplier=plan.facility(lease.supplier()).orElse(null);
            if(source==null||supplier==null||source.kind()!=FacilityKind.GOVERNMENT||!source.municipalOperatingUtilities()
                    ||supplier.kind()!=FacilityKind.WORKSHOP||!supplier.municipalOperatingSupplier()
                    ||!supplier.site().equals(source.site())||plan.repairSupplierAt(source.site()).orElse(null)!=supplier
                    ||!publicOwner(level,state,source)||!publicOwner(level,state,supplier)
                    ||worker.country!=source.countryId()||worker.city!=source.cityId())continue;
            var company=state.business(supplier.id());
            if(company==null||company.job!=Job.ENGINEER||company.country!=supplier.countryId()
                    ||!company.facility.equals(supplier.id())||!company.employees.contains(worker.id)
                    ||demandDistance(level,state,plan,source,supplier,players)>DEMAND_RADIUS*DEMAND_RADIUS)continue;
            var destination=trip.destination().equals(source.id())?source:supplier;
            if(assignedAt(level,state,plan,worker,lease,destination))return true;
        }
        return false;
    }

    private static boolean assignedAt(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian worker,
                                      Lease lease,InfrastructurePlan.Facility endpoint){
        RepairJob assigned=null;
        for(var job:state.repairs.values())if(worker.id.equals(job.repairWorker)){
            if(assigned!=null)return false;assigned=job;
        }
        var carried=CityRepairProcurement.carriedJob(state,worker);
        var plant=state.plantOperations.get(lease.source());
        if(plant!=null&&plant.worker.equals(worker.id)){
            if(assigned!=null||carried!=null||plant.writing||plant.phase==MunicipalPlantCustody.Phase.HOLD
                    ||!plant.facility.equals(lease.source())
                    ||!plant.supplier.equals(lease.source())&&!plant.supplier.equals(lease.supplier()))return false;
            String target=plant.phase==MunicipalPlantCustody.Phase.PICKUP||plant.phase==MunicipalPlantCustody.Phase.RETURN
                    ?plant.supplier:plant.facility;
            return target.equals(endpoint.id());
        }
        if(MunicipalPlantOperations.assigned(state,worker)||carried!=null&&assigned!=null&&carried!=assigned)return false;
        var job=carried!=null?carried:assigned;
        if(job==null||job.writing||state.repairs.get(job.id)!=job)return false;
        var target=plan.facility(job.facility).orElse(null);
        if(target==null||!target.site().equals(endpoint.site())
                ||!(target.municipalOperatingUtilities()||target.municipalOperatingSupplier()&&target.id().equals(lease.supplier())))return false;
        if(carried!=null){
            var cargo=carried.repairCargo;
            if(!cargo.supplier().equals(lease.source())&&!cargo.supplier().equals(lease.supplier()))return false;
            // The physical approach requires an already settled worker. A
            // paid loaded commute must retain its original endpoint authority
            // before that arrival, without authorizing any inventory action.
            return CityRepairProcurement.carriedDestination(level,state,worker,assigned)==endpoint;
        }
        if(job.bucketReturnPending()){
            var approach=MunicipalBucketReturn.approach(level,state,job,worker);
            return approach!=null&&approach.facility()==endpoint;
        }
        if(job.complete()||CityLifeService.cycle(level.getServer())<=job.observedCycle||!publicOwner(level,state,target))return false;
        var destination=CityRepairProcurement.destination(level,state,job);
        if(destination==null)return false;
        if(destination.facility()==endpoint)return true;
        var approach=CityRepairProcurement.approach(level,state,worker,job);
        return approach!=null&&approach.facility()==endpoint;
    }

    /** A real observed commute can bridge the gap between the original
     * properties before a municipal job exists. Employment, the native ticket
     * and its actual living body must all identify this same engineer. A saved
     * position, pending assignment or unattended body cannot retain a lease. */
    private static double engineerDistance(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,
                                            InfrastructurePlan.Facility supplier,List<ServerPlayer> players){
        var company=state.business(supplier.id());var transport=TransportService.state(level.getServer());
        if(company==null||company.job!=Job.ENGINEER||transport==null)return Double.POSITIVE_INFINITY;
        double nearest=Double.POSITIVE_INFINITY;
        for(var id:company.employees){
            var worker=state.civilian(id);
            if(worker==null||worker.job!=Job.ENGINEER||worker.health<=0||worker.country!=source.countryId()
                    ||worker.city!=source.cityId()||!worker.workplace.equals(supplier.id())||worker.trip==null)continue;
            var ticket=transport.trip(worker.trip);
            if(ticket==null||ticket.terminal()||ticket.actor().kind()!=ActorKind.CIVILIAN||!ticket.actor().id().equals(id)
                    ||!(ticket.origin().equals(source.id())||ticket.origin().equals(supplier.id())
                        ||ticket.destination().equals(source.id())||ticket.destination().equals(supplier.id())))continue;
            var body=CityLifeService.transitBody(level,id);
            if(body==null||body.level()!=level||!body.isAlive()||body.isRemoved()||level.getEntity(id)!=body)continue;
            for(var player:players)nearest=Math.min(nearest,player.distanceToSqr(body));
        }
        return nearest;
    }

    private static Set<Long> chunks(InfrastructurePlan.Facility source,InfrastructurePlan.Facility supplier){
        var chunks=new LinkedHashSet<Long>();
        for(var facility:List.of(source,supplier)){
            var box=facility.footprint();
            // The bound derives from these existing authored dimensions, not
            // from truncating a larger property and partially admitting it.
            if(box.width()!=32||box.depth()!=32)return Set.of();
            for(int x=Math.floorDiv(box.minX()-MARGIN,16);x<=Math.floorDiv(box.maxX()+MARGIN,16);x++)
                for(int z=Math.floorDiv(box.minZ()-MARGIN,16);z<=Math.floorDiv(box.maxZ()+MARGIN,16);z++)
                    chunks.add(ChunkPos.asLong(x,z));
        }
        return chunks.size()<=MAX_CHUNKS_PER_CITY?Set.copyOf(chunks):Set.of();
    }

    /** Called by the existing CityLife owner before its native utility reads.
     * Adding a ticket only requests normal asynchronous chunk work. Admission
     * never claims that the resulting chunks are already entity ticking. */
    static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        requireThread(level.getServer());
        var session=ACTIVE.get(level);
        if(!current(level,state,plan)){
            release(level);return;
        }
        if(session!=null&&(session.state!=state||session.plan!=plan)){
            release(level);session=null;
        }
        long now=level.getGameTime();
        if(now%REFRESH_TICKS!=0||session!=null&&session.refreshed==now)return;
        var players=level.players().stream().filter(player->present(level,player)).toList();
        if(players.isEmpty()){
            release(level);return;
        }
        var candidates=new ArrayList<Candidate>();
        for(var source:plan.allPowerFacilities()){
            if(source.kind()!=FacilityKind.GOVERNMENT||!source.municipalOperatingUtilities()||!publicOwner(level,state,source))continue;
            var supplier=plan.repairSupplierAt(source.site()).orElse(null);
            if(supplier==null||supplier.kind()!=FacilityKind.WORKSHOP||!supplier.municipalOperatingSupplier()
                    ||!supplier.site().equals(source.site())||!publicOwner(level,state,supplier))continue;
            var company=state.business(supplier.id());
            if(company==null||company.job!=Job.ENGINEER||company.country!=supplier.countryId()
                    ||!company.facility.equals(supplier.id()))continue;
            double nearest=demandDistance(level,state,plan,source,supplier,players);
            if(nearest>DEMAND_RADIUS*DEMAND_RADIUS)continue;
            var requested=chunks(source,supplier);
            if(requested.isEmpty()||requested.stream().anyMatch(chunk->!level.getWorldBorder().isWithinBounds(new ChunkPos(chunk))))continue;
            candidates.add(new Candidate(new Lease(source.id(),supplier.id(),requested),nearest));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance).thenComparing(candidate->candidate.lease.source()));
        var selected=new LinkedHashMap<String,Lease>();int requested=0;
        for(var candidate:candidates){
            if(selected.size()>=MAX_CITIES)break;
            var lease=candidate.lease;
            if(requested+lease.chunks().size()>MAX_CHUNKS)continue;
            selected.put(lease.source(),lease);requested+=lease.chunks().size();
        }
        if(selected.isEmpty()){
            release(level);return;
        }
        if(session==null){session=new Session(state,plan);ACTIVE.put(level,session);}
        // Retire old owners before acquiring replacements. Four observed
        // districts are a hard cap; excess demand waits without extra tickets.
        for(var previous:List.copyOf(session.leases.values()))if(!previous.equals(selected.get(previous.source())))remove(level,previous);
        session.leases.clear();session.leases.putAll(selected);session.refreshed=now;
        try{
            for(var lease:session.leases.values())for(long chunk:lease.chunks())
                level.getChunkSource().addRegionTicket(TICKET,new ChunkPos(chunk),TICKET_DISTANCE,lease.source());
        }catch(RuntimeException|Error failure){release(level);throw failure;}
    }
    private static void remove(ServerLevel level,Lease lease){
        for(long chunk:lease.chunks())level.getChunkSource().removeRegionTicket(TICKET,new ChunkPos(chunk),TICKET_DISTANCE,lease.source());
    }
    private static void release(ServerLevel level){
        var session=ACTIVE.remove(level);if(session==null)return;
        for(var lease:session.leases.values())remove(level,lease);
    }
    static void stopped(MinecraftServer server){
        requireThread(server);
        for(var level:List.copyOf(ACTIVE.keySet()))if(level.getServer()==server)release(level);
    }
}
