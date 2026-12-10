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
        var plan=InfrastructureServer.planFor(region.getLevel()).orElse(null);if(plan==null||plan.nativePlan())return;
        build(chunk,plan);
    }
    /** Shared production writer; detached native ProtoChunks exercise its exact transactions in acceptance tests. */
    public static void build(ChunkAccess chunk,InfrastructurePlan plan){
        if(plan.nativePlan())throw new IllegalArgumentException("Observed native parking is never a template construction reservation");
        // Appended runtime districts are entirely material-backed. They never
        // enter the original FEATURES writer, even in a later generated chunk.
        plan=plan.generationPlan();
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
                        // A single finite commissioning tool and spare seed, only
                        // in the fresh timber policy's original managed locker.
                        // Chunk proof prevents any reload/reconstruction reseed.
                        if(f.municipalTimberSupplier()&&pos.equals(MunicipalTimberYard.stock(f))
                                &&blockEntity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity timber){
                            timber.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
                            timber.setItem(1,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_SAPLING));
                        }
                        // Explicit one-time commissioning stock: one ordinary
                        // replacement of each supported hardware type. Never
                        // seed an existing or reconstructed container.
                        if(f.regionalRecoveryDonor()&&pos.getX()==f.footprint().minX()+4
                                &&pos.getY()==f.groundY()+1&&pos.getZ()==f.footprint().maxZ()-3
                                &&blockEntity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity reserve){
                            reserve.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE));
                            reserve.setItem(1,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FURNACE));
                            reserve.setItem(2,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LECTERN));
                            if(f.regionalExtraction())reserve.setItem(3,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
                            if(f.regionalForestry()){
                                reserve.setItem(4,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
                                reserve.setItem(5,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_SAPLING));
                            }
                            // One finite commissioning charge for one replacement
                            // tool. Native furnace processing still owns all ingots.
                            if(f.regionalSmelting()){
                                reserve.setItem(6,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAW_IRON,3));
                                reserve.setItem(7,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL));
                            }
                        }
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
            if(facility.municipalExpansionLot()&&!InfrastructureGrowthPlanner.nativeSoil(level,column.below()))return false;
            for(int y=facility.minimumY();y<=facility.maximumY();y++){
                var p=new BlockPos(x,y,z);var original=ModernFacilityTemplates.block(facility,x,y,z);
                var wanted=DevelopmentBlueprint.initialCell(facility,p)?original:expected.getOrDefault(p,Blocks.AIR.defaultBlockState());
                if(wanted==null||!DevelopmentBlueprint.matchesInstalled(level.getBlockState(p),wanted))return false;
                if(!wanted.hasBlockEntity()&&level.getBlockEntity(p)!=null||wanted.hasBlockEntity()&&(level.getBlockEntity(p)==null||level.getBlockEntity(p).isRemoved()))return false;
            }
        }
        return true;
    }
    public enum DevelopmentWriteOutcome { ROLLED_BACK, MATERIAL_RETAINED, COMPLETED }

    /** The caller reserves the exact item before attempting the world write.
     * A failure returns that item only after loaded native cells prove that
     * the attempt left no material or foreign state behind. */
    public static DevelopmentWriteAttempt developmentAttempt(net.minecraft.server.level.ServerLevel level,
            InfrastructurePlan.Facility facility,DevelopmentBlueprint.Step step){
        return new DevelopmentWriteAttempt(level,facility,step);
    }
    public static boolean placeDevelopmentStep(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility facility,
                                               DevelopmentBlueprint.Step step){
        return developmentAttempt(level,facility,step).write()==DevelopmentWriteOutcome.COMPLETED;
    }
    public static final class DevelopmentWriteAttempt {
        private final net.minecraft.server.level.ServerLevel level;
        private final InfrastructurePlan.Facility facility;
        private final DevelopmentBlueprint.Step step;
        private final List<DevelopmentBlueprint.Cell> written=new ArrayList<>();
        private boolean started;
        private DevelopmentWriteOutcome outcome=DevelopmentWriteOutcome.ROLLED_BACK;
        private DevelopmentWriteAttempt(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility facility,DevelopmentBlueprint.Step step){
            this.level=level;this.facility=facility;this.step=step;
        }
        public DevelopmentWriteOutcome outcome(){return outcome;}
        public DevelopmentWriteOutcome write(){
            if(started)throw new IllegalStateException("A native development write cannot be replayed");
            started=true;
            if(!admitted())return outcome;
            Throwable failure=null;
            try{
                if(writeCells())outcome=DevelopmentWriteOutcome.COMPLETED;
            }catch(RuntimeException|Error thrown){failure=thrown;throw thrown;
            }finally{
                if(outcome!=DevelopmentWriteOutcome.COMPLETED){
                    try{rollback();}
                    catch(RuntimeException|Error rollbackFailure){
                        if(failure==null)throw rollbackFailure;
                        if(failure!=rollbackFailure)failure.addSuppressed(rollbackFailure);
                    }
                }
            }
            return outcome;
        }
        private boolean admitted(){
            if(!level.getServer().isSameThread()||!facility.municipalDevelopmentLot()
                    ||InfrastructureServer.facility(level,facility.id()).filter(facility::equals).isEmpty()
                    ||InfrastructureServer.checkpointFor(level).filter(d->d.landReady(facility.id())).isEmpty())return false;
            for(var cell:step.cells()){
                var p=cell.position();var original=ModernFacilityTemplates.block(facility,p.getX(),p.getY(),p.getZ());
                if(original==null||!original.equals(cell.state())||DevelopmentBlueprint.initialCell(facility,p)
                        ||facility.municipalExpansionLot()&&!InfrastructureGrowthPlanner.nativeSoil(level,new BlockPos(p.getX(),facility.groundY()-1,p.getZ()))
                        ||com.huntersandgates.citylife.TrainingService.blocksAt(level,p)
                        ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                        ||!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p)||!level.getBlockState(p).isAir()
                        ||level.getBlockEntity(p)!=null||!level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(p),
                        entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())return false;
            }
            return true;
        }
        private boolean writeCells(){
            for(var cell:step.cells()){
                var p=cell.position();
                // A synchronous callback from the previous cell may have
                // changed this cell since initial preflight. Never overwrite it.
                if(!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p)
                        ||!level.getBlockState(p).isAir()||level.getBlockEntity(p)!=null
                        ||!cell.state().canSurvive(level,p)
                        ||com.huntersandgates.citylife.TrainingService.blocksAt(level,p)
                        ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                        ||!level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(p),
                        entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())return false;
                // Register before entering native code: even an exception
                // after setBlock changes the world must preserve custody.
                written.add(cell);outcome=DevelopmentWriteOutcome.MATERIAL_RETAINED;
                if(!level.setBlock(p,cell.state(),18))return false;
            }
            for(var cell:written){
                if(!level.hasChunkAt(cell.position())||!DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()))return false;
                level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }
            for(var cell:step.cells()){
                var p=cell.position();
                if(!level.hasChunkAt(p))return false;
                var actual=level.getBlockState(p);
                if(!DevelopmentBlueprint.matches(actual,cell.state())||!actual.canSurvive(level,p))return false;
                var entity=level.getBlockEntity(p);
                if(cell.state().hasBlockEntity()?(entity==null||entity.isRemoved()):entity!=null)return false;
            }
            return true;
        }
        private void rollback(){
            try{
                var removed=new ArrayList<DevelopmentBlueprint.Cell>();
                for(int i=written.size()-1;i>=0;i--){
                    var cell=written.get(i);var p=cell.position();
                    // The exact block identity and fixed properties authorize
                    // rollback of our own ordinary connection/open changes.
                    // Installed copper surface equivalence is deliberately NOT
                    // sufficient. Never remove a callback-populated inventory
                    // or any other block entity during this uncertain rollback.
                    if(level.hasChunkAt(p)&&level.getBlockEntity(p)==null
                            &&!com.huntersandgates.citylife.TrainingService.blocksAt(level,p)
                            &&!com.huntersandgates.tournament.TournamentService.protectedBlock(level,p)
                            &&DevelopmentBlueprint.matches(level.getBlockState(p),cell.state())
                            &&level.setBlock(p,Blocks.AIR.defaultBlockState(),18))removed.add(cell);
                }
                for(var cell:removed)if(level.hasChunkAt(cell.position()))level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }finally{
                // Read back after rollback notifications, even if native
                // code threw. Unobserved or retained state never earns a refund.
                if(written.stream().allMatch(c->level.hasChunkAt(c.position())
                        &&level.getBlockEntity(c.position())==null&&level.getBlockState(c.position()).isAir()))
                    outcome=DevelopmentWriteOutcome.ROLLED_BACK;
            }
        }
    }
    /** Reserve all later feature writes, including a neighbor generated after this asset. */
    public static boolean prevents(WorldGenRegion region,BlockPos position){
        var plan=InfrastructureServer.planFor(region.getLevel()).orElse(null);
        return plan!=null&&!plan.nativePlan()&&plan.at(position.getX(),position.getY(),position.getZ()).isPresent();
    }
}
