package com.huntersandgates.country;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Experimental, metadata-only Living Nations geography. No server hooks,
 * chunk tickets, saved-data mutations or changes to legacy generation.
 */
public final class LivingNationsPlan {
    public static final int POLICY = 1;
    public static final int DEFAULT_PROVINCES = 3;

    public enum SettlementTier {
        CAPITAL(1536), MAJOR_CITY(1024), REGIONAL_CITY(512),
        TOWN(256), VILLAGE(128);
        private final int nominalWidth;
        SettlementTier(int nominalWidth) { this.nominalWidth = nominalWidth; }
        public int nominalWidth() { return nominalWidth; }
    }

    /** Widths are nominal diameters (CountryModel uses inclusive radius). */
    public record Settings(CountryConfig countries, int provinces,
                           int capitalWidth, int majorWidth, int regionalWidth) {
        public Settings {
            Objects.requireNonNull(countries);
            if (provinces < 2 || provinces > 4
                    || !validWidth(capitalWidth) || !validWidth(majorWidth)
                    || !validWidth(regionalWidth) || capitalWidth < majorWidth
                    || majorWidth < regionalWidth)
                throw new IllegalArgumentException("Invalid Living Nations profile");
        }
        public static Settings defaults() {
            return new Settings(new CountryConfig(8, 16384, 3),
                    DEFAULT_PROVINCES, 1536, 1024, 512);
        }
    }

    public record Province(int countryId, int id, Bounds bounds,
                           List<Integer> cityIds) {
        public Province {
            Objects.requireNonNull(bounds);
            cityIds = List.copyOf(cityIds);
            if (countryId < 0 || countryId > 31 || id < 0 || id >= 4)
                throw new IllegalArgumentException("Invalid province identity");
        }
        public String key() { return countryId + "/" + id; }
    }

    private LivingNationsPlan() {}

    private static boolean validWidth(int width) {
        return width >= 128 && width <= 4096 && width % 32 == 0;
    }

    public static SettlementTier tier(City city) {
        Objects.requireNonNull(city);
        return city.capital() ? SettlementTier.CAPITAL
                : city.id() == 1 ? SettlementTier.MAJOR_CITY : SettlementTier.REGIONAL_CITY;
    }

    /**
     * Fresh-world preview only. Reuses canonical country and city identities.
     * Country's constructor rejects overlapping or out-of-bounds city sites.
     * Never use this to resize an existing save or publish native worldgen.
     */
    public static List<Country> preview(long seed, Settings settings) {
        Objects.requireNonNull(settings);
        List<Country> result = new ArrayList<>();
        for (Country country : CountryModel.generate(seed, settings.countries())) {
            List<City> cities = new ArrayList<>();
            for (City city : country.cities()) {
                int width = switch (tier(city)) {
                    case CAPITAL -> settings.capitalWidth();
                    case MAJOR_CITY -> settings.majorWidth();
                    default -> settings.regionalWidth();
                };
                cities.add(new City(city.id(), city.name(), city.x(), city.z(),
                        width / 2, city.capital()));
            }
            Country planned = new Country(country.id(), country.name(), country.government(),
                    country.association(), country.bounds(), cities, country.policy());
            provinces(planned, settings.provinces());
            result.add(planned);
        }
        return List.copyOf(result);
    }

    /**
     * Read-only province overlay for saved or preview geography. IDs follow
     * ascending spatial bands, not mutable country/city names. Cuts must not
     * divide any existing inclusive city footprint. Prefer north-south bands,
     * then try east-west; reject impossible requests rather than relocate cities.
     * The initial policy deliberately preserves rectangular national boundaries.
     */
    public static List<Province> provinces(Country country, int count) {
        Objects.requireNonNull(country);
        if (count < 2 || count > 4)
            throw new IllegalArgumentException("Expected two to four provinces");
        for (boolean alongZ : new boolean[]{true, false}) {
            List<Province> plan = partition(country, count, alongZ);
            if (!plan.isEmpty()) return plan;
        }
        throw new IllegalArgumentException("Province boundaries cannot preserve existing city footprints");
    }

    private static List<Province> partition(Country country, int count, boolean alongZ) {
        Bounds b = country.bounds();
        int min = alongZ ? b.minZ() : b.minX();
        int max = alongZ ? b.maxZ() : b.maxX();
        int minBand = Math.max(1, (max - min) / (count * 4));
        int[] cuts = new int[count + 1];
        cuts[0] = min;
        cuts[count] = max;
        for (int i = 1; i < count; i++) {
            int low = cuts[i - 1] + minBand;
            int high = max - (count - i) * minBand;
            if (low > high) return List.of();
            int target = min + (int) ((long) (max - min) * i / count);
            List<Integer> candidates = new ArrayList<>();
            candidates.add(Math.clamp(target, low, high));
            candidates.add(low);
            candidates.add(high);
            for (City city : country.cities()) {
                int center = alongZ ? city.z() : city.x();
                candidates.add(center - city.radius());
                candidates.add(center + city.radius() + 1);
            }
            Integer best = null;
            for (int candidate : candidates) {
                if (candidate < low || candidate > high) continue;
                boolean safe = true;
                for (City city : country.cities()) {
                    int center = alongZ ? city.z() : city.x();
                    if (center - city.radius() < candidate
                            && candidate <= center + city.radius()) {
                        safe = false;
                        break;
                    }
                }
                if (safe && (best == null || Math.abs(candidate - target) < Math.abs(best - target)
                        || Math.abs(candidate - target) == Math.abs(best - target) && candidate < best))
                    best = candidate;
            }
            if (best == null) return List.of();
            cuts[i] = best;
        }
        List<Province> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Bounds region = alongZ
                    ? new Bounds(b.minX(), cuts[i], b.maxX(), cuts[i + 1])
                    : new Bounds(cuts[i], b.minZ(), cuts[i + 1], b.maxZ());
            List<Integer> cities = new ArrayList<>();
            for (City city : country.cities()) {
                if (region.contains(city.x(), city.z())) {
                    if (!region.containsFootprint(city.x(), city.z(), city.radius()))
                        return List.of();
                    cities.add(city.id());
                }
            }
            result.add(new Province(country.id(), i, region, cities));
        }
        return List.copyOf(result);
    }

    public static Optional<Province> provinceAt(List<Province> plan, double x, double z) {
        Objects.requireNonNull(plan);
        return plan.stream().filter(p -> p.bounds().contains(x, z)).findFirst();
    }
}
