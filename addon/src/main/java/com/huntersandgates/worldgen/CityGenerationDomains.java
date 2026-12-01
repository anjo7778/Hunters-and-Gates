package com.huntersandgates.worldgen;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Pure, bounded dependency envelopes for the versioned native city generation policy. */
public final class CityGenerationDomains {
    public static final String POLICY = "canonical_native_city_v1";
    public static final int WRITE_RADIUS = 1;
    public static final int READ_RADIUS = 8;
    public static final int PREPARED_RADIUS = WRITE_RADIUS + READ_RADIUS;
    public static final int ACTIVATION_RADIUS = PREPARED_RADIUS + WRITE_RADIUS;
    public static final int MAX_WRITERS = 2_048;
    public static final int MAX_PREPARED = 8_192;
    public static final int MAX_ACTIVATION = 12_288;
    public static final int MAX_DOMAINS = CitySitePlan.MAX_COUNTRIES * CitySitePlan.MAX_SITES_PER_COUNTRY;

    private CityGenerationDomains() {}

    public record Coordinate(int x, int z) implements Comparable<Coordinate> {
        public long key() { return (x & 0xffffffffL) | ((long) z << 32); }
        @Override public int compareTo(Coordinate other) {
            int row = Integer.compare(z, other.z);
            return row == 0 ? Integer.compare(x, other.x) : row;
        }
    }

