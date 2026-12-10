package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Exact original commissioned cells, using the existing repair job, physical
 * carrier and bounded scheduler. Owner furnishings outside a recorded unit
 * are neither inspected as damage nor rewritten. */
final class CityOriginalRepair {
    static final int ROAD_WALK_RADIUS=96;
    record Cell(BlockPos position,BlockState state){}
    record Target(InfrastructurePlan.Facility facility,BlockPos position,BlockState original,
                  MunicipalRepairSupply.Required required,List<Cell> cells){
        Target{cells=List.copyOf(cells);}
    }
    record Progress(int inspected,int written){}
    record RoadObservation(InfrastructurePlan.Facility source,RoadConstructionServer.OriginalSurface proof){}
    enum Check { READY, COMPLETE, UNLOADED, FOREIGN, OCCUPIED, SUPPORT, UNSAFE }
    private CityOriginalRepair(){}
    static boolean managed(RepairJob job){return CityPropertyRepairFunding.managed(job);}
    static boolean commissioned(CityLifeState state,InfrastructurePlan.Facility facility){
        if(facility==null||!facility.municipalDevelopmentLot())return false;
        var project=state.development(facility.id());
        return project!=null&&project.commissioned&&project.cursor==project.steps&&project.escrow==0
                &&project.repairIndex<0&&project.cargoCount==0&&state.property(facility.id())!=null;
    }
    static RoadObservation roadObservation(ServerLevel level,CityLifeState state,InfrastructurePlan plan,BlockPos position){
        // At most the existing 288 cohort suppliers; no world or path survey.
        for(var source:plan.repairSuppliers().stream()
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList()){
            if(position.distSqr(source.entrance())>ROAD_WALK_RADIUS*ROAD_WALK_RADIUS||!InfrastructureServer.isReady(level,source.id()))continue;
            var property=state.property(source.id());
            if(property==null||!property.owner.equals(Owner.publicOwner(source.countryId()))||property.locked||property.renter!=null)continue;
            var proof=RoadConstructionServer.originalSurface(level,position,source.id()).orElse(null);
            if(proof!=null&&proof.country()==source.countryId()&&proof.city()==source.cityId()
                    &&proof.state().equals(level.getBlockState(position))&&required(proof.state())!=null)return new RoadObservation(source,proof);
        }
        return null;
    }
    private static boolean inside(InfrastructurePlan.Facility facility,BlockPos position){
        return facility.footprint().contains(position.getX(),position.getZ())
                &&position.getY()>=facility.minimumY()&&position.getY()<=facility.maximumY();
    }
    static BlockPos canonical(BlockPos position,BlockState state){
        if(state.getBlock() instanceof DoorBlock&&state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)return position.below();
        if(state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD)return position.relative(state.getValue(BedBlock.FACING).getOpposite());
        return position;
    }
    private static boolean knownEntity(BlockState state){
        return state.getBlock() instanceof BedBlock||state.is(Blocks.BARREL)||state.is(Blocks.LECTERN)
                ||state.is(Blocks.FURNACE)||state.is(Blocks.SMOKER);
    }
    private static boolean ordinaryEntity(ServerLevel level,BlockPos position,BlockState expected,boolean empty){
        var entity=level.getBlockEntity(position);
        if(!expected.hasBlockEntity())return entity==null;
        if(!knownEntity(expected)||entity==null||entity.isRemoved())return false;
        var type=expected.getBlock() instanceof BedBlock?BlockEntityType.BED:expected.is(Blocks.BARREL)?BlockEntityType.BARREL
                :expected.is(Blocks.LECTERN)?BlockEntityType.LECTERN:expected.is(Blocks.FURNACE)?BlockEntityType.FURNACE:BlockEntityType.SMOKER;
        if(entity.getType()!=type)return false;
        var tag=entity.saveWithoutMetadata(level.registryAccess());
        return !tag.contains("LootTable")&&!tag.contains("LootTableSeed")&&!tag.contains("CustomName")&&tag.getString("Lock").isEmpty()
                &&(!empty||!(entity instanceof Container container)||container.isEmpty());
    }
    /** A named/loot-backed replacement container and a differently oriented
     * owner block never become an automatic reconstruction order. */
    static BlockState observed(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,BlockPos position,BlockState actual){
        if(!commissioned(state,facility)||!InfrastructureServer.isReady(level,facility.id())||!inside(facility,position)
                ||actual.isAir()||!actual.getFluidState().isEmpty())return null;
        var expected=ModernFacilityTemplates.block(facility,position.getX(),position.getY(),position.getZ());
        if(expected==null||expected.isAir()||!DevelopmentBlueprint.matchesInstalled(actual,expected)
                ||!ordinaryEntity(level,position,actual,false))return null;
        // Retain an actually observed copper variant. Other activation and
        // connection state is reconstructed from the exact original template.
        var original=actual.getBlock()==expected.getBlock()?expected:actual;
        var canonical=canonical(position,original);
        if(!canonical.equals(position)){
            original=ModernFacilityTemplates.block(facility,canonical.getX(),canonical.getY(),canonical.getZ());
            if(original==null||!level.hasChunkAt(canonical)||!DevelopmentBlueprint.matchesInstalled(level.getBlockState(canonical),original)
                    ||!ordinaryEntity(level,canonical,original,false))return null;
        }
        return required(original)==null?null:original;
    }
    static MunicipalRepairSupply.Required required(BlockState original){
        if(original==null||original.isAir()||!original.getFluidState().isEmpty()||original.hasBlockEntity()&&!knownEntity(original))return null;
        if(original.is(Blocks.WATER_CAULDRON))return new MunicipalRepairSupply.Required(Items.CAULDRON,Blocks.CAULDRON.defaultBlockState());
        if(original.getBlock() instanceof SlabBlock&&original.getValue(SlabBlock.TYPE)==SlabType.DOUBLE)return null;
        var item=original.getBlock().asItem();String id=BuiltInRegistries.ITEM.getKey(item).toString();
        // Provider-specific layered blocks have no implicit one-item repair.
        if(!(item instanceof BlockItem blockItem)||blockItem.getBlock()!=original.getBlock()
                ||CityPropertyRepairFunding.materialPrice(id)<=0)return null;
        return new MunicipalRepairSupply.Required(item,original);
    }
    static Target at(ServerLevel level,CityLifeState state,RepairJob job){return at(level,state,job,job.cursor);}
    static Target at(ServerLevel level,CityLifeState state,RepairJob job,int index){
        if(!managed(job)||job.work!=RepairWork.RESTORE_BLOCK||index<0||index>=job.blocks.size()||job.supportState())return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var facility=plan.facility(job.facility).orElse(null);if(facility==null||!InfrastructureServer.isReady(level,facility.id()))return null;
        var record=job.blocks.get(index);var p=record.position();var position=new BlockPos(p.x(),p.y(),p.z());
        var original=CityReconstruction.restore(record);var required=required(original);if(required==null)return null;
        if(job.roadTarget!=null){
            var proof=RoadConstructionServer.originalSurface(level,position,job.facility).orElse(null);
            if(job.funding!=null||proof==null||!proof.fingerprint().equals(job.roadTarget.fingerprint())
                    ||!proof.palette().equals(job.roadTarget.palette())||proof.country()!=job.roadTarget.country()||proof.city()!=job.roadTarget.city()
                    ||facility.countryId()!=proof.country()||facility.cityId()!=proof.city()
                    ||plan.repairSupplier(facility.site()).filter(f->f.id().equals(facility.id())).isEmpty()
                    ||position.distSqr(facility.entrance())>ROAD_WALK_RADIUS*ROAD_WALK_RADIUS||!proof.state().equals(original))return null;
            return new Target(facility,position,original,required,List.of(new Cell(position,required.replacement())));
        }
        if(job.funding==null||!commissioned(state,facility)||!inside(facility,position))return null;
        if(job.upgradePolicy!=null)return CityBuildingUpgrade.target(level,state,facility,job,position,original);
        var expected=ModernFacilityTemplates.block(facility,position.getX(),position.getY(),position.getZ());
        if(expected==null||expected.isAir()||!DevelopmentBlueprint.matchesInstalled(original,expected)
                ||!canonical(position,original).equals(position))return null;
        var cells=new ArrayList<Cell>();cells.add(new Cell(position,required.replacement()));
        if(original.getBlock() instanceof DoorBlock||original.getBlock() instanceof BedBlock){
            var other=original.getBlock() instanceof DoorBlock?position.above():position.relative(original.getValue(BedBlock.FACING));
            if(!inside(facility,other))return null;
            var second=ModernFacilityTemplates.block(facility,other.getX(),other.getY(),other.getZ());
            if(second==null||!second.is(original.getBlock()))return null;
            cells.add(new Cell(other,second));
        }
        return new Target(facility,position,original,required,cells);
    }
    static Check inspect(ServerLevel level,Target target){
        if(target==null)return Check.UNSAFE;int missing=0;
        for(var cell:target.cells()){
            var position=cell.position();
            if(!level.hasChunkAt(position))return Check.UNLOADED;
            if(!level.getWorldBorder().isWithinBounds(position)||level.isOutsideBuildHeight(position)
                    ||TrainingService.blocksAt(level,position)||TournamentService.protectedBlock(level,position))return Check.UNSAFE;
            for(int x:new int[]{-2,0,2})for(int z:new int[]{-2,0,2})if(!level.hasChunkAt(position.offset(x,0,z)))return Check.UNLOADED;
            var actual=level.getBlockState(position);
            if(actual.isAir()){
                if(level.getBlockEntity(position)!=null)return Check.FOREIGN;missing++;
            }else if(!DevelopmentBlueprint.matches(actual,cell.state())||!ordinaryEntity(level,position,cell.state(),false))return Check.FOREIGN;
            if(!level.getEntities((Entity)null,new AABB(position),entity->entity instanceof LivingEntity||entity.canBeCollidedWith()).isEmpty())return Check.OCCUPIED;
        }
        if(missing==0)return Check.COMPLETE;
        // A complete single-cell replacement is never consumed as input.
        // Compatible original two-cell counterparts remain untouched.
        for(var cell:target.cells()){
            boolean upper=cell.state().getBlock() instanceof DoorBlock&&cell.state().getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER;
            if(!upper&&!cell.state().canSurvive(level,cell.position()))return Check.SUPPORT;
        }
        return Check.READY;
    }
    static boolean needed(ServerLevel level,Target target){
        var check=inspect(level,target);return check==Check.READY||check==Check.OCCUPIED||check==Check.SUPPORT||check==Check.UNLOADED;
    }
    static boolean authorized(ServerLevel level,CityLifeState state,RepairJob job){
        return CityPropertyRepairFunding.authorized(state,job)&&at(level,state,job)!=null;
    }
    static Progress advance(ServerLevel level,CityLifeState state,RepairJob job,long cycle,int budget){
        if(budget<=0)return new Progress(0,0);
        if(!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null)))return new Progress(1,0);
        if(CityRepairProcurement.hasConstructionWork(state,job))return new Progress(1,0);
        if(job.repairPayment!=null){
            // A callback save proves that the finite input left cargo, but
            // not which later native changes were made by this exact attempt.
            CityPropertyRepairFunding.settle(state,job,false);return new Progress(1,0);
        }
        if(!authorized(level,state,job)){
            CityPropertyRepairFunding.refundHeld(state,job);CityRepairCrew.release(level,state,job);
            CityBuildingUpgrade.retireIfEmpty(state,job);return new Progress(1,0);
        }
        var target=at(level,state,job);var check=inspect(level,target);
        if(check==Check.COMPLETE){
            if(job.repairCargo!=null){CityPropertyRepairFunding.refundHeld(state,job);CityRepairCrew.release(level,state,job);}
            else{job.cursor++;state.changed();if(job.complete())CityRepairCrew.release(level,state,job);}
            return new Progress(1,0);
        }
        if(check!=Check.READY){
            if(check==Check.FOREIGN||check==Check.UNSAFE){
                CityPropertyRepairFunding.refundHeld(state,job);CityRepairCrew.release(level,state,job);
                CityBuildingUpgrade.retireIfEmpty(state,job);
            }
            return new Progress(1,0);
        }
        int missing=(int)target.cells().stream().filter(c->level.getBlockState(c.position()).isAir()).count();
        if(missing>budget)return new Progress(1,0);
        var source=CityRepairProcurement.supplier(level,state,job);var company=source==null?null:state.business(source.id());
        String item=BuiltInRegistries.ITEM.getKey(target.required().item()).toString();
        if(!CityPropertyRepairFunding.payable(state,job,company,item)){CityRepairCrew.release(level,state,job);return new Progress(Math.max(1,missing),0);}
        if(job.repairCargo==null){CityRepairProcurement.request(level,state,job);return new Progress(Math.max(1,missing),0);}
        if(!job.repairCargo.item().equals(item)||job.repairCargo.cursor()!=job.cursor||!job.repairCargo.supplier().equals(source.id())){
            CityPropertyRepairFunding.refundHeld(state,job);CityRepairCrew.release(level,state,job);return new Progress(Math.max(1,missing),0);
        }
        var worker=CityRepairCrew.readyWorker(level,state,job,state.property(job.facility),company);
        if(worker==null)return new Progress(Math.max(1,missing),0);
        var attempt=new WriteAttempt(level,state,job,target);int written=0;job.writing=true;
        try{
            if(!CityPropertyRepairFunding.reserve(state,job,company))return new Progress(Math.max(1,missing),0);
            try{attempt.write();}
            finally{
                if(attempt.outcome==MunicipalRepairUnit.WriteOutcome.ROLLED_BACK)CityPropertyRepairFunding.rollback(state,job);
                else if(CityPropertyRepairFunding.settle(state,job,attempt.outcome==MunicipalRepairUnit.WriteOutcome.COMPLETED)
                        &&attempt.outcome==MunicipalRepairUnit.WriteOutcome.COMPLETED){
                    job.completedRecord(job.cursor);
                    CityBuildingUpgrade.recordPaidInstallation(state,job);
                    state.payWork(worker.id,cycle);written=1;
                }
                state.changed();
            }
        }finally{job.writing=false;}
        if(job.complete())CityRepairCrew.release(level,state,job);
        return new Progress(Math.max(1,missing),written);
    }
    /** Loaded ordinary native attendance. Road work may leave the original
     * workshop forecourt only inside its fixed local walking radius. */
    static boolean present(ServerLevel level,Villager body,Target target){
        if(body==null||target==null||!body.isAlive()||body.isRemoved()||body.isPassenger()||body.level()!=level
                ||!level.hasChunkAt(body.blockPosition())||!level.hasChunkAt(target.position())
                ||body.distanceToSqr(Vec3.atCenterOf(target.position()))>36)return false;
        if(!inside(target.facility(),target.position())&&body.distanceToSqr(Vec3.atCenterOf(target.facility().entrance()))>ROAD_WALK_RADIUS*ROAD_WALK_RADIUS)return false;
        if(inside(target.facility(),target.position())&&!target.facility().usableBounds().contains(body.position()))return false;
        if(!loadedBetween(level,body.blockPosition(),target.position()))return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(target.position()),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target.position());
    }
    private static boolean loadedBetween(ServerLevel level,BlockPos first,BlockPos last){
        for(int x=Math.floorDiv(Math.min(first.getX(),last.getX()),16);x<=Math.floorDiv(Math.max(first.getX(),last.getX()),16);x++)
            for(int z=Math.floorDiv(Math.min(first.getZ(),last.getZ()),16);z<=Math.floorDiv(Math.max(first.getZ(),last.getZ()),16);z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    static boolean navigate(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body,Target target){
        if(target==null||body.isPassenger()||!body.isAlive())return false;
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(present(level,body,target)){
            body.getNavigation().stop();body.getLookControl().setLookAt(target.position().getX()+.5,target.position().getY()+.5,target.position().getZ()+.5);return true;
        }
        var candidates=new ArrayList<BlockPos>();
        for(int rise:new int[]{0,1,-1,-2,-3,-4,-5})for(var direction:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=4;distance++){
            var candidate=target.position().relative(direction,distance).above(rise);var feet=Vec3.atBottomCenterOf(candidate);
            boolean local=inside(target.facility(),target.position())?target.facility().usableBounds().contains(feet)
                    :feet.distanceToSqr(Vec3.atCenterOf(target.facility().entrance()))<=ROAD_WALK_RADIUS*ROAD_WALK_RADIUS;
            if(!local||feet.distanceToSqr(Vec3.atCenterOf(target.position()))>36||!loadedBetween(level,body.blockPosition(),candidate)
                    ||!loadedBetween(level,candidate,target.position())||!CityLifeService.safeSpawn(level,candidate,body))continue;
            var hit=level.clip(new ClipContext(feet.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(target.position()),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target.position()))candidates.add(candidate);
        }
        candidates.sort(Comparator.comparingDouble(p->body.distanceToSqr(Vec3.atBottomCenterOf(p))));
        for(var candidate:candidates){var path=body.getNavigation().createPath(candidate,0);
            if(path==null||!path.canReach()||!path.getTarget().equals(candidate)||path.getEndNode()==null
                    ||!path.getEndNode().asBlockPos().equals(candidate))continue;
            HunterCityTravel.navigateTransit(level,body,candidate,.25);return true;
        }
        if(openContractDoor(level,state,job,worker,body,target.facility()))return true;
        body.getNavigation().stop();
        return true;
    }
    /** A commissioned civilian owner's current repair contract permits its
     * actual assigned engineer to operate a nearby original door. This is a
     * native door interaction, never a deed/guest grant, teleport or rewrite
     * of an owner replacement. Ordinary player boundary enforcement remains. */
    static boolean openContractDoor(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,Villager body,InfrastructurePlan.Facility facility){
        if(state.reconstructionCommit||job.funding==null||job.roadTarget!=null||job.funding.owner().kind()!=OwnerKind.CIVILIAN
                ||!CityPropertyRepairFunding.authorized(state,job)||!worker.id.equals(job.repairWorker)||!worker.id.equals(body.getUUID())
                ||worker.trip!=null||!worker.destination.isEmpty()||!job.facility.equals(worker.location)
                ||body.isPassenger()||!body.isAlive()||body.isRemoved()||!level.hasChunkAt(body.blockPosition()))return false;
        for(int y=-1;y<=1;y++)for(int z=-2;z<=2;z++)for(int x=-2;x<=2;x++){
            var position=body.blockPosition().offset(x,y,z);
            if(!inside(facility,position)||!level.hasChunkAt(position)||!level.hasChunkAt(position.above())
                    ||body.distanceToSqr(Vec3.atCenterOf(position))>9||TrainingService.blocksAt(level,position)||TournamentService.protectedBlock(level,position))continue;
            var expected=ModernFacilityTemplates.block(facility,position.getX(),position.getY(),position.getZ());
            if(expected==null||!(expected.getBlock() instanceof DoorBlock)||expected.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
            var actual=level.getBlockState(position);var upper=level.getBlockState(position.above());
            if(!(actual.getBlock() instanceof DoorBlock door)||actual.getValue(DoorBlock.OPEN)||!DevelopmentBlueprint.matches(actual,expected)
                    ||!DevelopmentBlueprint.matches(upper,expected.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER))
                    ||level.getBlockEntity(position)!=null||level.getBlockEntity(position.above())!=null)continue;
            var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(position),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(position)&&!hit.getBlockPos().equals(position.above()))continue;
            state.reconstructionCommit=true;
            try{door.setOpen(body,level,actual,position,true);}
            finally{state.reconstructionCommit=false;}
            return true;
        }
        return false;
    }
    /** Only this call's missing cells can be rolled back. Native containers
     * populated by callbacks and every foreign replacement are preserved. */
    static final class WriteAttempt {
        final ServerLevel level;final CityLifeState state;final RepairJob job;final Target target;
        final List<Cell> written=new ArrayList<>();boolean started;
        MunicipalRepairUnit.WriteOutcome outcome=MunicipalRepairUnit.WriteOutcome.ROLLED_BACK;
        WriteAttempt(ServerLevel level,CityLifeState state,RepairJob job,Target target){this.level=level;this.state=state;this.job=job;this.target=target;}
        MunicipalRepairUnit.WriteOutcome write(){
            if(started)throw new IllegalStateException("An original repair write cannot be replayed");started=true;
            if(inspect(level,target)!=Check.READY||!CityPropertyRepairFunding.authorized(state,job))return outcome;
            try{if(writeCells())outcome=MunicipalRepairUnit.WriteOutcome.COMPLETED;}
            finally{if(outcome!=MunicipalRepairUnit.WriteOutcome.COMPLETED)rollback();}
            return outcome;
        }
        private boolean writeCells(){
            for(var cell:target.cells()){
                var position=cell.position();if(!level.hasChunkAt(position))return false;var actual=level.getBlockState(position);
                if(!actual.isAir()){
                    if(!DevelopmentBlueprint.matches(actual,cell.state())||!ordinaryEntity(level,position,cell.state(),false))return false;
                    continue;
                }
                if(!level.hasChunkAt(position)||!level.getWorldBorder().isWithinBounds(position)||level.getBlockEntity(position)!=null
                        ||!cell.state().canSurvive(level,position)||TrainingService.blocksAt(level,position)||TournamentService.protectedBlock(level,position)
                        ||!CityPropertyRepairFunding.authorized(state,job)
                        ||!level.getEntities((Entity)null,new AABB(position),entity->entity instanceof LivingEntity||entity.canBeCollidedWith()).isEmpty())return false;
                written.add(cell);outcome=MunicipalRepairUnit.WriteOutcome.MATERIAL_RETAINED;
                if(!level.setBlock(position,cell.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var cell:written){
                if(!level.hasChunkAt(cell.position()))return false;
                var actual=level.getBlockState(cell.position());if(!DevelopmentBlueprint.matches(actual,cell.state()))return false;
                var shaped=Block.updateFromNeighbourShapes(actual,level,cell.position());
                if(!DevelopmentBlueprint.matches(shaped,cell.state())||!shaped.canSurvive(level,cell.position()))return false;
                if(!actual.equals(shaped)&&!level.setBlock(cell.position(),shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var cell:written){
                if(!level.hasChunkAt(cell.position())||!DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()))return false;
                level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }
            for(var cell:target.cells()){
                if(!level.hasChunkAt(cell.position())||!DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state())
                        ||!cell.state().canSurvive(level,cell.position())||!ordinaryEntity(level,cell.position(),cell.state(),written.contains(cell)))return false;
            }
            return CityPropertyRepairFunding.authorized(state,job)&&at(level,state,job)!=null;
        }
        private void rollback(){
            try{
                var removed=new ArrayList<Cell>();
                for(int i=written.size()-1;i>=0;i--){var cell=written.get(i);var position=cell.position();
                    if(level.hasChunkAt(position)&&level.getBlockEntity(position)==null
                            &&!TrainingService.blocksAt(level,position)&&!TournamentService.protectedBlock(level,position)
                            &&DevelopmentBlueprint.matches(level.getBlockState(position),cell.state())
                            &&level.setBlock(position,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))removed.add(cell);
                }
                for(var cell:removed)if(level.hasChunkAt(cell.position()))level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }finally{
                if(written.stream().allMatch(c->level.hasChunkAt(c.position())&&level.getBlockEntity(c.position())==null&&level.getBlockState(c.position()).isAir()))
                    outcome=MunicipalRepairUnit.WriteOutcome.ROLLED_BACK;
            }
        }
    }
}
