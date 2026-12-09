package com.huntersandgates.food.world;

import com.huntersandgates.food.mixin.FoodChunkMapInvoker;
import com.mojang.serialization.Codec;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;

/** Save consumed original crop blocks before their Food job credits output.
 * Only already loaded source chunks are serialized by the native owner. No
 * alternative block/material ledger, generated chunk or raw region writer. */
public final class FoodBlockCheckpoint {
    private static final int MAX_BLOCKS=64,MAX_CHUNKS=4;
    private static final Codec<PalettedContainer<BlockState>> STATES=PalettedContainer.codecRW(
            Block.BLOCK_STATE_REGISTRY,BlockState.CODEC,PalettedContainer.Strategy.SECTION_STATES,Blocks.AIR.defaultBlockState());
    private FoodBlockCheckpoint(){}

    public static boolean available(ServerLevel level,Collection<BlockPos> positions){
        if(level==null||level.noSave()||!level.getServer().isSameThread()||positions==null||positions.isEmpty()
                ||positions.size()>MAX_BLOCKS||!((Object)level.getChunkSource().chunkMap instanceof FoodChunkMapInvoker))return false;
        var chunks=new java.util.HashSet<ChunkPos>();
        for(var pos:positions){
            if(pos==null||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                    ||level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return false;
            chunks.add(new ChunkPos(pos));
        }
        return chunks.size()<=MAX_CHUNKS;
    }

    /** False withholds the original job's output. A failed disk write may
     * lose a harvested stalk; it must never credit stock while that stalk can
     * be restored from an older chunk. The original input reservation remains. */
    public static boolean blocks(ServerLevel level,Map<BlockPos,BlockState> expected){
        if(expected==null||expected.values().stream().anyMatch(java.util.Objects::isNull)||!available(level,expected.keySet()))return false;
        var chunks=new LinkedHashMap<ChunkPos,LevelChunk>();boolean complete=false;
        try{
            for(var row:expected.entrySet()){
                if(!level.getBlockState(row.getKey()).equals(row.getValue()))return false;
                var pos=new ChunkPos(row.getKey());chunks.putIfAbsent(pos,level.getChunkSource().getChunkNow(pos.x,pos.z));
            }
            var cache=level.getChunkSource();var writer=(FoodChunkMapInvoker)(Object)cache.chunkMap;
            for(var chunk:chunks.values()){
                chunk.setUnsaved(true);
                if(!writer.huntersgates$saveFoodChunk(chunk))return false;
            }
            cache.chunkMap.flushWorker();
            for(var pos:chunks.keySet()){
                var stored=cache.chunkMap.read(pos).get(10,TimeUnit.SECONDS);
                var local=new LinkedHashMap<BlockPos,BlockState>();
                expected.forEach((block,state)->{if(new ChunkPos(block).equals(pos))local.put(block,state);});
                if(stored.isEmpty()||!matches(stored.get(),pos,local))return false;
            }
            if(expected.entrySet().stream().anyMatch(row->!level.getBlockState(row.getKey()).equals(row.getValue())))return false;
            complete=true;return true;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            com.mojang.logging.LogUtils.getLogger().warn("Food crop chunk checkpoint denied: {}",failure.toString());
            return false;
        }finally{
            if(!complete)chunks.values().forEach(chunk->chunk.setUnsaved(true));
        }
    }

    /** Decode the original persisted block palettes without loading a chunk
     * into the world, registering POIs or trusting the current live blocks. */
    public static boolean matches(CompoundTag chunk,ChunkPos position,Map<BlockPos,BlockState> expected){
        if(chunk==null||position==null||expected==null||expected.isEmpty()||expected.size()>MAX_BLOCKS
                ||!chunk.contains("xPos",Tag.TAG_INT)||!chunk.contains("zPos",Tag.TAG_INT)
                ||chunk.getInt("xPos")!=position.x||chunk.getInt("zPos")!=position.z||!chunk.contains("sections",Tag.TAG_LIST))return false;
        var sections=chunk.getList("sections",Tag.TAG_COMPOUND);
        if(sections.isEmpty()||sections.size()>1024)return false;
        var palettes=new java.util.HashMap<Integer,PalettedContainer<BlockState>>();
        for(var block:expected.keySet())if(block==null||!new ChunkPos(block).equals(position))return false;
        for(var value:sections){
            var section=(CompoundTag)value;
            // Vanilla persists a byte; pinned Tellus preserves tall-world
            // section coordinates as an int. Accept those exact two native
            // forms and never truncate an int into a different section.
            if(!section.contains("Y",Tag.TAG_BYTE)&&!section.contains("Y",Tag.TAG_INT))return false;
            int y=section.getInt("Y");
            if(expected.keySet().stream().noneMatch(block->Math.floorDiv(block.getY(),16)==y))continue;
            if(!section.contains("block_states",Tag.TAG_COMPOUND)||palettes.containsKey(y))return false;
            var states=STATES.parse(NbtOps.INSTANCE,section.getCompound("block_states")).result().orElse(null);
            if(states==null)return false;palettes.put(y,states);
        }
        for(var row:expected.entrySet()){
            var pos=row.getKey();var states=palettes.get(Math.floorDiv(pos.getY(),16));
            if(states==null||row.getValue()==null||!row.getValue().equals(states.get(pos.getX()&15,pos.getY()&15,pos.getZ()&15)))return false;
        }
        return true;
    }
}
