package com.huntersandgates.worldgen.lostcities;

import com.huntersandgates.transport.RoadNetworkPlan.Anchor;
import com.huntersandgates.transport.RoadNetworkPlan.LocalAnchors;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import mcjty.lostcities.config.LostCityProfile;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.config.StreetGenerationMode;
import mcjty.lostcities.worldgen.street.HierarchicalStreetPlanner;
import mcjty.lostcities.worldgen.street.PlannedRoadType;
import mcjty.lostcities.worldgen.street.PlannedStreetInfo;
import mcjty.lostcities.worldgen.street.StreetPlannerSettings;

/**
 * Optional native geometry hints. No world, native dimension provider, building
 * cache, height source or chunk source is consulted. A raw planned street is not
 * evidence of effective city occupancy, a generated entrance or driveability.
 * Call only after the common facade has accepted the exact optional runtime.
 */
public final class LostCitiesRoadCandidates {
    public static final String POLICY = "lostcities_1_21_8_4_8_anchor_hints_v1";
    public static final String DIMENSION = "minecraft:overworld";
    public static final int MAX_SITES = 288;
    public static final int MAX_SIDE_CHUNKS = 256;
    public static final int MAX_SAMPLES_PER_SITE = 6 * MAX_SIDE_CHUNKS;
    public static final int MAX_SAMPLES = MAX_SITES * MAX_SAMPLES_PER_SITE;

    private LostCitiesRoadCandidates() {}

    /** Samples count distinct queried chunk coordinates per site, not terrain or chunks generated. */
    public record Hints(Map<SiteKey, LocalAnchors> anchors, String nativeStreetFingerprint, int samples) {
        public Hints {
            if (anchors == null || anchors.size() > MAX_SITES || nativeStreetFingerprint == null
                    || !nativeStreetFingerprint.matches("[0-9a-f]{64}") || samples < 0 || samples > MAX_SAMPLES)
                throw new IllegalArgumentException("Invalid bounded native street hints");
            anchors.forEach((key, value) -> { Objects.requireNonNull(key); Objects.requireNonNull(value); });
            anchors = Collections.unmodifiableMap(new LinkedHashMap<>(anchors));
        }
    }

    /**
     * The caller already validated the world's selected profile. A null survey
     * denotes legacy all-site admission; otherwise rejected sites are omitted
     * and the logical graph supplies explicitly non-native reserved anchors.
     */
    public static Hints candidates(long seed, String dimension, String selectedProfile,
                                   CitySitePlan plan, CityTerrainSurvey.Result survey) {
        Objects.requireNonNull(plan, "plan");
        StreetPlannerSettings settings = settings(dimension, selectedProfile);
        if (plan.siteCount() > MAX_SITES) throw new IllegalArgumentException("Too many road candidate sites");
        if (survey != null && (survey.seed() != seed
                || !plan.fingerprint().equals(CitySitePlan.of(seed, survey.countries()).fingerprint())))
            throw new IllegalArgumentException("Street candidates require the saved city survey and geometry");
        // Reject all unsupported geometry before performing any native query.
        for (CitySitePlan.Site site : plan.sites()) {
            long width = (long) site.maxChunkX() - site.minChunkX() + 1;
            long depth = (long) site.maxChunkZ() - site.minChunkZ() + 1;
            if (width < 1 || width > MAX_SIDE_CHUNKS || depth < 1 || depth > MAX_SIDE_CHUNKS)
                throw new IllegalArgumentException("Street candidate side exceeds the fixed 256-chunk bound");
        }
        var planner = new HierarchicalStreetPlanner(seed, dimension, settings);
        Map<SiteKey, LocalAnchors> anchors = new LinkedHashMap<>();
        int count = 0;
        for (CitySitePlan.Site site : plan.sites().stream().sorted(Comparator
                .comparingInt(CitySitePlan.Site::countryId).thenComparingInt(CitySitePlan.Site::cityId)).toList()) {
            if (survey != null && !survey.admitted(site.countryId(), site.cityId())) continue;
            Samples samples = new Samples(planner);
            Anchor junction = junction(site, samples);
            Anchor north = entrance(site, samples, Side.NORTH);
            Anchor east = entrance(site, samples, Side.EAST);
            Anchor south = entrance(site, samples, Side.SOUTH);
            Anchor west = entrance(site, samples, Side.WEST);
            anchors.put(new SiteKey(site.countryId(), site.cityId()), new LocalAnchors(junction, north, east, south, west));
            count = Math.addExact(count, samples.size());
        }
        return new Hints(anchors, fingerprint(dimension, settings), count);
    }

    /** Restore binding only: reads the registered settings and samples no coordinates. */
    public static String policyFingerprint(String dimension, String selectedProfile) {
        return fingerprint(dimension, settings(dimension, selectedProfile));
    }

    private static StreetPlannerSettings settings(String dimension, String selectedProfile) {
        if (!DIMENSION.equals(dimension) || !LostCitiesCompatibility.PROFILE.equals(selectedProfile))
            throw new IllegalArgumentException("Native street hints require the selected owned Overworld profile");
        LostCityProfile profile = ProfileSetup.STANDARD_PROFILES.get(selectedProfile);
        if (profile == null || !selectedProfile.equals(profile.getName())
                || profile.STREET_GENERATION_MODE != StreetGenerationMode.HIERARCHICAL_GRID_V1)
            throw new IllegalStateException("The registered owned native street profile is unavailable");
        StreetPlannerSettings value = StreetPlannerSettings.fromProfile(profile);
        // Mirror the reviewed profile's public upper bounds as well as the
        // planner constructor's lower bounds; malformed mutable fields cannot
        // turn a finite coordinate count into an unbounded native search.
        if (value.primarySpacingX() > 128 || value.primarySpacingZ() > 128 || value.primaryForceEvery() > 16
                || value.secondaryMaxCountX() > 128 || value.secondaryMaxCountZ() > 128
                || value.minimumRoadSeparation() > 32 || value.minimumEdgeDistance() > 32
                || value.tertiaryMaxLength() > 32 || !Float.isFinite(value.primaryOptionalChance())
                || !Float.isFinite(value.tertiaryChance()))
            throw new IllegalArgumentException("Native street settings exceed the reviewed profile bounds");
        return value;
    }

