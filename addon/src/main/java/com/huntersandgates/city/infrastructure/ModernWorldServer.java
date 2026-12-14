package com.huntersandgates.city.infrastructure;

import com.huntersandgates.worldgen.HybridStartupProfile;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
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
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Single pre-spawn activation transaction for construction, facilities and transport. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ModernWorldServer {
    private static final Map<ServerLevel,Boolean> ACTIVE=new ConcurrentHashMap<>();
    private static final Map<ServerLevel,Boolean> CANONICAL_FEATURES=new ConcurrentHashMap<>();
    private static final Map<ServerLevel,Boolean> CANONICAL_FEATURE_LIGHT=new ConcurrentHashMap<>();
    private static final Map<ServerLevel,String> NOTICES=new ConcurrentHashMap<>();
    private ModernWorldServer(){}
    private static boolean physicalRuntimeAvailable(){return version("automobility","0.5.0.b")&&version("mtr","4.1.0-beta.2")&&ModList.get().isLoaded("hunter_society");}
    public static boolean available(){return LostCitiesIntegration.available()&&physicalRuntimeAvailable();}
    public static boolean available(ServerLevel level){
        boolean nativeConstruction=WorldCityServer.usesNativeProvider(level)&&com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level)
                .flatMap(p->p.planning(level)).map(p->p.fullInfrastructure(level)).orElse(false);
        return physicalRuntimeAvailable()&&(WorldCityServer.usesNativeProvider(level)?nativeConstruction:LostCitiesIntegration.available());
    }
    private static boolean version(String id,String expected){return ModList.get().getModContainerById(id).map(c->c.getModInfo().getVersion().toString().equals(expected)).orElse(false);}
    public static boolean enabled(ServerLevel level){return Boolean.TRUE.equals(ACTIVE.get(level));}
    public static boolean usesCanonicalFeatures(ServerLevel level){return Boolean.TRUE.equals(CANONICAL_FEATURES.get(level));}
    public static boolean usesCanonicalFeatureLight(ServerLevel level){return Boolean.TRUE.equals(CANONICAL_FEATURE_LIGHT.get(level));}
    public static String status(ServerLevel level){return enabled(level)?"Modern city infrastructure is active. Facilities and routes open as their physical sections generate.":NOTICES.getOrDefault(level,"This world preserves its existing city-generation policy.");}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void loaded(LevelEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!level.dimension().equals(Level.OVERWORLD))return;
        CountryServer.requireThread(level.getServer());ACTIVE.remove(level);CANONICAL_FEATURES.remove(level);CANONICAL_FEATURE_LIGHT.remove(level);NOTICES.remove(level);
        var root=level.getServer().getWorldPath(LevelResource.ROOT);var owner=level.getServer().getSingleplayerProfile();
        if(SaveCheckpointGuard.mayExist(root.resolve("data").resolve(ModernGenerationQuarantine.FAILURE_MARKER)))throw new IllegalStateException("A recorded modern construction failure is preserved. Automatic generation cannot resume or fall back to an older policy.");
        Optional<Boolean> request=owner==null?Optional.empty():NewWorldInfrastructureHandoff.consume(root,owner.getId());if(owner==null)NewWorldInfrastructureHandoff.cancel();
        if(CityProviderServer.usesReplacementGenerator(level)
                &&CityProviderServer.publishedProvider(level).flatMap(provider->provider.planning(level)).filter(value->value.fullInfrastructure(level)).isEmpty()){
            NativeParkingCommissioning.restore(level);
            NOTICES.put(level,InfrastructureServer.planFor(level).isPresent()
                    ?"Native public parking endpoints are commissioned. Taxi and road freight require current loaded pedestrian and vehicle clearance."
                    :"Native replacement generator owns this world. Public parking endpoints require explicit owner commissioning.");
            return;
        }
        var factory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
        ModernWorldSavedData saved=level.getDataStorage().get(factory,ModernWorldSavedData.NAME);
        boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(root.resolve("data"),ModernWorldSavedData.NAME);if(saved==null&&exists)saved=ModernWorldSavedData.unreadableFile();
        if(saved==null&&SaveCheckpointGuard.hasModernDependents(root.resolve("data")))
            throw new IllegalStateException("Modern activation is missing but dependent physical checkpoints remain. Preserve the world; explicit recovery is required.");
        if(saved!=null&&!saved.healthy())throw new IllegalStateException("Modern-world activation is unreadable. Its data is preserved; generation cannot fall back to a conflicting older policy.");
        var nativePlanning=WorldCityServer.usesNativeProvider(level)
                ? CityProviderServer.publishedProvider(level).flatMap(p->p.planning(level))
                : Optional.<com.huntersandgates.worldgen.provider.CityPlanningIntegration>empty();
        boolean nativeConstruction=nativePlanning.map(p->p.fullInfrastructure(level)).orElse(false);
        if(nativeConstruction&&request.isPresent()&&!request.orElseThrow())throw new IllegalStateException("Selected full civilization codec conflicts with the infrastructure-off creation setting");
        boolean fresh=saved==null&&!exists&&request.orElse(nativeConstruction)&&!((ServerLevelData)level.getLevelData()).isInitialized()
                &&WorldCityServer.terrainDiagnosticsFor(level).isPresent()&&RoadNetworkServer.diagnosticsFor(level).map(d->d.createdDuringLoad()&&d.newCityWorld()).orElse(false);
        if(saved==null&&!fresh){
            if(nativeConstruction)throw new IllegalStateException("Existing native civilization cannot acquire a missing construction checkpoint");
            if(request.isPresent())level.getDataStorage().set(ModernWorldSavedData.NAME,ModernWorldSavedData.disabled());return;
        }
        if(saved!=null&&!saved.enabled())return;
        if(!available(level))throw new IllegalStateException("This full modern world requires its saved reviewed city provider and pinned physical vehicle/NPC runtimes. Existing construction is preserved.");
        try{
            ModernGenerationQuarantine.initialize(level);
            ACTIVE.put(level,true);
            CANONICAL_FEATURES.put(level,saved==null||saved.usesCanonicalFeatures());
            CANONICAL_FEATURE_LIGHT.put(level,saved==null||saved.usesCanonicalFeatureLight());
            HybridStartupProfile.phase("infrastructure_setup");
            InfrastructureServer.initialize(level,fresh);
            HybridStartupProfile.phase("physical_road_planning");
            RoadConstructionServer.initialize(level,fresh);
            HybridStartupProfile.phase("rail_planning");
            com.huntersandgates.transport.service.RailInfrastructureServer.initialize(level,fresh);
            HybridStartupProfile.phase("infrastructure_binding");
            if(nativeConstruction)nativePlanning.orElseThrow().bindInfrastructure(level);
            String cities=WorldCityServer.planFor(level).orElseThrow().fingerprint(),roads=RoadNetworkServer.planFor(level).orElseThrow().fingerprint();
            String facilities=InfrastructureServer.planFor(level).orElseThrow().fingerprint(),construction=RoadConstructionServer.planFor(level).orElseThrow().fingerprint();
            String rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow().fingerprint();
            if(saved==null){saved=ModernWorldSavedData.create(true,cities,roads,facilities,construction,rail);level.getDataStorage().set(ModernWorldSavedData.NAME,saved);}
            else if(!saved.matches(cities,roads,facilities,construction,rail))throw new IllegalStateException("Modern-world component identities no longer match the saved activation");
            if(fresh){
                // Freeze the activation and its component records before native
                // spawn preparation can request the first modern FEATURES chunk.
                // A crash during that first construction must not reopen under
                // the previous city-only policy merely because autosave had not run.
                try{
                    Files.createDirectories(root.resolve("data"));
                    HybridStartupProfile.phase("durable_checkpoint");
                    level.getDataStorage().save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                    var tag=net.minecraft.nbt.NbtIo.readCompressed(root.resolve("data").resolve(ModernWorldSavedData.NAME+".dat"),net.minecraft.nbt.NbtAccounter.create(1_048_576));
                    var durable=ModernWorldSavedData.load(tag.getCompound("data"),level.registryAccess());
                    if(!durable.healthy()||!durable.enabled()||!durable.matches(cities,roads,facilities,construction,rail))throw new IllegalStateException("Durable modern activation does not match the frozen plans");
                }catch(java.io.IOException cannotPreserve){throw new IllegalStateException("Modern activation could not be durably saved before construction",cannotPreserve);}
            }
            HybridStartupProfile.phase("after_infrastructure");
            LogUtils.getLogger().info("Modern-world policy active: infrastructure {}, construction {}",facilities,construction);
        }catch(RuntimeException|Error failure){ACTIVE.remove(level);CANONICAL_FEATURES.remove(level);CANONICAL_FEATURE_LIGHT.remove(level);InfrastructureServer.clear(level);RoadConstructionServer.clear(level);com.huntersandgates.transport.service.RailInfrastructureServer.clear(level);NOTICES.put(level,"Modern-world data is preserved and generation is stopped.");throw failure;}
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level){ACTIVE.remove(level);CANONICAL_FEATURES.remove(level);CANONICAL_FEATURE_LIGHT.remove(level);NOTICES.remove(level);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(l->l.getServer()==event.getServer());CANONICAL_FEATURES.keySet().removeIf(l->l.getServer()==event.getServer());CANONICAL_FEATURE_LIGHT.keySet().removeIf(l->l.getServer()==event.getServer());NOTICES.keySet().removeIf(l->l.getServer()==event.getServer());}
}
