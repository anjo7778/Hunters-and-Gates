package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Bounded, immutable terrain decisions made before a fresh world's city plan is
 * published. Sampling is injected; this policy cannot load chunks or mutate a
 * country. Its nine points describe sampled suitability, not final foundations.
 */
public final class CityTerrainSurvey {
    public static final int POLICY_VERSION = 1;
    public static final String POLICY_ID = "sampled_native_grade_v1";
    public static final int MAX_CANDIDATES = 9;
    public static final int MAX_SAMPLES_PER_SITE = 25;
    public static final int MAX_SITES = 32 * 9;
    public static final int MIN_HEIGHT = -4096;
    public static final int MAX_HEIGHT = 4096;
    private static final int[][] OFFSETS = {
            {0, 0}, {0, -1}, {-1, 0}, {1, 0}, {0, 1},
            {-1, -1}, {1, -1}, {-1, 1}, {1, 1}
    };
    private static final Comparator<Decision> DECISION_ORDER = Comparator.comparingInt(Decision::countryId)
            .thenComparingInt(Decision::cityId);
    private static final Comparator<Sample> SAMPLE_ORDER = Comparator.comparingInt(Sample::z).thenComparingInt(Sample::x);

    private CityTerrainSurvey() {}

    public enum Outcome { READY, RELOCATED, UNSUITABLE, UNSUPPORTED }
    public enum Reason {
        SUITABLE, WET, EXCESS_RELIEF, EXCESS_CUT, EXCESS_FILL, LEVEL_SPAN,
        NO_SUITABLE_CANDIDATE, UNSUPPORTED_GENERATOR
    }

    /** Both values are first-free Y, rather than the occupied surface-block Y. */
    public record Heights(int oceanFloorHeight, int surfaceHeight) {
        public Heights { validateHeights(oceanFloorHeight, surfaceHeight); }
    }

    @FunctionalInterface
    public interface Sampler {
        Heights sample(int x, int z);
        /** Optional preparation of this candidate's still-missing original points. */
        default void prefetch(List<Point> coordinates){}
    }

    public record Sample(int x, int z, int oceanFloorHeight, int surfaceHeight) {
        public Sample {
            validateCoordinate(x); validateCoordinate(z);
            validateHeights(oceanFloorHeight, surfaceHeight);
        }
    }

    public record Assessment(Reason reason, int minimumSurfaceY, int maximumSurfaceY,
                             int wetSamples, int maximumCut, int maximumFill,
                             int minimumNativeLevel, int maximumNativeLevel) {
        public boolean suitable() { return reason == Reason.SUITABLE; }
    }

