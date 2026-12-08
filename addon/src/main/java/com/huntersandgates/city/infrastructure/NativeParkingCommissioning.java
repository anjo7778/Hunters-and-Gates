package com.huntersandgates.city.infrastructure;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Explicit owner-authorized adoption into the existing infrastructure and
 * CityLife owners. The prepared receipt is durable before the existing economic
 * bootstrap runs; replay is idempotent and never changes the frozen manifest. */
public final class NativeParkingCommissioning {
    private NativeParkingCommissioning(){}
    public record Result(boolean ok,String message,String fingerprint){}

    /** Integrated-world owner or a dedicated server's permission-4 operator.
     * This is an economic/public-property action, not the level-2 damage role. */
    public static boolean authorized(CommandSourceStack source){
        if(source==null)return false;
        return source.getServer().isDedicatedServer()?source.hasPermission(4)
                :source.getEntity() instanceof ServerPlayer player&&CountryServer.canEdit(player);
    }
    public static InfrastructurePlan draft(ServerLevel level,List<NativeParkingEndpoint> endpoints){
        CountryServer.requireThread(level.getServer());
        var binding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("No admitted native provider"));
        var countries=CountryServer.publishedCountries(level.getServer()).orElseThrow(()->new IllegalStateException("Country owner is unavailable"));
        return InfrastructurePlan.nativeParking(level.getSeed(),CitySitePlan.of(level.getSeed(),countries).fingerprint(),binding,endpoints);
    }

    public static Result commission(CommandSourceStack source,InfrastructurePlan proposed,String exactFingerprint){
        var server=source.getServer();CountryServer.requireThread(server);
        if(!authorized(source))return new Result(false,"Only the world owner or a dedicated permission-4 operator may commission public endpoints.","");
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            return new Result(false,"The original Hunter Society economic owner is unavailable; no native parking records or funds were created.","");
        var level=source.getLevel();
        if(level!=server.overworld()||proposed==null||!proposed.nativePlan()||!proposed.fingerprint().equals(exactFingerprint))
            return new Result(false,"Confirm the exact complete native endpoint manifest in the Overworld.","");
        try{
            requireIdentity(level,proposed);
            var existing=checkpoint(level);
            if(existing!=null){
                if(!existing.healthy()||!existing.plan().nativePlan()||!existing.plan().fingerprint().equals(exactFingerprint))
                    throw new IllegalStateException("An existing infrastructure checkpoint cannot be replaced or extended");
                resume(level,existing);return new Result(true,"The same native public endpoints are already commissioned; no additional bootstrap was issued.",exactFingerprint);
            }
            for(var f:proposed.facilities())if(!NativeParkingObservation.matches(level,f.nativeEndpoint()))
                throw new IllegalStateException("A selected original parking lot, pedestrian connector or road berth is unloaded or changed");
            var services=SocietyServices.state(server);if(services==null)throw new IllegalStateException("Preserved Society records are unavailable");
            // Complete all validation on a detached copy before changing either owner.
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(services.cityLife()));register(copy,proposed);
            UUID actor=source.getEntity() instanceof ServerPlayer player?player.getUUID():
                    UUID.nameUUIDFromBytes("huntersgates:dedicated-server-owner".getBytes(StandardCharsets.UTF_8));
            var prepared=InfrastructureSavedData.prepareNative(proposed,actor);
            level.getDataStorage().set(InfrastructureSavedData.NAME,prepared);
            durableInfrastructure(level,prepared); // durable authorization precedes all CityLife mutation
            resume(level,prepared);
            return new Result(true,"Commissioned "+proposed.facilities().size()+" real public parking endpoints for taxi and road freight through the existing CityLife and transport owners.",exactFingerprint);
        }catch(IllegalArgumentException|IllegalStateException unavailable){
            return new Result(false,unavailable.getMessage(),exactFingerprint);
        }
    }

    /** Restore only a previously authorized typed checkpoint. This runs before
     * publication and does not require or load any endpoint chunks. Live use is
     * independently held until those exact physical observations are available. */
    static void restore(ServerLevel level){
        CountryServer.requireThread(level.getServer());var saved=checkpoint(level);if(saved==null)return;
        if(!saved.healthy()||!saved.plan().nativePlan())throw new IllegalStateException("Native infrastructure checkpoint is unreadable or belongs to another generation source");
        requireIdentity(level,saved.plan());resume(level,saved);
    }

    private static void resume(ServerLevel level,InfrastructureSavedData saved){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))throw new IllegalStateException("The original Hunter Society owner is required to restore this native parking checkpoint; its records are preserved");
        var services=SocietyServices.state(level.getServer());if(services==null)throw new IllegalStateException("Preserved Society records are unavailable");
        var state=services.cityLife();var plan=saved.plan();
        var storefronts=NativeStorefrontRegistration.allowedForRestore(level,plan);
        if(saved.nativeCommitted()){
            requireRegistered(state,plan,storefronts); // committed public money/property cannot be silently recreated
        }else{
            var copy=CityLifeCodec.decode(CityLifeCodec.encode(state));register(copy,plan,storefronts);
            register(state,plan,storefronts);SocietyServices.changed(level.getServer());
            durableSociety(level,state); // original economic owner, no second wallet or journal
            saved.commitNative();durableInfrastructure(level,saved);
        }
        InfrastructureServer.publishNative(level,saved);
    }

    /** Pure owner reconciliation used for preflight and authorized recovery.
     * PARKING retains the original one-million-per-country public bootstrap;
     * it creates no business, household, civilian, grant or additional ledger. */
    static void register(CityLifeState state,InfrastructurePlan plan){
        register(state,plan,List.of());
    }
    private static void register(CityLifeState state,InfrastructurePlan plan,List<NativeStorefrontEndpoint> storefronts){
        NativeStorefrontRegistration.validateAdditions(state,plan,storefronts);
        if(!plan.nativePlan()||!state.infrastructureFingerprint().isEmpty()&&!state.infrastructureFingerprint().equals(plan.fingerprint())
                ||state.properties().stream().anyMatch(p->plan.withStorefronts(storefronts).facility(p.id()).isEmpty()))
            throw new IllegalStateException("Existing CityLife property identity conflicts with the frozen native manifest");
        if(!state.bind(plan.fingerprint()))throw new IllegalStateException("CityLife is bound to another infrastructure plan");
        for(var f:plan.facilities())state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
        requireRegistered(state,plan,storefronts);
    }
    static void requireRegistered(CityLifeState state,InfrastructurePlan plan){
        requireRegistered(state,plan,List.of());
    }
    private static void requireRegistered(CityLifeState state,InfrastructurePlan plan,List<NativeStorefrontEndpoint> storefronts){
        NativeStorefrontRegistration.validateAdditions(state,plan,storefronts);
        long extras=state.properties().stream().filter(p->plan.facility(p.id()).isEmpty()).count();
        if(!state.infrastructureFingerprint().equals(plan.fingerprint())||state.properties().size()!=plan.facilities().size()+extras)
            throw new IllegalStateException("The native commissioning receipt and CityLife owner disagree");
        for(var f:plan.facilities()){
            var p=state.property(f.id());
            if(p==null||!p.kind().equals("PARKING")||p.country()!=f.countryId()||p.city()!=f.cityId()||!p.address().equals(f.address())
                    ||!p.owner().equals(CityLifeState.Owner.publicOwner(f.countryId()))||p.locked()||p.renter()!=null||p.listed())
                throw new IllegalStateException("Native parking requires the exact existing PUBLIC property and permission");
        }
    }
    private static void requireIdentity(ServerLevel level,InfrastructurePlan plan){
        if(!Level.OVERWORLD.equals(level.dimension())||!plan.nativePlan()||plan.seed()!=level.getSeed())throw new IllegalStateException("Native manifest belongs to another level");
        var current=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("Native provider is not admitted"));
        plan.nativeBinding().orElseThrow().requireSame(current);
        var countries=CountryServer.publishedCountries(level.getServer()).orElseThrow(()->new IllegalStateException("Country records are unavailable"));
        if(!plan.geometryFingerprint().equals(CitySitePlan.of(level.getSeed(),countries).fingerprint()))throw new IllegalStateException("Native manifest belongs to another political geography");
    }
    static InfrastructureSavedData checkpoint(ServerLevel level){
        var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
        var saved=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
        if(saved==null&&SaveCheckpointGuard.mayHaveCheckpoint(directory(level),InfrastructureSavedData.NAME))return InfrastructureSavedData.unreadableFile();
        return saved;
    }

    /** Admission classifies every existing primary/recovery copy by exact
     * source. A missing, corrupt, legacy or foreign copy is never waived. */
    public static boolean compatibleCheckpoint(ServerLevel level,CityProviderBinding binding){
        if(binding==null)return false;
        try{
            var saved=checkpoint(level);
            if(saved==null||!saved.healthy()||!saved.plan().nativePlan()||!saved.plan().nativeBinding().filter(binding::equals).isPresent())return false;
            for(String suffix:List.of(".dat",".dat_old")){
                var path=directory(level).resolve(InfrastructureSavedData.NAME+suffix);
                if(!SaveCheckpointGuard.mayExist(path))continue;
                if(!Files.isRegularFile(path))return false;
                var read=InfrastructureSavedData.load(NbtIo.readCompressed(path,NbtAccounter.create(4*1024*1024)).getCompound("data"),level.registryAccess());
                if(!read.healthy()||!read.plan().nativePlan()||!read.plan().fingerprint().equals(saved.plan().fingerprint())
                        ||!read.plan().nativeBinding().filter(binding::equals).isPresent()
                        ||!read.nativeCommissioner().equals(saved.nativeCommissioner()))return false;
            }return true;
        }catch(java.io.IOException|RuntimeException unreadable){return false;}
    }
    private static java.nio.file.Path directory(ServerLevel level){return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");}
    private static void flush(ServerLevel level){level.getDataStorage().save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();}
    private static void durableInfrastructure(ServerLevel level,InfrastructureSavedData expected){
        try{
            Files.createDirectories(directory(level));flush(level);
            var read=InfrastructureSavedData.load(NbtIo.readCompressed(directory(level).resolve(InfrastructureSavedData.NAME+".dat"),NbtAccounter.create(4*1024*1024)).getCompound("data"),level.registryAccess());
            if(!read.healthy()||!read.plan().fingerprint().equals(expected.plan().fingerprint())
                    ||read.nativeCommitted()!=expected.nativeCommitted()||!read.nativeCommissioner().equals(expected.nativeCommissioner()))
                throw new IllegalStateException("Durable native infrastructure receipt does not match the authorized manifest");
        }catch(java.io.IOException failure){throw new IllegalStateException("Could not durably preserve native commissioning",failure);}
    }
    private static void durableSociety(ServerLevel level,CityLifeState state){
        try{
            flush(level);
            var root=NbtIo.readCompressed(directory(level).resolve("hunter_society.dat"),NbtAccounter.create(128L*1024*1024));
            var services=root.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            if(!services.contains("citylife",Tag.TAG_BYTE_ARRAY)
                    ||!Arrays.equals(services.getByteArray("citylife"),CityLifeCodec.encode(state).getBytes(StandardCharsets.UTF_8)))
                throw new IllegalStateException("Original Society owner did not durably retain the exact native public property and economic state");
        }catch(java.io.IOException failure){throw new IllegalStateException("Could not durably preserve original CityLife commissioning",failure);}
    }
}
