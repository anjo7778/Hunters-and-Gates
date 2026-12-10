package com.huntersandgates.worldgen;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.worldgen.CityGenerationDomains.Domain;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Configuration;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Decision;
import com.huntersandgates.worldgen.CityStructureReferenceFacts.Footprint;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesStructureOracle;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Complete structure metadata for coordinated cities. Preparation and persistence
 * run on the server thread; native planners see only an immutable published view.
 * This class has no optional native types in its public or stored state.
 */
public final class CityStructureReferenceOracle {
    private static final Map<ServerLevel, Session> SESSIONS = new ConcurrentHashMap<>();

    private record Snapshot(Map<Long, Integer> facts, Set<String> preparedDomains) {
        private Snapshot { facts = CityStructureReferenceFacts.snapshotFacts(facts); preparedDomains = Set.copyOf(preparedDomains); }
    }

    private static final class Session {
        final Configuration configuration;
        final CityStructureOracleSavedData.Context context;
        final CityStructureOracleSavedData saved;
        final Map<String, Domain> domains;
        final Set<Long> protectedChunks;
        volatile Snapshot snapshot;

        Session(Configuration configuration, CityStructureOracleSavedData.Context context,
                CityStructureOracleSavedData saved, List<Domain> domains, Snapshot snapshot) {
            this.configuration = configuration; this.context = context; this.saved = saved;
            Map<String, Domain> byId = new HashMap<>();
            Set<Long> protectedChunks = new HashSet<>();
            for (Domain domain : domains) {
                if (byId.put(domain.id(), domain) != null) throw new IllegalArgumentException("Duplicate coordinated city domain");
                for (var coordinate : domain.protectedChunks()) protectedChunks.add(coordinate.key());
            }
            this.domains = Map.copyOf(byId); this.protectedChunks = CityStructureReferenceFacts.snapshotChunks(protectedChunks);
            this.snapshot = snapshot;
        }
    }

    private CityStructureReferenceOracle() {}

    /** Load and validate retained facts before any native planning in a restored world. */
    public static void initialize(ServerLevel level, List<Domain> domains) {
        requireServerThread(level);
        List<Domain> active = WorldCityServer.coordinatedDomainsFor(level)
                .orElseThrow(() -> new IllegalStateException("Structure oracle requires a published coordinated city policy"));
        if (!active.equals(domains) || domains.size() > CityGenerationDomains.MAX_DOMAINS)
            throw new IllegalArgumentException("Structure oracle domains differ from the published city policy");
        Configuration configuration = configuration(level);
        var context = new CityStructureOracleSavedData.Context(level.getSeed(), level.dimension().location().toString(),
                WorldCityServer.planFor(level).orElseThrow().fingerprint(), configuration.signature());
        Session previous = SESSIONS.get(level);
        if (previous != null) {
            if (!previous.context.equals(context) || !Set.copyOf(previous.domains.values()).equals(Set.copyOf(domains)))
                throw new IllegalStateException("A live structure oracle cannot change its world or generation policy");
            return;
        }
        var storage = level.getDataStorage();
        var factory = new SavedData.Factory<CityStructureOracleSavedData>(
                () -> CityStructureOracleSavedData.create(context), CityStructureOracleSavedData::load, null);
        CityStructureOracleSavedData saved = storage.get(factory, CityStructureOracleSavedData.NAME);
        if (saved == null) {
            var directory = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
            if (SaveCheckpointGuard.mayHaveCheckpoint(directory, CityStructureOracleSavedData.NAME))
                throw new IllegalStateException("Existing city structure facts could not be read and must be preserved");
            saved = CityStructureOracleSavedData.create(context);
            storage.set(CityStructureOracleSavedData.NAME, saved);
        }
        if (!saved.matches(context))
            throw new IllegalStateException("Saved city structure facts do not match this world, native source or configuration");
        Map<String, Domain> expected = new HashMap<>();
        for (Domain domain : domains) {
            if (expected.put(domain.id(), domain) != null) throw new IllegalArgumentException("Duplicate city domain");
        }
        Map<Long, Integer> merged = new HashMap<>();
        Set<String> prepared = new HashSet<>();
        for (var entry : saved.entries().values()) {
            Domain domain = expected.get(entry.id());
            if (domain == null || !entry.domainFingerprint().equals(domainFingerprint(context, domain))
                    || !entry.facts().keySet().equals(preparedKeys(domain)))
                throw new IllegalStateException("Saved city structure facts have an unknown or changed footprint");
            merge(merged, entry.facts());
            prepared.add(domain.id());
        }
        SESSIONS.put(level, new Session(configuration, context, saved, domains, new Snapshot(merged, prepared)));
    }

