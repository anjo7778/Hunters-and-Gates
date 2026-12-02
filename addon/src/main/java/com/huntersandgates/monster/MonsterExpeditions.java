package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Bounded abstract scouting and allied reinforcement. The home roster excludes traveling guards. */
public final class MonsterExpeditions {
    public static final int MEMBERS = 2;
    public enum Kind { SCOUT, REINFORCE }
    public enum Status { OUTBOUND, RETURNING, SCOUTED, REINFORCED, ABORTED, DISPERSED }
    public enum Observation { UNKNOWN, EMPTY, EXTINCT, ALLY, RIVAL }
    public record Mission(UUID id, Region target, Kind kind, Status status, long departed, long due,
                          Observation observation, long observedDay) {
        public Mission {
            Objects.requireNonNull(id); Objects.requireNonNull(target); Objects.requireNonNull(kind);
            Objects.requireNonNull(status); Objects.requireNonNull(observation);
            if (departed < 0 || due <= departed || (observation == Observation.UNKNOWN) != (observedDay == -1)
                    || (observedDay != -1 && (observedDay <= departed || observedDay > due)))
                throw new IllegalArgumentException("Invalid expedition chronology");
        }
        public boolean active() { return status == Status.OUTBOUND || status == Status.RETURNING; }
    }
    private final NavigableMap<Region, Mission> missions = new TreeMap<>();
    public Optional<Mission> mission(Region home) { return Optional.ofNullable(missions.get(home)); }
    public int away(Region home) { Mission m = missions.get(home); return m != null && m.active() ? MEMBERS : 0; }
    public int traveling() { return (int)missions.values().stream().filter(Mission::active).count() * MEMBERS; }
    private static UUID id(Colony c, Region target, Kind kind, long day) {
        return UUID.nameUUIDFromBytes(("hg-expedition-1:" + c.id() + ":" + target.x() + ":" + target.z() + ":" + kind + ":" + day).getBytes(StandardCharsets.UTF_8));
    }
    private static int distance(Region a, Region b) { return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()); }
    private static boolean validRoute(Region home, Region target) {
        int d = distance(home, target); return d >= 1 && d <= 2 && (home.x() == target.x() || home.z() == target.z());
    }
    private static List<Region> candidates(Region home, int radius) {
        var result = new ArrayList<Region>(radius * 4);
        for (int d = 1; d <= radius; d++) for (int[] offset : new int[][] {{d,0},{0,d},{-d,0},{0,-d}}) {
            try { result.add(new Region(home.x() + offset[0], home.z() + offset[1])); }
            catch (IllegalArgumentException outside) { /* world edge */ }
        }
        return result;
    }
    private static Observation observe(MonsterSocietyState state, Region home, Region target, long day) {
        var c = state.colony(target).orElse(null);
        if (c == null || c.founded() > day) return Observation.EMPTY;
        if (c.extinct()) return Observation.EXTINCT;
        return state.strategy(home).orElseThrow().faction().equals(state.strategy(target).orElseThrow().faction()) ? Observation.ALLY : Observation.RIVAL;
    }
    private boolean needsAid(MonsterSocietyState state, Region home, Region target, long day) {
        var c = state.colony(target).orElse(null);
        if (c == null || c.founded() >= day || c.extinct() || observe(state, home, target, day) != Observation.ALLY) return false;
        int alert = state.strategy(target).orElseThrow().alert();
        return c.population() + away(target) + MEMBERS <= c.species().capacity
                && (c.guards() < Math.max(3, c.population() / 6) || (alert >= 35 && c.guards() < c.population() / 3));
    }
    /** Called once, after this home's daily ecology update. Delivery uses current committed target state. */
    void tick(MonsterSocietyState state, Region home, long day) {
        Colony c = state.colony(home).orElseThrow();
        Mission m = missions.get(home);
        if (m != null && m.active()) {
            if (day < m.due()) return;
            int distance = distance(home, m.target());
            if (m.status() == Status.OUTBOUND) {
                Observation sighting = observe(state, home, m.target(), day);
                if (m.kind() == Kind.REINFORCE && needsAid(state, home, m.target(), day)) {
                    state.adjustExpeditionRoster(m.target(), MEMBERS, 0);
                    missions.put(home, new Mission(m.id(), m.target(), m.kind(), Status.REINFORCED, m.departed(), day, sighting, day));
                } else {
                    missions.put(home, new Mission(m.id(), m.target(), m.kind(), Status.RETURNING, m.departed(), day + distance, sighting, day));
                }
            } else {
                Status result;
                if (c.extinct()) result = Status.DISPERSED;
                else {
                    state.adjustExpeditionRoster(home, MEMBERS, 0);
                    result = m.kind() == Kind.SCOUT ? Status.SCOUTED : Status.ABORTED;
                }
                missions.put(home, new Mission(m.id(), m.target(), m.kind(), result, m.departed(), day, m.observation(), m.observedDay()));
            }
            return;
        }
        // One small group at a time; leave the champion and a home defense reserve behind.
        if (day % 14 != 3 || day > Long.MAX_VALUE - 4 || c.extinct() || c.stage() < 2 || day - c.founded() < 28
                || c.guards() - state.castes(home).exceptional() < 6 || state.strategy(home).orElseThrow().alert() >= 50) return;
        Region target = null; Kind kind = Kind.REINFORCE;
        for (Region candidate : candidates(home, 2)) {
            if (needsAid(state, home, candidate, day)) { target = candidate; break; }
        }
        if (target == null) {
            kind = Kind.SCOUT;
            if (state.castes(home).scouts() == 0) return;
            var neighbors = candidates(home, 1);
            if (neighbors.isEmpty()) return;
            int offset = Math.floorMod(Long.hashCode(state.seed() ^ c.id().getLeastSignificantBits() ^ day), neighbors.size());
            for (int i = 0; i < neighbors.size(); i++) {
                Region candidate = neighbors.get((offset + i) % neighbors.size());
                if (m == null || !candidate.equals(m.target()) || neighbors.size() == 1) { target = candidate; break; }
            }
        }
        if (target == null) return;
        int distance = distance(home, target), cost = 4 * distance; // provision two guards for the round trip
        if (c.stock() < c.population() * 2 + cost) return;
        state.adjustExpeditionRoster(home, -MEMBERS, -cost);
        missions.put(home, new Mission(id(c, target, kind, day), target, kind, Status.OUTBOUND, day, day + distance, Observation.UNKNOWN, -1));
    }
    /** Latest observation is deliberately not omniscient or permanent. */
    boolean recentlyScoutedEmpty(Region home, Region target, long day) {
        Mission m = missions.get(home);
        return m != null && m.kind() == Kind.SCOUT && m.status() == Status.SCOUTED && m.target().equals(target)
                && m.observation() == Observation.EMPTY && day - m.observedDay() <= 14;
    }
    void write(DataOutputStream out) throws IOException {
        out.writeInt(missions.size());
        for (var entry : missions.entrySet()) {
            Region home = entry.getKey(); Mission m = entry.getValue();
            out.writeInt(home.x()); out.writeInt(home.z());
            out.writeInt(m.target().x()); out.writeInt(m.target().z());
            out.writeLong(m.id().getMostSignificantBits()); out.writeLong(m.id().getLeastSignificantBits());
            out.writeUTF(m.kind().name()); out.writeUTF(m.status().name());
            out.writeLong(m.departed()); out.writeLong(m.due()); out.writeUTF(m.observation().name()); out.writeLong(m.observedDay());
        }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_COLONIES) throw new IllegalArgumentException("Invalid expedition count");
        for (int i = 0; i < count; i++) {
            Region home = new Region(in.readInt(), in.readInt()); Region target = new Region(in.readInt(), in.readInt());
            UUID uuid = new UUID(in.readLong(), in.readLong());
            Mission m = new Mission(uuid, target, Kind.valueOf(in.readUTF()), Status.valueOf(in.readUTF()),
                    in.readLong(), in.readLong(), Observation.valueOf(in.readUTF()), in.readLong());
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing expedition home"));
            int d = distance(home, target);
            if (!validRoute(home, target) || (m.kind() == Kind.SCOUT && d != 1) || !id(c, target, m.kind(), m.departed()).equals(uuid)
                    || m.departed() < c.founded() || m.departed() - c.founded() < 28 || m.departed() % 14 != 3
                    || m.departed() > Long.MAX_VALUE - 4 || m.departed() > c.lastDay() || c.stage() < 2
                    || (m.active() ? m.due() <= c.lastDay() : m.due() > c.lastDay())
                    || (m.active() && c.population() + MEMBERS > c.species().capacity))
                throw new IllegalArgumentException("Invalid expedition ownership or timing");
            if (m.kind() == Kind.REINFORCE) {
                Colony destination = state.colony(target).orElseThrow(() -> new IllegalArgumentException("Missing reinforcement destination"));
                if (destination.founded() >= m.departed() || !state.strategy(home).orElseThrow().faction().equals(state.strategy(target).orElseThrow().faction()))
                    throw new IllegalArgumentException("Invalid reinforcement faction");
            }
            long arrival = m.departed() + d, returnDay = arrival + d;
            boolean valid = switch (m.status()) {
                case OUTBOUND -> m.due() == arrival && m.observation() == Observation.UNKNOWN;
                case RETURNING -> m.due() == returnDay && m.observedDay() == arrival;
                case SCOUTED -> m.kind() == Kind.SCOUT && m.due() == returnDay && m.observedDay() == arrival;
                case REINFORCED -> m.kind() == Kind.REINFORCE && m.due() == arrival && m.observedDay() == arrival && m.observation() == Observation.ALLY;
                case ABORTED -> m.kind() == Kind.REINFORCE && m.due() == returnDay && m.observedDay() == arrival;
                case DISPERSED -> m.due() == returnDay && m.observedDay() == arrival && c.extinct();
            };
            if (!valid || missions.putIfAbsent(home, m) != null) throw new IllegalArgumentException("Invalid expedition phase");
        }
    }
}
