package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.*;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.provider.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Explicit append-only storefront admission. The native infrastructure root
 * and original parking endpoints are immutable. This owner stores only typed
 * physical receipts; CityLife owns every property, business, stock and account. */
public final class NativeStorefrontRegistration {
    private NativeStorefrontRegistration(){}
    public record Result(boolean ok,String message,String facility){}
    private record Published(InfrastructurePlan root,InfrastructurePlan view,NativeStorefrontSavedData owner){}
    private static final Map<ServerLevel,Published> ACTIVE=new ConcurrentHashMap<>();
    public static boolean authorized(CommandSourceStack source){return NativeParkingCommissioning.authorized(source);}
    static InfrastructurePlan viewFor(ServerLevel level,InfrastructurePlan root){
        var p=ACTIVE.get(level);return p!=null&&p.root==root?p.view:root;
    }
    static boolean registered(ServerLevel level,String id){
        var p=ACTIVE.get(level);return p!=null&&InfrastructureServer.checkpointFor(level).map(c->c.plan()==p.root).orElse(false)
                &&p.view.facility(id).map(InfrastructurePlan.Facility::nativeStorefront).orElse(false);
    }
    static boolean ready(ServerLevel level,String id){
        var p=ACTIVE.get(level);if(!registered(level,id)||!p.owner.entry(id).committed())return false;
        var city=SocietyServices.publishedCityState(level.getServer()).orElse(null);if(city==null)return false;
        try{requireProperty(city,p.view.facility(id).orElseThrow());}
        catch(IllegalStateException unavailable){return false;}
        return NativeStorefrontObservation.matches(level,p.owner.entry(id).endpoint());
    }
    public static Result inspect(CommandSourceStack source,int x,int z){
        return inspect(source,x,z,FacilityKind.SHOP);
    }
    public static Result inspectWorkshop(CommandSourceStack source,int x,int z){
        return inspect(source,x,z,FacilityKind.WORKSHOP);
    }
    public static Result inspectHome(CommandSourceStack source,int x,int z){return inspect(source,x,z,FacilityKind.HOUSE);}
    public static Result inspectPolice(CommandSourceStack source,int x,int z){return inspect(source,x,z,FacilityKind.POLICE);}
    private static Optional<NativeStorefrontEndpoint> observe(ServerLevel level,int x,int z,FacilityKind kind){
        return switch(kind){
            case SHOP->NativeStorefrontObservation.observe(level,x,z);
            case WORKSHOP->NativeStorefrontObservation.observeWorkshop(level,x,z);
            case HOUSE->NativeStorefrontObservation.observeHome(level,x,z);
            case POLICE->NativeStorefrontObservation.observePolice(level,x,z);
            default->Optional.empty();
        };
    }
    private static String requirements(FacilityKind kind){
        return switch(kind){
            case HOUSE->"original HouseLot with two complete reachable ground-floor beds";
            case POLICE->"original City hall or Courthouse GovernmentBuildingLot with reachable ground-floor lectern and bell";
            case WORKSHOP->"original StoreBuildingLot with reachable ground-floor crafting table, furnace and anvil";
            default->"original StoreBuildingLot";
        };
    }
    private static Result inspect(CommandSourceStack source,int x,int z,FacilityKind kind){
        if(!authorized(source))return new Result(false,"Only the world owner or a dedicated permission-4 operator may inspect storefronts.","");
        var e=observe(source.getLevel(),x,z,kind).orElse(null);
        if(e==null)return new Result(false,"No complete loaded "+requirements(kind)+", usable doorway and pedestrian access to an adjacent native road. No chunks were requested.","");
        String classification=e.use()==null?e.retail().trade()+" ("+e.retail().scale()+")":e.use().nativeType()+"; "+e.use().interior()+"; explicit "+kind.name()+" use";
        return new Result(true,e.facilityId()+"; "+classification+"; door "+e.door()+"; public service "+e.entrance()
                +(e.workshop()!=null?"; crafting "+e.workshop().crafting().position()+"; furnace "+e.workshop().furnace().position()+"; anvil "+e.workshop().anvil().position():"")
                +(e.use()!=null?"; physical fixtures "+e.use().fixtures().stream().map(NativeBuildingUse.Fixture::position).toList():"")
                +"; observed receipt "+e.fingerprint()+". Registration uses the existing CityLife "+e.facilityKind().name()+" owner; native inventories and residents are not adopted.",e.facilityId());
    }
    public static Result register(CommandSourceStack source,int x,int z){
        return register(source,x,z,FacilityKind.SHOP);
    }
    public static Result registerWorkshop(CommandSourceStack source,int x,int z){
        return register(source,x,z,FacilityKind.WORKSHOP);
    }
    public static Result registerHome(CommandSourceStack source,int x,int z){return register(source,x,z,FacilityKind.HOUSE);}
    public static Result registerPolice(CommandSourceStack source,int x,int z){return register(source,x,z,FacilityKind.POLICE);}
    private static Result register(CommandSourceStack source,int x,int z,FacilityKind kind){
        if(!authorized(source))return new Result(false,"Only the world owner or a dedicated permission-4 operator may register storefronts.","");
        CountryServer.requireThread(source.getServer());
        if(source.getLevel()!=source.getServer().overworld()||!ModList.get().isLoaded("hunter_society"))
            return new Result(false,"Native storefront registration requires the original Society owner in the Overworld.","");
        try{
            var observed=observe(source.getLevel(),x,z,kind).orElseThrow(()->new IllegalStateException("No complete loaded "+requirements(kind)
                    +" with a usable doorway and adjacent native road connector. No chunks were requested."));
            var level=source.getLevel();var root=ensureRoot(source);var data=checkpoint(level);
            if(data!=null){requireSource(data,root);if(!compatibleCheckpoint(level,root.nativeBinding().orElseThrow()))throw new IllegalStateException("Native storefront primary/recovery evidence is unavailable or conflicts with its source");}
            var state=SocietyServices.state(source.getServer());if(state==null)throw new IllegalStateException("Preserved Society state is unavailable");
            var city=state.cityLife();
            if(data==null)data=NativeStorefrontSavedData.create(root.nativeBinding().orElseThrow(),root.fingerprint());
            var old=data.entry(observed.facilityId());
            if(old!=null&&!old.endpoint().equals(observed))throw new IllegalStateException("That native lot is already registered with a different frozen doorway or classification; preserve it for explicit recovery");
            var all=new ArrayList<>(data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList());
            if(old==null)all.add(observed);
            var view=root.withStorefronts(all); // reject overlap with original parking before authorizing anything
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(city));
            validateAdditions(copy,root,data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList());
            registerCity(copy,view.facility(observed.facilityId()).orElseThrow());
            if(!NativeStorefrontObservation.matches(level,observed))throw new IllegalStateException("Storefront physical observations changed before registration");
            UUID actor=source.getEntity() instanceof ServerPlayer player?player.getUUID()
                    :UUID.nameUUIDFromBytes("huntersgates:dedicated-server-owner".getBytes(StandardCharsets.UTF_8));
            data.prepare(observed,actor);
            level.getDataStorage().set(NativeStorefrontSavedData.NAME,data);
            saveRegistry(level,data); // durable typed authorization precedes the original economic bootstrap
            resume(level,root,data);
            return new Result(true,(old==null?"Registered":"Verified existing")+" "+observed.facilityKind().name()+" "+observed.facilityId()
                    +" through the original CityLife property/household/business owner. No blocks, native inventories, native residents or food supplier bindings were changed.",observed.facilityId());
        }catch(IllegalArgumentException|IllegalStateException unavailable){return new Result(false,unavailable.getMessage(),"");}
    }
    private static InfrastructurePlan ensureRoot(CommandSourceStack source){
        var level=source.getLevel();var root=NativeParkingCommissioning.checkpoint(level);
        InfrastructurePlan proposed;
        if(root!=null){
            if(!root.healthy()||!root.plan().nativePlan())throw new IllegalStateException("An existing infrastructure checkpoint cannot be replaced");
            proposed=root.plan();
        }else{
            if(SaveCheckpointGuard.mayHaveCheckpoint(directory(level),NativeStorefrontSavedData.NAME))throw new IllegalStateException("Native storefront records have lost their original infrastructure root; preserve the world for recovery");
            var binding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("No admitted native city provider"));
            var countries=CountryServer.publishedCountries(source.getServer()).orElseThrow(()->new IllegalStateException("Country records are unavailable"));
            proposed=InfrastructurePlan.nativeStorefrontBase(level.getSeed(),CitySitePlan.of(level.getSeed(),countries).fingerprint(),binding);
        }
        var result=NativeParkingCommissioning.commission(source,proposed,proposed.fingerprint());
        if(!result.ok())throw new IllegalStateException(result.message());return proposed;
    }
    static void restore(ServerLevel level){
        var data=checkpoint(level);if(data==null)return;
        var root=NativeParkingCommissioning.checkpoint(level);
        if(root==null||!root.healthy()||!root.nativeCommitted())throw new IllegalStateException("Storefront receipts require the original committed native infrastructure root");
        requireSource(data,root.plan());
        if(!compatibleCheckpoint(level,root.plan().nativeBinding().orElseThrow()))throw new IllegalStateException("Storefront checkpoint copies conflict with their native source");
        resume(level,root.plan(),data);
    }
    private static void resume(ServerLevel level,InfrastructurePlan root,NativeStorefrontSavedData data){
        if(!ModList.get().isLoaded("hunter_society"))throw new IllegalStateException("The original Society owner is required to restore storefronts; its records are preserved");
        var services=SocietyServices.state(level.getServer());if(services==null)throw new IllegalStateException("Preserved Society state is unavailable");
        var city=services.cityLife();var view=root.withStorefronts(data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList());
        validateAdditions(city,root,data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList());
        for(var entry:data.entries()){
            var facility=view.facility(entry.endpoint().facilityId()).orElseThrow();
            if(entry.committed()){requireProperty(city,facility);continue;}
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(city));registerCity(copy,facility);
            registerCity(city,facility);
            saveCity(level,city);
            data.commit(facility.id());saveRegistry(level,data);
        }
        // Only committed receipts enter ordinary lookup, shopping and readiness.
        ACTIVE.put(level,new Published(root,view,data));
    }
    static List<NativeStorefrontEndpoint> allowedForRestore(ServerLevel level,InfrastructurePlan root){
        var data=checkpoint(level);if(data==null)return List.of();requireSource(data,root);
        if(!compatibleCheckpoint(level,root.nativeBinding().orElseThrow()))throw new IllegalStateException("Storefront primary/recovery source is unavailable");
        return data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList();
    }
    /** Exact additional property identities only; pending authorized entries may
     * be absent until their original economic owner is durably reconciled. */
    static void validateAdditions(CityLifeState city,InfrastructurePlan root,List<NativeStorefrontEndpoint> allowed){
        var view=root.withStorefronts(allowed);
        if(!city.infrastructureFingerprint().isEmpty()&&!city.infrastructureFingerprint().equals(root.fingerprint()))
            throw new IllegalStateException("CityLife belongs to another infrastructure root");
        for(var property:city.properties()){
            var f=view.facility(property.id()).orElseThrow(()->new IllegalStateException("CityLife contains a property absent from the exact native receipts"));
            if(f.nativeStorefront())requireProperty(city,f);
        }
    }
    static void registerCity(CityLifeState city,InfrastructurePlan.Facility facility){
        if(!facility.nativeStorefront())throw new IllegalArgumentException("Not a typed native storefront");
        var existing=city.property(facility.id());
        if(existing==null&&!city.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address()))
            throw new IllegalStateException("CityLife lacks capacity or founding funds for this complete property");
        requireProperty(city,facility); // never recreate a missing business under an existing deed
    }
    static void requireProperty(CityLifeState city,InfrastructurePlan.Facility facility){
        var p=city.property(facility.id());var b=city.business(facility.id());
        boolean home=facility.storefront().use() instanceof NativeBuildingUse.Home;
        if(p==null||!p.kind().equals(facility.kind().name())||p.country()!=facility.countryId()||p.city()!=facility.cityId()
                ||!p.address().equals(facility.address())
                ||(home?b!=null||!city.nativeHomeFounded(facility.id()):b==null||b.country()!=facility.countryId()
                    ||facility.kind()==FacilityKind.WORKSHOP&&b.job()!=CityLifeState.Job.ENGINEER
                    ||facility.kind()==FacilityKind.POLICE&&b.job()!=CityLifeState.Job.POLICE))
            throw new IllegalStateException("The native ground-floor receipt and original CityLife owners disagree");
    }
    private static void requireSource(NativeStorefrontSavedData data,InfrastructurePlan root){
        if(!data.healthy()||!root.nativePlan()||!data.infrastructure().equals(root.fingerprint())
                ||!data.binding().equals(root.nativeBinding().orElseThrow()))throw new IllegalStateException("Native storefront records are unreadable or belong to another source");
        root.withStorefronts(data.entries().stream().map(NativeStorefrontSavedData.Entry::endpoint).toList());
    }
    static NativeStorefrontSavedData checkpoint(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        var data=level.getDataStorage().get(new SavedData.Factory<NativeStorefrontSavedData>(NativeStorefrontSavedData::unreadableFile,NativeStorefrontSavedData::load,null),NativeStorefrontSavedData.NAME);
        return data==null&&SaveCheckpointGuard.mayHaveCheckpoint(directory(level),NativeStorefrontSavedData.NAME)?NativeStorefrontSavedData.unreadableFile():data;
    }
    public static boolean compatibleCheckpoint(ServerLevel level,CityProviderBinding binding){
        if(binding==null)return false;
        try{
            var data=checkpoint(level);var root=NativeParkingCommissioning.checkpoint(level);
            if(data==null||root==null||!root.healthy()||!root.plan().nativePlan()||!binding.equals(root.plan().nativeBinding().orElse(null)))return false;
            requireSource(data,root.plan());
            var primary=PrimarySavedDataCheckpoint.read(directory(level).resolve(NativeStorefrontSavedData.NAME+".dat"),4*1024*1024).orElse(null);
            if(primary==null)return false;var disk=NativeStorefrontSavedData.load(primary,level.registryAccess());
            if(!data.extendsReceipt(disk))return false;
            var old=directory(level).resolve(NativeStorefrontSavedData.NAME+".dat_old");
            if(SaveCheckpointGuard.mayExist(old)){
                var prior=PrimarySavedDataCheckpoint.read(old,4*1024*1024).orElse(null);
                if(prior==null||!disk.extendsReceipt(NativeStorefrontSavedData.load(prior,level.registryAccess())))return false;
            }return true;
        }catch(RuntimeException unavailable){return false;}
    }
    private static Path directory(ServerLevel level){return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");}
    private static void force(Path file)throws java.io.IOException{
        try(var channel=FileChannel.open(file,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){channel.force(true);}
    }
    private static void saveRegistry(ServerLevel level,NativeStorefrontSavedData data){
        boolean ok=false;
        try{
            var expected=data.save(new CompoundTag(),level.registryAccess());data.setDirty();
            var path=directory(level).resolve(NativeStorefrontSavedData.NAME+".dat");data.save(path.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            if(data.isDirty())throw new IllegalStateException("Native storefront authorization save failed; retry the same registration");
            force(path);
            var root=PrimarySavedDataCheckpoint.read(path,4*1024*1024).orElseThrow(()->new IllegalStateException("Native storefront primary readback is unavailable"));
            if(!expected.equals(root))throw new IllegalStateException("Native storefront primary differs from its exact live receipt");ok=true;
        }catch(java.io.IOException failure){throw new IllegalStateException("Could not preserve native storefront authorization; retry the same registration",failure);}
        finally{if(!ok)data.setDirty();}
    }
    private static void saveCity(ServerLevel level,CityLifeState city){
        var owner=SocietyServices.publishedNativeOwner(level.getServer()).orElseThrow(()->new IllegalStateException("Original Society owner is unavailable"));
        boolean ok=false;
        try{
            var access=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var names=access.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==owner).map(Map.Entry::getKey).toList();
            if(names.size()!=1)throw new IllegalStateException("Society has no unique native storage identity");
            var path=access.huntersgates$dataFile(names.getFirst()).toPath();
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IllegalStateException("The original Society primary is missing");
            var expected=CityLifeCodec.encode(city);owner.setDirty();owner.save(path.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            if(owner.isDirty())throw new IllegalStateException("Original Society save failed; prepared storefront authorization is retained");
            force(path);var disk=SocietyServicesStorage.readPrimaryCity(path).orElseThrow(()->new IllegalStateException("Original CityLife primary readback is unavailable"));
            if(!expected.equals(CityLifeCodec.encode(disk))||!expected.equals(CityLifeCodec.encode(city)))throw new IllegalStateException("Original CityLife primary did not retain exact storefront state");ok=true;
        }catch(java.io.IOException failure){throw new IllegalStateException("Could not preserve original CityLife storefront registration",failure);}
        finally{if(!ok)owner.setDirty();}
    }
    /** FML reflects every declared method on an automatic subscriber. Keep
     * that reflection away from optional Society types captured by private
     * persistence lambdas in the registration implementation. */
    @EventBusSubscriber(modid=HuntersGates.ID)
    public static final class Lifecycle {
        private Lifecycle(){}
        @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
        @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(l->l.getServer()==event.getServer());}
    }
}
