package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.mixin.WorkshopChunkMapInvoker;
import com.mojang.logging.LogUtils;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Ordered checkpoint candidate using the existing Minecraft save owners.
 * No alternate material ledger or raw region-file writes. A dirty flag or
 * a return from save() is insufficient: compare the exact persisted NBT.
 * This is not yet qualified for frequent production scheduling.
 */
public final class WorkshopSaveCheckpoint {
    private static final long READ_BUDGET=768L*1024*1024;
    static boolean society(ServerLevel level,CommerceState state){
        if(!valid(level)||state==null)return false;
        var server=level.getServer();
        try{
            var services=SocietyServices.state(server);
            if(services==null||services.commerce()!=state)return false;
            var data=SocietyServices.nativeData(server);
            var storage=level.getDataStorage();
            var accessor=(WorkshopDataStorageAccessor)(Object)storage;
            var names=accessor.huntersgates$cachedData().entrySet().stream()
                .filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();
            if(names.size()!=1)return false;
            var path=accessor.huntersgates$dataFile(names.getFirst()).toPath();
            // The native save file must already exist before physical work.
            // Do not rely on creating a new directory entry mid-transaction.
            if(!Files.isRegularFile(path))return false;
            var expected=state.toTag();
            data.setDirty();data.save(path.toFile(),level.registryAccess());
            if(data.isDirty())return false;
            try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}
            var disk=NbtIo.readCompressed(path,NbtAccounter.create(READ_BUDGET));
            boolean matches=matchesCommerce(disk,expected)&&expected.equals(state.toTag());
            if(!matches)data.setDirty();
            return matches;
        }catch(Exception|LinkageError failure){
            SocietyServices.changed(server);
            LogUtils.getLogger().warn("Workshop society save checkpoint denied: {}",failure.toString());
            return false;
        }
    }
    static boolean matchesCommerce(CompoundTag disk,CompoundTag expected){
        if(disk==null||expected==null||!disk.contains("data",Tag.TAG_COMPOUND))return false;
        var data=disk.getCompound("data");
        if(!data.contains(SocietyServicesStorage.TAG_KEY,Tag.TAG_COMPOUND))return false;
        var services=data.getCompound(SocietyServicesStorage.TAG_KEY);
        return services.contains("commerce",Tag.TAG_COMPOUND)&&expected.equals(services.getCompound("commerce"));
    }
    static boolean machines(ServerLevel level,BlockEntity... controllers){
        return controllers!=null&&controllers.length==2&&checkpoint(level,controllers);
    }
    /** The regional receiver has exactly one existing native locker.
     * This uses the same native chunk save/readback, not a second writer.
     * Not a filesystem power-loss guarantee. */
    public static boolean regionalLocker(ServerLevel level,net.minecraft.world.level.block.entity.BarrelBlockEntity locker){
        return checkpoint(level,locker);
    }
    public static Optional<CompoundTag> readRegionalLocker(ServerLevel level,net.minecraft.world.level.block.entity.BarrelBlockEntity locker){
        if(!valid(level)||locker==null||locker.isRemoved()||locker.getLevel()!=level)return Optional.empty();
        try{
            var pos=locker.getBlockPos();var cache=level.getChunkSource();var chunk=new ChunkPos(pos);
            if(cache.getChunkNow(chunk.x,chunk.z)==null||level.getBlockEntity(pos)!=locker)return Optional.empty();
            cache.chunkMap.flushWorker();
            var stored=cache.chunkMap.read(chunk).get(10,TimeUnit.SECONDS);
            if(stored.isEmpty()||!stored.get().contains("block_entities",Tag.TAG_LIST))return Optional.empty();
            CompoundTag found=null;
            for(var value:stored.get().getList("block_entities",Tag.TAG_COMPOUND)){
                var row=(CompoundTag)value;
                if(row.contains("x",Tag.TAG_INT)&&row.contains("y",Tag.TAG_INT)&&row.contains("z",Tag.TAG_INT)
                        &&row.getInt("x")==pos.getX()&&row.getInt("y")==pos.getY()&&row.getInt("z")==pos.getZ()){
                    if(found!=null)return Optional.empty();
                    found=row.copy();found.remove("keepPacked");
                }
            }
            return Optional.ofNullable(found);
        }catch(Exception|LinkageError unavailable){
            if(unavailable instanceof InterruptedException)Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
    private static boolean checkpoint(ServerLevel level,BlockEntity... controllers){
        if(!valid(level)||controllers==null||controllers.length<1||controllers.length>2)return false;
        try{
            var expected=new LinkedHashMap<BlockPos,CompoundTag>();
            for(var entity:controllers){
                if(entity==null||entity.isRemoved()||entity.getLevel()!=level)return false;
                var pos=entity.getBlockPos();
                if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null
                        ||level.getBlockEntity(pos)!=entity||expected.containsKey(pos))return false;
                entity.setChanged();
                expected.put(pos.immutable(),entity.saveWithFullMetadata(level.registryAccess()));
            }
            // Flush native chunk writes, then read the actual saved chunk
            // through its own I/O worker, not the live block entity.
            var cache=level.getChunkSource();
            var writer=(WorkshopChunkMapInvoker)(Object)cache.chunkMap;
            var chunks=new LinkedHashSet<ChunkPos>();
            for(var pos:expected.keySet())chunks.add(new ChunkPos(pos));
            for(var chunk:chunks){
                var loaded=cache.getChunkNow(chunk.x,chunk.z);
                if(loaded==null)return false;
                loaded.setUnsaved(true);
                if(!writer.huntersgates$saveWorkshopChunk(loaded)){loaded.setUnsaved(true);return false;}
            }
            cache.chunkMap.flushWorker();
            var disk=new HashMap<ChunkPos,CompoundTag>();
            for(var entry:expected.entrySet()){
                var chunk=new ChunkPos(entry.getKey());
                if(!disk.containsKey(chunk)){
                    var stored=cache.chunkMap.read(chunk).get(10,TimeUnit.SECONDS);
                    if(stored.isEmpty())return false;
                    disk.put(chunk,stored.get());
                }
                if(!matchesController(disk.get(chunk),entry.getKey(),entry.getValue()))return false;
                var live=level.getBlockEntity(entry.getKey());
                if(live==null||!entry.getValue().equals(live.saveWithFullMetadata(level.registryAccess())))return false;
            }
            return true;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();
            LogUtils.getLogger().warn("Workshop chunk save checkpoint denied: {}",failure.toString());
            return false;
        }
    }
    static boolean matchesController(CompoundTag chunk,BlockPos pos,CompoundTag expected){
        if(chunk==null||expected==null||!chunk.contains("block_entities",Tag.TAG_LIST))return false;
        var rows=chunk.getList("block_entities",Tag.TAG_COMPOUND);
        int found=0;
        for(var value:rows){
            var row=(CompoundTag)value;
            if(row.getInt("x")==pos.getX()&&row.getInt("y")==pos.getY()&&row.getInt("z")==pos.getZ()
                    &&row.contains("x",Tag.TAG_INT)&&row.contains("y",Tag.TAG_INT)&&row.contains("z",Tag.TAG_INT)){
                // Chunk serializer may add the non-custody keepPacked flag.
                var normalized=row.copy();normalized.remove("keepPacked");
                if(!expected.equals(normalized)||++found!=1)return false;
            }
        }
        return found==1;
    }
    private static boolean valid(ServerLevel level){
        return level!=null&&level.dimension().equals(Level.OVERWORLD)&&level.getServer().isSameThread();
    }
    private WorkshopSaveCheckpoint(){}
}
