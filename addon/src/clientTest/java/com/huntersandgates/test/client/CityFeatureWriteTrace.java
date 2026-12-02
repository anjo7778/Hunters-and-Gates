package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Test-only observations of successful region writes over manufactured-looking blocks.
 * The hook uses the previous state returned by the real write; it never reads or
 * requests another chunk and never changes a placement decision.
 */
public final class CityFeatureWriteTrace {
    public static final int SAMPLE_LIMIT = 512;
    public static final int TRANSITION_LIMIT = 256;
    private static final int ERROR_LIMIT = 8;
    private static volatile CityFeatureWriteTrace active;

    private final ServerLevel level;
    private final Set<Long> watched;
    private final List<Map<String, Object>> samples = new ArrayList<>();
    private final Map<Transition, Long> transitions = new LinkedHashMap<>();
    private final List<String> errors = new ArrayList<>();
    private long observedWrites;
    private long omittedTransitionWrites;
    private long errorCount;
    private boolean stopped;

    private CityFeatureWriteTrace(ServerLevel level, Set<Long> watched) {
        this.level = level;
        this.watched = Set.copyOf(watched);
    }

    public static synchronized CityFeatureWriteTrace bind(ServerLevel level, Set<Long> watched) {
        if (!Boolean.getBoolean("huntersgates.cityAudit") || watched.size() != CityGenerationOrderProbe.MANIFEST_SIZE) {
            throw new IllegalStateException("Feature write tracing requires the fixed isolated city audit manifest");
        }
        if (active != null) throw new IllegalStateException("A previous world's feature write trace is still active");
        var trace = new CityFeatureWriteTrace(level, watched);
        active = trace;
        return trace;
    }

    /** Called only after the original ChunkAccess.setBlockState has returned. */
    public static void record(WorldGenRegion region, ChunkAccess chunk, BlockPos position,
                              BlockState before, BlockState after, Supplier<String> currentlyGenerating) {
        var trace = active;
        if (trace == null || region.getLevel() != trace.level || before == null
                || before.getBlock() == after.getBlock() || !trace.watched.contains(chunk.getPos().toLong())) return;
        try {
            String from = BuiltInRegistries.BLOCK.getKey(before.getBlock()).toString();
            if (!manufactured(from)) return;
            String to = BuiltInRegistries.BLOCK.getKey(after.getBlock()).toString();
            String feature = currentlyGenerating == null ? "unavailable" : String.valueOf(currentlyGenerating.get());
            if (feature.length() > 512) throw new IllegalStateException("Feature identity exceeds the diagnostic string bound");
            trace.append(region.getCenter(), chunk.getPos(), position, feature, from, to);
        } catch (RuntimeException | LinkageError error) {
            // Diagnostic failures must not interrupt or change the native write.
            trace.error(error);
        }
    }

    private synchronized void append(ChunkPos origin, ChunkPos target, BlockPos position,
                                     String feature, String from, String to) {
        if (stopped) return;
        observedWrites++;
        var transition = new Transition(feature, from, to);
        Long count = transitions.get(transition);
        if (count != null || transitions.size() < TRANSITION_LIMIT) transitions.put(transition, count == null ? 1 : count + 1);
        else omittedTransitionWrites++;
        if (samples.size() < SAMPLE_LIMIT) {
            samples.add(Map.of("sequence", observedWrites,
                    "generating_chunk", List.of(origin.x, origin.z),
                    "target_chunk", List.of(target.x, target.z),
                    "position", List.of(position.getX(), position.getY(), position.getZ()),
                    "feature", feature, "before", from, "after", to));
        }
    }

    private synchronized void error(Throwable error) {
        errorCount++;
        if (errors.size() < ERROR_LIMIT) {
            String text = error.getClass().getName() + ": " + String.valueOf(error.getMessage());
            errors.add(text.substring(0, Math.min(text.length(), 512)));
        }
    }

    public void stop() {
        synchronized (CityFeatureWriteTrace.class) {
            if (active == this) active = null;
        }
        synchronized (this) { stopped = true; }
    }

    public synchronized Map<String, Object> evidence() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", 1);
        result.put("scope", "Successful WorldGenRegion.setBlock calls whose returned previous block has a manufactured-looking registry ID, within the fixed manifest. Excludes direct section/chunk writes, including OreFeature; source block provenance is not inferred. Recorder order is not a complete scheduler trace.");
        result.put("manifest_size", watched.size());
        result.put("observed_writes", observedWrites);
        result.put("sample_limit", SAMPLE_LIMIT);
        result.put("samples", List.copyOf(samples));
        result.put("omitted_samples", observedWrites - samples.size());
        result.put("transition_limit", TRANSITION_LIMIT);
        result.put("transitions", transitions.entrySet().stream().map(entry -> Map.of(
                "feature", entry.getKey().feature(), "before", entry.getKey().before(),
                "after", entry.getKey().after(), "count", entry.getValue())).toList());
        result.put("omitted_transition_writes", omittedTransitionWrites);
        result.put("error_count", errorCount);
        result.put("errors", List.copyOf(errors));
        result.put("stopped", stopped);
        return Map.copyOf(result);
    }

    private static boolean manufactured(String id) {
        return id.contains("glass") || id.contains("terracotta") || id.contains("concrete")
                || id.contains("bricks") || id.endsWith("_planks") || id.endsWith("_bookshelf")
                || id.equals("minecraft:bookshelf") || id.equals("minecraft:iron_bars")
                || id.equals("minecraft:glowstone") || id.equals("minecraft:sea_lantern");
    }

    private record Transition(String feature, String before, String after) {}
}
