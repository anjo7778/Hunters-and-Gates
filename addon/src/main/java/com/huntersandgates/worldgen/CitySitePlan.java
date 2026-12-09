package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable geometry published before new chunks generate. This class neither
 * accesses a world nor changes a country: every admitted chunk fits wholly in
 * one existing city footprint and its national bounds. Queries inspect at most
 * 32 countries and nine sites; no per-chunk index is allocated.
 */
public final class CitySitePlan {
    public static final int CHUNK_SIZE = 16;
    public static final int MAX_COUNTRIES = 32;
    public static final int MAX_SITES_PER_COUNTRY = 9;

    /** Chunk bounds are inclusive; center and radius retain the approved block coordinates. */
    public record Site(int countryId, int cityId, int centerX, int centerZ, int radius, boolean capital,
                       int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        public boolean containsChunk(int chunkX, int chunkZ) {
            return chunkX >= minChunkX && chunkX <= maxChunkX
                    && chunkZ >= minChunkZ && chunkZ <= maxChunkZ;
        }
        public long coveredChunkCount() {
            return ((long) maxChunkX - minChunkX + 1) * ((long) maxChunkZ - minChunkZ + 1);
        }
    }

    private record Area(Bounds bounds, List<Site> sites) {
        private Area { sites = List.copyOf(sites); }
    }

    private final List<Area> areas;
    private final List<Site> sites;
    private final String fingerprint;
    private final long coveredChunkCount;

    private CitySitePlan(List<Area> areas, List<Site> sites, String fingerprint, long coveredChunkCount) {
        this.areas = List.copyOf(areas);
        this.sites = List.copyOf(sites);
        this.fingerprint = fingerprint;
        this.coveredChunkCount = coveredChunkCount;
    }

    public static CitySitePlan of(long seed, List<Country> countries) {
        Objects.requireNonNull(countries, "countries");
        if (countries.isEmpty() || countries.size() > MAX_COUNTRIES)
            throw new IllegalArgumentException("City generation requires 1–32 countries");
        List<Country> ordered = new ArrayList<>(countries);
        ordered.forEach(country -> Objects.requireNonNull(country, "country"));
        ordered.sort(Comparator.comparingInt(Country::id));
        List<Area> areas = new ArrayList<>(ordered.size());
        List<Site> sites = new ArrayList<>();
        StringBuilder geometry = new StringBuilder("huntersgates:city-sites:v1\n")
                .append(seed).append('\n').append(ordered.size()).append('\n');
        long covered = 0;
        for (int index = 0; index < ordered.size(); index++) {
            Country country = ordered.get(index);
            if (index > 0 && country.id() == ordered.get(index - 1).id())
                throw new IllegalArgumentException("Duplicate country identity in city plan");
            for (int earlier = 0; earlier < index; earlier++) {
                if (overlap(country.bounds(), ordered.get(earlier).bounds())
                        &&(country.geography()==null||ordered.get(earlier).geography()==null
                            ||country.geography().code().equals(ordered.get(earlier).geography().code())
                            ||!country.geography().projection().equals(ordered.get(earlier).geography().projection())))
                    throw new IllegalArgumentException("Overlapping national bounds in city plan");
            }
            if (country.cities().isEmpty() || country.cities().size() > MAX_SITES_PER_COUNTRY)
                throw new IllegalArgumentException("Invalid city count in generation plan");
            Bounds bounds = country.bounds();
            geometry.append(country.id()).append(':').append(bounds.minX()).append(':').append(bounds.minZ())
                    .append(':').append(bounds.maxX()).append(':').append(bounds.maxZ())
                    .append(':').append(country.cities().size()).append('\n');
            if(country.geography()!=null)geometry.append("geography:").append(country.geography().catalogueSha256()).append(':').append(country.geography().code()).append(':').append(country.geography().projection()).append('\n');
            List<Site> local = new ArrayList<>(country.cities().size());
            for (City city : country.cities()) {
                // City footprints include both extreme block coordinates. A
                // country's maximum is exclusive. Long arithmetic also makes
                // edge queries safe if callers supply arbitrary chunk integers.
                long minX = Math.max((long) city.x() - city.radius(), bounds.minX());
                long minZ = Math.max((long) city.z() - city.radius(), bounds.minZ());
                long maxX = Math.min((long) city.x() + city.radius(), (long) bounds.maxX() - 1);
                long maxZ = Math.min((long) city.z() + city.radius(), (long) bounds.maxZ() - 1);
                int minChunkX = Math.toIntExact(Math.ceilDiv(minX, CHUNK_SIZE));
                int minChunkZ = Math.toIntExact(Math.ceilDiv(minZ, CHUNK_SIZE));
                int maxChunkX = Math.toIntExact(Math.floorDiv(maxX - (CHUNK_SIZE - 1), CHUNK_SIZE));
                int maxChunkZ = Math.toIntExact(Math.floorDiv(maxZ - (CHUNK_SIZE - 1), CHUNK_SIZE));
                if (minChunkX > maxChunkX || minChunkZ > maxChunkZ)
                    throw new IllegalArgumentException("City site has no complete generation chunk");
                Site site = new Site(country.id(), city.id(), city.x(), city.z(), city.radius(), city.capital(),
                        minChunkX, minChunkZ, maxChunkX, maxChunkZ);
                local.add(site);
                sites.add(site);
                covered = Math.addExact(covered, site.coveredChunkCount());
                geometry.append(city.id()).append(':').append(city.x()).append(':').append(city.z())
                        .append(':').append(city.radius()).append(':').append(city.capital() ? 1 : 0).append('\n');
            }
            areas.add(new Area(bounds, local));
        }
        return new CitySitePlan(areas, sites, sha256(geometry.toString()), covered);
    }

    public Optional<Site> cityAtChunk(int chunkX, int chunkZ) {
        long minX = (long) chunkX * CHUNK_SIZE;
        long minZ = (long) chunkZ * CHUNK_SIZE;
        long maxX = minX + CHUNK_SIZE - 1;
        long maxZ = minZ + CHUNK_SIZE - 1;
        for (Area area : areas) {
            Bounds bounds = area.bounds();
            if (minX < bounds.minX() || minZ < bounds.minZ() || maxX >= bounds.maxX() || maxZ >= bounds.maxZ())
                continue;
            for (Site site : area.sites()) if (site.containsChunk(chunkX, chunkZ)) return Optional.of(site);
        }
        return Optional.empty();
    }

    /** A uniform interior factor lets all native Lost Cities decisions use the same footprint. */
    public float cityFactor(int chunkX, int chunkZ) { return cityAtChunk(chunkX, chunkZ).isPresent() ? 1.0f : 0.0f; }
    public int siteCount() { return sites.size(); }
    public long coveredChunkCount() { return coveredChunkCount; }
    public List<Site> sites() { return sites; }

    /** Geometry and world seed only: renaming or changing laws cannot reroll physical placement. */
    public String fingerprint() { return fingerprint; }

    private static boolean overlap(Bounds first, Bounds second) {
        return first.minX() < second.maxX() && first.maxX() > second.minX()
                && first.minZ() < second.maxZ() && first.maxZ() > second.minZ();
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }
}
