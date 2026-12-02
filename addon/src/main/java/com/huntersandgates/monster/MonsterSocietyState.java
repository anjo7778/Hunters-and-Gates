package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** First-party abstract ecology. No entity, item, raid, terrain or chunk ownership. */
public final class MonsterSocietyState {
    public static final int REGION_SIZE = 256, MAX_COLONIES = 1024, MAX_VISITS = 32, MAX_BYTES = 256_000;
    private static final int SCHEMA = 1, MAX_REGION = 117_188, MAX_DEVELOPMENT = 120;
    public enum Species {
        INSECTOID(256, 3, 64, 3, true), GOBLIN(128, 3, 32, 2, true),
        ORC(128, 4, 28, 1, true), UNDEAD(128, 2, 12, 0, false),
        DRAGON(12, 6, 10, 1, false), FUNGAL(256, 3, 72, 4, true),
        DEMON(96, 4, 16, 0, false), BEAST(64, 3, 20, 2, false);
        public final int capacity, yield, regeneration, births;
        public final boolean colonizes;
        Species(int capacity, int yield, int regeneration, int births, boolean colonizes) {
            this.capacity = capacity; this.yield = yield; this.regeneration = regeneration;
            this.births = births; this.colonizes = colonizes;
        }
        public int habitatCapacity() { return capacity * 4; }
        public int stockCapacity() { return capacity * 6; }
    }
    public record Region(int x, int z) implements Comparable<Region> {
        public Region {
            if (Math.abs((long)x) > MAX_REGION || Math.abs((long)z) > MAX_REGION)
                throw new IllegalArgumentException("Region outside supported world bounds");
        }
        public static Region atBlock(int x, int z) {
            return new Region(Math.floorDiv(x, REGION_SIZE), Math.floorDiv(z, REGION_SIZE));
        }
        @Override public int compareTo(Region other) {
            int first = Integer.compare(x, other.x); return first != 0 ? first : Integer.compare(z, other.z);
        }
    }
    public record Colony(UUID id, Region region, Species species, long founded, long lastDay,
                         int leaders, int workers, int guards, int young, int stock, int habitat, int development) {
        public Colony {
            Objects.requireNonNull(id); Objects.requireNonNull(region); Objects.requireNonNull(species);
            if (founded < 0 || lastDay < founded || leaders < 0 || leaders > 1 || workers < 0 || guards < 0 || young < 0
                    || (long)leaders + workers + guards + young > species.capacity
                    || stock < 0 || stock > species.stockCapacity() || habitat < 0 || habitat > species.habitatCapacity()
                    || development < 0 || development > MAX_DEVELOPMENT)
                throw new IllegalArgumentException("Invalid colony record");
            if (leaders == 0 && workers + guards + young != 0) throw new IllegalArgumentException("Missing colony leader");
        }
        public int population() { return leaders + workers + guards + young; }
        public int stage() { return development >= 120 ? 3 : development >= 60 ? 2 : development >= 20 ? 1 : 0; }
        public boolean extinct() { return population() == 0; }
    }
    public record Summary(int colonies, int extinct, int population, long completedDay, boolean pending) {}
    private final long seed;
    private long completedDay;
    private Region cursor;
    private final NavigableMap<Region, Colony> colonies = new TreeMap<>();

