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
    /** Transient original admission decision, not a saved or published owner. */
    private record Prepared(CityGenerationProvider provider, CityProviderSavedData saved, CityProviderAdmission.Mode mode) {}
    private static final Map<ServerLevel,Admission> ACTIVE=new ConcurrentHashMap<>();
    private static final Map<ServerLevel,Prepared> PREPARED=new ConcurrentHashMap<>();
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
    /** Original ownership preflight for country geography. Planned geometry is
     * itself an input to the final provider hash, so this read-only selection
     * is never exposed through publishedProvider or bindingFor. */
    public static Optional<CityGenerationProvider> geographyProvider(ServerLevel level){
        var prepared=prepare(level);
        if(prepared.mode()!=CityProviderAdmission.Mode.CREATE&&prepared.mode()!=CityProviderAdmission.Mode.RESTORE)
            return Optional.empty();
        if(prepared.provider().planning(level).isEmpty())return admittedProvider(level);
        return Optional.of(prepared.provider());
    }
    /** Only a fully bound native provider can supply runtime generation work. */
    public static Optional<CityGenerationProvider> admittedProvider(ServerLevel level){
        var result=admit(level);
        return result.binding()==null?Optional.empty():Optional.of(result.provider());
    }
    /** Includes an existing unadopted third-party world. Never run legacy
     * construction there, even while the replacement services are incomplete. */
    public static boolean usesReplacementGenerator(ServerLevel level){
        return admit(level).provider()!=null;
    }

    private static Prepared prepare(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        if(!Level.OVERWORLD.equals(level.dimension()))throw new IllegalArgumentException("City provider admission is Overworld-only");
        var existing=PREPARED.get(level);if(existing!=null)return existing;
        var factory=new SavedData.Factory<CityProviderSavedData>(CityProviderSavedData::unreadable,CityProviderSavedData::load,null);
        var saved=level.getDataStorage().get(factory,CityProviderSavedData.NAME);
        var data=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(data,CityProviderSavedData.NAME);
        var provider=CityGenerationProviders.forWorld(level).orElse(null);
        boolean initialized=((ServerLevelData)level.getLevelData()).isInitialized();
        var legacy=provider==null?new LegacyState(false,false):legacyState(level,data,saved==null?null:saved.binding);
        boolean marker=legacy.marker()||(!initialized&&SaveCheckpointGuard.mayHaveCheckpoint(data,CountrySavedData.NAME));
        var mode=CityProviderAdmission.decide(provider!=null,saved!=null,exists,saved!=null&&saved.binding!=null,
                legacy.conflict(),marker,initialized);
        var prepared=new Prepared(provider,saved,mode);
        PREPARED.put(level,prepared);return prepared;
    }

    private static Admission admit(ServerLevel level){
        CountryServer.requireThread(level.getServer());
        var existing=ACTIVE.get(level);if(existing!=null)return existing;
        var prepared=prepare(level);var provider=prepared.provider();var mode=prepared.mode();
        CityProviderBinding binding=null;
        if(mode==CityProviderAdmission.Mode.CREATE||mode==CityProviderAdmission.Mode.RESTORE){
            // Country load precedes the original survey. Never compute or save
            // a partial configuration hash or publish a provisional binding.
            if(provider.planning(level).isPresent()&&com.huntersandgates.worldgen.WorldCityServer.planFor(level).isEmpty())
                return new Admission(provider,null);
            binding=new CityProviderBinding(provider.id().toString(),provider.version(),level.getSeed(),
                    level.dimension().location().toString(),provider.configurationHash(level));
            if(mode==CityProviderAdmission.Mode.RESTORE){
                prepared.saved().binding.requireSame(binding);
                if(provider.planning(level).isPresent()&&!NativePlannedOwnership.compatible(level,
                        level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),prepared.saved().binding,provider))
                    throw new IllegalStateException("Original native planned owners changed before final provider binding");
            }else level.getDataStorage().set(CityProviderSavedData.NAME,CityProviderSavedData.create(binding));
        }
        var admitted=new Admission(provider,binding);
        ACTIVE.put(level,admitted);return admitted;
    }

    /** Only an already bound, explicitly selected native planning codec. */
    public static Optional<CityPlanningIntegration> plannedProvider(ServerLevel level){return publishedProvider(level).flatMap(p->p.planning(level));}
    private static LegacyState legacyState(ServerLevel level,Path data,CityProviderBinding binding){
        var provider=CityGenerationProviders.forWorld(level).orElse(null);
        if(NativePlannedOwnership.compatibleBeforePlanning(level,data,binding,provider))return new LegacyState(true,false);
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

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void loaded(LevelEvent.Load event){
        if(event.getLevel() instanceof ServerLevel level&&Level.OVERWORLD.equals(level.dimension())){
            var admitted=admit(level);var prepared=PREPARED.get(level);
            if((prepared.mode()==CityProviderAdmission.Mode.CREATE||prepared.mode()==CityProviderAdmission.Mode.RESTORE)
                    &&admitted.binding()==null)
                throw new IllegalStateException("Native city policy did not finish before provider publication");
        }
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level){ACTIVE.remove(level);PREPARED.remove(level);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(level->level.getServer()==event.getServer());PREPARED.keySet().removeIf(level->level.getServer()==event.getServer());}
}
