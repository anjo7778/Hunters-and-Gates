package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Separate road-cell work authority with the original engineer, unpaid
 * material cargo and treasury. No building bounds are extended. */
final class MunicipalRoadRepair {
    private MunicipalRoadRepair(){}
    /** One explicit pre-damage observation. Automatic explosion enrollment is
     * enabled separately after whole native workforce qualification. */
    static RepairJob recordThreatened(ServerLevel level,CityLifeState state,BlockPos target){
        if(state==null||state.reconstructionCommit||state.repairs.size()>=256||!level.getServer().isSameThread()
                ||CityLifeService.state(level.getServer())!=state)return null;
        var permit=MunicipalDistributionServer.roadWorkPermit(level,state,target).orElse(null);if(permit==null)return null;
        var access=MunicipalRoadAccess.capture(level,state,permit);if(access==null)return null;
        var positions=new HashSet<Position>();access.parts.forEach(p->positions.add(p.before().position()));
        positions.add(new Position(target.getX(),target.getY(),target.getZ()));
        for(var old:state.repairs.values())if(!old.complete()&&old.conduitSite!=null){
            if(positions.contains(old.conduitSite.position())||old.roadAccess!=null
                    &&old.roadAccess.parts.stream().anyMatch(p->positions.contains(p.before().position())))return null;
        }
        var job=new RepairJob(UUID.randomUUID(),permit.source(),List.of(MunicipalRoadAccess.record(target,level.getBlockState(target))),
                CityLifeService.cycle(level.getServer()),RepairWork.ROAD_CONDUIT_RESTORE,MunicipalRoadAccess.site(permit));
        job.roadAccess=access;state.repairs.put(job.id,job);changed(level,state);return job;
    }
    static boolean work(RepairJob job){return job!=null&&job.work==RepairWork.ROAD_CONDUIT_RESTORE;}
    static BlockPos point(RepairJob job){var p=job.conduitSite.position();return new BlockPos(p.x(),p.y(),p.z());}
    static boolean valid(ServerLevel level,CityLifeState state,RepairJob job){
        if(!work(job)||job.complete()||job.writing||state.repairs.get(job.id)!=job||job.conduitSite==null
                ||job.roadHeldCargo!=null||!MunicipalDistributionServer.matchesRoadWorksite(level,state,job.conduitSite))return false;
        var source=InfrastructureServer.facility(level,job.facility).orElse(null);var property=state.property(job.facility);
        return source!=null&&source.kind()==FacilityKind.GOVERNMENT&&source.municipalCountryDistribution()
                &&InfrastructureServer.isReady(level,source.id())&&property!=null
                &&property.owner.equals(Owner.publicOwner(source.countryId()))&&!property.locked&&property.renter==null;
    }
    static MunicipalRepairSupply.Required required(ServerLevel level,CityLifeState state,RepairJob job){
        if(!valid(level,state,job))return null;
        var original=CityReconstruction.restore(job.blocks.getFirst());
        if(original==null||!job.conduitSite.material(job.blocks.getFirst().block())||original.hasBlockEntity()||!original.getFluidState().isEmpty())return null;
        var item=original.getBlock().asItem();
        return RepairMaterialPolicy.itemFor(job.blocks.getFirst().block())==null?null:new MunicipalRepairSupply.Required(item,original);
    }
    static boolean needsWork(ServerLevel level,RepairJob job){
        if(!work(job)||job.conduitSite==null||job.roadHeldCargo!=null)return false;var pos=point(job);
        return level.hasChunkAt(pos)&&level.getBlockEntity(pos)==null&&level.getBlockState(pos).isAir();
    }
    static boolean cargo(RepairJob job,Civilian worker){
        var cargo=job.repairCargo;
        return cargo!=null&&cargo.carrier().equals(worker.id)&&worker.id.equals(job.repairWorker)&&cargo.cursor()==0
                &&cargo.item().equals(RepairMaterialPolicy.itemFor(job.blocks.getFirst().block()));
    }
    static boolean present(ServerLevel level,CityLifeState state,RepairJob job,Villager body){
        if(!valid(level,state,job)||body==null||!body.isAlive()||body.isRemoved()||body.isPassenger()||body.level()!=level
                ||level.getEntity(body.getUUID())!=body||!level.isPositionEntityTicking(body.blockPosition()))return false;
        var pos=point(job);
        if(!level.hasChunkAt(pos)||!level.hasChunkAt(body.blockPosition())||!body.onGround()
                ||body.distanceToSqr(Vec3.atCenterOf(pos))>36||!CityRepairCrew.loadedBetween(level,body.blockPosition(),pos))return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(pos),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(pos);
    }
    static boolean navigate(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body){
        if(job.roadAccess!=null)return MunicipalRoadWork.navigate(level,state,job,worker,body);
        if(!valid(level,state,job)||!cargo(job,worker)||worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(job.facility))return false;
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());var target=point(job);
        if(present(level,state,job,body)){body.getNavigation().stop();body.getLookControl().setLookAt(target.getX()+.5,target.getY()+.5,target.getZ()+.5);return true;}
        var candidates=new ArrayList<BlockPos>();
        for(int rise=0;rise<=5;rise++)for(Direction direction:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++){
            var feet=target.relative(direction,distance).above(rise);
            if(Vec3.atBottomCenterOf(feet).distanceToSqr(Vec3.atCenterOf(target))>36
                    ||!CityRepairCrew.loadedBetween(level,feet,target)||!CityLifeService.safeSpawn(level,feet,body))continue;
            var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(feet).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(target))continue;
            candidates.add(feet);
        }
        candidates.sort(Comparator.comparingDouble(pos->body.distanceToSqr(Vec3.atBottomCenterOf(pos))));
        for(var feet:candidates){
            var path=body.getNavigation().createPath(feet,0);
            if(path!=null&&path.canReach()&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(feet)){
                HunterCityTravel.navigateTransit(level,body,feet,.25);return true;
            }
        }
        body.getNavigation().stop();return true;
    }
    static int advance(ServerLevel level,CityLifeState state,RepairJob job){
        if(!valid(level,state,job))return 0;
        return job.roadAccess==null?advanceExposed(level,state,job):MunicipalRoadWork.advance(level,state,job);
    }
    static int advanceExposed(ServerLevel level,CityLifeState state,RepairJob job){
        if(!valid(level,state,job))return 0;
        var pos=point(job);if(!level.hasChunkAt(pos))return 0;
        var original=CityReconstruction.restore(job.blocks.getFirst());if(original==null)return 0;
        if(level.getBlockState(pos).equals(original)&&level.getBlockEntity(pos)==null){
            if(job.repairCargo!=null)return 0; // Return the unpaid original cargo before retiring external work.
            job.cursor=1;CityRepairCrew.release(level,state,job);changed(level,state);return 0;
        }
        if(!needsWork(level,job))return 0;
        var property=state.property(job.facility);var company=CityRepairCrew.provider(level,state,job,property);
        if(company==null)return 0;
        var worker=CityRepairCrew.reserveWorker(level,state,job,property,company);
        if(worker==null)return 0;
        if(!cargo(job,worker)){CityRepairProcurement.request(level,state,job);return 0;}
        var cargo=job.repairCargo;
        long price=RepairMaterialPolicy.price(cargo.item());
        if(!company.facility.equals(cargo.supplier())||!RepairMaterialPolicy.canPay(state.publicBalance(property.country),company.cash,company.totalSales,cargo.item())
                ||company.cash>CityLifeState.MAX_MONEY-price-1)return 0;
        var body=CityLifeService.transitBody(level,worker.id);
        if(worker.trip!=null||!worker.destination.isEmpty()||!worker.location.equals(job.facility)||!present(level,state,job,body))return 0;
        if(!safe(level,pos)||!original.canSurvive(level,pos))return 0;
        long treasury=state.publicBalance(property.country),cash=company.cash,sales=company.totalSales;
        boolean completed=false,refund=true;job.writing=true;
        try{
            try{level.setBlock(pos,original,Block.UPDATE_ALL);}
            catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().debug("Native road maintenance callback at {}",pos,failure);}
            if(level.hasChunkAt(pos)){
                boolean written=level.getBlockState(pos).equals(original)&&level.getBlockEntity(pos)==null;
                completed=written&&SocietyServices.state(level.getServer()).cityLife()==state&&state.repairs.get(job.id)==job
                        &&state.property(job.facility)==property&&property.owner.equals(Owner.publicOwner(property.country))&&!property.locked&&property.renter==null
                        &&state.business(company.facility)==company&&state.publicBalance(property.country)==treasury&&company.cash==cash&&company.totalSales==sales;
                refund=!written&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null;
            }else refund=false;
            if(completed){
                state.publicFunds.put(property.country,state.publicBalance(property.country)-price-1);
                company.cash+=price+1;company.totalSales+=price;job.repairCargo=null;
                if(job.roadAccess==null){job.cursor=1;job.restored=1;}
                else{job.roadAccess.placed=true;job.roadAccess.settledMaterial=cargo;}
            }else if(!refund){job.repairCargo=null;job.roadHeldCargo=cargo;}
        }finally{job.writing=false;changed(level,state);}
        if(completed&&job.roadAccess==null)CityRepairCrew.release(level,state,job);
        return completed?1:0;
    }
    private static boolean safe(ServerLevel level,BlockPos pos){
        if(!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos)||TrainingService.blocksAt(level,pos)
                ||TournamentService.protectedBlock(level,pos))return false;
        for(int x:new int[]{-2,0,2})for(int z:new int[]{-2,0,2})if(!level.hasChunkAt(pos.offset(x,0,z)))return false;
        return level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null
                &&level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
}
