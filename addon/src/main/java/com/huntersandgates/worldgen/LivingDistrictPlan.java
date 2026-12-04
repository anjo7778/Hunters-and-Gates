package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Living Nations metadata-only district reservations. Uses the canonical
 * CitySitePlan chunk geometry; no chunks, tickets, terrain writes or transport
 * services are created here. Adjacent district aprons still overlap: these
 * reservations are NOT independent CityGenerationDomains or native work units.
 */
public final class LivingDistrictPlan {
    public static final int POLICY = 1;
    public static final int MAX_CORE_SIDE = 16;
    public static final int MAX_GRID_SIDE = 16;
    public static final int MAX_DISTRICTS_PER_CITY = MAX_GRID_SIDE * MAX_GRID_SIDE;

    public enum Zone {
        DOWNTOWN, CIVIC, HUNTER, COMMERCIAL, TRANSIT,
        RESIDENTIAL, INDUSTRIAL, PARK, MIXED
    }
    public enum Axis { X, Z }

    /** Stable within an admitted geometry/policy, not dependent on names or query order. */
    public record Key(int countryId, int cityId, int column, int row) {
        public Key {
            if (countryId < 0 || countryId >= CitySitePlan.MAX_COUNTRIES
                    || cityId < 0 || cityId >= CitySitePlan.MAX_SITES_PER_COUNTRY
                    || column < 0 || column >= MAX_GRID_SIDE || row < 0 || row >= MAX_GRID_SIDE)
                throw new IllegalArgumentException("Invalid district identity");
        }
        public String stableId() { return "d/" + countryId + "/" + cityId + "/" + row + "/" + column; }
    }

    /** Half-open chunk coordinates; neighboring cores never overlap. */
    public record Core(int minX, int minZ, int endX, int endZ) {
        public Core {
            long width = (long) endX - minX, depth = (long) endZ - minZ;
            if (width < 1 || width > MAX_CORE_SIDE || depth < 1 || depth > MAX_CORE_SIDE)
                throw new IllegalArgumentException("District exceeds core budget");
        }
        public int width() { return endX - minX; }
        public int depth() { return endZ - minZ; }
        public int chunks() { return width() * depth(); }
        public boolean contains(int x, int z) {
            return x >= minX && x < endX && z >= minZ && z < endZ;
        }
        public long expandedChunks(int radius) {
            if (radius < 0 || radius > CityGenerationDomains.ACTIVATION_RADIUS)
                throw new IllegalArgumentException("Unsupported dependency apron");
            return ((long) width() + 2L * radius) * (depth() + 2L * radius);
        }
    }

    public record District(Key key, Core core, Zone zone) {
        public District {
            Objects.requireNonNull(key);
            Objects.requireNonNull(core);
            Objects.requireNonNull(zone);
        }
    }

    /**
     * Candidate shared street/utility crossing. X means an east-west crossing,
     * Z a north-south crossing. Coordinates are in chunks: the boundary is
     * exclusive for the first core, inclusive for the second, and along is the
     * shared crossing chunk on the perpendicular axis. This is not a built road
     * or a transit route, and must be admitted by the existing topology owner.
     */
    public record Seam(Key first, Key second, Axis axis, int boundary, int along) {
        public Seam {
            Objects.requireNonNull(first);
            Objects.requireNonNull(second);
            Objects.requireNonNull(axis);
            if (first.countryId() != second.countryId() || first.cityId() != second.cityId()
                    || (axis == Axis.X
                        ? second.column() != first.column() + 1 || second.row() != first.row()
                        : second.row() != first.row() + 1 || second.column() != first.column()))
                throw new IllegalArgumentException("Seam must join consecutive districts");
        }
    }

    /** Arithmetic audit only. Even passing single-site limits cannot prove group admission. */
    public record Envelope(long core, long writers, long prepared, long activation) {
        public boolean fitsLegacySingleSiteLimits() {
            return writers <= CityGenerationDomains.MAX_WRITERS
                    && prepared <= CityGenerationDomains.MAX_PREPARED
                    && activation <= CityGenerationDomains.MAX_ACTIVATION;
        }
    }

    private final String geometryFingerprint;
    private final CitySitePlan.Site site;
    private final int columns, rows;
    private final List<District> districts;
    private final List<Seam> seams;

    private LivingDistrictPlan(String geometryFingerprint, CitySitePlan.Site site,
                               int columns, int rows, List<District> districts, List<Seam> seams) {
        this.geometryFingerprint = geometryFingerprint;
        this.site = site;
        this.columns = columns;
        this.rows = rows;
        this.districts = List.copyOf(districts);
        this.seams = List.copyOf(seams);
    }

