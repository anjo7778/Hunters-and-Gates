package com.huntersandgates.city.infrastructure;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.CityStreetProviders;
import com.mojang.serialization.Codec;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Server-owned completion ledger; generation workers only write a chunk-local attachment. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class InfrastructureServer {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> CHUNK_PROOF=ATTACHMENTS.register("infrastructure_proof",()->AttachmentType.builder(()->"").serialize(Codec.STRING).build());
    public static final Supplier<AttachmentType<String>> GENERATION_PROOF=ATTACHMENTS.register("modern_generation_proof",()->AttachmentType.builder(()->"").serialize(Codec.STRING).build());
    private static final Map<ServerLevel,InfrastructureSavedData> ACTIVE=new ConcurrentHashMap<>();
    private InfrastructureServer(){}
    public static Optional<InfrastructurePlan> planFor(ServerLevel level){var data=ACTIVE.get(level);return data==null?Optional.empty():Optional.of(NativeStorefrontRegistration.viewFor(level,data.plan()));}
    public static Optional<InfrastructurePlan.Facility> facility(ServerLevel level,String id){return planFor(level).flatMap(p->p.facility(id));}
    public static boolean isReady(ServerLevel level,String id){
        var data=ACTIVE.get(level);if(data==null)return false;
        if(NativeStorefrontRegistration.registered(level,id))return NativeStorefrontRegistration.ready(level,id);
        if(!data.ready(id)||!data.plan().nativePlan()&&!com.huntersandgates.citylife.CityDevelopment.serviceReady(level,id))return false;
        var facility=data.plan().facility(id).orElse(null);
        return facility!=null&&(!data.plan().nativePlan()||NativeParkingObservation.matches(level,facility.nativeEndpoint()));
    }
    static void publishNative(ServerLevel level,InfrastructureSavedData saved){
        CountryServer.requireThread(level.getServer());
        if(!saved.healthy()||!saved.plan().nativePlan()||!saved.nativeCommitted())throw new IllegalArgumentException("Native infrastructure is not committed");
        var current=ACTIVE.get(level);
        if(current!=null&&current!=saved&&!current.plan().fingerprint().equals(saved.plan().fingerprint()))throw new IllegalStateException("Published infrastructure cannot be replaced");
        ACTIVE.put(level,saved);
    }
    public static Optional<InfrastructureSavedData> checkpointFor(ServerLevel level){CountryServer.requireThread(level.getServer());return Optional.ofNullable(ACTIVE.get(level));}
    /** Reserve one bounded loaded roadside extension after the city owner has
     * admitted demand, funds, workers and real utility capacity. This writes
     * only the land manifest: every native building cell still needs stock. */
    public static Optional<InfrastructurePlan.GrowthReservation> reserveLoaded(ServerLevel level,
            com.huntersandgates.transport.RoadNetworkPlan.SiteKey site,FacilityKind kind){
        return previewGrowth(level,site,kind).flatMap(reservation->reserveLoaded(level,reservation));
    }
    /** Advance only the bounded search cursor; reserve no land or property.
     * The city owner can price this exact material blueprint before commit. */
    public static Optional<InfrastructurePlan.GrowthReservation> previewGrowth(ServerLevel level,
            com.huntersandgates.transport.RoadNetworkPlan.SiteKey site,FacilityKind kind){
        CountryServer.requireThread(level.getServer());var saved=ACTIVE.get(level);
        if(saved==null||!saved.healthy()||saved.plan().repairSupplier(site).filter(InfrastructurePlan.Facility::municipalConstructionWorkshop).isEmpty())return Optional.empty();
        var before=saved.plan();var search=InfrastructureGrowthPlanner.searchLoaded(level,before,site,kind,saved.growthSearchCursor(site,kind));
        if(ACTIVE.get(level)!=saved||saved.plan()!=before)return Optional.empty();
        saved.growthSearchCursor(site,kind,search.nextCursor());
        return search.reservation();
    }
    /** Commit only the exact reviewed proposal, with a fresh native preflight.
     * A competing reservation or changed site never changes its identity. */
    public static Optional<InfrastructurePlan.GrowthReservation> reserveLoaded(ServerLevel level,InfrastructurePlan.GrowthReservation expected){
        CountryServer.requireThread(level.getServer());var saved=ACTIVE.get(level);
        if(saved==null||expected==null||!saved.healthy()||!InfrastructureGrowthPlanner.admissible(level,saved.plan(),expected))return Optional.empty();
        try{saved.reserveGrowth(expected);return Optional.of(expected);}
        catch(IllegalArgumentException stale){return Optional.empty();}
    }
    /** Called exactly once by the full-world activation coordinator, before spawn generation. */
    public static void initialize(ServerLevel level,boolean freshAuthorized){
        CountryServer.requireThread(level.getServer());ACTIVE.remove(level);
        if(!level.dimension().equals(Level.OVERWORLD))throw new IllegalArgumentException("Infrastructure requires the Overworld");
        var cities=WorldCityServer.planFor(level).orElseThrow(()->new IllegalStateException("Physical city plan is unavailable"));
        var terrain=WorldCityServer.terrainFor(level).orElseThrow(()->new IllegalStateException("Saved city admission is unavailable"));
        var roads=RoadNetworkServer.planFor(level).orElseThrow(()->new IllegalStateException("Road plan is unavailable"));
        var countries=CountryServer.data(level.getServer());if(!countries.healthy())throw new IllegalStateException("Country records are unavailable");
        var streets=com.huntersandgates.transport.roads.CityStreetReservations.create(level,cities,terrain,roads);
        var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
        InfrastructureSavedData saved=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
        boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),InfrastructureSavedData.NAME);
        if(saved==null&&exists)saved=InfrastructureSavedData.unreadableFile();
        if(saved==null){
            if(!freshAuthorized)throw new IllegalStateException("Existing world has no authorized infrastructure checkpoint");
            var sampler=com.huntersandgates.worldgen.CityTerrainSampler.create(level);
            var coasts=CoastalSurvey.survey(countries.state().countries(),cities,terrain,roads,sampler);
            var admission=com.huntersandgates.transport.roads.HarborAccessAdmission.admit(level.getSeed(),countries.state().countries(),cities,terrain,roads,streets,coasts);
            var planned=InfrastructurePlan.create(level.getSeed(),countries.state().countries(),cities,terrain,roads,admission.accepted(),
                            ModList.get().isLoaded("hunter_society"),ModList.get().isLoaded("hunter_society"),ModList.get().isLoaded("hunter_society"))
                    .withWorkshopAssetRepair()
                    .withEmergencyTimber()
                    .withRegionalRecoveryCane()
                    .withAutonomousDevelopment()
                    .withConstructionWorkshops()
                    .withCoastalRejections(admission.rejected().stream().map(com.huntersandgates.transport.roads.HarborAccessAdmission.Rejection::city).toList());
            planned=com.huntersandgates.transport.roads.RoadGradeAdmission.fit(planned,roads,cities,terrain,streets,countries.state().countries());
            var access=com.huntersandgates.transport.roads.RoadAccessPlanner.create(roads,streets,planned,countries.state().countries(),terrain);
            var islands=IslandSurvey.survey(level.getSeed(),countries.state().countries(),cities,terrain,roads,planned,access,sampler);
            planned=planned.withIslands(islands.sites(),islands.rejected());
            saved=InfrastructureSavedData.create(planned);
            level.getDataStorage().set(InfrastructureSavedData.NAME,saved);
        }else{
            if(!saved.healthy())throw new IllegalStateException("Saved infrastructure is unreadable; original data is preserved");
            var expected=InfrastructurePlan.create(level.getSeed(),countries.state().countries(),cities,terrain,roads,saved.plan().coasts())
                    .withCoastalRejections(saved.plan().omissions().stream().filter(o->o.reason().equals("no_safe_access")).map(InfrastructurePlan.Omission::site).toList());
            expected=com.huntersandgates.transport.roads.RoadGradeAdmission.fit(expected,roads,cities,terrain,streets,countries.state().countries());
            expected=expected.withIslands(saved.plan().islands(),saved.plan().omissions().stream().filter(o->o.kind()==FacilityKind.ISLAND_ESTATE).map(InfrastructurePlan.Omission::site).toList());
            expected=expected.withSavedTemplatePolicies(saved.plan());
            if(!expected.fingerprint().equals(saved.plan().fingerprint())||!expected.growthFingerprint().equals(saved.plan().growthFingerprint()))
                throw new IllegalStateException("Infrastructure checkpoint does not match frozen world policy");
        }
        ACTIVE.put(level,saved);
    }
    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var data=ACTIVE.get(level);if(data==null||data.plan().nativePlan())return;var chunk=event.getChunk();
        if(chunk.getPersistedStatus().isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES)||!data.plan().generationPlan().reservesChunk(chunk.getPos().x,chunk.getPos().z)||!chunk.hasData(CHUNK_PROOF))return;
        if(!data.plan().fingerprint().equals(chunk.getData(CHUNK_PROOF)))return;
        // Chunk-load callbacks may precede FULL. Queue only immutable facts and never request a neighbor.
        int x=chunk.getPos().x,z=chunk.getPos().z;
        level.getServer().execute(()->{if(ACTIVE.get(level)==data)data.markComplete(x,z);});
    }
    public static void clear(ServerLevel level){ACTIVE.remove(level);}
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)clear(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(l->l.getServer()==event.getServer());}
}
