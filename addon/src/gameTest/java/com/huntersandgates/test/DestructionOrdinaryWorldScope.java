package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;

/**
 * Establishes the ordinary-world premise of these tests inside the shared native test server.
 * Earlier construction tests may have saved their own activation/quarantine records. Preserve those
 * records exactly; do not make production treat an unknown city as ordinary wilderness.
 */
final class DestructionOrdinaryWorldScope implements AutoCloseable {
    private static final Map<ServerLevel,Lease> LEASES = new IdentityHashMap<>();
    private static final List<String> RECORD_NAMES = List.of(ModernWorldSavedData.NAME,
            InfrastructureSavedData.NAME,ModernGenerationQuarantine.NAME);
    private final Lease lease;
    private boolean closed;

    private DestructionOrdinaryWorldScope(Lease lease) { this.lease=lease; }

    static DestructionOrdinaryWorldScope enter(GameTestHelper helper,BlockPos target) {
        ServerLevel level=helper.getLevel();
        if(!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD))
            throw new AssertionError("Ordinary destruction fixtures require the owning Overworld thread");
        Lease lease=LEASES.get(level);
        if(lease==null) {
            lease=new Lease(level);
            try { lease.install(); }
            catch(Throwable failure) {
                try { lease.restore(); } catch(Throwable cleanup) { failure.addSuppressed(cleanup); }
                throw new AssertionError("Cannot establish the ordinary destruction fixture: "+lease.describe(target),failure);
            }
            LEASES.put(level,lease);
        }
        lease.references++;
        var scope=new DestructionOrdinaryWorldScope(lease);
        try {
            var property=DestructionCityBridge.propertyAt(level,target);
            var legacy=DestructionCityBridge.legacyRepairOwnership(level,target);
            helper.assertTrue(property.kind()==DestructionCityBridge.PropertyKind.OUTSIDE
                            &&legacy==DestructionCityBridge.LegacyOwnership.ABSENT,
                    "Ordinary-world OUTSIDE/ABSENT precondition failed: property="+property.kind()+", legacy="+legacy
                            +"; current="+lease.describe(target)+"; inherited="+lease.inherited);
            return scope;
        } catch(RuntimeException|Error failure) {
            try { scope.close(); } catch(RuntimeException|Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    @Override public void close() {
        if(closed)return;
        if(!lease.level.getServer().isSameThread())throw new AssertionError("Ordinary fixture closed off the owning thread");
        closed=true;
        if(--lease.references!=0)return;
        try { lease.restore(); }
        catch(Throwable failure) { throw new AssertionError("Ordinary destruction fixture did not restore its original state",failure); }
        finally { LEASES.remove(lease.level,lease); }
    }

    private static final class Slot {
        final Map<Object,Object> map;
        final Object key,previous;
        final boolean present;
        Slot(Map<Object,Object> map,Object key) {
            this.map=map;this.key=key;present=map.containsKey(key);previous=map.get(key);
        }
        void restore() { if(present)map.put(key,previous);else map.remove(key); }
    }

    private record BackingFile(Path path,byte[] bytes,FileTime modified) {
        static BackingFile capture(Path path)throws Exception {
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return new BackingFile(path,null,null);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>32L*1024*1024)
                throw new IllegalStateException("Cannot preserve fixture checkpoint "+path.getFileName());
            return new BackingFile(path,Files.readAllBytes(path),Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
        void restore()throws Exception {
            if(bytes==null)Files.deleteIfExists(path);
            else {
                Files.createDirectories(path.getParent());Files.write(path,bytes);Files.setLastModifiedTime(path,modified);
                if(!java.util.Arrays.equals(bytes,Files.readAllBytes(path)))
                    throw new AssertionError("Fixture checkpoint bytes were not restored: "+path.getFileName());
            }
        }
    }

    private static final class Lease {
        final ServerLevel level;
        final List<Slot> slots=new ArrayList<>();
        final List<BackingFile> files=new ArrayList<>();
        Map<Object,Object> cache;
        Object nativeOwner,oldServices,oldQuarantine;
        Method setServices,setQuarantine;
        String inherited="capture incomplete";
        int references;
        boolean mutated,servicesChanged,restored;
        Lease(ServerLevel level) { this.level=level; }

        void install()throws Exception {
            IOUtilities.waitUntilIOWorkerComplete();
            cache=map(level.getDataStorage(),"cache");
            for(String name:RECORD_NAMES)slots.add(new Slot(cache,name));
            slots.add(new Slot(map(ModernWorldServer.class,"ACTIVE"),level));
            slots.add(new Slot(map(ModernWorldServer.class,"CANONICAL_FEATURES"),level));
            slots.add(new Slot(map(ModernWorldServer.class,"CANONICAL_FEATURE_LIGHT"),level));
            slots.add(new Slot(map(InfrastructureServer.class,"ACTIVE"),level));
            slots.add(new Slot(map(ModernGenerationQuarantine.class,"ACTIVE"),level));
            Path directory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
            for(String name:RECORD_NAMES) {
                files.add(BackingFile.capture(directory.resolve(name+".dat")));
                files.add(BackingFile.capture(directory.resolve(name+".dat_old")));
            }
            files.add(BackingFile.capture(directory.resolve(ModernGenerationQuarantine.FAILURE_MARKER)));
            inherited=describe(null);

            mutated=true;
            for(Slot slot:slots)slot.map.remove(slot.key);
            for(BackingFile file:files)Files.deleteIfExists(file.path());
            level.getDataStorage().set(ModernWorldSavedData.NAME,ModernWorldSavedData.disabled());
            if(ModList.get().isLoaded("hunter_society"))installEmptyCity();
        }

        private void installEmptyCity()throws Exception {
            // Only the installed native owner is touched, and only while the native mod is present.
            ClassLoader loader=DestructionOrdinaryWorldScope.class.getClassLoader();
            Class<?> services=Class.forName("com.huntersandgates.society.SocietyServices",false,loader);
            Class<?> carrier=Class.forName("com.huntersandgates.society.SocietyServicesCarrier",false,loader);
            nativeOwner=services.getMethod("nativeData",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
            Method getServices=carrier.getMethod("hg$getServices"),getQuarantine=carrier.getMethod("hg$getQuarantinedServices");
            oldServices=getServices.invoke(nativeOwner);oldQuarantine=getQuarantine.invoke(nativeOwner);
            Class<?> type=getServices.getReturnType();
            setServices=carrier.getMethod("hg$setServices",type);
            setQuarantine=carrier.getMethod("hg$setQuarantinedServices",getQuarantine.getReturnType());
            Object original=oldServices==null?type.getConstructor().newInstance():oldServices;
            String[] names={"life","commerce","civic","policyRevision","autonomousSummits","autonomousTactics","raidDebriefs","cityLife","transport"};
            Object[] values=new Object[names.length];Class<?>[] types=new Class<?>[names.length];
            for(int index=0;index<names.length;index++) {
                Method getter=type.getMethod(names[index]);types[index]=getter.getReturnType();values[index]=getter.invoke(original);
                if(names[index].equals("cityLife"))values[index]=types[index].getConstructor().newInstance();
            }
            Object isolated=type.getConstructor(types).newInstance(values);
            servicesChanged=true;
            setServices.invoke(nativeOwner,isolated);setQuarantine.invoke(nativeOwner,new Object[]{null});
        }

        void restore()throws Exception {
            if(restored||!mutated)return;restored=true;
            Throwable failure=null;
            try { IOUtilities.waitUntilIOWorkerComplete(); } catch(Throwable error) { failure=error; }
            if(servicesChanged) {
                try { setServices.invoke(nativeOwner,oldServices); }
                catch(Throwable error) { failure=append(failure,error); }
                try { setQuarantine.invoke(nativeOwner,oldQuarantine); }
                catch(Throwable error) { failure=append(failure,error); }
                if(nativeOwner instanceof SavedData data)data.setDirty();
            }
            // Stop the temporary checkpoint from taking part in later saves before restoring bytes.
            for(int index=slots.size()-1;index>=0;index--)
                try { slots.get(index).restore(); } catch(Throwable error) { failure=append(failure,error); }
            for(BackingFile file:files)
                try { file.restore(); } catch(Throwable error) { failure=append(failure,error); }
            if(failure!=null)throw new Exception("Could not restore every original ordinary-world fixture record",failure);
        }

        String describe(BlockPos point) {
            StringBuilder text=new StringBuilder("modernActive=").append(ModernWorldServer.enabled(level));
            try { text.append(", infrastructureActive=").append(InfrastructureServer.checkpointFor(level).isPresent()); }
            catch(Throwable failure) { text.append(", infrastructureError=").append(failure.getClass().getSimpleName()); }
            if(point!=null)text.append(", target=").append(point.toShortString()).append(", loaded=").append(DestructionService.loaded(level,point));
            if(cache!=null)for(String name:RECORD_NAMES) {
                Object value=cache.get(name);text.append(", ").append(name).append('=');
                if(value==null)text.append(cache.containsKey(name)?"cached-absent":"uncached");
                else if(value instanceof ModernWorldSavedData modern)text.append("healthy:").append(modern.healthy()).append("/enabled:").append(modern.enabled());
                else if(value instanceof InfrastructureSavedData infrastructure)text.append("healthy:").append(infrastructure.healthy());
                else if(value instanceof ModernGenerationQuarantine quarantine) {
                    var tag=quarantine.save(new CompoundTag(),level.registryAccess());
                    text.append("schema:").append(tag.getInt("schema")).append("/failed:").append(tag.getBoolean("failed"));
                }else text.append(value.getClass().getSimpleName());
            }
            text.append(", savedFiles=");
            Path directory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
            for(String name:RECORD_NAMES)for(String suffix:List.of(".dat",".dat_old"))
                if(!Files.notExists(directory.resolve(name+suffix)))text.append(name).append(suffix).append(';');
            if(!Files.notExists(directory.resolve(ModernGenerationQuarantine.FAILURE_MARKER)))text.append(ModernGenerationQuarantine.FAILURE_MARKER);
            return text.toString();
        }
    }

    private static Throwable append(Throwable first,Throwable next) {
        if(first==null)return next;first.addSuppressed(next);return first;
    }

    @SuppressWarnings("unchecked") private static Map<Object,Object> map(Object owner,String name)throws Exception {
        Class<?> type=owner instanceof Class<?> clazz?clazz:owner.getClass();
        Field field=type.getDeclaredField(name);field.setAccessible(true);
        Object value=field.get(owner instanceof Class<?>?null:owner);
        if(!(value instanceof Map<?,?>))throw new IllegalStateException("Unexpected native fixture map "+type.getName()+"."+name);
        return (Map<Object,Object>)value;
    }
}
