package com.huntersandgates.worldgen;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Pure classification of complete, immutable native structure-reference metadata. */
public final class CityStructureReferenceFacts {
    public static final int VILLAGE = 1;
    public static final int CONFIGURED_STRUCTURE = 2;
    public static final int MAX_STRUCTURE_TYPES = 4_096;
    public static final String SOURCE = "lostcities-1.21-8.4.8/complete-reference-oracle-v1";

    private CityStructureReferenceFacts() {}

    /** Packed chunk keys hash as x^z. A rectangular city concentrates them
     * into very few hashes, so JDK immutable open-addressed collections probe
     * long clusters on every native structure query. Detached HashMap/HashSet
     * snapshots retain collision-tree lookup and publish the same immutable
     * values, including absent/unknown facts, without exposing a mutable alias. */
    static Map<Long,Integer> snapshotFacts(Map<Long,Integer> facts){
        var copy=new HashMap<>(facts);
        copy.forEach((key,value)->{Objects.requireNonNull(key);Objects.requireNonNull(value);});
        return Collections.unmodifiableMap(copy);
    }
    static Set<Long> snapshotChunks(Set<Long> chunks){
        var copy=new HashSet<>(chunks);
        copy.forEach(Objects::requireNonNull);
        return Collections.unmodifiableSet(copy);
    }

    public enum Decision { NOT_APPLICABLE, UNKNOWN, NONE, DIRECT, ADJACENT }

    /** Mirrors the reviewed native switches, including its terrain-transition margin. */
    public record Rules(boolean avoidVillages, boolean avoidVillagesAdjacent,
                        boolean avoidStructuresAdjacent, boolean avoidFlattening,
                        boolean hasAvoidedStructures) {
        public boolean terrainTransition() { return avoidFlattening && (avoidVillages || hasAvoidedStructures); }
        public int margin() { return terrainTransition() || avoidVillagesAdjacent || avoidStructuresAdjacent ? 1 : 0; }
        public boolean disabled() { return margin() == 0 && !avoidVillages && !hasAvoidedStructures; }
        private boolean avoids(int flags, boolean insideFootprint) {
            return (flags & VILLAGE) != 0 && avoidVillages
                    && (insideFootprint || terrainTransition() || avoidVillagesAdjacent)
                    || (flags & CONFIGURED_STRUCTURE) != 0
                    && (insideFootprint || terrainTransition() || avoidStructuresAdjacent);
        }
    }

    public record Configuration(Rules rules, Map<String, Integer> structures, String signature) {
        public Configuration {
            Objects.requireNonNull(rules, "rules");
            if (structures == null || structures.size() > MAX_STRUCTURE_TYPES)
                throw new IllegalArgumentException("Structure registry exceeds the oracle bound");
            structures = Map.copyOf(structures);
            for (var entry : structures.entrySet()) {
                if (!entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9/._-]+") || entry.getKey().length() > 256)
                    throw new IllegalArgumentException("Invalid structure registry identity");
                validateFlags(entry.getValue());
            }
            if (!configurationDigest(rules, structures).equals(signature))
                throw new IllegalArgumentException("Structure configuration fingerprint mismatch");
        }
        public static Configuration of(Rules rules, Map<String, Integer> structures) {
            return new Configuration(rules, structures, configurationDigest(rules, structures));
        }
    }

    /** SINGLE's (-1,-1) marker is not a physical offset. Multi sections retain their exact offsets. */
    public record Footprint(int chunkX, int chunkZ, int minX, int minZ, int maxX, int maxZ) {
        public Footprint {
            long width = (long) maxX - minX + 1, height = (long) maxZ - minZ + 1;
            if (width < 1 || height < 1 || width > CityGenerationDomains.MAX_PREPARED
                    || height > CityGenerationDomains.MAX_PREPARED
                    || width * height > CityGenerationDomains.MAX_PREPARED
                    || chunkX < minX || chunkX > maxX || chunkZ < minZ || chunkZ > maxZ)
                throw new IllegalArgumentException("Invalid bounded multibuilding footprint");
        }
        public static Footprint of(int chunkX, int chunkZ, int offsetX, int offsetZ, int width, int height, boolean multi) {
            if (!multi) return new Footprint(chunkX, chunkZ, chunkX, chunkZ, chunkX, chunkZ);
            if (width < 1 || height < 1 || offsetX < 0 || offsetZ < 0 || offsetX >= width || offsetZ >= height)
                throw new IllegalArgumentException("Invalid native multibuilding position");
            int minX = Math.subtractExact(chunkX, offsetX), minZ = Math.subtractExact(chunkZ, offsetZ);
            return new Footprint(chunkX, chunkZ, minX, minZ,
                    Math.addExact(minX, width - 1), Math.addExact(minZ, height - 1));
        }
        public boolean contains(int x, int z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ; }
    }