    /**
     * Accepted decisions retain the selected nine samples. An unsuitable site
     * retains its original nine samples and original logical coordinates; its
     * reason says the bounded search failed, not that every candidate was wet.
     * Unsupported decisions retain no samples. Counts are unique coordinates
     * within this site, even when an external sampler shares a wider cache.
     */
    public record Decision(int countryId, int cityId, int originX, int originZ,
                           int selectedX, int selectedZ, int radius, int candidateIndex,
                           int sampledCoordinates, Outcome outcome, Reason reason, List<Sample> samples) {
        public Decision {
            if (countryId < 0 || countryId > 31 || cityId < 0 || cityId > 8 || radius < 16 || radius > 2048)
                throw new IllegalArgumentException("Invalid terrain site identity");
            validateCoordinate(originX); validateCoordinate(originZ);
            validateCoordinate(selectedX); validateCoordinate(selectedZ);
            Objects.requireNonNull(outcome, "outcome"); Objects.requireNonNull(reason, "reason");
            samples = canonicalSamples(samples);
            if (outcome == Outcome.UNSUPPORTED) {
                if (candidateIndex != -1 || sampledCoordinates != 0 || !samples.isEmpty()
                        || reason != Reason.UNSUPPORTED_GENERATOR || originX != selectedX || originZ != selectedZ)
                    throw new IllegalArgumentException("Unsupported terrain decision cannot move or sample a site");
            } else {
                if (samples.size() != 9 || sampledCoordinates < 9 || sampledCoordinates > MAX_SAMPLES_PER_SITE)
                    throw new IllegalArgumentException("Invalid terrain sample count");
                if (!sampleCoordinates(samples).equals(new HashSet<>(points(selectedX, selectedZ, radius))))
                    throw new IllegalArgumentException("Terrain samples do not cover the exact selected footprint lattice");
                Assessment assessment = assess(samples);
                if (outcome == Outcome.UNSUITABLE) {
                    if (candidateIndex != -1 || reason != Reason.NO_SUITABLE_CANDIDATE || assessment.suitable()
                            || originX != selectedX || originZ != selectedZ)
                        throw new IllegalArgumentException("Unsuitable terrain must retain its rejected original site");
                } else {
                    if (!assessment.suitable() || reason != Reason.SUITABLE || candidateIndex < 0 || candidateIndex >= MAX_CANDIDATES
                            || (outcome == Outcome.READY) != (candidateIndex == 0))
                        throw new IllegalArgumentException("Accepted terrain decision must have suitable samples and a valid candidate");
                    Point selected = candidate(originX, originZ, radius, candidateIndex);
                    if (selected.x() != selectedX || selected.z() != selectedZ)
                        throw new IllegalArgumentException("Selected terrain coordinates do not match the recorded candidate");
                    if (outcome == Outcome.READY && sampledCoordinates != 9)
                        throw new IllegalArgumentException("An accepted original site samples exactly nine coordinates");
                    Set<Point> required = new HashSet<>(points(originX, originZ, radius));
                    required.addAll(points(selectedX, selectedZ, radius));
                    if (sampledCoordinates < required.size())
                        throw new IllegalArgumentException("Terrain accounting omits original or selected samples");
                }
            }
        }
        public boolean admitted() { return outcome == Outcome.READY || outcome == Outcome.RELOCATED; }
    }

    public static final class Result {
        private final long seed;
        private final List<Country> countries;
        private final List<Decision> decisions;
        private final Set<Integer> admitted;
        private final String fingerprint;
        private final int sampledCoordinates;

        private Result(long seed, List<Country> countries, List<Decision> decisions) {
            this.seed = seed; this.countries = List.copyOf(countries); this.decisions = List.copyOf(decisions);
            Set<Integer> accepted = new HashSet<>(); int sampled = 0;
            for (Decision decision : decisions) {
                if (decision.admitted()) accepted.add(key(decision.countryId(), decision.cityId()));
                sampled += decision.sampledCoordinates();
            }
            admitted = Set.copyOf(accepted); sampledCoordinates = sampled;
            fingerprint = CityTerrainSurvey.fingerprint(seed, decisions);
        }
        public long seed() { return seed; }
        public List<Country> countries() { return countries; }
        public List<Decision> decisions() { return decisions; }
        public String fingerprint() { return fingerprint; }
        public int sampledCoordinates() { return sampledCoordinates; }
        public int admittedSiteCount() { return admitted.size(); }
        public boolean admitted(int countryId, int cityId) {
            return countryId >= 0 && countryId < 32 && cityId >= 0 && cityId < 9
                    && admitted.contains(key(countryId, cityId));
        }
    }

    /** Evaluate candidates in stable ID order; rejected sites retain their logical originals. */
    public static Result survey(long seed, List<Country> countries, Sampler sampler) {
        Objects.requireNonNull(sampler, "sampler");
        List<Country> resolved = new ArrayList<>(canonicalCountries(countries));
        List<Decision> decisions = new ArrayList<>();
        for (int countryIndex = 0; countryIndex < resolved.size(); countryIndex++) {
            Country current = resolved.get(countryIndex);
            for (int cityId = 0; cityId < current.cities().size(); cityId++) {
                City original = current.cities().get(cityId);
                Map<Point, Heights> cache = new HashMap<>();
                List<Sample> originalSamples = List.of(); Decision decision = null;
                for (int index = 0; index < MAX_CANDIDATES; index++) {
                    Point center = candidate(original.x(), original.z(), original.radius(), index);
                    Country proposed = replace(current, original, center);
                    if (proposed == null) continue; // Bounds and every other site precede all terrain queries.
                    List<Sample> samples = sample(center, original.radius(), sampler, cache);
                    if (index == 0) originalSamples = samples;
                    if (assess(samples).suitable()) {
                        decision = new Decision(current.id(), cityId, original.x(), original.z(), center.x(), center.z(),
                                original.radius(), index, cache.size(), index == 0 ? Outcome.READY : Outcome.RELOCATED,
                                Reason.SUITABLE, samples);
                        current = proposed;
                        break;
                    }
                }
                if (decision == null) {
                    decision = new Decision(current.id(), cityId, original.x(), original.z(), original.x(), original.z(),
                            original.radius(), -1, cache.size(), Outcome.UNSUITABLE, Reason.NO_SUITABLE_CANDIDATE, originalSamples);
                }
                decisions.add(decision);
            }
            resolved.set(countryIndex, current);
        }
        return restore(seed, resolved, decisions);
    }

