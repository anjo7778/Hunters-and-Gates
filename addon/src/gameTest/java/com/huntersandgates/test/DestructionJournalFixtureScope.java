package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.IOUtilities;

/** Component-fixture isolation only. Production keeps its one original journal and session. */
final class DestructionJournalFixtureScope implements AutoCloseable {
    private static final class Slot<K,V> {
        final Map<K,V> map; final K key; final V previous; final boolean present;
        Slot(Map<K,V> map,K key){this.map=map;this.key=key;present=map.containsKey(key);previous=map.get(key);}
        void restore(){if(present)map.put(key,previous);else map.remove(key);}
        boolean restored(){return map.containsKey(key)==present&&map.get(key)==previous;}
    }
    private record FileState(Path path,byte[] bytes,FileTime modified) {
        static FileState capture(Path path)throws Exception {
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return new FileState(path,null,null);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>32L*1024*1024)
                throw new AssertionError("Cannot preserve original destruction checkpoint "+path);
            return new FileState(path,Files.readAllBytes(path),Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
        void restore()throws Exception {
            if(bytes==null)Files.deleteIfExists(path);
            else {Files.write(path,bytes);Files.setLastModifiedTime(path,modified);}
        }
        boolean restored()throws Exception {
            return bytes==null?Files.notExists(path,LinkOption.NOFOLLOW_LINKS)
                    :Arrays.equals(bytes,Files.readAllBytes(path))&&modified.equals(Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
    }
    private final ServerLevel level;
    private final Slot<MinecraftServer,DestructionSavedData> data;
    private final Slot<MinecraftServer,Object> session;
    private final Slot<String,SavedData> storage;
    private final List<FileState> files;
    private DestructionSavedData original;
    private CompoundTag originalTag;
    private boolean dirty,mutated,closed;

    @SuppressWarnings("unchecked")
    private DestructionJournalFixtureScope(ServerLevel level)throws Exception {
        this.level=level;var server=level.getServer();
        if(!server.isSameThread())throw new AssertionError("Journal fixture requires the owning thread");
        IOUtilities.waitUntilIOWorkerComplete();
        var dataField=DestructionService.class.getDeclaredField("DATA");dataField.setAccessible(true);
        var sessionField=DestructionService.class.getDeclaredField("SESSIONS");sessionField.setAccessible(true);
        data=new Slot<>((Map<MinecraftServer,DestructionSavedData>)dataField.get(null),server);
        session=new Slot<>((Map<MinecraftServer,Object>)sessionField.get(null),server);
        var nativeStorage=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
        storage=new Slot<>(nativeStorage.huntersgates$cachedData(),DestructionSavedData.NAME);
        Path primary=nativeStorage.huntersgates$dataFile(DestructionSavedData.NAME).toPath();
        files=List.of(FileState.capture(primary),FileState.capture(primary.resolveSibling(primary.getFileName()+"_old")));
    }
    static DestructionJournalFixtureScope open(ServerLevel level)throws Exception {
        var scope=new DestructionJournalFixtureScope(level);
        try {
            scope.mutated=true;
            scope.original=DestructionService.data(level.getServer());
            if(!scope.original.healthy(level.getSeed()))throw new AssertionError("Preserve unavailable original journal; fixture cannot replace it");
            scope.originalTag=scope.original.save(new CompoundTag(),level.registryAccess());scope.dirty=scope.original.isDirty();
            var isolated=DestructionSavedData.load(scope.originalTag.copy(),level.registryAccess());
            if(!isolated.healthy(level.getSeed())||!isolated.save(new CompoundTag(),level.registryAccess()).equals(scope.originalTag))
                throw new AssertionError("Fixture journal copy changed the original native owner");
            level.getDataStorage().set(DestructionSavedData.NAME,isolated);scope.data.map.put(level.getServer(),isolated);
            scope.session.map.remove(level.getServer());
            return scope;
        } catch(Exception|Error failure) {
            try{scope.close();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}throw failure;
        }
    }
    boolean independentSession(){return session.map.get(level.getServer())!=null&&session.map.get(level.getServer())!=session.previous;}
    DestructionSavedData original(){return original;}
    @Override public void close(){
        if(closed||!mutated)return;closed=true;
        if(!level.getServer().isSameThread())throw new AssertionError("Journal fixture closed off the owning thread");
        Throwable failure=null;
        try{IOUtilities.waitUntilIOWorkerComplete();}catch(Throwable error){failure=error;}
        storage.restore();data.restore();session.restore();
        for(var file:files)try{file.restore();}catch(Throwable error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        try {
            if(!storage.restored()||!data.restored()||!session.restored()
                    ||originalTag!=null&&(!originalTag.equals(original.save(new CompoundTag(),level.registryAccess()))||original.isDirty()!=dirty))
                throw new AssertionError("Fixture did not restore exact prior journal/cache/session identities and bytes");
            for(var file:files)if(!file.restored())throw new AssertionError("Original destruction checkpoint bytes changed");
        } catch(Throwable error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        if(failure!=null)throw new AssertionError("Destruction fixture isolation cleanup failed",failure);
    }
}