    /**
     * Called once all bounded prerequisites have reached CARVERS. No chunks are
     * requested here, and none of the supplied ChunkAccess objects are retained.
     */
    public static void prepare(ServerLevel level, Domain domain, Map<Long, ChunkAccess> preparedChunks) {
        requireServerThread(level);
        Session session = SESSIONS.get(level);
        if (session == null) throw new IllegalStateException("City structure oracle has not been initialized");
        if (!domain.equals(session.domains.get(domain.id())))
            throw new IllegalArgumentException("Cannot prepare an unpublished city domain");
        if (!configuration(level).signature().equals(session.configuration.signature()))
            throw new IllegalStateException("Native avoidance configuration changed during city generation");
        Set<Long> expected = preparedKeys(domain);
        if (preparedChunks == null || preparedChunks.size() > CityGenerationDomains.MAX_PREPARED
                || !preparedChunks.keySet().equals(expected))
            throw new IllegalArgumentException("City structure preparation requires every bounded prerequisite exactly once");
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<Long, Integer> facts = new HashMap<>();
        for (var coordinate : domain.prepared()) {
            ChunkAccess chunk = preparedChunks.get(coordinate.key());
            if (chunk == null || chunk.getPos().toLong() != coordinate.key()
                    || !chunk.getPersistedStatus().isOrAfter(ChunkStatus.CARVERS))
                throw new IllegalStateException("City structure prerequisite is missing, misplaced or incomplete");
            var references = chunk.getAllReferences();
            if (references.size() > CityStructureReferenceFacts.MAX_STRUCTURE_TYPES)
                throw new IllegalStateException("Native structure references exceed the reviewed registry bound");
            int flags = 0;
            for (var reference : references.entrySet()) {
                if (reference.getValue().isEmpty()) continue;
                var key = registry.getResourceKey(reference.getKey());
                // Native avoidance ignores unregistered structures as well.
                if (key.isPresent()) {
                    Integer type = session.configuration.structures().get(key.get().location().toString());
                    if (type == null) throw new IllegalStateException("Structure registry changed during city generation");
                    flags |= type;
                }
            }
            facts.put(coordinate.key(), flags);
        }
        boolean retained = session.snapshot.preparedDomains().contains(domain.id());
        if (!retained) for (var coordinate : domain.writers()) {
            if (preparedChunks.get(coordinate.key()).getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))
                throw new IllegalStateException("An existing city writer has no preserved complete structure facts");
        }
        var entry = CityStructureOracleSavedData.Entry.create(session.context, domain.id(),
                domainFingerprint(session.context, domain), facts);
        Map<Long, Integer> merged = new HashMap<>(session.snapshot.facts());
        merge(merged, facts);
        Set<String> prepared = new HashSet<>(session.snapshot.preparedDomains());
        prepared.add(domain.id());
        // Validate all overlaps before mutating SavedData or publishing the new view.
        session.saved.add(entry);
        session.snapshot = new Snapshot(merged, prepared);
    }

    /** Safe on native world-generation workers and on later ServerLevel API reads. */
    public static Decision classify(ServerLevel level, Footprint footprint) {
        var active = WorldCityServer.coordinatedDomainsFor(level);
        if (active.isEmpty()) return Decision.NOT_APPLICABLE;
        Session session = SESSIONS.get(level);
        if (session != null) {
            Decision decision = CityStructureReferenceFacts.classify(session.snapshot.facts(), session.configuration.rules(), footprint);
            if (decision != Decision.UNKNOWN) return decision;
            return intersects(footprint, session.protectedChunks) ? Decision.UNKNOWN : Decision.NOT_APPLICABLE;
        }
        for (Domain domain : active.get()) for (var coordinate : domain.protectedChunks()) {
            if (footprint.contains(coordinate.x(), coordinate.z())) return Decision.UNKNOWN;
        }
        return Decision.NOT_APPLICABLE;
    }

    public static boolean hasPreparedFacts(ServerLevel level, Domain domain) {
        Session session = SESSIONS.get(level);
        return session != null && domain.equals(session.domains.get(domain.id()))
                && session.snapshot.preparedDomains().contains(domain.id());
    }

    public static void unload(ServerLevel level) { SESSIONS.remove(level); }

    private static Configuration configuration(ServerLevel level) {
        if (!LostCitiesIntegration.available()) throw new IllegalStateException("Reviewed native city runtime is unavailable");
        return LostCitiesStructureOracle.configuration(level);
    }
    private static void requireServerThread(ServerLevel level) {
        if (!Level.OVERWORLD.equals(level.dimension()) || !level.getServer().isSameThread())
            throw new IllegalStateException("City structure oracle mutation requires the overworld server thread");
    }
    private static Set<Long> preparedKeys(Domain domain) {
        Set<Long> keys = new HashSet<>();
        for (var coordinate : domain.prepared()) keys.add(coordinate.key());
        return keys;
    }
    private static String domainFingerprint(CityStructureOracleSavedData.Context context, Domain domain) {
        return CityStructureReferenceFacts.domainFingerprint(context.seed(), context.dimension(), context.geometry(), domain);
    }
    private static void merge(Map<Long, Integer> target, Map<Long, Integer> values) {
        for (var entry : values.entrySet()) {
            Integer previous = target.putIfAbsent(entry.getKey(), entry.getValue());
            if (previous != null && !previous.equals(entry.getValue()))
                throw new IllegalStateException("Overlapping city domains disagree about immutable structure references");
        }
    }
    private static boolean intersects(Footprint footprint, Set<Long> protectedChunks) {
        for (long z = footprint.minZ(); z <= footprint.maxZ(); z++) for (long x = footprint.minX(); x <= footprint.maxX(); x++) {
            if (protectedChunks.contains(CityStructureReferenceFacts.key((int) x, (int) z))) return true;
        }
        return false;
    }
}