    /** A supported sampler was unavailable; no site moves, samples or gains physical admission. */
    public static Result unsupported(long seed, List<Country> countries) {
        List<Country> canonical = canonicalCountries(countries);
        List<Decision> decisions = new ArrayList<>();
        for (Country country : canonical) for (City city : country.cities())
            decisions.add(new Decision(country.id(), city.id(), city.x(), city.z(), city.x(), city.z(), city.radius(),
                    -1, 0, Outcome.UNSUPPORTED, Reason.UNSUPPORTED_GENERATOR, List.of()));
        return restore(seed, canonical, decisions);
    }

    /**
     * Validate an NBT decision list before a level's country data is available.
     * Unknown/missing identities, mixed unsupported results and malformed sample
     * geometry fail closed. The returned order is canonical and immutable.
     */
    public static List<Decision> validateDecisions(List<Decision> values) {
        Objects.requireNonNull(values, "decisions");
        if (values.isEmpty() || values.size() > MAX_SITES) throw new IllegalArgumentException("Invalid terrain decision count");
        List<Decision> decisions = new ArrayList<>(values);
        decisions.forEach(value -> Objects.requireNonNull(value, "decision"));
        decisions.sort(DECISION_ORDER);
        int country = 0, city = 0;
        boolean unsupported = decisions.getFirst().outcome() == Outcome.UNSUPPORTED;
        for (Decision decision : decisions) {
            if (decision.countryId() == country + 1 && decision.cityId() == 0 && city > 0) { country++; city = 0; }
            if (decision.countryId() != country || decision.cityId() != city++)
                throw new IllegalArgumentException("Terrain decisions have missing or duplicate identities");
            if ((decision.outcome() == Outcome.UNSUPPORTED) != unsupported)
                throw new IllegalArgumentException("Unsupported terrain cannot be mixed with completed survey decisions");
        }
        return List.copyOf(decisions);
    }

    /**
     * Bind saved decisions to the already resolved country records, without any
     * sampling. Both original and selected topology and exact per-site query
     * counts are checked. Country geometry has its own CitySitePlan fingerprint;
     * this result additionally identifies the frozen survey and admission set.
     */
    public static Result restore(long seed, List<Country> countries, List<Decision> values) {
        List<Country> resolved = canonicalCountries(countries);
        List<Decision> decisions = validateDecisions(values);
        if (resolved.stream().mapToInt(country -> country.cities().size()).sum() != decisions.size())
            throw new IllegalArgumentException("Terrain decisions do not cover every logical city");
        Map<Integer, Decision> byId = new HashMap<>();
        for (Decision decision : decisions) byId.put(key(decision.countryId(), decision.cityId()), decision);
        for (Country savedCountry : resolved) {
            List<City> originalCities = new ArrayList<>();
            for (City savedCity : savedCountry.cities()) {
                Decision decision = byId.get(key(savedCountry.id(), savedCity.id()));
                if (decision == null || decision.selectedX() != savedCity.x() || decision.selectedZ() != savedCity.z()
                        || decision.radius() != savedCity.radius())
                    throw new IllegalArgumentException("Saved terrain decision does not match country geometry");
                originalCities.add(new City(savedCity.id(), savedCity.name(), decision.originX(), decision.originZ(),
                        savedCity.radius(), savedCity.capital()));
            }
            Country current = new Country(savedCountry.id(), savedCountry.name(), savedCountry.government(),
                    savedCountry.association(), savedCountry.bounds(), originalCities, savedCountry.policy(),savedCountry.geography());
            for (City original : originalCities) {
                Decision decision = byId.get(key(current.id(), original.id()));
                if (decision.outcome() == Outcome.UNSUPPORTED) continue;
                Set<Point> queried = new HashSet<>(); Country selected = null;
                int last = decision.admitted() ? decision.candidateIndex() : MAX_CANDIDATES - 1;
                for (int index = 0; index <= last; index++) {
                    Point center = candidate(original.x(), original.z(), original.radius(), index);
                    Country proposed = replace(current, original, center);
                    if (proposed == null) continue;
                    queried.addAll(points(center.x(), center.z(), original.radius()));
                    if (decision.admitted() && index == last) selected = proposed;
                }
                if (queried.size() != decision.sampledCoordinates())
                    throw new IllegalArgumentException("Saved terrain sample accounting does not match valid candidate geometry");
                if (decision.admitted()) {
                    if (selected == null) throw new IllegalArgumentException("Saved terrain candidate overlaps or escapes its country");
                    current = selected;
                }
            }
            if (!current.equals(savedCountry)) throw new IllegalArgumentException("Saved terrain topology cannot be restored");
        }
        return new Result(seed, resolved, decisions);
    }

