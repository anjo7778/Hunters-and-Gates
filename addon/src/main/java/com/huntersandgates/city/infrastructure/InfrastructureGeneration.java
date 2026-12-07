package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Chunk-local original assets, committed only during the authorized fresh FEATURES operation. */
public final class InfrastructureGeneration {
    public static final int MAX_SUPPORT_DEPTH=256;
    private InfrastructureGeneration(){}
    private record Column(int x,int z,int bottom,InfrastructurePlan.Facility facility){}
    public static void generate(WorldGenRegion region,ChunkAccess chunk){
        if(!chunk.getPos().equals(region.getCenter())||chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))return;
        var plan=InfrastructureServer.planFor(region.getLevel()).orElse(null);if(plan==null)return;
        build(chunk,plan);
    }
    /** Shared production writer; detached native ProtoChunks exercise its exact transactions in acceptance tests. */
    public static void build(ChunkAccess chunk,InfrastructurePlan plan){
        if(chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))throw new IllegalStateException("Existing completed chunks cannot receive a new facility");
        var facilities=plan.atChunk(chunk.getPos().x,chunk.getPos().z);if(facilities.isEmpty())return;
        if(chunk.hasData(InfrastructureServer.CHUNK_PROOF)){
            if(!plan.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)))throw new IllegalStateException("Infrastructure chunk belongs to a different saved generation policy");
            return;
        }
        List<Column> columns=new ArrayList<>();var pos=new BlockPos.MutableBlockPos();
        // Complete preflight before the first write: never overwrite a previously generated block entity.
        for(var f:facilities){
            if(f.minimumY()<=chunk.getMinBuildHeight()||f.maximumY()>=chunk.getMaxBuildHeight())throw new IllegalStateException("Facility escapes bounded generation height");
            int x0=Math.max(f.footprint().minX(),chunk.getPos().getMinBlockX()),x1=Math.min(f.footprint().maxX(),chunk.getPos().getMaxBlockX());
            int z0=Math.max(f.footprint().minZ(),chunk.getPos().getMinBlockZ()),z1=Math.min(f.footprint().maxZ(),chunk.getPos().getMaxBlockZ());
            for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++){
                for(int y=f.minimumY();y<=f.maximumY();y++){pos.set(x,y,z);if(chunk.getBlockState(pos).hasBlockEntity())throw new IllegalStateException("Facility reservation intersects an existing generated block entity");}
                int bottom=f.minimumY()-1,limit=Math.max(chunk.getMinBuildHeight(),bottom-MAX_SUPPORT_DEPTH);
                for(;bottom>limit;bottom--){pos.set(x,bottom,z);BlockState state=chunk.getBlockState(pos);if(state.getFluidState().isEmpty()&&state.isSolidRender(chunk,pos)&&!state.hasBlockEntity())break;}
                pos.set(x,bottom,z);if(bottom==limit&&!chunk.getBlockState(pos).isSolidRender(chunk,pos))throw new IllegalStateException("Facility has no bounded foundation anchor");
                columns.add(new Column(x,z,bottom,f));
            }
        }
        for(var c:columns){
            var f=c.facility;
            for(int y=c.bottom+1;y<f.minimumY();y++){pos.set(c.x,y,c.z);chunk.setBlockState(pos,Blocks.STONE.defaultBlockState(),false);}
            for(int y=f.minimumY();y<=f.maximumY();y++){
                pos.set(c.x,y,c.z);BlockState state=DevelopmentBlueprint.initialBlock(f,c.x,y,c.z);if(state==null)continue;
                chunk.setBlockState(pos,state,false);
                if(state.getBlock() instanceof EntityBlock entityBlock){
                    var blockEntity=entityBlock.newBlockEntity(pos.immutable(),state);
                    if(blockEntity!=null){
                        // One finite commissioned iron pickaxe, only in the fresh
                        // ore-supplier's authored barrel. Never refill on load.
                        if(f.municipalOreSupplier()&&pos.equals(MunicipalOreYard.stock(f))
                                &&blockEntity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel)
                            barrel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
                        chunk.setBlockEntity(blockEntity);
                    }
                }
            }
        }
        chunk.setData(InfrastructureServer.CHUNK_PROOF,plan.fingerprint());chunk.setUnsaved(true);
    }
    /** Revalidate the exact saved lot before a runtime construction step.
     * Completed prefix cells must still exist; unbuilt cells must remain air.
     * Changed player blocks, occupied cells and unloaded chunks never receive
     * a replacement write or a synthetic completion receipt. */
    public static boolean developmentClear(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility facility,
                                           List<DevelopmentBlueprint.Step> steps,int completedSteps){
        return developmentClear(level,facility,steps,completedSteps,-1);
    }
    /** A recorded missing previously-paid step may be repaired without
     * rolling back the construction cursor or its original funding. */
    public static boolean developmentClear(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility facility,
                                           List<DevelopmentBlueprint.Step> steps,int completedSteps,int repairIndex){
        if(repairIndex < -1||repairIndex>=completedSteps)return false;
        if(!level.getServer().isSameThread()||!facility.municipalDevelopmentLot()||completedSteps<0||completedSteps>steps.size()
                ||InfrastructureServer.facility(level,facility.id()).filter(facility::equals).isEmpty()
                ||InfrastructureServer.checkpointFor(level).filter(d->d.landReady(facility.id())).isEmpty())return false;
        var expected=new java.util.HashMap<BlockPos,BlockState>();
        for(int i=0;i<completedSteps;i++){
            if(i==repairIndex)continue;
            var installed=steps.get(i);
            // A disaster can remove several already paid steps. Repair the
            // oldest one, retaining the others as missing work, without
            // treating a foreign replacement or half-door as free air.
            if(repairIndex>=0&&installed.cells().stream().allMatch(c->level.hasChunkAt(c.position())
                    &&level.getBlockState(c.position()).isAir()&&level.getBlockEntity(c.position())==null))continue;
            for(var cell:installed.cells())expected.put(cell.position(),cell.state());
        }
        var b=facility.footprint();
        for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
            var column=new BlockPos(x,facility.groundY(),z);if(!level.hasChunkAt(column))return false;
            for(int y=facility.minimumY();y<=facility.maximumY();y++){
                var p=new BlockPos(x,y,z);var original=ModernFacilityTemplates.block(facility,x,y,z);
                var wanted=DevelopmentBlueprint.initialCell(facility,p)?original:expected.getOrDefault(p,Blocks.AIR.defaultBlockState());
                if(wanted==null||!DevelopmentBlueprint.matchesInstalled(level.getBlockState(p),wanted))return false;
                if(!wanted.hasBlockEntity()&&level.getBlockEntity(p)!=null||wanted.hasBlockEntity()&&(level.getBlockEntity(p)==null||level.getBlockEntity(p).isRemoved()))return false;
            }
        }
        return true;
    }
    /** Original infrastructure writer applied to one funded, attended runtime
     * step. The caller owns exact material custody and funding; this owner
     * validates the native placement and never generates replacement stock. */
    public static boolean placeDevelopmentStep(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility facility,
                                               DevelopmentBlueprint.Step step){
        if(!level.getServer().isSameThread()||!facility.municipalDevelopmentLot()
                ||InfrastructureServer.facility(level,facility.id()).filter(facility::equals).isEmpty()
                ||InfrastructureServer.checkpointFor(level).filter(d->d.landReady(facility.id())).isEmpty())return false;
        for(var cell:step.cells()){
            var p=cell.position();var original=ModernFacilityTemplates.block(facility,p.getX(),p.getY(),p.getZ());
            if(original==null||!original.equals(cell.state())||DevelopmentBlueprint.initialCell(facility,p)
                    ||com.huntersandgates.citylife.TrainingService.blocksAt(level,p)
                    ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                    ||!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p)||!level.getBlockState(p).isAir()
                    ||level.getBlockEntity(p)!=null||!level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(p),
                    entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())return false;
        }
        var written=new ArrayList<DevelopmentBlueprint.Cell>();
        for(var cell:step.cells()){
            if(!cell.state().canSurvive(level,cell.position())||!level.setBlock(cell.position(),cell.state(),18)){
                for(int i=written.size()-1;i>=0;i--){var previous=written.get(i);
                    if(level.getBlockState(previous.position()).equals(previous.state()))level.setBlock(previous.position(),Blocks.AIR.defaultBlockState(),3);
                }
                return false;
            }
            written.add(cell);
        }
        for(var cell:written)level.updateNeighborsAt(cell.position(),cell.state().getBlock());
        // A survival update may remove a cell. Missing final placement is not
        // paid work. Roll back only unchanged cells from this exact attempt.
        if(written.stream().anyMatch(c->!DevelopmentBlueprint.matches(level.getBlockState(c.position()),c.state())
                ||c.state().hasBlockEntity()&&level.getBlockEntity(c.position())==null)){
            for(int i=written.size()-1;i>=0;i--){var previous=written.get(i);
                if(level.getBlockState(previous.position()).equals(previous.state()))level.setBlock(previous.position(),Blocks.AIR.defaultBlockState(),3);
            }
            return false;
        }
        return true;
    }
    /** Reserve all later feature writes, including a neighbor generated after this asset. */
    public static boolean prevents(WorldGenRegion region,BlockPos position){
        var plan=InfrastructureServer.planFor(region.getLevel()).orElse(null);
        return plan!=null&&plan.at(position.getX(),position.getY(),position.getZ()).isPresent();
    }
}