    public static Decision classify(Map<Long, Integer> facts, Rules rules, Footprint footprint) {
        if (rules.disabled()) return Decision.NONE;
        int margin = rules.margin();
        long minX = (long) footprint.minX() - margin, minZ = (long) footprint.minZ() - margin;
        long maxX = (long) footprint.maxX() + margin, maxZ = (long) footprint.maxZ() + margin;
        if (minX < Integer.MIN_VALUE || minZ < Integer.MIN_VALUE || maxX > Integer.MAX_VALUE || maxZ > Integer.MAX_VALUE)
            return Decision.UNKNOWN;
        boolean avoided = false;
        for (long z = minZ; z <= maxZ; z++) for (long x = minX; x <= maxX; x++) {
            Integer flags = facts.get(key((int) x, (int) z));
            // Even a visible DIRECT reference cannot authorize caching an incomplete
            // coordinated footprint. Its own generation waits for all prerequisites.
            if (flags == null) return Decision.UNKNOWN;
            avoided |= rules.avoids(flags, footprint.contains((int) x, (int) z));
        }
        if (!avoided) return Decision.NONE;
        return rules.avoids(facts.get(key(footprint.chunkX(), footprint.chunkZ())), true)
                ? Decision.DIRECT : Decision.ADJACENT;
    }

    public static String domainFingerprint(long seed, String dimension, String geometry, CityGenerationDomains.Domain domain) {
        StringBuilder canonical = new StringBuilder(SOURCE).append('\n').append(seed).append('\n')
                .append(dimension).append('\n').append(geometry).append('\n').append(domain.id()).append('\n');
        appendCoordinates(canonical, "protected", domain.protectedChunks());
        appendCoordinates(canonical, "writers", domain.writers());
        appendCoordinates(canonical, "prepared", domain.prepared());
        appendCoordinates(canonical, "activation", domain.activation());
        return digest(canonical.toString());
    }

    public static String factsFingerprint(String domain, String configuration, Map<Long, Integer> facts) {
        StringBuilder canonical = new StringBuilder(SOURCE).append('\n').append(domain).append('\n').append(configuration).append('\n');
        facts.keySet().stream().sorted(CityStructureReferenceFacts::compareKeys).forEach(key ->
                canonical.append(x(key)).append(',').append(z(key)).append(':').append(facts.get(key)).append('\n'));
        return digest(canonical.toString());
    }

    public static long key(int x, int z) { return (x & 0xffffffffL) | ((long) z << 32); }
    public static int x(long key) { return (int) key; }
    public static int z(long key) { return (int) (key >>> 32); }
    public static int compareKeys(long first, long second) {
        int row = Integer.compare(z(first), z(second));
        return row == 0 ? Integer.compare(x(first), x(second)) : row;
    }
    public static boolean isDigest(String value) { return value != null && value.matches("[0-9a-f]{64}"); }
    public static void validateFlags(int flags) {
        if (flags < 0 || flags > (VILLAGE | CONFIGURED_STRUCTURE)) throw new IllegalArgumentException("Invalid structure-reference flags");
    }
    private static String configurationDigest(Rules rules, Map<String, Integer> structures) {
        StringBuilder canonical = new StringBuilder(SOURCE).append('\n').append(rules).append('\n');
        new TreeMap<>(structures).forEach((id, flags) -> canonical.append(id).append(':').append(flags).append('\n'));
        return digest(canonical.toString());
    }
    private static void appendCoordinates(StringBuilder canonical, String kind, List<CityGenerationDomains.Coordinate> coordinates) {
        canonical.append(kind).append('\n');
        for (var coordinate : coordinates) canonical.append(coordinate.x()).append(',').append(coordinate.z()).append('\n');
    }
    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
