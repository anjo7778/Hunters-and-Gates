package com.huntersandgates.transport.roads;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.CityStreetProviders;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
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

/** Frozen geometry is worker-readable; completion remains on the Minecraft server thread. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RoadConstructionServer {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> CHUNK_PROOF = ATTACHMENTS.register("road_construction_proof",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());
    public record Diagnostics(boolean created, int terrainCoordinates, long baseHeightCalls, long terrainNanos) {
        public Diagnostics(boolean created, int terrainCoordinates, long baseHeightCalls) { this(created, terrainCoordinates, baseHeightCalls, 0); }
    }
    private record Active(RoadConstructionPlan plan, RoadConstructionSavedData data, Diagnostics diagnostics, RoadSurfacePalette palette) {}
    private static final Map<ServerLevel, Active> ACTIVE = new ConcurrentHashMap<>();
    private RoadConstructionServer() {}

    /** Only the full-world coordinator may authorize a missing checkpoint before spawn. */
    public static void initialize(ServerLevel level, boolean freshAuthorized) {
        CountryServer.requireThread(level.getServer()); ACTIVE.remove(level); RoadFurnitureServer.clear(level);
        boolean providerConstruction=WorldCityServer.usesNativeProvider(level)&&com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level)
                .flatMap(p->p.planning(level)).map(p->p.fullInfrastructure(level)).orElse(false);
        if (!Level.OVERWORLD.equals(level.dimension()) || (WorldCityServer.usesNativeProvider(level)?!providerConstruction:!CityStreetProviders.available()))
            throw new IllegalStateException("Road construction requires the reviewed city runtime in the Overworld");
        var graph = RoadNetworkServer.planFor(level).orElseThrow(); var geometry = WorldCityServer.planFor(level).orElseThrow();
        var terrain = WorldCityServer.terrainFor(level).orElseThrow(); var infrastructure = InfrastructureServer.planFor(level).orElseThrow().generationPlan();
        var factory = new SavedData.Factory<RoadConstructionSavedData>(RoadConstructionSavedData::unreadableFile, RoadConstructionSavedData::load, null);
        var saved = level.getDataStorage().get(factory, RoadConstructionSavedData.NAME);
        boolean fileExists = SaveCheckpointGuard.mayHaveCheckpoint(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"), RoadConstructionSavedData.NAME);
        if (saved == null && fileExists) saved = RoadConstructionSavedData.unreadableFile();
        if (saved == null && !freshAuthorized) throw new IllegalStateException("Existing worlds cannot acquire physical roads by loading a missing file");
        if (saved != null && !saved.healthy()) throw new IllegalStateException("Physical-road checkpoint is unreadable and preserved");
        var streets = CityStreetReservations.create(level,geometry,terrain,graph);
        var access = RoadAccessPlanner.create(graph, streets, infrastructure, terrain.countries(), terrain);
        RoadConstructionPlan plan; RoadFurniturePlan furniture; Diagnostics diagnostics;
        if (saved == null) {
            var sampler = new RoadTerrainSampler(level);
            plan = RoadConstructionPlan.create(graph, geometry, terrain, access, streets, sampler);
            furniture = RoadFurniturePlan.create(plan, infrastructure, graph, terrain.countries());
            saved = RoadConstructionSavedData.create(plan, furniture); level.getDataStorage().set(RoadConstructionSavedData.NAME, saved);
            diagnostics = new Diagnostics(true, sampler.sampledCoordinates(), sampler.baseHeightCalls(), sampler.elapsedNanos());
        } else {
            plan = saved.restore(graph, geometry, terrain, access, streets); diagnostics = new Diagnostics(false, 0, 0);
            furniture = RoadFurniturePlan.restore(saved.furniture().orElseThrow(() -> new IllegalStateException("Frozen road signs and controls are missing")),
                    plan, infrastructure, graph, terrain.countries());
        }
        var palette=providerConstruction?com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).orElseThrow()
                .planning(level).orElseThrow().roadSurfacePalette(level):RoadSurfacePalette.legacy();
        ACTIVE.put(level, new Active(plan, saved, diagnostics, java.util.Objects.requireNonNull(palette)));
        RoadFurnitureServer.initialize(level, plan, furniture);
    }
    public static Optional<RoadConstructionPlan> planFor(ServerLevel level) { return Optional.ofNullable(ACTIVE.get(level)).map(Active::plan); }
    public record OriginalSurface(String fingerprint,String palette,int country,int city,BlockState state){}
    /** Read-only original surface authority. A loaded generated chunk and its
     * saved completion must both prove the frozen plan. This never surveys
     * replacement terrain, builds a road or extends its original receipt. */
    public static Optional<OriginalSurface> originalSurface(ServerLevel level,BlockPos position){
        return originalSurface(level,position,null);
    }
    public static Optional<OriginalSurface> originalSurface(ServerLevel level,BlockPos position,String accessOwner){
        CountryServer.requireThread(level.getServer());var active=ACTIVE.get(level);
        if(active==null||!level.getWorldBorder().isWithinBounds(position)||level.isOutsideBuildHeight(position))return Optional.empty();
        int x=position.getX(),z=position.getZ();var column=active.plan.surface(x,z).orElse(null);
        if(column==null||column.floorY()!=position.getY()||!active.data.completed(x>>4,z>>4))return Optional.empty();
        var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null||!chunk.hasData(CHUNK_PROOF)||!active.plan.fingerprint().equals(chunk.getData(CHUNK_PROOF)))return Optional.empty();
        var site=WorldCityServer.planFor(level).flatMap(p->p.cityAtChunk(x>>4,z>>4)).orElse(null);
        var furniture=RoadFurnitureServer.planFor(level).orElse(null);
        if(furniture==null)return Optional.empty();
        var access=accessOwner==null?null:active.plan.access(accessOwner).filter(a->active.plan.accessSurface(accessOwner,x,z)).orElse(null);
        if(site==null&&access==null)return Optional.empty();
        var original=RoadFurnitureGeneration.surface(active.plan,furniture,position,active.palette.surface(column,x,z));
        return Optional.of(new OriginalSurface(active.plan.fingerprint(),active.palette.policy(),site!=null?site.countryId():access.city().countryId(),
                site!=null?site.cityId():access.city().cityId(),original));
    }
    public static Optional<RoadConstructionSavedData> checkpointFor(ServerLevel level) {
        CountryServer.requireThread(level.getServer()); return Optional.ofNullable(ACTIVE.get(level)).map(Active::data);
    }
    public static Optional<Diagnostics> diagnosticsFor(ServerLevel level) { return Optional.ofNullable(ACTIVE.get(level)).map(Active::diagnostics); }
    public static OptionalInt cityLevelFor(ServerLevel level, int chunkX, int chunkZ) {
        var active = ACTIVE.get(level); if (active == null) return OptionalInt.empty();
        var city = WorldCityServer.planFor(level).flatMap(g -> g.cityAtChunk(chunkX, chunkZ));
        if (city.isEmpty()) return OptionalInt.empty();
        var grade = active.plan.cityGrade(city.get().countryId(), city.get().cityId());
        return grade.isEmpty() ? OptionalInt.empty() : OptionalInt.of((grade.getAsInt() - 71) / 6);
    }

    /** Called after native biome decoration; does not cross the chunk boundary. */
    public static RoadConstruction.Result generate(WorldGenRegion region, ChunkAccess chunk) {
        var active = ACTIVE.get(region.getLevel());
        if (active == null || !chunk.getPos().equals(region.getCenter()) || !active.plan.reservesChunk(chunk.getPos().x, chunk.getPos().z))
            return new RoadConstruction.Result(0, 0, 0, 0, 0);
        if (chunk.hasData(CHUNK_PROOF)) throw new IllegalStateException("A partially generated road chunk must not be reconstructed from changed terrain");
        var result = RoadConstruction.build(chunk, active.plan, active.palette);
        var furniture = RoadFurnitureServer.planFor(region.getLevel()).orElseThrow(() -> new IllegalStateException("Physical road furniture was not initialized"));
        RoadFurnitureGeneration.build(chunk, active.plan, furniture, region.registryAccess());
        if (result.columns() > 0) chunk.setData(CHUNK_PROOF, active.plan.fingerprint());
        return result;
    }

    /** Historical completed construction, not a claim that damage or traffic cannot now obstruct the route. */
    public static boolean isReady(ServerLevel level, List<Point> route) {
        CountryServer.requireThread(level.getServer()); var active = ACTIVE.get(level); if (active == null || route.isEmpty()) return false;
        for (int i = 0; i < route.size(); i++) if (!active.plan.coversCenterline(i == 0 ? route.getFirst() : route.get(i - 1), route.get(i))) return false;
        for (long key : requiredChunks(route)) if (active.plan.reservesChunk(ChunkPos.getX(key), ChunkPos.getZ(key))
                && !active.data.completed(ChunkPos.getX(key), ChunkPos.getZ(key))) return false;
        return true;
    }
    /** Replacement-provider observations are not legacy construction receipts.
     * Do not register a route or commission a facility from this result alone. */
    public static Optional<NativeProviderStreetObservation.Observation> observeNativeStreet(
            ServerLevel level, Point start, Point end, int halfWidth) {
        return NativeProviderStreetObservation.observe(level, start, end, halfWidth);
    }

    /** Current loaded evidence for a connected corridor. Not a construction receipt. */
    public static Optional<NativeProviderStreetObservation.CorridorObservation> observeNativeCorridor(
            ServerLevel level, List<Point> corners, int halfWidth) {
        return NativeProviderStreetObservation.observeCorridor(level, corners, halfWidth);
    }

    /** Searches only already loaded physical pavement under the admitted provider.
     * This query cannot commission facilities, register a service or charge a fare. */
    public static Optional<NativeProviderStreetObservation.DiscoveryObservation> discoverNativeCorridor(
            ServerLevel level, Point start, Point end, int halfWidth) {
        return NativeProviderStreetObservation.discoverCorridor(level, start, end, halfWidth);
    }

    public static boolean traversableLoaded(ServerLevel level, int x, int z) {
        CountryServer.requireThread(level.getServer()); var active = ACTIVE.get(level); if (active == null) return false;
        var column = active.plan.surface(x, z); if (column.isEmpty() || column.get().shoulder()) return false;
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk != null && chunk.hasData(CHUNK_PROOF) && active.plan.fingerprint().equals(chunk.getData(CHUNK_PROOF))
                && RoadConstruction.traversableColumn(chunk, x, z, column.get());
    }
    public static Set<Long> requiredChunks(List<Point> route) {
        if (route.isEmpty() || route.size() > RoadConstructionPlan.MAX_POINTS) throw new IllegalArgumentException("Invalid road route");
        TreeSet<Long> result = new TreeSet<>(); int padding = RoadConstructionPlan.HALF_WIDTH + RoadConstructionPlan.SHOULDER;
        for (int i = 0; i < route.size(); i++) {
            Point a = i == 0 ? route.getFirst() : route.get(i - 1), b = route.get(i);
            if (a.x() != b.x() && a.z() != b.z()) throw new IllegalArgumentException("Road route must follow orthogonal construction spans");
            for (int z = Math.floorDiv(Math.min(a.z(), b.z()) - padding, 16); z <= Math.floorDiv(Math.max(a.z(), b.z()) + padding, 16); z++)
                for (int x = Math.floorDiv(Math.min(a.x(), b.x()) - padding, 16); x <= Math.floorDiv(Math.max(a.x(), b.x()) + padding, 16); x++) {
                    result.add(ChunkPos.asLong(x, z));
                    if (result.size() > RoadConstructionSavedData.MAX_COMPLETED_CHUNKS) throw new IllegalArgumentException("Route construction exceeds its budget");
                }
        }
        return Set.copyOf(result);
    }
    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return; var active = ACTIVE.get(level); if (active == null) return;
        var chunk = event.getChunk(); int x = chunk.getPos().x, z = chunk.getPos().z;
        if (chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES) || !chunk.hasData(CHUNK_PROOF)
                || !active.plan.fingerprint().equals(chunk.getData(CHUNK_PROOF)) || !active.plan.reservesChunk(x, z)) return;
        level.getServer().execute(() -> { if (ACTIVE.get(level) == active) { active.data.markComplete(x, z, active.plan); RoadFurnitureServer.loadedChunk(level, x, z); } });
    }
    @SubscribeEvent public static void chunkUnloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            int x = event.getChunk().getPos().x, z = event.getChunk().getPos().z;
            level.getServer().execute(() -> RoadFurnitureServer.unloadedChunk(level, x, z));
        }
    }
    public static void clear(ServerLevel level) { ACTIVE.remove(level); RoadFurnitureServer.clear(level); }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) { if (event.getLevel() instanceof ServerLevel level) clear(level); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ACTIVE.keySet().removeIf(level -> level.getServer() == event.getServer()); RoadFurnitureServer.stopped(event.getServer()); }
}
