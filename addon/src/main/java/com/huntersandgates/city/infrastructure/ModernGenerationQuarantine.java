package com.huntersandgates.city.infrastructure;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** A partial FEATURES writer is never retried against its own changed terrain. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ModernGenerationQuarantine extends SavedData {
    public static final String NAME="huntersgates_modern_generation_quarantine";
    public static final String FAILURE_MARKER=NAME+".failed";
    private static final Map<ServerLevel,ModernGenerationQuarantine> ACTIVE=new ConcurrentHashMap<>();
    private volatile boolean failed;
    private int chunkX,chunkZ;
    private String reason="";
    private CompoundTag preserved;
    private Path failureMarker;
    private ModernGenerationQuarantine(){}
    /** Validate existing bytes without creating or publishing a construction owner. */
    public static void requireSavedUsable(ServerLevel level){readSaved(level);}
    private static ModernGenerationQuarantine readSaved(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Generation quarantine must be read on the server thread");
        var factory=new SavedData.Factory<ModernGenerationQuarantine>(ModernGenerationQuarantine::new,ModernGenerationQuarantine::load,null);
        var data=level.getDataStorage().get(factory,NAME);
        var directory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        if(SaveCheckpointGuard.mayExist(directory.resolve(FAILURE_MARKER)))throw new IllegalStateException("A durable modern construction failure marker is present. The incomplete world is preserved and automatic generation is stopped.");
        if(data==null&&SaveCheckpointGuard.mayHaveCheckpoint(directory,NAME))throw new IllegalStateException("Unreadable modern generation quarantine is preserved");
        if(data!=null)data.requireUsable();return data;
    }
    public static void initialize(ServerLevel level){
        var data=readSaved(level);
        var directory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        if(data==null){data=new ModernGenerationQuarantine();level.getDataStorage().set(NAME,data);data.setDirty();}
        data.failureMarker=directory.resolve(FAILURE_MARKER);ACTIVE.put(level,data);
    }
    public static void requireUsable(ServerLevel level){var data=ACTIVE.get(level);if(data==null)throw new IllegalStateException("Modern generation has no initialized failure boundary");data.requireUsable();}
    synchronized void requireUsable(){if(failed||preserved!=null)throw new IllegalStateException("A prior modern construction failure quarantined this world; automatic retry is disabled: "+reason);}
    public static void failed(ServerLevel level,ChunkPos chunk,Throwable reason){var data=ACTIVE.get(level);if(data==null)throw new IllegalStateException("Cannot preserve a modern generation failure",reason);data.record(chunk,reason);}
    private synchronized void record(ChunkPos chunk,Throwable failure){
        if(failed||preserved!=null)return;failed=true;chunkX=chunk.x;chunkZ=chunk.z;
        reason=failure.getClass().getSimpleName()+": "+String.valueOf(failure.getMessage());if(reason.length()>512)reason=reason.substring(0,512);setDirty();
        // FEATURES can fail before a new world's first normal save. Keep a
        // separate write-once marker so an older queued SavedData snapshot can
        // never erase the failure and reopening cannot fall back to an older
        // generation policy. Even a partially written marker stops generation.
        if(failureMarker!=null)try{
            Files.createDirectories(failureMarker.getParent());
            byte[] bytes=("modern_generation_failure_v1\n"+chunkX+","+chunkZ+"\n"+reason+"\n").getBytes(StandardCharsets.UTF_8);
            try(var channel=FileChannel.open(failureMarker,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
                var buffer=ByteBuffer.wrap(bytes);while(buffer.hasRemaining())channel.write(buffer);channel.force(true);
            }
        }catch(java.nio.file.FileAlreadyExistsException alreadyPreserved){
            // A previous process or worker already recorded the immutable stop.
        }catch(java.io.IOException cannotPreserve){throw new IllegalStateException("Could not durably preserve the modern construction failure",cannotPreserve);}
    }
    public static ModernGenerationQuarantine load(CompoundTag tag,HolderLookup.Provider provider){
        var data=new ModernGenerationQuarantine();
        try{
            InfrastructureSavedData.exact(tag,"schema","failed","x","z","reason");
            if(InfrastructureSavedData.integer(tag,"schema")!=1||!tag.contains("failed",Tag.TAG_BYTE)||tag.getByte("failed")<0||tag.getByte("failed")>1||!tag.contains("reason",Tag.TAG_STRING))throw new IllegalArgumentException("Unknown quarantine");
            data.failed=tag.getBoolean("failed");data.chunkX=InfrastructureSavedData.integer(tag,"x");data.chunkZ=InfrastructureSavedData.integer(tag,"z");data.reason=tag.getString("reason");
            if(data.reason.length()>512||data.failed&&data.reason.isBlank()||!data.failed&&(!data.reason.isEmpty()||data.chunkX!=0||data.chunkZ!=0))throw new IllegalArgumentException("Invalid quarantine");
        }catch(IllegalArgumentException invalid){data.preserved=tag.copy();}return data;
    }
    @Override public synchronized CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){if(preserved!=null)return preserved.copy();tag.putInt("schema",1);tag.putBoolean("failed",failed);tag.putInt("x",chunkX);tag.putInt("z",chunkZ);tag.putString("reason",reason);return tag;}
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(l->l.getServer()==event.getServer());}
}