    private static String fingerprint(String dimension, StreetPlannerSettings settings) {
        String text = POLICY + '\n' + LostCitiesCompatibility.VERSION + '\n' + LostCitiesCompatibility.PROFILE + '\n'
                + dimension + '\n' + StreetGenerationMode.HIERARCHICAL_GRID_V1.name() + '\n'
                + settings.primarySpacingX() + ':' + settings.primarySpacingZ() + ':'
                + Float.floatToIntBits(settings.primaryOptionalChance()) + ':' + settings.primaryForceEvery() + ':'
                + settings.secondaryMinCountX() + ':' + settings.secondaryMaxCountX() + ':'
                + settings.secondaryMinCountZ() + ':' + settings.secondaryMaxCountZ() + ':'
                + settings.minimumRoadSeparation() + ':' + settings.minimumEdgeDistance() + ':'
                + Float.floatToIntBits(settings.tertiaryChance()) + ':'
                + settings.tertiaryMinLength() + ':' + settings.tertiaryMaxLength() + '\n';
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 is required", impossible); }
    }

    private static Anchor junction(CitySitePlan.Site site, Samples samples) {
        int cx = Math.clamp(Math.floorDiv(site.centerX(), 16), site.minChunkX(), site.maxChunkX());
        int cz = Math.clamp(Math.floorDiv(site.centerZ(), 16), site.minChunkZ(), site.maxChunkZ());
        Candidate best = null;
        for (int x = site.minChunkX(); x <= site.maxChunkX(); x++) best = nearer(site, best, candidate(samples, x, cz, null));
        for (int z = site.minChunkZ(); z <= site.maxChunkZ(); z++) best = nearer(site, best, candidate(samples, cx, z, null));
        return best == null ? new Anchor(new Point(center(cx), center(cz)), false)
                : new Anchor(new Point(center(best.x()), center(best.z())), true);
    }

    private enum Side { NORTH, EAST, SOUTH, WEST }
    private record Candidate(int x, int z, PlannedRoadType type) {}

    private static Anchor entrance(CitySitePlan.Site site, Samples samples, Side side) {
        boolean alongX = side == Side.NORTH || side == Side.SOUTH;
        int fixed = switch (side) {
            case NORTH -> site.minChunkZ(); case SOUTH -> site.maxChunkZ();
            case WEST -> site.minChunkX(); case EAST -> site.maxChunkX();
        };
        int min = alongX ? site.minChunkX() : site.minChunkZ();
        int max = alongX ? site.maxChunkX() : site.maxChunkZ();
        Candidate best = null;
        for (int at = min; at <= max; at++)
            best = nearer(site, best, candidate(samples, alongX ? at : fixed, alongX ? fixed : at, side));
        int centerChunk = Math.clamp(Math.floorDiv(alongX ? site.centerX() : site.centerZ(), 16), min, max);
        int transverse = best == null ? center(centerChunk) : center(alongX ? best.x() : best.z());
        int boundary = Math.multiplyExact(fixed, 16) + (side == Side.SOUTH || side == Side.EAST ? 15 : 0);
        return new Anchor(alongX ? new Point(transverse, boundary) : new Point(boundary, transverse), best != null);
    }

    private static Candidate candidate(Samples samples, int x, int z, Side side) {
        PlannedStreetInfo street = samples.at(x, z);
        if (!street.isRoad()) return null;
        boolean connects = side == null ? street.north() || street.south() || street.east() || street.west()
                : side == Side.NORTH || side == Side.SOUTH ? street.north() && street.south() : street.east() && street.west();
        return connects ? new Candidate(x, z, street.roadType()) : null;
    }

    private static Candidate nearer(CitySitePlan.Site site, Candidate current, Candidate next) {
        if (next == null) return current;
        if (current == null) return next;
        int order = Long.compare(distance(site, next), distance(site, current));
        if (order == 0) order = Integer.compare(current.type().ordinal(), next.type().ordinal());
        if (order == 0) order = Integer.compare(next.z(), current.z());
        if (order == 0) order = Integer.compare(next.x(), current.x());
        return order < 0 ? next : current;
    }

    private static long distance(CitySitePlan.Site site, Candidate candidate) {
        long dx = (long) center(candidate.x()) - site.centerX(), dz = (long) center(candidate.z()) - site.centerZ();
        return dx * dx + dz * dz;
    }
    private static int center(int chunk) { return Math.addExact(Math.multiplyExact(chunk, 16), 8); }

    private static final class Samples {
        private final HierarchicalStreetPlanner planner;
        private final Map<Long, PlannedStreetInfo> values = new HashMap<>();
        private Samples(HierarchicalStreetPlanner planner) { this.planner = planner; }
        private PlannedStreetInfo at(int x, int z) {
            long key = ((long) x << 32) | (z & 0xffffffffL);
            PlannedStreetInfo existing = values.get(key);
            if (existing != null) return existing;
            if (values.size() >= MAX_SAMPLES_PER_SITE) throw new IllegalStateException("Native street hint query budget exceeded");
            PlannedStreetInfo value = planner.getStreetInfo(x, z);
            values.put(key, value);
            return value;
        }
        private int size() { return values.size(); }
    }
}
