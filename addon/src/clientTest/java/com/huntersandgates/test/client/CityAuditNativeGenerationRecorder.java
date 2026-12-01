package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mcjty.lostcities.api.ILostChunkInfo;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Bounded test-only observations of the exact BuildingInfo returned to native generation. */
public final class CityAuditNativeGenerationRecorder {
    private static final int MAX_TARGETS = 98;
    private static final int MAX_STRUCTURE_TYPES = 32;
    private static final int MAX_STARTS_PER_TYPE = 128;
    private static final int MAX_ERRORS = 8;
    private static volatile CityAuditNativeGenerationRecorder active;

    private ServerLevel level;
    private final Set<Long> watched;
    private final Map<Long, Capture> captures = new LinkedHashMap<>();
    private final Map<Long, Map<String, Object>> records = new LinkedHashMap<>();
    private final List<String> errors = new ArrayList<>();
    private int duplicates;
    private int errorCount;
    private boolean stopped;

    private CityAuditNativeGenerationRecorder(ServerLevel level, Set<Long> watched) {
        this.level = level;
        this.watched = Set.copyOf(watched);
    }

    static synchronized CityAuditNativeGenerationRecorder bind(ServerLevel level, Set<Long> watched) {
        if (active != null || watched.size() != MAX_TARGETS)
            throw new IllegalStateException("Native generation recorder requires one exact fresh 98-chunk manifest");
        return active = new CityAuditNativeGenerationRecorder(level, watched);
    }

    /** Called after the one original planner call; never calls the planner again. */
    public static void record(ChunkCoord coord, IDimensionInfo provider, BuildingInfo original) {
        CityAuditNativeGenerationRecorder recorder = active;
        if (recorder == null) return;
        try {
            recorder.capture(coord, provider, original);
        } catch (Throwable error) {
            // Observation must not cancel native generation. Validation occurs on the server thread.
            recorder.error(error);
        }
    }

    private synchronized void capture(ChunkCoord coord, IDimensionInfo provider, BuildingInfo original) {
        if (stopped || level == null || !watched.contains(ChunkPos.asLong(coord.chunkX(), coord.chunkZ()))) return;
        var world = provider.getWorld();
        if (world == null || world.getLevel() != level || !coord.dimension().equals(level.dimension())) return;
        long key = ChunkPos.asLong(coord.chunkX(), coord.chunkZ());
        if (records.containsKey(key)) { duplicates++; return; }
        if (records.size() >= MAX_TARGETS) { error(new IllegalStateException("Native generation capture exceeded its manifest")); return; }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("chunk_x", coord.chunkX()); data.put("chunk_z", coord.chunkZ());
        data.put("building_info_identity_hash", System.identityHashCode(original));
        data.put("provider_identity_hash", System.identityHashCode(provider));
        data.put("generation_world_class", world.getClass().getName());
        data.put("returned_original", true);
        data.put("stage", "metadata");
        try {
            if (original == null || original.provider != provider || !original.coord.equals(coord))
                throw new IllegalStateException("Native planner returned an unexpected coordinate or provider");
            Map<String, Object> fields = metadata(original);
            captures.put(key, new Capture(original, fields, System.nanoTime()));
            data.put("metadata", fields);
            data.put("native_cache_cleanup_seconds", Config.CACHE_CLEANUP_SECONDS.get());
            data.put("stage", "structure_references");
            if (!(world instanceof WorldGenRegion region) || !region.getCenter().equals(new ChunkPos(coord.chunkX(), coord.chunkZ())))
                throw new IllegalStateException("Native generation result was not captured in its actual center region");
            data.put("region_center", List.of(region.getCenter().x, region.getCenter().z));
            data.put("structure_references", structureReferences(region));
            data.put("stage", "complete");
        } catch (Throwable error) {
            data.put("error", bounded(error));
            error(error);
        } finally {
            records.put(key, immutable(data));
        }
    }

