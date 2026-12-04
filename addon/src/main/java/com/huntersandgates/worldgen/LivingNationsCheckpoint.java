package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.country.LivingNationsPlan.Province;
import com.huntersandgates.worldgen.LivingDistrictPlan.Key;
import com.huntersandgates.worldgen.LivingDistrictTerrain.Evidence;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Versioned, deterministic metadata checkpoint. Only canonical, already
 * supplied country geometry is used. Missing district samples mean unsurveyed,
 * never approved. Neither capture nor restore grants native generation rights.
 */
public final class LivingNationsCheckpoint {
    public static final int SCHEMA = 1;
    public static final int MAX_BYTES = 16 * 1024 * 1024;
    public static final int MAX_PROVINCES = CitySitePlan.MAX_COUNTRIES * 4;
    public static final int MAX_EVIDENCE = CitySitePlan.MAX_COUNTRIES
            * CitySitePlan.MAX_SITES_PER_COUNTRY * LivingDistrictPlan.MAX_DISTRICTS_PER_CITY;
    private static final int MAGIC = 0x48474c4e;
    private static final Comparator<Key> ORDER = Comparator.comparingInt(Key::countryId)
            .thenComparingInt(Key::cityId).thenComparingInt(Key::row).thenComparingInt(Key::column);
    private final String geometry;
    private final int provinceCount;
    private final List<Province> provinces;
    private final List<Evidence> surveyed;

    private LivingNationsCheckpoint(String geometry, int provinceCount,
                                    List<Province> provinces, List<Evidence> surveyed) {
        this.geometry = geometry;
        this.provinceCount = provinceCount;
        this.provinces = List.copyOf(provinces);
        this.surveyed = List.copyOf(surveyed);
    }

    public String geometry() { return geometry; }
    public int provinceCount() { return provinceCount; }
    public List<Province> provinces() { return provinces; }
    public List<Evidence> surveyed() { return surveyed; }

    public static LivingNationsCheckpoint capture(long seed, List<Country> countries,
                                                   int provinceCount, List<Evidence> evidence) {
        var geometry = CitySitePlan.of(seed, countries);
        var provinces = provinces(countries, provinceCount);
        Objects.requireNonNull(evidence);
        if (evidence.size() > MAX_EVIDENCE) throw new IllegalArgumentException("Too many district surveys");
        var sorted = new ArrayList<>(evidence);
        sorted.sort(Comparator.comparing(e -> e.district().key(), ORDER));
        Map<Integer, LivingDistrictPlan> cache = new HashMap<>();
        Key previous = null;
        for (var e : sorted) {
            var key = e.district().key();
            if (key.equals(previous) || !geometry.fingerprint().equals(e.geometryFingerprint())
                    || !district(geometry, cache, key).equals(e.district()))
                throw new IllegalArgumentException("Duplicate or foreign district evidence");
            previous = key;
        }
        return new LivingNationsCheckpoint(geometry.fingerprint(), provinceCount, provinces, sorted);
    }

    private static List<Province> provinces(List<Country> countries, int count) {
        if (count < 2 || count > 4) throw new IllegalArgumentException("Unsupported province count");
        List<Province> result = new ArrayList<>();
        countries.stream().sorted(Comparator.comparingInt(Country::id))
                .forEach(c -> result.addAll(LivingNationsPlan.provinces(c, count)));
        return List.copyOf(result);
    }

    private static LivingDistrictPlan.District district(CitySitePlan geometry,
                                                       Map<Integer, LivingDistrictPlan> cache, Key key) {
        int id = key.countryId() * CitySitePlan.MAX_SITES_PER_COUNTRY + key.cityId();
        var plan = cache.computeIfAbsent(id, ignored -> LivingDistrictPlan.of(geometry, key.countryId(), key.cityId()));
        if (key.row() >= plan.rows() || key.column() >= plan.columns())
            throw new IllegalArgumentException("Unknown district identity");
        return plan.districts().get(key.row() * plan.columns() + key.column());
    }