    /** Deterministic checkpoint input: no country names, policies, clocks or collection iteration order. */
    public static String fingerprint(long seed, List<Decision> values) {
        List<Decision> decisions = validateDecisions(values);
        StringBuilder canonical = new StringBuilder("huntersgates:city-terrain:")
                .append(POLICY_VERSION).append('\n').append(POLICY_ID).append('\n').append(seed).append('\n')
                .append(decisions.size()).append('\n');
        for (Decision decision : decisions) {
            canonical.append(decision.countryId()).append(':').append(decision.cityId()).append(':')
                    .append(decision.originX()).append(':').append(decision.originZ()).append(':')
                    .append(decision.selectedX()).append(':').append(decision.selectedZ()).append(':')
                    .append(decision.radius()).append(':').append(decision.candidateIndex()).append(':')
                    .append(decision.sampledCoordinates()).append(':').append(decision.outcome().name()).append(':')
                    .append(decision.reason().name()).append(':').append(decision.samples().size()).append('\n');
            for (Sample sample : decision.samples()) canonical.append(sample.x()).append(':').append(sample.z()).append(':')
                    .append(sample.oceanFloorHeight()).append(':').append(sample.surfaceHeight()).append('\n');
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible); }
    }

    /** Native pinned defaults: estimates do not override the native per-chunk elevation calculation. */
    public static int nativeLevel(int firstFreeHeight) {
        if (firstFreeHeight < 75) return 0;
        return (int) Math.min(8, 1 + (firstFreeHeight - 75L) / 8L);
    }

    public static Assessment assess(List<Sample> samples) {
        if (samples == null || samples.size() != 9) throw new IllegalArgumentException("Terrain assessment requires nine samples");
        int minimum = Integer.MAX_VALUE, maximum = Integer.MIN_VALUE, wet = 0, cut = 0, fill = 0;
        int minLevel = 8, maxLevel = 0;
        for (Sample sample : samples) {
            Objects.requireNonNull(sample, "sample");
            int surface = sample.oceanFloorHeight() - 1, level = nativeLevel(sample.oceanFloorHeight()), grade = 71 + 6 * level;
            minimum = Math.min(minimum, surface); maximum = Math.max(maximum, surface);
            if (sample.surfaceHeight() > sample.oceanFloorHeight()) wet++;
            cut = Math.max(cut, Math.max(0, surface - grade)); fill = Math.max(fill, Math.max(0, grade - surface));
            minLevel = Math.min(minLevel, level); maxLevel = Math.max(maxLevel, level);
        }
        Reason reason = wet > 0 ? Reason.WET : maximum - minimum > 12 ? Reason.EXCESS_RELIEF
                : cut > 8 ? Reason.EXCESS_CUT : fill > 8 ? Reason.EXCESS_FILL
                : maxLevel - minLevel > 1 ? Reason.LEVEL_SPAN : Reason.SUITABLE;
        return new Assessment(reason, minimum, maximum, wet, cut, fill, minLevel, maxLevel);
    }

    public record Point(int x, int z) {}
    private static int key(int country, int city) { return (country << 4) | city; }
    private static Point candidate(int x, int z, int radius, int index) {
        return new Point(Math.toIntExact((long) x + (long) OFFSETS[index][0] * radius),
                Math.toIntExact((long) z + (long) OFFSETS[index][1] * radius));
    }
    private static List<Point> points(int x, int z, int radius) {
        List<Point> points = new ArrayList<>(9);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
            points.add(new Point(Math.toIntExact((long) x + (long) dx * radius), Math.toIntExact((long) z + (long) dz * radius)));
        return List.copyOf(points);
    }
    private static Country replace(Country country, City city, Point center) {
        try { return country.withSite(new City(city.id(), city.name(), center.x(), center.z(), city.radius(), city.capital())); }
        catch (IllegalArgumentException invalidGeometry) { return null; }
    }
    private static List<Sample> sample(Point center, int radius, Sampler sampler, Map<Point, Heights> cache) {
        List<Sample> samples = new ArrayList<>(9);
        var coordinates=points(center.x(),center.z(),radius);
        var missing=coordinates.stream().filter(point->!cache.containsKey(point)).toList();
        if(cache.size()+missing.size()>MAX_SAMPLES_PER_SITE)throw new IllegalStateException("Terrain coordinate budget exceeded");
        sampler.prefetch(missing);
        for (Point point : coordinates) {
            Heights heights = cache.get(point);
            if (heights == null) {
                if (cache.size() >= MAX_SAMPLES_PER_SITE) throw new IllegalStateException("Terrain coordinate budget exceeded");
                heights = sampler.sample(point.x(), point.z());
                if (heights == null) throw new IllegalArgumentException("Terrain sampler returned no heights");
                cache.put(point, heights);
            }
            samples.add(new Sample(point.x(), point.z(), heights.oceanFloorHeight(), heights.surfaceHeight()));
        }
        return List.copyOf(samples);
    }
    private static List<Sample> canonicalSamples(List<Sample> values) {
        Objects.requireNonNull(values, "samples");
        if (values.size() > 9) throw new IllegalArgumentException("Too many retained terrain samples");
        List<Sample> samples = new ArrayList<>(values);
        samples.forEach(value -> Objects.requireNonNull(value, "sample")); samples.sort(SAMPLE_ORDER);
        if (sampleCoordinates(samples).size() != samples.size()) throw new IllegalArgumentException("Duplicate terrain sample coordinate");
        return List.copyOf(samples);
    }
    private static Set<Point> sampleCoordinates(List<Sample> samples) {
        Set<Point> coordinates = new HashSet<>();
        for (Sample sample : samples) coordinates.add(new Point(sample.x(), sample.z()));
        return coordinates;
    }
    private static List<Country> canonicalCountries(List<Country> values) {
        Objects.requireNonNull(values, "countries");
        if (values.isEmpty() || values.size() > 32) throw new IllegalArgumentException("Invalid terrain country count");
        List<Country> countries = new ArrayList<>(values);
        countries.forEach(value -> Objects.requireNonNull(value, "country")); countries.sort(Comparator.comparingInt(Country::id));
        for (int index = 0; index < countries.size(); index++) {
            Country country = countries.get(index);
            if (country.id() != index) throw new IllegalArgumentException("Terrain countries have missing or duplicate identities");
            for (int earlier = 0; earlier < index; earlier++) {
                var a = country.bounds(); var b = countries.get(earlier).bounds();
                if (a.minX() < b.maxX() && a.maxX() > b.minX() && a.minZ() < b.maxZ() && a.maxZ() > b.minZ()
                        &&(country.geography()==null||countries.get(earlier).geography()==null
                            ||country.geography().code().equals(countries.get(earlier).geography().code())
                            ||!country.geography().projection().equals(countries.get(earlier).geography().projection())))
                    throw new IllegalArgumentException("Terrain countries overlap");
            }
        }
        return List.copyOf(countries);
    }
    private static void validateCoordinate(int value) {
        if (Math.abs((long) value) > 2_000_000) throw new IllegalArgumentException("Terrain coordinate exceeds national limits");
    }
    private static void validateHeights(int floor, int surface) {
        if (floor < MIN_HEIGHT || surface > MAX_HEIGHT || floor > surface)
            throw new IllegalArgumentException("Invalid terrain height pair");
    }
}