    /** No request outside the existing 3x3 STRUCTURE_REFERENCES region, and create=false. */
    private List<Map<String, Object>> structureReferences(WorldGenRegion region) {
        var registry = region.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var result = new ArrayList<Map<String, Object>>(9);
        for (int z = region.getCenter().z - 1; z <= region.getCenter().z + 1; z++) {
            for (int x = region.getCenter().x - 1; x <= region.getCenter().x + 1; x++) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("chunk_x", x); entry.put("chunk_z", z);
                var chunk = region.getChunk(x, z, ChunkStatus.STRUCTURE_REFERENCES, false);
                entry.put("available", chunk != null);
                var structures = new ArrayList<Map<String, Object>>();
                if (chunk != null) {
                    var references = chunk.getAllReferences();
                    entry.put("structure_type_count", references.size());
                    boolean truncated = references.size() > MAX_STRUCTURE_TYPES;
                    int types = 0;
                    for (var reference : references.entrySet()) {
                        if (types++ >= MAX_STRUCTURE_TYPES) break;
                        var id = registry.getKey(reference.getKey());
                        if (id == null) throw new IllegalStateException("Structure reference has no registry identity");
                        var starts = reference.getValue();
                        truncated |= starts.size() > MAX_STARTS_PER_TYPE;
                        long[] boundedStarts = new long[Math.min(MAX_STARTS_PER_TYPE, starts.size())];
                        var startsIterator = starts.iterator();
                        for (int index = 0; index < boundedStarts.length; index++) boundedStarts[index] = startsIterator.nextLong();
                        var positions = Arrays.stream(boundedStarts).sorted()
                                .mapToObj(value -> { var pos = new ChunkPos(value); return List.of(pos.x, pos.z); }).toList();
                        boolean village = registry.getHolder(id).map(holder -> holder.is(StructureTags.VILLAGE)).orElse(false);
                        structures.add(Map.of("structure", id.toString(), "village", village,
                                "start_count", starts.size(), "starts", positions));
                    }
                    structures.sort(java.util.Comparator.comparing(value -> (String) value.get("structure")));
                    entry.put("truncated", truncated);
                    if (truncated) error(new IllegalStateException("Structure references exceeded the bounded native capture"));
                }
                entry.put("structures", List.copyOf(structures));
                result.add(immutable(entry));
            }
        }
        return List.copyOf(result);
    }

    private static Map<String, Object> metadata(BuildingInfo info) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("native_city", info.isCity());
        fields.put("native_building", info.getBuildingType());
        fields.put("selected_building", info.buildingType == null ? null : info.buildingType.getName());
        fields.put("has_building", info.hasBuilding);
        fields.put("outside_chunk", info.outsideChunk);
        fields.put("city_dispatch_before_void_check", info.isCity || (info.outsideChunk && info.hasBuilding));
        fields.put("city_level", info.getCityLevel());
        fields.put("ground_y", info.getCityGroundLevel());
        fields.put("floors", info.getNumFloors());
        var multi = info.multiBuildingPos;
        fields.put("multibuilding_position", List.of(multi.x(), multi.z(), multi.w(), multi.h()));
        fields.put("direct_structure_avoidance", info.hasDirectStructureAvoidance());
        return immutable(fields);
    }

    synchronized Map<String, Object> compareReadback(long key, ILostChunkInfo readback) {
        Map<String, Object> result = new LinkedHashMap<>();
        Capture captured = captures.get(key);
        result.put("captured", captured != null);
        result.put("readback_identity_hash", System.identityHashCode(readback));
        if (captured != null) {
            result.put("generation_to_readback_elapsed_nanos", System.nanoTime() - captured.capturedAtNanos());
            result.put("native_cache_cleanup_seconds_at_readback", Config.CACHE_CLEANUP_SECONDS.get());
            // Reference identity is the proof; hash codes alone can collide.
            result.put("same_building_info_reference", captured.original() == readback);
            result.put("generation_metadata", captured.fields());
            Map<String, Object> retained = metadata(captured.original());
            result.put("retained_original_metadata", retained);
            result.put("original_metadata_unchanged", captured.fields().equals(retained));
            if (readback instanceof BuildingInfo info) {
                Map<String, Object> current = metadata(info);
                result.put("readback_metadata", current);
                result.put("generation_metadata_equal", captured.fields().equals(current));
            } else {
                result.put("readback_class", readback == null ? "null" : readback.getClass().getName());
            }
        }
        return immutable(result);
    }

    synchronized void requireCompleteTarget(long key) {
        if (errorCount != 0 || duplicates != 0 || !captures.containsKey(key) || !"complete".equals(records.get(key).get("stage")))
            throw new IllegalStateException("Exact native generation-call observation is missing, repeated or incomplete");
    }

    synchronized void requireComplete() {
        if (!records.keySet().equals(watched) || !captures.keySet().equals(watched) || errorCount != 0 || duplicates != 0)
            throw new IllegalStateException("Exact native generation-call observations do not cover the unchanged manifest");
    }

    synchronized Map<String, Object> evidence() {
        Map<String, Object> chunks = new LinkedHashMap<>();
        records.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ChunkPos pos = new ChunkPos(entry.getKey()); chunks.put(pos.x + "," + pos.z, entry.getValue());
        });
        return Map.of("schema", 1, "manifest_size", watched.size(), "captured_chunks", records.size(),
                "duplicates", duplicates, "error_count", errorCount, "errors", List.copyOf(errors),
                "chunks", immutable(chunks), "stopped", stopped,
                "scope", "exact original BuildingInfo returned to native generate; retained reference comparison and existing 3x3 structure references only; observation can change timing, interleavings and time-based cache expiry");
    }

    void stop() {
        synchronized (CityAuditNativeGenerationRecorder.class) {
            if (active == this) active = null;
        }
        synchronized (this) {
            stopped = true;
            captures.clear();
            level = null;
        }
    }

    private synchronized void error(Throwable error) {
        errorCount++;
        if (errors.size() < MAX_ERRORS) errors.add(bounded(error));
    }

    private static String bounded(Throwable error) {
        String value = error.getClass().getName() + ": " + String.valueOf(error.getMessage());
        return value.substring(0, Math.min(512, value.length()));
    }

    private static Map<String, Object> immutable(Map<String, Object> value) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }

    private record Capture(BuildingInfo original, Map<String, Object> fields, long capturedAtNanos) {}
}
