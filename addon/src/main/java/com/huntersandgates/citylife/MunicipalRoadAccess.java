package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Pre-damage native access snapshot and strict cold geometry rebind. This
 * never infers missing original cover, loads terrain or creates an item. */
final class MunicipalRoadAccess {
    private MunicipalRoadAccess(){}
    static RepairBlock record(BlockPos position,BlockState state){
        var properties=new TreeMap<String,String>();
        state.getValues().forEach((property,value)->properties.put(property.getName(),value(property,value)));
        return new RepairBlock(new Position(position.getX(),position.getY(),position.getZ()),
                BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),properties);
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String value(Property property,Comparable value){return property.getName(value);}
    static MunicipalRoadWorkAuthority.Permit permit(ConduitRepairSite site){
        var p=site.position();return new MunicipalRoadWorkAuthority.Permit(site.infrastructure(),site.roads(),site.geometry(),
                site.country(),site.fragment(),site.source(),new BlockPos(p.x(),p.y(),p.z()),MunicipalConduitGeometry.Channel.valueOf(site.channel()));
    }
    static ConduitRepairSite site(MunicipalRoadWorkAuthority.Permit permit){
        var p=permit.position();return new ConduitRepairSite(permit.infrastructure(),permit.roads(),permit.geometry(),permit.country(),
                permit.fragment(),permit.source(),new Position(p.getX(),p.getY(),p.getZ()),permit.channel().name());
    }
    static boolean proved(ServerLevel level,String roads,BlockPos p){
        var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return chunk!=null&&chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                &&roads.equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF));
    }
    static MunicipalRoadAccessState capture(ServerLevel level,CityLifeState state,MunicipalRoadWorkAuthority.Permit permit){
        if(!level.getServer().isSameThread()||MunicipalDistributionServer.roadWorkPermit(level,state,permit.position()).filter(permit::equals).isEmpty())return null;
        return captureCurrentCover(level,state,permit);
    }
    /** Existing recorded original target authority survives the fault; only
     * the now-loaded cover/floor are inspected here, without generating any
     * missing before-image or requiring the target to be intact again. */
    static MunicipalRoadAccessState captureRecorded(ServerLevel level,CityLifeState state,RepairJob job){
        if(!level.getServer().isSameThread()||CityLifeService.state(level.getServer())!=state||state.repairs.get(job.id)!=job
                ||job.roadDeferred==null||job.conduitSite==null||!MunicipalDistributionServer.matchesRoadWorksite(level,state,job.conduitSite))return null;
        var target=MunicipalRoadRepair.point(job);if(!proved(level,job.conduitSite.roads(),target)||level.getBlockEntity(target)!=null)return null;
        var original=CityReconstruction.restore(job.blocks.getFirst());var actual=level.getBlockState(target);
        if(original==null||!actual.isAir()&&!actual.equals(original))return null;
        return captureCurrentCover(level,state,permit(job.conduitSite));
    }
    private static MunicipalRoadAccessState captureCurrentCover(ServerLevel level,CityLifeState state,MunicipalRoadWorkAuthority.Permit permit){
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);var roads=MunicipalDistributionServer.roadPlanFor(level,state).orElse(null);
        if(infrastructure==null||roads==null)return null;
        for(var plan:MunicipalRoadAccessPlan.repairCandidates(permit,infrastructure,roads)){
            var parts=new ArrayList<MunicipalRoadAccessState.Part>();boolean allowed=true;
            for(var floor:plan.floors()){
                if(!proved(level,permit.roads(),floor)||!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP)
                        ||!level.getBlockState(floor).getFluidState().isEmpty()||level.getBlockEntity(floor)!=null){allowed=false;break;}
            }
            if(!allowed)continue;
            for(var position:plan.excavation()){
                if(!proved(level,permit.roads(),position)||!level.getWorldBorder().isWithinBounds(position)
                        ||TrainingService.blocksAt(level,position)||com.huntersandgates.tournament.TournamentService.protectedBlock(level,position)
                        ||level.getBlockEntity(position)!=null){allowed=false;break;}
                var before=level.getBlockState(position);
                if(before.isAir()){
                    var column=roads.surface(position.getX(),position.getZ()).orElse(null);
                    // A current road gap is not an original air-valued cover
                    // obligation. Retain the target claim until native cover
                    // can actually be inspected; never infer future pavement.
                    if(column!=null&&position.getY()==column.floorY()){allowed=false;break;}
                    var empty=record(position,before);parts.add(new MunicipalRoadAccessState.Part(empty,empty,"",0));continue;
                }
                var cover=MunicipalRoadCoverPolicy.expected(before);
                if(cover==null||!before.isCollisionShapeFullBlock(level,position)){allowed=false;break;}
                parts.add(new MunicipalRoadAccessState.Part(record(position,before),record(position,cover.replacement()),
                        BuiltInRegistries.ITEM.getKey(cover.replacement().getBlock().asItem()).toString(),cover.items()));
            }
            if(allowed)return new MunicipalRoadAccessState(plan.fingerprint(),plan.direction().name(),parts);
        }
        return null;
    }
    static MunicipalRoadAccessPlan.Plan geometry(ServerLevel level,CityLifeState state,RepairJob job){
        if(job==null||job.roadAccess==null||job.conduitSite==null||!MunicipalDistributionServer.matchesRoadWorksite(level,state,job.conduitSite))return null;
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);var roads=MunicipalDistributionServer.roadPlanFor(level,state).orElse(null);
        if(infrastructure==null||roads==null)return null;
        var saved=job.roadAccess;
        for(var plan:MunicipalRoadAccessPlan.compatibleCandidates(permit(job.conduitSite),infrastructure,roads)){
            if(!plan.fingerprint().equals(saved.plan)||!plan.direction().name().equals(saved.direction)||plan.excavation().size()!=saved.parts.size())continue;
            boolean exact=true;for(int index=0;index<saved.parts.size();index++){
                var p=saved.parts.get(index).before().position();
                if(!plan.excavation().get(index).equals(new BlockPos(p.x(),p.y(),p.z()))){exact=false;break;}
            }
            if(exact){
                for(var floor:plan.floors())if(!proved(level,job.conduitSite.roads(),floor)
                        ||!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP)
                        ||!level.getBlockState(floor).getFluidState().isEmpty()||level.getBlockEntity(floor)!=null){exact=false;break;}
                if(exact)return plan;
            }
        }
        return null;
    }
}
