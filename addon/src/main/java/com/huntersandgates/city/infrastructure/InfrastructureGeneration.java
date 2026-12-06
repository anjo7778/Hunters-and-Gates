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
                pos.set(c.x,y,c.z);BlockState state=ModernFacilityTemplates.block(f,c.x,y,c.z);if(state==null)continue;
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
    /** Reserve all later feature writes, including a neighbor generated after this asset. */
    public static boolean prevents(WorldGenRegion region,BlockPos position){
        var plan=InfrastructureServer.planFor(region.getLevel()).orElse(null);
        return plan!=null&&plan.at(position.getX(),position.getY(),position.getZ()).isPresent();
    }
}