    public MonsterSocietyState(long seed, long completedDay) {
        if (completedDay < 0) throw new IllegalArgumentException("Negative world day");
        this.seed = seed; this.completedDay = completedDay;
    }
    public long seed() { return seed; }
    public long completedDay() { return completedDay; }
    public Optional<Colony> colony(Region region) { return Optional.ofNullable(colonies.get(region)); }
    public List<Colony> colonies() { return List.copyOf(colonies.values()); }
    public Summary summary() {
        int population = 0, extinct = 0;
        for (Colony c : colonies.values()) { population += c.population(); if (c.extinct()) extinct++; }
        return new Summary(colonies.size(), extinct, population, completedDay, cursor != null);
    }
    /** Explicit owner-created debug seed, not a claimed gate-break event. Regions are reserved even after extinction. */
    public Colony found(Region region, Species species, long day) {
        Objects.requireNonNull(region); Objects.requireNonNull(species);
        if (day < completedDay || (cursor != null && day == completedDay)) throw new IllegalArgumentException("World clock precedes saved simulation");
        if (colonies.size() >= MAX_COLONIES || colonies.containsKey(region)) throw new IllegalArgumentException("Region already reserved or colony limit reached");
        int workers = Math.min(6, species.capacity - 3);
        Colony c = new Colony(id(region, species), region, species, day, day, 1, workers, 2, 0,
                Math.min(24, species.stockCapacity()), species.habitatCapacity(), 0);
        colonies.put(region, c); return c;
    }
    private UUID id(Region region, Species species) {
        return UUID.nameUUIDFromBytes(("hg-ecology-1:" + seed + ":" + region.x + ":" + region.z + ":" + species.name()).getBytes(StandardCharsets.UTF_8));
    }
    /** Advances whole world days in coordinate order, with a persisted cursor. Each visit or day boundary costs one work unit. */
    public int advance(long targetDay, int maxVisits) {
        if (targetDay < 0 || maxVisits < 0 || maxVisits > MAX_VISITS) throw new IllegalArgumentException("Invalid advance budget");
        if (maxVisits == 0 || targetDay <= completedDay) return 0;
        if (colonies.isEmpty()) { completedDay = targetDay; cursor = null; return 1; }
        int used = 0;
        while (used < maxVisits && completedDay < targetDay) {
            long day = completedDay + 1;
            Map.Entry<Region, Colony> next = cursor == null ? colonies.firstEntry() : colonies.higherEntry(cursor);
            used++;
            if (next == null) { completedDay = day; cursor = null; continue; }
            Colony c = next.getValue(); cursor = next.getKey();
            if (c.lastDay >= day) continue; // includes new founders and migrants created during this day
            Colony updated = step(c, day);
            colonies.put(cursor, updated);
            expand(updated, day);
        }
        return used;
    }
    private static Colony step(Colony c, long day) {
        if (c.lastDay != day - 1) throw new IllegalStateException("Noncontiguous colony day");
        Species s = c.species;
        int habitat = Math.min(s.habitatCapacity(), c.habitat + s.regeneration);
        if (c.extinct()) return new Colony(c.id, c.region, s, c.founded, day, 0, 0, 0, 0, c.stock, habitat, c.development);
        int workers = c.workers, guards = c.guards, young = c.young, leaders = c.leaders, dev = c.development;
        int stock = c.stock;
        int need = leaders + workers + guards + young;
        int desiredStock = Math.min(s.stockCapacity(), need * 4 + 12);
        int gathered = Math.min(habitat, Math.min(workers * s.yield, Math.max(0, desiredStock - stock)));
        habitat -= gathered; stock += gathered;
        boolean fed = stock >= need;
        if (!fed) {
            int shortage = need - stock;
            int loss = Math.min(young, shortage); young -= loss; shortage -= loss;
            loss = Math.min(workers, shortage); workers -= loss; shortage -= loss;
            loss = Math.min(guards, shortage); guards -= loss; shortage -= loss;
            leaders -= Math.min(leaders, shortage); stock = 0;
        } else {
            stock -= need;
            int mature = (young + 1) / 2;
            int newGuards = (guards * 3 < workers && mature > 0) ? (mature + 1) / 2 : 0;
            young -= mature; guards += newGuards; workers += mature - newGuards;
            int population = leaders + workers + guards + young;
            int carryingCapacity = Math.min(s.capacity, s.regeneration + habitat / 16);
            int births = Math.min(s.births, Math.min(Math.max(0, carryingCapacity - population), Math.max(0, stock - population) / 3));
            young += births; stock -= births * 3;
            if (stock >= population + 2 && dev < MAX_DEVELOPMENT) {
                stock -= 2; dev = Math.min(MAX_DEVELOPMENT, dev + 1 + workers / 8);
            }
        }
        return new Colony(c.id, c.region, s, c.founded, day, leaders, workers, guards, young, stock, habitat, dev);
    }
    /** Transfers existing adults and supplies, rather than generating a free army. No physical structures are created. */
    private void expand(Colony c, long day) {
        if (!c.species.colonizes || c.stage() < 2 || day % 7 != 0 || c.workers < 24 || c.guards < 4
                || c.stock < c.population() * 2 + 18 || colonies.size() >= MAX_COLONIES) return;
        int[][] offsets = {{1,0},{0,1},{-1,0},{0,-1}};
        int start = Math.floorMod(Long.hashCode(seed ^ c.id.getLeastSignificantBits() ^ day), 4);
        for (int i = 0; i < 4; i++) {
            int[] offset = offsets[(start + i) % 4];
            Region target;
            try { target = new Region(c.region.x + offset[0], c.region.z + offset[1]); }
            catch (IllegalArgumentException outside) { continue; }
            if (colonies.containsKey(target)) continue;
            Colony parent = new Colony(c.id, c.region, c.species, c.founded, day, c.leaders,
                    c.workers - 7, c.guards - 2, c.young, c.stock - 18, c.habitat, c.development);
            Colony child = new Colony(id(target, c.species), target, c.species, day, day, 1, 6, 2, 0, 18,
                    c.species.habitatCapacity(), 0);
            colonies.put(c.region, parent); colonies.put(target, child); return;
        }
    }
    /** Strict bounded binary checkpoint; no Java object deserialization. */
    public byte[] encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeInt(SCHEMA); out.writeLong(seed); out.writeLong(completedDay); out.writeBoolean(cursor != null);
                if (cursor != null) writeRegion(out, cursor);
                out.writeInt(colonies.size());
                for (Colony c : colonies.values()) {
                    writeRegion(out, c.region); out.writeUTF(c.species.name());
                    out.writeLong(c.id.getMostSignificantBits()); out.writeLong(c.id.getLeastSignificantBits());
                    out.writeLong(c.founded); out.writeLong(c.lastDay);
                    out.writeInt(c.leaders); out.writeInt(c.workers); out.writeInt(c.guards); out.writeInt(c.young);
                    out.writeInt(c.stock); out.writeInt(c.habitat); out.writeInt(c.development);
                }
            }
            byte[] result = bytes.toByteArray();
            if (result.length > MAX_BYTES) throw new IllegalStateException("Ecology checkpoint too large");
            return result;
        } catch (IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static MonsterSocietyState decode(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Ecology checkpoint too large");
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != SCHEMA) throw new IllegalArgumentException("Unknown ecology schema");
            MonsterSocietyState state = new MonsterSocietyState(in.readLong(), in.readLong());
            int marker = in.readUnsignedByte(); if (marker > 1) throw new IllegalArgumentException("Invalid cursor marker");
            state.cursor = marker == 1 ? readRegion(in) : null;
            int count = in.readInt(); if (count < 0 || count > MAX_COLONIES) throw new IllegalArgumentException("Invalid colony count");
            for (int i = 0; i < count; i++) {
                Region region = readRegion(in); Species s = Species.valueOf(in.readUTF());
                UUID uuid = new UUID(in.readLong(), in.readLong());
                Colony c = new Colony(uuid, region, s, in.readLong(), in.readLong(), in.readInt(), in.readInt(),
                        in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt());
                long expectedDay = state.completedDay;
                if (state.cursor != null && region.compareTo(state.cursor) <= 0) expectedDay = Math.addExact(expectedDay, 1);
                if (!uuid.equals(state.id(region, s)) || c.lastDay != Math.max(c.founded, expectedDay)
                        || state.colonies.putIfAbsent(region, c) != null) throw new IllegalArgumentException("Invalid colony identity or checkpoint");
            }
            if (state.cursor != null && (!state.colonies.containsKey(state.cursor) || state.completedDay == Long.MAX_VALUE))
                throw new IllegalArgumentException("Invalid cursor");
            if (in.read() != -1) throw new IllegalArgumentException("Trailing ecology bytes");
            return state;
        } catch (IOException | ArithmeticException malformed) { throw new IllegalArgumentException("Unreadable ecology checkpoint", malformed); }
    }
    private static void writeRegion(DataOutputStream out, Region region) throws IOException { out.writeInt(region.x); out.writeInt(region.z); }
    private static Region readRegion(DataInputStream in) throws IOException { return new Region(in.readInt(), in.readInt()); }
}