    /** Lists use canonical Z/X order. The prepared and activation aprons are not city occupancy. */
    public record Domain(String id, List<Coordinate> protectedChunks, List<Coordinate> writers,
                         List<Coordinate> prepared, List<Coordinate> activation) {
        public Domain {
            if (id == null || !id.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid generation domain identity");
            protectedChunks = ordered(protectedChunks, MAX_WRITERS);
            writers = ordered(writers, MAX_WRITERS);
            prepared = ordered(prepared, MAX_PREPARED);
            activation = ordered(activation, MAX_ACTIVATION);
            if (!new java.util.HashSet<>(writers).containsAll(protectedChunks)
                    || !new java.util.HashSet<>(prepared).containsAll(writers)
                    || !new java.util.HashSet<>(activation).containsAll(prepared))
                throw new IllegalArgumentException("Generation dependency envelopes must contain their inner areas");
        }
        public boolean protects(int x, int z) { return contains(protectedChunks, x, z); }
        public boolean writes(int x, int z) { return contains(writers, x, z); }
        public boolean prepares(int x, int z) { return contains(prepared, x, z); }
        public boolean activates(int x, int z) { return contains(activation, x, z); }
        private static boolean contains(List<Coordinate> coordinates, int x, int z) {
            return java.util.Collections.binarySearch(coordinates, new Coordinate(x, z)) >= 0;
        }
    }

    public static List<Domain> create(CitySitePlan plan, CityTerrainSurvey.Result survey) {
        if (!plan.fingerprint().equals(CitySitePlan.of(survey.seed(), survey.countries()).fingerprint()))
            throw new IllegalArgumentException("Generation domains require the persisted surveyed geometry");
        List<CitySitePlan.Site> sites = plan.sites().stream()
                .filter(site -> survey.admitted(site.countryId(), site.cityId()))
                .sorted(Comparator.comparingInt(CitySitePlan.Site::countryId).thenComparingInt(CitySitePlan.Site::cityId))
                .toList();
        int[] parent = new int[sites.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
            // Reject excessive imported geometry before enumerating a single footprint.
            requireBound(sites.get(i), WRITE_RADIUS, MAX_WRITERS);
            requireBound(sites.get(i), PREPARED_RADIUS, MAX_PREPARED);
            requireBound(sites.get(i), ACTIVATION_RADIUS, MAX_ACTIVATION);
        }
        // A writer of either city must never wait on a different unfinished city.
        // Activation aprons may overlap when neither city's writers reach the other apron.
        for (int i = 0; i < sites.size(); i++) for (int j = i + 1; j < sites.size(); j++) {
            if (interacts(sites.get(i), sites.get(j))) parent[find(parent, j)] = find(parent, i);
        }
        Map<Integer, List<CitySitePlan.Site>> groups = new LinkedHashMap<>();
        for (int i = 0; i < sites.size(); i++) groups.computeIfAbsent(find(parent, i), ignored -> new ArrayList<>()).add(sites.get(i));
        List<Domain> domains = new ArrayList<>();
        for (List<CitySitePlan.Site> group : groups.values()) {
            var core = envelope(group, 0, MAX_WRITERS);
            var writers = envelope(group, WRITE_RADIUS, MAX_WRITERS);
            var prepared = envelope(group, PREPARED_RADIUS, MAX_PREPARED);
            var activation = envelope(group, ACTIVATION_RADIUS, MAX_ACTIVATION);
            StringBuilder canonical = new StringBuilder(POLICY).append('\n').append(plan.fingerprint()).append('\n')
                    .append(survey.fingerprint()).append('\n');
            for (Coordinate coordinate : core) canonical.append(coordinate.x()).append(',').append(coordinate.z()).append('\n');
            domains.add(new Domain(digest(canonical.toString()), core, writers, prepared, activation));
        }
        return List.copyOf(domains);
    }

    public static String fingerprint(List<Domain> domains) {
        if (domains.size() > MAX_DOMAINS) throw new IllegalArgumentException("Too many generation domains");
        StringBuilder canonical = new StringBuilder(POLICY).append('\n');
        domains.stream().map(Domain::id).sorted().forEach(id -> canonical.append(id).append('\n'));
        return digest(canonical.toString());
    }

    private static int find(int[] parents, int index) {
        while (parents[index] != index) { parents[index] = parents[parents[index]]; index = parents[index]; }
        return index;
    }
    private static boolean interacts(CitySitePlan.Site first, CitySitePlan.Site second) {
        int reach = WRITE_RADIUS + ACTIVATION_RADIUS;
        return (long) first.minChunkX() <= (long) second.maxChunkX() + reach
                && (long) second.minChunkX() <= (long) first.maxChunkX() + reach
                && (long) first.minChunkZ() <= (long) second.maxChunkZ() + reach
                && (long) second.minChunkZ() <= (long) first.maxChunkZ() + reach;
    }
    private static void requireBound(CitySitePlan.Site site, int radius, int maximum) {
        long width = (long) site.maxChunkX() - site.minChunkX() + 1 + 2L * radius;
        long depth = (long) site.maxChunkZ() - site.minChunkZ() + 1 + 2L * radius;
        if (width < 1 || depth < 1 || width > maximum || depth > maximum || width * depth > maximum)
            throw new IllegalArgumentException("City generation dependency area exceeds the supported bound");
    }
    private static List<Coordinate> envelope(List<CitySitePlan.Site> sites, int radius, int maximum) {
        TreeSet<Coordinate> coordinates = new TreeSet<>();
        for (var site : sites) {
            int minX = Math.subtractExact(site.minChunkX(), radius), maxX = Math.addExact(site.maxChunkX(), radius);
            int minZ = Math.subtractExact(site.minChunkZ(), radius), maxZ = Math.addExact(site.maxChunkZ(), radius);
            for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                coordinates.add(new Coordinate(x, z));
                if (coordinates.size() > maximum) throw new IllegalArgumentException("Connected cities exceed the generation dependency budget");
            }
        }
        return List.copyOf(coordinates);
    }
    private static List<Coordinate> ordered(List<Coordinate> source, int maximum) {
        if (source == null || source.isEmpty() || source.size() > maximum)
            throw new IllegalArgumentException("Invalid bounded generation domain");
        List<Coordinate> copy = List.copyOf(source);
        for (int i = 1; i < copy.size(); i++) if (copy.get(i - 1).compareTo(copy.get(i)) >= 0)
            throw new IllegalArgumentException("Generation coordinates must be unique and canonically ordered");
        return copy;
    }
    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
