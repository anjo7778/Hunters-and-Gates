package com.huntersandgates.worldgen.provider;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.transport.RoadNetworkSavedData;
import com.huntersandgates.worldgen.WorldCitySavedData;
import com.huntersandgates.worldgen.CityGenerationQuarantineSavedData;
import com.huntersandgates.worldgen.CityStructureOracleSavedData;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Single provider admission owner, before country and legacy city initialization.
 * Native lot metadata is not proof of infrastructure commissioning. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityProviderServer {
    public static final String CHECKPOINT=CityProviderSavedData.NAME;
    private record Admission(CityGenerationProvider provider, CityProviderBinding binding) {}
    private record LegacyState(boolean marker, boolean conflict) {}
    private static final Map<ServerLevel,Admission> ACTIVE=new ConcurrentHashMap<>();
    private CityProviderServer(){}

    public static Optional<CityProviderBinding> bindingFor(ServerLevel level){
        return Optional.ofNullable(ACTIVE.get(level)).map(Admission::binding);
    }
    /** Read-only query: never initializes or adopts a provider. */
    public static Optional<CityGenerationProvider> publishedProvider(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        var result=ACTIVE.get(level);
        return result==null||result.binding()==null?Optional.empty():Optional.of(result.provider());
    }
    /** Only a bound native provider can supply a new country origin. */
    public static Optional<CityGenerationProvider> admittedProvider(ServerLevel level){
        // A typed country-planning codec must install geography before its
        // final provider fingerprint can include that geometry. The existing
        // WorldCity owner validates its saved policy; binding follows at LOW.
        var planned=CityGenerationProviders.forWorld(level).filter(p->p.planning(level).isPresent());
        if(planned.isPresent()){
            CountryServer.requireThread(level.getServer());
            var saved=level.getDataStorage().get(new SavedData.Factory<CityProviderSavedData>(CityProviderSavedData::unreadable,CityProviderSavedData::load,null),CityProviderSavedData.NAME);
            boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),CityProviderSavedData.NAME);
            CityProviderAdmission.decide(true,saved!=null,exists,saved!=null&&saved.binding!=null,false,false,
                    ((ServerLevelData)level.getLevelData()).isInitialized());
            if(saved!=null){
                var binding=saved.binding;var selected=planned.orElseThrow();
                if(!binding.provider().equals(selected.id().toString())||!binding.version().equals(selected.version())
                        ||binding.seed()!=level.getSeed()||!binding.dimension().equals(level.dimension().location().toString()))
                    throw new IllegalStateException("Saved native planning provider identity changed; preserve the world");
            }
            return planned;
        }
        var result=admit(level);
        return result.binding()==null?Optional.empty():Optional.of(result.provider());
    }
    /** Includes an existing unadopted third-party world. Never run legacy
     * construction there, even while the replacement services are incomplete. */
    public static boolean usesReplacementGenerator(ServerLevel level){
        // Explicit HG-native planning owns the full city transaction. The
        // unmanaged replacement path only commissions observed endpoints.
        if(CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level)).isPresent())return false;
        return admit(level).provider()!=null;
    }

    private static Admission admit(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        if(!Level.OVERWORLD.equals(level.dimension()))throw new IllegalArgumentException("City provider admission is Overworld-only");
        var existing=ACTIVE.get(level);if(existing!=null)return existing;
        var factory=new SavedData.Factory<CityProviderSavedData>(CityProviderSavedData::unreadable,CityProviderSavedData::load,null);
        var saved=level.getDataStorage().get(factory,CityProviderSavedData.NAME);
        var data=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(data,CityProviderSavedData.NAME);
        var provider=CityGenerationProviders.forWorld(level).orElse(null);
        boolean initialized=((ServerLevelData)level.getLevelData()).isInitialized();
        var legacy=provider==null?new LegacyState(false,false):legacyState(level,data,saved==null?null:saved.binding);
        var planning=provider==null?Optional.<CityPlanningIntegration>empty():provider.planning(level);
        if(planning.isPresent()){
            var city=level.getDataStorage().get(new SavedData.Factory<WorldCitySavedData>(WorldCitySavedData::unreadableFile,WorldCitySavedData::load,null),WorldCitySavedData.NAME);
            var geometry=com.huntersandgates.worldgen.WorldCityServer.planFor(level).orElseThrow(()->new IllegalStateException("Native planning must install its original saved geometry before provider binding"));
            if(city==null||!city.healthy()||!city.usesNativeProvider()||!city.matches(geometry)
                    ||!city.providerPolicy().equals(planning.orElseThrow().policy())
                    ||initialized&&saved==null
                    ||SaveCheckpointGuard.mayHaveCheckpoint(data,com.huntersandgates.city.infrastructure.NativeStorefrontSavedData.NAME)
                    ||SaveCheckpointGuard.mayExist(data.resolve(ModernGenerationQuarantine.FAILURE_MARKER)))
                throw new IllegalStateException("Native planning records do not authorize this provider binding; preserve the world");
            var activation=level.getDataStorage().get(new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null),ModernWorldSavedData.NAME);
            if(activation==null&&SaveCheckpointGuard.mayHaveCheckpoint(data,ModernWorldSavedData.NAME)
                    ||activation!=null&&!activation.healthy())throw new IllegalStateException("Native activation is unreadable; preserve the original records");
            legacy=new LegacyState(false,false);
        }
        boolean marker=legacy.marker()||(!initialized&&SaveCheckpointGuard.mayHaveCheckpoint(data,CountrySavedData.NAME));
        var mode=CityProviderAdmission.decide(provider!=null,saved!=null,exists,saved!=null&&saved.binding!=null,
                legacy.conflict(),marker,initialized);
        CityProviderBinding binding=null;
        if(mode==CityProviderAdmission.Mode.CREATE||mode==CityProviderAdmission.Mode.RESTORE){
            binding=new CityProviderBinding(provider.id().toString(),provider.version(),level.getSeed(),
                    level.dimension().location().toString(),provider.configurationHash(level));
            if(mode==CityProviderAdmission.Mode.RESTORE)saved.binding.requireSame(binding);
            else level.getDataStorage().set(CityProviderSavedData.NAME,CityProviderSavedData.create(binding));
        }
        var admitted=new Admission(provider,binding);
        ACTIVE.put(level,admitted);return admitted;
    }

    private static LegacyState legacyState(ServerLevel level,Path data,CityProviderBinding binding){
        var storage=level.getDataStorage();
        var city=storage.get(new SavedData.Factory<WorldCitySavedData>(WorldCitySavedData::unreadableFile,WorldCitySavedData::load,null),WorldCitySavedData.NAME);
        var modern=storage.get(new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null),ModernWorldSavedData.NAME);
        boolean cityFile=SaveCheckpointGuard.mayHaveCheckpoint(data,WorldCitySavedData.NAME);
        boolean modernFile=SaveCheckpointGuard.mayHaveCheckpoint(data,ModernWorldSavedData.NAME);
        boolean conflict=(city==null?cityFile:!city.healthy()||city.enabled())
                ||(modern==null?modernFile:!modern.healthy()||modern.enabled())
                ||java.util.List.of("huntersgates_road_construction","huntersgates_rail_infrastructure","huntersgates_waterway_survey","huntersgates_modern_generation_quarantine")
                        .stream().anyMatch(name->SaveCheckpointGuard.mayHaveCheckpoint(data,name))
                ||SaveCheckpointGuard.mayHaveCheckpoint(data,com.huntersandgates.city.infrastructure.InfrastructureSavedData.NAME)
                        &&!com.huntersandgates.city.infrastructure.NativeParkingCommissioning.compatibleCheckpoint(level,binding)
                ||SaveCheckpointGuard.mayHaveCheckpoint(data,com.huntersandgates.city.infrastructure.NativeStorefrontSavedData.NAME)
                        &&!com.huntersandgates.city.infrastructure.NativeStorefrontRegistration.compatibleCheckpoint(level,binding)
                ||SaveCheckpointGuard.mayHaveCheckpoint(data,RoadNetworkSavedData.NAME)
                ||SaveCheckpointGuard.mayHaveCheckpoint(data,CityGenerationQuarantineSavedData.NAME)
                ||SaveCheckpointGuard.mayHaveCheckpoint(data,CityStructureOracleSavedData.NAME)
                ||SaveCheckpointGuard.mayExist(data.resolve(ModernGenerationQuarantine.FAILURE_MARKER));
        // Older bound replacement worlds may contain a healthy disabled
        // legacy marker. A new binding must never adopt an existing marker.
        return new LegacyState(cityFile||modernFile||city!=null||modern!=null,conflict);
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void loaded(LevelEvent.Load event){
        if(event.getLevel() instanceof ServerLevel level&&Level.OVERWORLD.equals(level.dimension()))admit(level);
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)ACTIVE.remove(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(level->level.getServer()==event.getServer());}
}
