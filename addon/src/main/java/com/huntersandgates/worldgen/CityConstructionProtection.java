package com.huntersandgates.worldgen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Retains the volumes actually built by native city generation while their bounded
 * FEATURES transaction is active. Natural placed features still run and may write
 * outside these volumes. No world/chunk reads, planner queries or random draws are
 * performed by the write check, including the direct-section ore path.
 */
public final class CityConstructionProtection {
    private static final Map<ServerLevel, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    private record Volume(int minimumY, int maximumY) {
        boolean contains(int y) { return y >= minimumY && y <= maximumY; }
    }
    private static final class Session {
        final Map<Long, Volume> volumes = new ConcurrentHashMap<>();
        final LongAdder deniedWriteChecks = new LongAdder();
        final LongAdder registeredVolumes = new LongAdder();
    }
    private CityConstructionProtection() {}

    /** Called with the native record already chosen for the current generation call. */
    public static void record(ServerLevel level, int chunkX, int chunkZ, int minimumY, int maximumY) {
        var domains = WorldCityServer.coordinatedDomainsFor(level);
        if (domains.isEmpty() || domains.get().stream().noneMatch(domain -> domain.protects(chunkX, chunkZ))) return;
        if (minimumY > maximumY) throw new IllegalArgumentException("Invalid native city construction volume");
        Volume volume = new Volume(Math.max(level.getMinBuildHeight(), minimumY),
                Math.min(level.getMaxBuildHeight() - 1, maximumY));
        Session session = SESSIONS.computeIfAbsent(level, ignored -> new Session());
        Volume previous = session.volumes.putIfAbsent(ChunkPos.asLong(chunkX, chunkZ), volume);
        if (previous != null && !previous.equals(volume))
            throw new IllegalStateException("Native city construction identity changed within one generation transaction");
        if (previous == null) session.registeredVolumes.increment();
    }

    /** Extend an existing construction claim through the support and its original anchor, preserving identity and clearance. */
    public static void extendDownward(ServerLevel level, int chunkX, int chunkZ, int minimumY) {
        Session session = SESSIONS.get(level);
        if (session == null) throw new IllegalStateException("Foundation support has no native construction claim");
        session.volumes.compute(ChunkPos.asLong(chunkX, chunkZ), (key, previous) -> {
            if (previous == null) throw new IllegalStateException("Foundation support has no native construction claim");
            if (minimumY < level.getMinBuildHeight() || minimumY > previous.maximumY)
                throw new IllegalArgumentException("Foundation support escaped its construction bounds");
            return new Volume(Math.min(previous.minimumY, minimumY), previous.maximumY);
        });
    }

    /** Scope is based on the actual placed feature type; no diagnostic strings are parsed. */
    public static Scope enter(WorldGenLevel world, boolean nativeCityFeature) {
        if (!(world instanceof WorldGenRegion region) || WorldCityServer.coordinatedDomainsFor(region.getLevel()).isEmpty())
            return new Scope(null, null, false, false);
        Scope previous = CURRENT.get();
        Scope scope = new Scope(previous, region.getLevel(), nativeCityFeature
                || previous != null && previous.level == region.getLevel() && previous.nativeCityFeature, true);
        CURRENT.set(scope);
        return scope;
    }

    /** Invoked only by the native generation-region write permission check. */
    public static boolean prevents(WorldGenRegion region, BlockPos position) {
        Scope scope = CURRENT.get();
        if (scope == null || scope.nativeCityFeature || scope.level != region.getLevel()) return false;
        Session session = SESSIONS.get(scope.level);
        if (session == null) return false;
        Volume volume = session.volumes.get(ChunkPos.asLong(position.getX() >> 4, position.getZ() >> 4));
        if (volume == null || !volume.contains(position.getY())) return false;
        session.deniedWriteChecks.increment();
        return true;
    }

    /**
     * Native LostCityFeature catches Exceptions from its terrain generator. Keep
     * an owned construction failure in the enclosing placed-feature scopes so
     * that catch cannot publish a successful FEATURES status. Only the current
     * worker's active, coordinated native city invocation can record a failure.
     */
    public static void constructionFailed(WorldGenRegion region, ChunkAccess chunk, Throwable failure) {
        Scope current = CURRENT.get();
        if (current == null || !current.nativeCityFeature || current.level != region.getLevel()
                || !current.level.dimension().equals(Level.OVERWORLD)) return;
        ChunkPos position = chunk.getPos();
        if (!position.equals(region.getCenter()) || WorldCityServer.cityFactor(current.level, position.x, position.z) != 1
                || WorldCityServer.coordinatedDomainsFor(current.level)
                        .filter(domains -> domains.stream().anyMatch(domain -> domain.protects(position.x, position.z))).isEmpty()) return;
        // A nested selector may also catch its child's exception. Every enclosing
        // scope for this world retains the first cause until its own return gate.
        for (Scope scope = current; scope != null; scope = scope.previous)
            if (scope.level == current.level && scope.constructionFailure == null) scope.constructionFailure = failure;
    }

    /** Once all writers finish, no later FEATURES origin can reach this city's protected chunks. */
    public static void release(ServerLevel level, CityGenerationDomains.Domain domain) {
        Session session = SESSIONS.get(level);
        if (session != null) for (var coordinate : domain.protectedChunks()) session.volumes.remove(coordinate.key());
    }
    public static void unload(ServerLevel level) { SESSIONS.remove(level); }
    public static Map<String, Object> diagnostics(ServerLevel level) {
        Session session = SESSIONS.get(level);
        return Map.of("registered_volumes", session == null ? 0L : session.registeredVolumes.sum(),
                "retained_volumes", session == null ? 0 : session.volumes.size(),
                "denied_write_checks", session == null ? 0L : session.deniedWriteChecks.sum());
    }

    public static final class Scope implements AutoCloseable {
        private final Scope previous;
        private final ServerLevel level;
        private final boolean nativeCityFeature;
        private final boolean installed;
        private Throwable constructionFailure;
        private boolean closed;
        private Scope(Scope previous, ServerLevel level, boolean nativeCityFeature, boolean installed) {
            this.previous = previous; this.level = level; this.nativeCityFeature = nativeCityFeature; this.installed = installed;
        }
        /** Called after the native placed feature returns, outside its internal catch. */
        public void throwIfConstructionFailed() {
            if (constructionFailure instanceof RuntimeException failure) throw failure;
            if (constructionFailure instanceof Error failure) throw failure;
            if (constructionFailure != null) throw new IllegalStateException("Native city construction failed", constructionFailure);
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (!installed) return;
            if (CURRENT.get() != this) throw new IllegalStateException("Native feature protection scopes closed out of order");
            if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
        }
    }
}
