package com.huntersandgates.phone;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Public regional site directory and north-up geometry; no road or gate discovery. */
public final class PhoneMap {
    public static final int MAX_SITES = 32 * 9, MAX_LABEL = 80, MAX_COORDINATE = 2_000_000;
    public record Site(int country, int city, String countryName, String name, int x, int z, boolean capital) {
        public Site {
            if (country < 0 || country > 31 || city < 0 || city > 8 || capital != (city == 0)
                    || Math.abs((long)x) > MAX_COORDINATE || Math.abs((long)z) > MAX_COORDINATE
                    || name == null || name.isBlank() || name.length() > MAX_LABEL
                    || countryName == null || countryName.isBlank() || countryName.length() > MAX_LABEL)
                throw new IllegalArgumentException("Invalid city directory site");
        }
    }
    public record View(boolean available, List<Site> sites) {
        public View {
            sites = List.copyOf(sites);
            if (sites.size() > MAX_SITES || (!available && !sites.isEmpty()))
                throw new IllegalArgumentException("Invalid city directory");
            var identities = new HashSet<Integer>();
            for (var site : sites) if (!identities.add(site.country() * 9 + site.city()))
                throw new IllegalArgumentException("Duplicate city site");
        }
    }
    public record Guidance(long blocks, String direction) {}
    public record Pixel(double x, double y) {}
    public record Extent(double centerX, double centerZ, double spanX, double spanZ) {
        public Extent {
            if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)
                    || !Double.isFinite(spanX) || !Double.isFinite(spanZ) || spanX <= 0 || spanZ <= 0)
                throw new IllegalArgumentException("Invalid map extent");
        }
        public Pixel project(double x, double z, int width, int height) {
            double scale = Math.min(Math.max(1,width) / spanX, Math.max(1,height) / spanZ);
            return new Pixel(width / 2.0 + (x - centerX) * scale,
                    height / 2.0 + (z - centerZ) * scale);
        }
    }
    private PhoneMap() {}
    public static View unavailable() { return new View(false, List.of()); }
    public static View directory(List<Site> sites) {
        return new View(true, sites.stream().sorted(Comparator.comparingInt(Site::country)
                .thenComparingInt(Site::city)).toList());
    }
    public static Guidance guidance(double x, double z, Site target) {
        double dx = target.x() - x, dz = target.z() - z;
        long distance = Math.round(Math.hypot(dx, dz));
        if (distance == 0) return new Guidance(0, "At site");
        int octant = Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0), 8);
        return new Guidance(distance, new String[]{"N","NE","E","SE","S","SW","W","NW"}[octant]);
    }
    public static Extent extent(List<Site> sites) {
        if (sites.isEmpty()) return new Extent(0, 0, 128, 128);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (var site : sites) {
            minX = Math.min(minX, site.x()); maxX = Math.max(maxX, site.x());
            minZ = Math.min(minZ, site.z()); maxZ = Math.max(maxZ, site.z());
        }
        return new Extent((minX + (double)maxX) / 2, (minZ + (double)maxZ) / 2,
                Math.max(128, (double)maxX - minX + 128), Math.max(128, (double)maxZ - minZ + 128));
    }
}
