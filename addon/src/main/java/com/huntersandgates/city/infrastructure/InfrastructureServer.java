package com.huntersandgates.city.infrastructure;

import com.huntersandgates.worldgen.HybridStartupProfile;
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
    public static Optional<InfrastructurePlan> planFor(ServerLevel level){var data=ACTIVE.get(level);return data==null?Optional.empty():Optional.of(data.plan());}
    public static Optional<InfrastructurePlan.Facility> facility(ServerLevel level,String id){return planFor(level).flatMap(p->p.facility(id));}
    public static boolean isReady(ServerLevel level,String id){
        var data=ACTIVE.get(level);if(data==null||!data.ready(id))return false;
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
    /** Called exactly once by the full-world activation coordinator, before spawn generation. */
    public static void initialize(ServerLevel level,boolean freshAuthorized){
        CountryServer.requireThread(level.getServer());ACTIVE.remove(level);
        if(!level.dimension().equals(Level.OVERWORLD))throw new IllegalArgumentException("Infrastructure requires the Overworld");
        var cities=WorldCityServer.planFor(level).orElseThrow(()->new IllegalStateException("Physical city plan is unavailable"));
        var terrain=WorldCityServer.terrainFor(level).orElseThrow(()->new IllegalStateException("Saved city admission is unavailable"));
        var roads=RoadNetworkServer.planFor(level).orElseThrow(()->new IllegalStateException("Road plan is unavailable"));
        var countries=CountryServer.data(level.getServer());if(!countries.healthy())throw new IllegalStateException("Country records are unavailable");
        var streets=CityStreetProviders.owned(level).localStreets(level.getSeed(),cities,terrain,roads);
        var factory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
        InfrastructureSavedData saved=level.getDataStorage().get(factory,InfrastructureSavedData.NAME);
        boolean exists=SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),InfrastructureSavedData.NAME);
        if(saved==null&&exists)saved=InfrastructureSavedData.unreadableFile();
        boolean geographic=countries.state().countries().stream().anyMatch(c->c.geography()!=null);
        FullWaterFootprint.Source fullWater=null;
        if(geographic){
            var original=com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).flatMap(p->p.planning(level))
                    .filter(p->p.fullInfrastructure(level)).flatMap(p->p.captureRawColumns(level))
                    .orElseThrow(()->new IllegalStateException("Geographic water admission requires original native block columns"));
            fullWater=new FullWaterFootprint.Source(FullWaterFootprint.nativeColumns(original),level.getMinBuildHeight(),level.getMaxBuildHeight());
        }
        if(saved==null){
            if(!freshAuthorized)throw new IllegalStateException("Existing world has no authorized infrastructure checkpoint");
            var sampler=com.huntersandgates.worldgen.CityTerrainSampler.create(level);
            HybridStartupProfile.phase("coastal_survey");
            var coasts=CoastalSurvey.survey(countries.state().countries(),cities,terrain,roads,sampler,fullWater);
            HybridStartupProfile.phase("harbor_access");
            var admission=com.huntersandgates.transport.roads.HarborAccessAdmission.admit(level.getSeed(),countries.state().countries(),cities,terrain,roads,streets,coasts);
            // Keep raw water admission separate from the grade and access decision.
            // Only the opted-in native benchmark collects the bounded diagnostic.
            if(HybridStartupProfile.installed()){
                HybridStartupProfile.phase("facility_placement",Map.of(
                        "surveyed",coasts.size(),"accepted",admission.accepted().size(),
                        "passes",admission.passes(),"rejected",admission.rejected().size(),
                        "examples",admission.rejected().stream().limit(8).map(rejection->{
                            String reason=rejection.detail();
                            return Map.of("country",rejection.city().countryId(),"city",rejection.city().cityId(),
                                    "reason",rejection.reason(),"detail",reason.substring(0,Math.min(192,reason.length())));
                        }).toList()));
            }
            var planned=InfrastructurePlan.create(level.getSeed(),countries.state().countries(),cities,terrain,roads,admission.accepted())
                    .withCoastalRejections(admission.rejected().stream().map(com.huntersandgates.transport.roads.HarborAccessAdmission.Rejection::city).toList());
            HybridStartupProfile.phase("road_grade_fit");
            planned=com.huntersandgates.transport.roads.RoadGradeAdmission.fit(planned,roads,cities,terrain,streets,countries.state().countries());
            HybridStartupProfile.phase("road_access");
            var access=com.huntersandgates.transport.roads.RoadAccessPlanner.create(roads,streets,planned,countries.state().countries(),terrain);
            HybridStartupProfile.phase("island_survey");
            var islands=IslandSurvey.survey(level.getSeed(),countries.state().countries(),cities,terrain,roads,planned,access,sampler,fullWater);
            HybridStartupProfile.phase("infrastructure_publish");
            planned=planned.withIslands(islands.sites(),islands.rejected());
            saved=InfrastructureSavedData.create(planned,geographic);
            level.getDataStorage().set(InfrastructureSavedData.NAME,saved);
        }else{
            if(!saved.healthy())throw new IllegalStateException("Saved infrastructure is unreadable; original data is preserved");
            if(saved.fullWaterFootprints()!=geographic)throw new IllegalStateException("Saved complete water policy does not match the frozen geographic profile");
            if(fullWater!=null){
                for(var coast:saved.plan().coasts()){
                    var owner=countries.state().countries().stream().filter(c->c.id()==coast.city().countryId()).findFirst().orElseThrow();
                    var city=cities.sites().stream().filter(c->c.countryId()==coast.city().countryId()&&c.cityId()==coast.city().cityId()).findFirst().orElseThrow();
                    if(!GeographicCoastAdmission.allows(owner,city,coast.footprint()))throw new IllegalStateException("Saved harbor no longer has its exact source landmass");
                    fullWater.requireReplay(coast.footprint(),coast.waterY(),4,coast.fullWater());
                }
                for(var island:saved.plan().islands()){
                    var owner=countries.state().countries().stream().filter(c->c.id()==island.city().countryId()).findFirst().orElseThrow();
                    var city=cities.sites().stream().filter(c->c.countryId()==island.city().countryId()&&c.cityId()==island.city().cityId()).findFirst().orElseThrow();
                    if(!GeographicCoastAdmission.allows(owner,city,island.footprint()))throw new IllegalStateException("Saved island no longer has its exact source landmass");
                    fullWater.requireReplay(island.footprint(),island.waterY(),5,island.fullWater());
                }
            }
            var expected=InfrastructurePlan.create(level.getSeed(),countries.state().countries(),cities,terrain,roads,saved.plan().coasts(),saved.plan().layout())
                    .withCoastalRejections(saved.plan().omissions().stream().filter(o->o.reason().equals("no_safe_access")).map(InfrastructurePlan.Omission::site).toList());
            expected=com.huntersandgates.transport.roads.RoadGradeAdmission.fit(expected,roads,cities,terrain,streets,countries.state().countries());
            expected=expected.withIslands(saved.plan().islands(),saved.plan().omissions().stream().filter(o->o.kind()==FacilityKind.ISLAND_ESTATE).map(InfrastructurePlan.Omission::site).toList());
            if(!expected.fingerprint().equals(saved.plan().fingerprint()))throw new IllegalStateException("Infrastructure checkpoint does not match frozen world policy");
        }
        ACTIVE.put(level,saved);
    }
    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var data=ACTIVE.get(level);if(data==null||data.plan().nativePlan())return;var chunk=event.getChunk();
        if(chunk.getPersistedStatus().isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.FEATURES)||!data.plan().reservesChunk(chunk.getPos().x,chunk.getPos().z)||!chunk.hasData(CHUNK_PROOF))return;
        if(!data.plan().fingerprint().equals(chunk.getData(CHUNK_PROOF)))return;
        // Chunk-load callbacks may precede FULL. Queue only immutable facts and never request a neighbor.
        int x=chunk.getPos().x,z=chunk.getPos().z;
        level.getServer().execute(()->{if(ACTIVE.get(level)==data)data.markComplete(x,z);});
    }
    public static void clear(ServerLevel level){ACTIVE.remove(level);}
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)clear(level);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){ACTIVE.keySet().removeIf(l->l.getServer()==event.getServer());}
}