    public byte[] encode() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC); out.writeInt(SCHEMA);
            out.writeInt(LivingNationsPlan.POLICY);
            out.writeInt(LivingDistrictPlan.POLICY);
            out.writeInt(LivingDistrictTerrain.POLICY);
            out.write(geometry.getBytes(StandardCharsets.US_ASCII));
            out.writeInt(provinceCount); out.writeInt(provinces.size());
            for (var p : provinces) {
                out.writeInt(p.countryId()); out.writeInt(p.id());
                var b = p.bounds();
                out.writeInt(b.minX()); out.writeInt(b.minZ()); out.writeInt(b.maxX()); out.writeInt(b.maxZ());
                out.writeInt(p.cityIds().size());
                for (int id : p.cityIds()) out.writeInt(id);
            }
            out.writeInt(surveyed.size());
            for (var evidence : surveyed) {
                var key = evidence.district().key();
                out.writeInt(key.countryId()); out.writeInt(key.cityId());
                out.writeInt(key.column()); out.writeInt(key.row());
                for (var s : evidence.samples()) {
                    out.writeInt(s.x()); out.writeInt(s.z());
                    out.writeInt(s.oceanFloorHeight()); out.writeInt(s.surfaceHeight());
                }
            }
        } catch (IOException impossible) { throw new IllegalStateException(impossible); }
        byte[] data = bytes.toByteArray();
        if (data.length > MAX_BYTES) throw new IllegalStateException("Living Nations checkpoint exceeds byte bound");
        return data;
    }

    /** Restore against canonical saved geometry, never regenerate or resize countries. */
    public static LivingNationsCheckpoint decode(byte[] bytes, long seed, List<Country> countries) {
        requireBytes(bytes);
        var geometry = CitySitePlan.of(seed, countries);
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC || in.readInt() != SCHEMA
                    || in.readInt() != LivingNationsPlan.POLICY || in.readInt() != LivingDistrictPlan.POLICY
                    || in.readInt() != LivingDistrictTerrain.POLICY)
                throw new IllegalArgumentException("Unknown Living Nations checkpoint policy");
            String hash = new String(in.readNBytes(64), StandardCharsets.US_ASCII);
            if (!geometry.fingerprint().equals(hash)) throw new IllegalArgumentException("Saved geography mismatch");
            int count = in.readInt();
            var expected = provinces(countries, count);
            int pCount = bounded(in.readInt(), MAX_PROVINCES);
            if (pCount != expected.size()) throw new IllegalArgumentException("Missing province records");
            for (var province : expected) {
                int country = in.readInt(), id = in.readInt();
                var bounds = new Bounds(in.readInt(), in.readInt(), in.readInt(), in.readInt());
                int cityCount = bounded(in.readInt(), CitySitePlan.MAX_SITES_PER_COUNTRY);
                List<Integer> ids = new ArrayList<>(cityCount);
                for (int i = 0; i < cityCount; i++) ids.add(in.readInt());
                if (!province.equals(new Province(country, id, bounds, ids)))
                    throw new IllegalArgumentException("Province boundaries or membership changed");
            }
            int entries = bounded(in.readInt(), MAX_EVIDENCE);
            // Each entry has four key ints plus nine four-int samples.
            if ((long) entries * 160 != in.available())
                throw new IllegalArgumentException("Invalid district evidence length");
            Map<Integer, LivingDistrictPlan> cache = new HashMap<>();
            List<Evidence> evidence = new ArrayList<>(entries);
            Key previous = null;
            for (int i = 0; i < entries; i++) {
                var key = new Key(in.readInt(), in.readInt(), in.readInt(), in.readInt());
                if (previous != null && ORDER.compare(previous, key) >= 0)
                    throw new IllegalArgumentException("Duplicate or unordered saved district");
                var district = district(geometry, cache, key);
                List<CityTerrainSurvey.Sample> samples = new ArrayList<>(LivingDistrictTerrain.SAMPLES_PER_DISTRICT);
                for (int j = 0; j < LivingDistrictTerrain.SAMPLES_PER_DISTRICT; j++)
                    samples.add(new CityTerrainSurvey.Sample(in.readInt(), in.readInt(), in.readInt(), in.readInt()));
                evidence.add(new Evidence(hash, district, samples));
                previous = key;
            }
            if (in.read() != -1) throw new IllegalArgumentException("Unexpected trailing checkpoint data");
            return new LivingNationsCheckpoint(hash, count, expected, evidence);
        } catch (IOException invalid) { throw new IllegalArgumentException("Truncated Living Nations checkpoint", invalid); }
    }

    private static int bounded(int n, int max) {
        if (n < 0 || n > max) throw new IllegalArgumentException("Invalid checkpoint count");
        return n;
    }

    public static void requireBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 96 || bytes.length > MAX_BYTES)
            throw new IllegalArgumentException("Invalid Living Nations checkpoint length");
    }

    public static String digest(byte[] bytes) {
        requireBytes(bytes);
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
