package com.huntersandgates.country;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** First-party, bounded political geography. City sites are plans, never chunk-loading worldgen. */
public final class CountryModel {
    public enum BorderPolicy { OPEN, ALLIES, RESIDENTS }
    public enum Relation { NEUTRAL, COOPERATIVE, CLOSED }
    public enum TrafficSide { UNSPECIFIED, LEFT, RIGHT }
    public enum SupplyRegion { GLOBAL, NORTH_AMERICA, EUROPE, EAST_ASIA }
    /** Explicit vehicle policy. An old country name never implies a lane or supplier. */
    public record RoadPolicy(TrafficSide trafficSide, SupplyRegion supplyRegion, boolean importsAllowed) {
        public RoadPolicy { Objects.requireNonNull(trafficSide); Objects.requireNonNull(supplyRegion); }
        public static RoadPolicy defaults() { return new RoadPolicy(TrafficSide.UNSPECIFIED, SupplyRegion.GLOBAL, true); }
    }
    public record Bounds(int minX, int minZ, int maxX, int maxZ) {
        public Bounds {
            if (minX >= maxX || minZ >= maxZ || Math.abs((long) minX) > 2_000_000
                    || Math.abs((long) minZ) > 2_000_000 || Math.abs((long) maxX) > 2_000_000
                    || Math.abs((long) maxZ) > 2_000_000) throw new IllegalArgumentException("Invalid national bounds");
        }
        public boolean contains(double x, double z) {
            return Double.isFinite(x) && Double.isFinite(z) && x >= minX && x < maxX && z >= minZ && z < maxZ;
        }
        public boolean containsFootprint(int x, int z, int radius) {
            return radius > 0 && (long) x - radius >= minX && (long) z - radius >= minZ
                    && (long) x + radius < maxX && (long) z + radius < maxZ;
        }
    }
    public record City(int id, String name, int x, int z, int radius, boolean capital) {
        public City {
            name = CountryModel.name(name);
            if (id < 0 || id > 8 || radius < 16 || radius > 2048 || capital != (id == 0))
                throw new IllegalArgumentException("Invalid city site");
        }
    }
    public record Policy(BorderPolicy border, boolean migrationAllowed, boolean internationalAid,
                         @SerializedName("roadPolicy") RoadPolicy road) {
        public Policy { Objects.requireNonNull(border); Objects.requireNonNull(road); }
        public Policy(BorderPolicy border, boolean migrationAllowed, boolean internationalAid) {
            this(border, migrationAllowed, internationalAid, RoadPolicy.defaults());
        }
        public static Policy defaults() { return new Policy(BorderPolicy.OPEN, true, true); }
    }
    public record Country(int id, String name, String government, String association, Bounds bounds,
                          List<City> cities, Policy policy) {
        public Country {
            name = CountryModel.name(name);
            if (id < 0 || id > 31 || government == null || government.isBlank() || government.length() > 80
                    || association == null || association.isBlank() || association.length() > 80)
                throw new IllegalArgumentException("Invalid country identity");
            Objects.requireNonNull(bounds); Objects.requireNonNull(policy);
            cities = List.copyOf(cities);
            if (cities.isEmpty() || cities.size() > 9) throw new IllegalArgumentException("Invalid city count");
            for (int i = 0; i < cities.size(); i++) {
                City city = cities.get(i);
                if (city.id() != i || !bounds.containsFootprint(city.x(), city.z(), city.radius()))
                    throw new IllegalArgumentException("City footprint escapes its country");
                for (int j = 0; j < i; j++) {
                    City other = cities.get(j);
                    if (Math.abs((long) city.x() - other.x()) <= city.radius() + other.radius()
                            && Math.abs((long) city.z() - other.z()) <= city.radius() + other.radius())
                        throw new IllegalArgumentException("City footprints overlap");
                }
            }
        }
        public Country edited(String newName, String capitalName, Policy newPolicy) {
            List<City> next = new ArrayList<>(cities);
            City old = next.getFirst();
            next.set(0, new City(0, capitalName, old.x(), old.z(), old.radius(), true));
            return new Country(id, newName, government, CountryModel.name(newName) + " Hunter Association", bounds, next, newPolicy);
        }
        /** A future terrain survey may move a site only after validating its full footprint. */
        public Country withSite(City site) {
            if (site.id() >= cities.size()) throw new IllegalArgumentException("Unknown city site");
            List<City> next = new ArrayList<>(cities); next.set(site.id(), site);
            return new Country(id, name, government, association, bounds, next, policy);
        }
    }
    private static final List<String> NAMES = List.of("Asterra", "Bellmere", "Caldora", "Demeris", "Elaris", "Fellwyn",
            "Galenor", "Halmera", "Istravel", "Junora", "Keldara", "Lumerin", "Mirevia", "Nerath", "Ordelis", "Peloria",
            "Quenora", "Ravelle", "Selenor", "Tavira", "Ulmeria", "Vessara", "Wendora", "Xelaris", "Yavren", "Zerelia",
            "Arvenna", "Brinvale", "Corvenia", "Dalvara", "Estoria", "Farendel");
    private static final int[][] CITY_OFFSETS = {{0,0},{-1,-1},{1,1},{1,-1},{-1,1},{0,-1},{0,1},{-1,0},{1,0}};
    private CountryModel() {}
    public static String name(String value) {
        if (value == null || value.isBlank() || !value.equals(value.strip()) || value.length() > 48
                || value.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x00a7))
            throw new IllegalArgumentException("Names must contain 1–48 plain characters");
        return value;
    }
    public static List<Country> generate(long seed, CountryConfig config) {
        Random random = new Random(seed ^ 0x4847434f554e5452L);
        List<String> names = new ArrayList<>(NAMES); Collections.shuffle(names, random);
        int columns = (int) Math.ceil(Math.sqrt(config.countryCount()));
        int rows = (config.countryCount() + columns - 1) / columns;
        int size = config.countrySize(), west = -(columns * size) / 2, north = -(rows * size) / 2;
        List<Country> countries = new ArrayList<>();
        for (int i = 0; i < config.countryCount(); i++) {
            int x = west + (i % columns) * size, z = north + (i / columns) * size;
            Bounds bounds = new Bounds(x, z, x + size, z + size);
            String name = names.get(i);
            List<City> cities = new ArrayList<>();
            for (int c = 0; c <= config.regionalCities(); c++) {
                int jitter = Math.max(1, size / 64);
                int cx = x + size / 2 + CITY_OFFSETS[c][0] * (size / 3) + random.nextInt(jitter * 2 + 1) - jitter;
                int cz = z + size / 2 + CITY_OFFSETS[c][1] * (size / 3) + random.nextInt(jitter * 2 + 1) - jitter;
                cities.add(new City(c, c == 0 ? name + " City" : name + " " + List.of("Northport", "Eastmere", "Stoneford", "Westhaven", "Greenbank", "Southgate", "Highfield", "Riverfall").get(c - 1),
                        cx, cz, c == 0 ? 96 : 64, c == 0));
            }
            String government = List.of("Civic Assembly", "Federal Council", "Parliamentary Council").get(random.nextInt(3));
            countries.add(new Country(i, name, government, name + " Hunter Association", bounds, cities, Policy.defaults()));
        }
        return List.copyOf(countries);
    }
    public static long mixed(long seed, long value) {
        long z = seed ^ value; z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL; return z ^ (z >>> 31);
    }
}