    /** Only build the requested city's metadata, never enumerate a country's chunks. */
    public static LivingDistrictPlan of(CitySitePlan plan, int countryId, int cityId) {
        Objects.requireNonNull(plan);
        long seed = Long.parseUnsignedLong(plan.fingerprint().substring(0, 16), 16);
        var site = plan.sites().stream()
                .filter(s -> s.countryId() == countryId && s.cityId() == cityId)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown canonical city"));
        int width = Math.addExact(Math.subtractExact(site.maxChunkX(), site.minChunkX()), 1);
        int depth = Math.addExact(Math.subtractExact(site.maxChunkZ(), site.minChunkZ()), 1);
        if (width < 1 || depth < 1 || width > MAX_CORE_SIDE * MAX_GRID_SIDE
                || depth > MAX_CORE_SIDE * MAX_GRID_SIDE)
            throw new IllegalArgumentException("Unsupported city district dimensions");
        int columns = Math.ceilDiv(width, MAX_CORE_SIDE), rows = Math.ceilDiv(depth, MAX_CORE_SIDE);
        List<District> districts = new ArrayList<>(columns * rows);
        int centerColumn = centerIndex(site.minChunkX(), width, columns,
                Math.floorDiv(site.centerX(), CitySitePlan.CHUNK_SIZE));
        int centerRow = centerIndex(site.minChunkZ(), depth, rows,
                Math.floorDiv(site.centerZ(), CitySitePlan.CHUNK_SIZE));
        for (int row = 0; row < rows; row++) for (int col = 0; col < columns; col++) {
            Key key = new Key(countryId, cityId, col, row);
            Core core = new Core(cut(site.minChunkX(), width, columns, col),
                    cut(site.minChunkZ(), depth, rows, row),
                    cut(site.minChunkX(), width, columns, col + 1),
                    cut(site.minChunkZ(), depth, rows, row + 1));
            districts.add(new District(key, core, zone(seed, key, site.capital(),
                    col - centerColumn, row - centerRow, columns, rows)));
        }
        List<Seam> seams = new ArrayList<>();
        for (District district : districts) {
            var k = district.key();
            var b = district.core();
            if (k.column() + 1 < columns) {
                var next = districts.get(k.row() * columns + k.column() + 1);
                seams.add(new Seam(k, next.key(), Axis.X, b.endX(), b.minZ() + b.depth() / 2));
            }
            if (k.row() + 1 < rows) {
                var next = districts.get((k.row() + 1) * columns + k.column());
                seams.add(new Seam(k, next.key(), Axis.Z, b.endZ(), b.minX() + b.width() / 2));
            }
        }
        return new LivingDistrictPlan(plan.fingerprint(), site, columns, rows, districts, seams);
    }

    private static int cut(int min, int width, int count, int index) {
        return Math.addExact(min, (int) ((long) width * index / count));
    }

    private static int centerIndex(int min, int width, int count, int center) {
        for (int i = 0; i < count; i++)
            if (center < cut(min, width, count, i + 1)) return i;
        return count - 1;
    }

    private static Zone zone(long seed, Key key, boolean capital, int dx, int dz,
                             int columns, int rows) {
        if (columns * rows == 1) return Zone.MIXED;
        if (dx == 0 && dz == 0) return Zone.DOWNTOWN;
        if (capital && dx == -1 && dz == 0) return Zone.CIVIC;
        if (capital && dx == 0 && dz == -1) return Zone.HUNTER;
        if (dx == 1 && dz == 0) return Zone.COMMERCIAL;
        if (dx == 0 && dz == 1) return Zone.TRANSIT;
        long identity = ((long) key.countryId() << 24) | ((long) key.cityId() << 16)
                | ((long) key.row() << 8) | key.column();
        int roll = (int) Math.floorMod(CountryModel.mixed(seed ^ 0x4c4e444953545231L, identity), 12L);
        boolean edge = key.column() == 0 || key.column() == columns - 1
                || key.row() == 0 || key.row() == rows - 1;
        if (edge && roll < 2) return Zone.INDUSTRIAL;
        if (roll < 4) return Zone.PARK;
        if (roll < 6) return Zone.MIXED;
        return Zone.RESIDENTIAL;
    }

    public String geometryFingerprint() { return geometryFingerprint; }
    public CitySitePlan.Site site() { return site; }
    public int columns() { return columns; }
    public int rows() { return rows; }
    public List<District> districts() { return districts; }
    public List<Seam> seams() { return seams; }
    public Optional<District> districtAt(int chunkX, int chunkZ) {
        if (!site.containsChunk(chunkX, chunkZ)) return Optional.empty();
        return districts.stream().filter(d -> d.core().contains(chunkX, chunkZ)).findFirst();
    }

    public Envelope legacyEnvelope() {
        long width = (long) site.maxChunkX() - site.minChunkX() + 1;
        long depth = (long) site.maxChunkZ() - site.minChunkZ() + 1;
        return new Envelope(width * depth,
                expanded(width, depth, CityGenerationDomains.WRITE_RADIUS),
                expanded(width, depth, CityGenerationDomains.PREPARED_RADIUS),
                expanded(width, depth, CityGenerationDomains.ACTIVATION_RADIUS));
    }
    private static long expanded(long width, long depth, int radius) {
        return (width + 2L * radius) * (depth + 2L * radius);
    }
}
