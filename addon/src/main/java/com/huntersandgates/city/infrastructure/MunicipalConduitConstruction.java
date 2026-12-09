package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionServer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** First-generation own-chunk kernel. Not enabled by a runtime feature hook:
 * a versioned network capability and operating source/endpoint admission must
 * be wired before this can become a generated municipal network. */
public final class MunicipalConduitConstruction {
    public static final int MAX_WRITES=256*4;
    public record Result(int electricityCells,int waterCells,int writes){}
    private MunicipalConduitConstruction(){}
    public static Result build(ChunkAccess chunk,MunicipalConduitGeometry geometry){
        Objects.requireNonNull(chunk);Objects.requireNonNull(geometry);
        if(!chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES))
            throw new IllegalStateException("Conduits never retrofit an already generated chunk");
        var cells=geometry.cellsInChunk(chunk.getPos().x,chunk.getPos().z);
        if(cells.isEmpty())return new Result(0,0,0);
        if(cells.size()>MAX_WRITES)throw new IllegalStateException("Conduit own-chunk write bound exceeded");
        if(!chunk.hasData(RoadConstructionServer.CHUNK_PROOF)||!geometry.roadFingerprint().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)))
            throw new IllegalStateException("Conduits require the exact original native road construction proof");
        var original=new LinkedHashMap<BlockPos,BlockState>();int electricity=0,water=0;
        // Finish the entire preflight before the first native block write.
        for(var cell:cells){
            var pos=cell.position();
            if(Math.floorDiv(pos.getX(),16)!=chunk.getPos().x||Math.floorDiv(pos.getZ(),16)!=chunk.getPos().z
                    ||pos.getY()<chunk.getMinBuildHeight()||pos.getY()>=chunk.getMaxBuildHeight())
                throw new IllegalStateException("Conduit escaped its native own-chunk height or horizontal bounds");
            var state=chunk.getBlockState(pos);
            if(state.hasBlockEntity()||chunk.getBlockEntity(pos)!=null)throw new IllegalStateException("Conduit would replace a native block entity at "+pos);
            original.put(pos,state);
            if(cell.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY)electricity++;else water++;
        }
        var attempted=new ArrayList<MunicipalConduitGeometry.Cell>();int writes=0;
        try{
            for(var cell:cells){
                var target=block(cell.channel());if(original.get(cell.position()).equals(target))continue;
                attempted.add(cell);
                chunk.setBlockState(cell.position(),target,false);
                if(!chunk.getBlockState(cell.position()).equals(target))throw new IllegalStateException("Native conduit block write was denied");
                writes++;
            }
            return new Result(electricity,water,writes);
        }catch(RuntimeException|Error failure){
            // This unpublished own chunk remains failed if any rollback fails.
            // Never hide a partial write or overwrite a newly displaced state.
            for(int i=attempted.size()-1;i>=0;i--){
                var cell=attempted.get(i);var current=chunk.getBlockState(cell.position());var before=original.get(cell.position());
                if(current.equals(before))continue;
                if(!current.equals(block(cell.channel())))throw new IllegalStateException("Conduit rollback found a displaced native state at "+cell.position(),failure);
                chunk.setBlockState(cell.position(),before,false);
                if(!chunk.getBlockState(cell.position()).equals(before))throw new IllegalStateException("Native conduit rollback failed",failure);
            }
            throw failure;
        }
    }
    public static BlockState block(MunicipalConduitGeometry.Channel channel){
        return (channel==MunicipalConduitGeometry.Channel.ELECTRICITY?Blocks.COPPER_BLOCK:Blocks.IRON_BLOCK).defaultBlockState();
    }
}
