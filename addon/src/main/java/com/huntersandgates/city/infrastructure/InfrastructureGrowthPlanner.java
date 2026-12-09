package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.WorldCityServer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Bounded read-only admission on already loaded land beside the existing
 * native road. It neither builds a route nor excavates or clears a block. */
public final class InfrastructureGrowthPlanner {
    public static final int MAX_ANCHORS=4,MAX_ROAD_VISITS=2_048,MAX_NATIVE_CANDIDATES=4;
    private static final List<Direction> DIRECTIONS=List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST);
    private InfrastructureGrowthPlanner(){}
    public record SearchResult(Optional<InfrastructurePlan.GrowthReservation> reservation,int nextCursor){}

    public static Optional<InfrastructurePlan.GrowthReservation> findLoaded(ServerLevel level,InfrastructurePlan plan,
                                                                          SiteKey site,FacilityKind kind){
        return searchLoaded(level,plan,site,kind,0).reservation();
    }
    public static SearchResult searchLoaded(ServerLevel level,InfrastructurePlan plan,SiteKey site,FacilityKind kind,int cursor){
        if(cursor<0||cursor>=MAX_ANCHORS*InfrastructurePlan.MAX_CANDIDATES)throw new IllegalArgumentException("Invalid growth search cursor");
        if(!level.getServer().isSameThread()||kind!=FacilityKind.SHOP&&kind!=FacilityKind.HOUSE
                ||plan.growthReservations().size()>=InfrastructurePlan.MAX_GROWTH_LOTS
                ||plan.growthReservations().stream().filter(r->r.facility().site().equals(site)).count()>=InfrastructurePlan.MAX_GROWTH_LOTS_PER_SITE)
            return new SearchResult(Optional.empty(),cursor);
        var supplier=plan.repairSupplier(site).filter(InfrastructurePlan.Facility::municipalConstructionWorkshop).orElse(null);
        var road=RoadConstructionServer.planFor(level).orElse(null);var state=CityLifeService.state(level.getServer());
        if(supplier==null||road==null||state==null||!plan.fingerprint().equals(state.infrastructureFingerprint())
                ||!publicAnchor(level,state,supplier))return new SearchResult(Optional.empty(),cursor);
        int ordinal=kind==FacilityKind.HOUSE?2:1;String prefix="f/"+site.countryId()+"/"+site.cityId()+"/"+kind.name().toLowerCase(Locale.ROOT)+"/";
        while(plan.facility(prefix+ordinal).isPresent())ordinal++;
        if(ordinal>9)return new SearchResult(Optional.empty(),cursor);String id=prefix+ordinal;
        var anchors=plan.bySite(site).stream().filter(f->publicAnchor(level,state,f))
                .sorted(Comparator.comparing((InfrastructurePlan.Facility f)->!f.id().equals(supplier.id())).thenComparing(InfrastructurePlan.Facility::id))
                .limit(MAX_ANCHORS).toList();
        if(anchors.isEmpty())return new SearchResult(Optional.empty(),cursor);
        int anchorIndex=Math.floorMod(cursor/InfrastructurePlan.MAX_CANDIDATES,anchors.size());
        int start=cursor%InfrastructurePlan.MAX_CANDIDATES;
        var candidates=new ArrayList<InfrastructurePlan.GrowthReservation>();
        Set<String> seen=new HashSet<>();
        var anchor=anchors.get(anchorIndex);
        {
            var frontage=loadedRoads(level,anchor,null,MAX_ROAD_VISITS);
            for(var point:frontage.points())for(var facing:DIRECTIONS){
                if(candidates.size()>=InfrastructurePlan.MAX_CANDIDATES)break;
                var column=road.surface(point.getX(),point.getZ()).orElse(null);
                if(column==null||column.slab())continue;
                int y=column.floorY()+1;
                var entrance=new BlockPos(point.getX()-2*facing.getStepX(),y+1,point.getZ()-2*facing.getStepZ());
                if(road.surface(entrance.getX(),entrance.getZ()).isPresent())continue;
                int x=facing==Direction.EAST?entrance.getX()-15:facing==Direction.WEST?entrance.getX():minimumForCenter(entrance.getX());
                int z=facing==Direction.SOUTH?entrance.getZ()-15:facing==Direction.NORTH?entrance.getZ():minimumForCenter(entrance.getZ());
                if(!seen.add(x+":"+z+":"+facing))continue;
                var box=new InfrastructurePlan.Footprint(x,z,x+15,z+15);
                var facility=new InfrastructurePlan.Facility(id,site,kind,box,y,facing,InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,y));
                var reservation=new InfrastructurePlan.GrowthReservation(facility,supplier.id(),anchor.id(),new BlockPos(point.getX(),y,point.getZ()),road.fingerprint());
                if(!geometryAvailable(level,plan,road,reservation))continue;
                candidates.add(reservation);
            }
        }
        int end=Math.min(candidates.size(),start+MAX_NATIVE_CANDIDATES);
        int next=end>=candidates.size()?(anchorIndex+1)%anchors.size()*InfrastructurePlan.MAX_CANDIDATES
                :anchorIndex*InfrastructurePlan.MAX_CANDIDATES+end;
        for(int i=start;i<end;i++)if(clearLoadedLand(level,candidates.get(i).facility()))return new SearchResult(Optional.of(candidates.get(i)),next);
        return new SearchResult(Optional.empty(),next);
    }

    /** Invert the original 16-cell entrance midpoint. Its integer division
     * truncates toward zero, so a negative centre has eight cells before it.
     * Keep original facility entrances and their saved geometry unchanged. */
    private static int minimumForCenter(int center){return center-(center<0?8:7);}

    /** Recheck immediately before appending the durable reservation. */
    public static boolean admissible(ServerLevel level,InfrastructurePlan plan,InfrastructurePlan.GrowthReservation reservation){
        if(!level.getServer().isSameThread())return false;
        var road=RoadConstructionServer.planFor(level).orElse(null);var state=CityLifeService.state(level.getServer());
        var anchor=plan.facility(reservation.anchor()).orElse(null);var supplier=plan.repairSupplier(reservation.facility().site()).orElse(null);
        if(road==null||state==null||!plan.fingerprint().equals(state.infrastructureFingerprint())||anchor==null||supplier==null
                ||!supplier.id().equals(reservation.supplier())||!supplier.municipalConstructionWorkshop()
                ||!publicAnchor(level,state,supplier)||!publicAnchor(level,state,anchor)
                ||!geometryAvailable(level,plan,road,reservation)||!clearLoadedLand(level,reservation.facility()))return false;
        return loadedRoads(level,anchor,reservation.frontage(),MAX_ROAD_VISITS).reached();
    }

    /** Growth never advertises an installed route from a saved geometry hint.
     * Native travel remains responsible for the worker's actual journey. */
    public static boolean accessReady(ServerLevel level,InfrastructurePlan.GrowthReservation reservation){
        if(!level.getServer().isSameThread())return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);var road=RoadConstructionServer.planFor(level).orElse(null);
        var state=CityLifeService.state(level.getServer());
        var anchor=plan==null?null:plan.facility(reservation.anchor()).orElse(null);
        return road!=null&&road.fingerprint().equals(reservation.roadFingerprint())&&state!=null&&anchor!=null
                &&publicAnchor(level,state,anchor)&&loadedRoads(level,anchor,reservation.frontage(),MAX_ROAD_VISITS).reached();
    }

    /** Ordered native walking cells for the existing transport owner. No
     * vehicle endpoint, route receipt or arrival is created here. The final
     * one-block walk-up must already have its actual funded foundation. */
    public static Optional<List<BlockPos>> pedestrianPath(ServerLevel level,InfrastructurePlan.GrowthReservation reservation){
        if(!level.getServer().isSameThread())return Optional.empty();
        var plan=InfrastructureServer.planFor(level).orElse(null);var road=RoadConstructionServer.planFor(level).orElse(null);
        var state=CityLifeService.state(level.getServer());var anchor=plan==null?null:plan.facility(reservation.anchor()).orElse(null);
        if(plan==null||road==null||state==null||anchor==null||!plan.fingerprint().equals(state.infrastructureFingerprint())
                ||plan.growthReservation(reservation.facility().id()).filter(reservation::equals).isEmpty()
                ||!road.fingerprint().equals(reservation.roadFingerprint())||!publicAnchor(level,state,anchor))return Optional.empty();
        var observed=loadedRoads(level,anchor,reservation.frontage(),MAX_ROAD_VISITS);if(!observed.reached())return Optional.empty();
        var result=new ArrayList<BlockPos>();
        for(int distance=0;distance<2;distance++){
            var p=anchor.entrance().relative(anchor.facing(),distance);var column=road.surface(p.getX(),p.getZ()).orElse(null);
            if(column==null||!roadLoaded(level,p.getX(),p.getZ()))return Optional.empty();
            append(result,new BlockPos(p.getX(),column.floorY()+1,p.getZ()));
        }
        for(var p:observed.path()){
            var column=road.surface(p.getX(),p.getZ()).orElse(null);if(column==null)return Optional.empty();
            append(result,new BlockPos(p.getX(),column.floorY()+1,p.getZ()));
        }
        var entrance=reservation.facility().entrance();var shoulder=entrance.relative(reservation.facility().facing());
        var column=road.surface(shoulder.getX(),shoulder.getZ()).orElse(null);
        var chunk=level.getChunkSource().getChunkNow(shoulder.getX()>>4,shoulder.getZ()>>4);
        if(column==null||chunk==null||RoadConstructionServer.checkpointFor(level).filter(saved->saved.completed(shoulder.getX()>>4,shoulder.getZ()>>4)).isEmpty()
                ||!chunk.hasData(RoadConstructionServer.CHUNK_PROOF)||!road.fingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF))
                ||!com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(chunk,shoulder.getX(),shoulder.getZ(),column)
                ||!level.hasChunkAt(entrance)||!level.getBlockState(entrance.below()).isFaceSturdy(level,entrance.below(),Direction.UP)
                ||!level.getBlockState(entrance.below()).getFluidState().isEmpty()
                ||!level.noCollision(new AABB(entrance.getX()+.2,entrance.getY(),entrance.getZ()+.2,entrance.getX()+.8,entrance.getY()+1.95,entrance.getZ()+.8))
                ||!level.getBlockState(entrance).getFluidState().isEmpty()||!level.getBlockState(entrance.above()).getFluidState().isEmpty())return Optional.empty();
        append(result,new BlockPos(shoulder.getX(),column.floorY()+1,shoulder.getZ()));append(result,entrance);
        return result.size()>192?Optional.empty():Optional.of(List.copyOf(result));
    }
    private static void append(List<BlockPos> path,BlockPos p){if(path.isEmpty()||!path.getLast().equals(p))path.add(p.immutable());}

    private static boolean publicAnchor(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility){
        var property=state.property(facility.id());
        return property!=null&&!property.locked()&&property.renter()==null
                &&property.owner().equals(CityLifeState.Owner.publicOwner(facility.countryId()))&&InfrastructureServer.isReady(level,facility.id());
    }

    private static boolean geometryAvailable(ServerLevel level,InfrastructurePlan plan,RoadConstructionPlan road,
                                             InfrastructurePlan.GrowthReservation reservation){
        var f=reservation.facility();var box=f.footprint();
        if(!road.fingerprint().equals(reservation.roadFingerprint())||plan.facility(f.id()).isPresent()
                ||f.minimumY()<=level.getMinBuildHeight()||f.maximumY()>=level.getMaxBuildHeight())return false;
        var anchor=plan.facility(reservation.anchor()).orElse(null);
        if(anchor==null||!anchor.site().equals(f.site())||anchor.entrance().distSqr(f.entrance())>96*96)return false;
        var countries=CountryServer.data(level.getServer());if(!countries.healthy())return false;
        var country=countries.state().countries().stream().filter(c->c.id()==f.countryId()).findFirst().orElse(null);
        if(country==null||!country.bounds().contains(box.minX(),box.minZ())||!country.bounds().contains(box.maxX(),box.maxZ()))return false;
        var cities=WorldCityServer.planFor(level).orElse(null);
        if(cities==null||cities.sites().stream().anyMatch(city->box.minX()<=city.maxChunkX()*16+23&&box.maxX()>=city.minChunkX()*16-8
                &&box.minZ()<=city.maxChunkZ()*16+23&&box.maxZ()>=city.minChunkZ()*16-8))return false;
        if(plan.facilities().stream().anyMatch(other->other.footprint().intersects(box,other.kind()==FacilityKind.PORT?128:2)))return false;
        var frontage=road.surface(reservation.frontage().getX(),reservation.frontage().getZ()).orElse(null);
        if(frontage==null||frontage.slab()||frontage.floorY()+1!=f.groundY()
                ||!roadLoaded(level,reservation.frontage().getX(),reservation.frontage().getZ()))return false;
        // The one-block shoulder is already part of the same actual roadway.
        var shoulder=f.entrance().relative(f.facing()).below();var shoulderColumn=road.surface(shoulder.getX(),shoulder.getZ()).orElse(null);
        var shoulderChunk=level.getChunkSource().getChunkNow(shoulder.getX()>>4,shoulder.getZ()>>4);
        if(shoulderColumn==null||shoulderColumn.slab()||shoulderColumn.floorY()+1!=f.groundY()||shoulderChunk==null
                ||RoadConstructionServer.checkpointFor(level).filter(saved->saved.completed(shoulder.getX()>>4,shoulder.getZ()>>4)).isEmpty()
                ||!shoulderChunk.hasData(RoadConstructionServer.CHUNK_PROOF)||!road.fingerprint().equals(shoulderChunk.getData(RoadConstructionServer.CHUNK_PROOF))
                ||!com.huntersandgates.transport.roads.RoadConstruction.traversableColumn(shoulderChunk,shoulder.getX(),shoulder.getZ(),shoulderColumn))return false;
        for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++)if(road.surface(x,z).isPresent())return false;
        return true;
    }

    /** A shallow foundation sits above unmodified full native soil. No tree,
     * furnished room, player block, fluid or occupied cell is cleared. */
    public static boolean clearLoadedLand(ServerLevel level,InfrastructurePlan.Facility f){
        if(!f.municipalExpansionLot())return false;var box=f.footprint();
        if(!level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(box.minX(),f.minimumY(),box.minZ(),box.maxX()+1,f.maximumY()+1,box.maxZ()+1),
                entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())return false;
        for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++){
            var support=new BlockPos(x,f.groundY()-1,z);
            if(!level.hasChunkAt(support)||!level.getWorldBorder().isWithinBounds(support)||!nativeSoil(level,support))return false;
            for(int y=f.minimumY();y<=f.maximumY();y++){
                var p=new BlockPos(x,y,z);
                if(!level.getBlockState(p).isAir()||level.getBlockEntity(p)!=null
                        ||com.huntersandgates.citylife.TrainingService.blocksAt(level,p)
                        ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,p))return false;
            }
        }
        return true;
    }
    public static boolean nativeSoil(ServerLevel level,BlockPos p){
        if(!level.hasChunkAt(p)||level.getBlockEntity(p)!=null)return false;var block=level.getBlockState(p);
        return (block.is(Blocks.GRASS_BLOCK)||block.is(Blocks.DIRT)||block.is(Blocks.COARSE_DIRT)||block.is(Blocks.ROOTED_DIRT)
                ||block.is(Blocks.PODZOL)||block.is(Blocks.MYCELIUM))
                &&block.isFaceSturdy(level,p,Direction.UP)&&block.getFluidState().isEmpty();
    }

    private record LoadedRoads(List<BlockPos> points,int visits,boolean reached,List<BlockPos> path){}
    private static boolean roadLoaded(ServerLevel level,int x,int z){
        return RoadConstructionServer.checkpointFor(level).filter(saved->saved.completed(x>>4,z>>4)).isPresent()
                &&RoadConstructionServer.traversableLoaded(level,x,z);
    }
    private static LoadedRoads loadedRoads(ServerLevel level,InfrastructurePlan.Facility anchor,BlockPos destination,int budget){
        var start=anchor.entrance().relative(anchor.facing(),2);var queue=new ArrayDeque<BlockPos>();var seen=new HashSet<Long>();var found=new ArrayList<BlockPos>();
        var previous=new HashMap<Long,BlockPos>();
        if(!roadLoaded(level,start.getX(),start.getZ()))return new LoadedRoads(List.of(),1,false,List.of());
        queue.add(start);seen.add(InfrastructurePlan.chunkKey(start.getX(),start.getZ()));int visited=0;
        while(!queue.isEmpty()&&visited<budget){
            var p=queue.removeFirst();visited++;
            if(destination!=null&&p.getX()==destination.getX()&&p.getZ()==destination.getZ()){
                var path=new ArrayList<BlockPos>();BlockPos at=p;
                while(at!=null){path.add(at);at=previous.get(InfrastructurePlan.chunkKey(at.getX(),at.getZ()));}
                java.util.Collections.reverse(path);return new LoadedRoads(List.copyOf(found),visited,true,List.copyOf(path));
            }
            found.add(p);
            for(var direction:DIRECTIONS){
                var next=p.relative(direction);long key=InfrastructurePlan.chunkKey(next.getX(),next.getZ());
                if(seen.size()>=MAX_ROAD_VISITS*4||seen.contains(key)||(long)(next.getX()-start.getX())*(next.getX()-start.getX())
                        +(long)(next.getZ()-start.getZ())*(next.getZ()-start.getZ())>96*96)continue;
                seen.add(key);if(roadLoaded(level,next.getX(),next.getZ())){previous.put(key,p);queue.add(next);}
            }
        }
        return new LoadedRoads(List.copyOf(found),visited,false,List.of());
    }
}
