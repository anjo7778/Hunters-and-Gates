package com.huntersandgates.monster;

import java.io.*;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Bounded, bilateral records for negotiable monster factions. Not a human diplomacy owner. */
public final class MonsterDiplomacy {
    public static final int MAX_RELATIONS = 2048;
    public enum Stance { HOSTILE, WARY, NEUTRAL, COOPERATIVE }
    public record Relation(UUID first, UUID second, int trust, long firstDay, long lastDay, long meetings, long suppliesShared) {
        public Relation {
            Objects.requireNonNull(first); Objects.requireNonNull(second);
            if (first.compareTo(second) >= 0 || trust < -6 || trust > 6 || firstDay <= 0 || firstDay % 7 != 0
                    || lastDay < firstDay || lastDay % 7 != 0 || meetings < 1 || meetings > (lastDay - firstDay) / 7 + 1
                    || Math.abs((long)trust) > meetings || suppliesShared < 0 || (suppliesShared / 12 > meetings)
                    || (suppliesShared / 12 == meetings && suppliesShared % 12 != 0))
                throw new IllegalArgumentException("Invalid faction relation");
        }
        public Stance stance() { return trust <= -3 ? Stance.HOSTILE : trust < 0 ? Stance.WARY : trust >= 3 ? Stance.COOPERATIVE : Stance.NEUTRAL; }
    }
    private record Pair(UUID first, UUID second) implements Comparable<Pair> {
        static Pair of(UUID a, UUID b) { return a.compareTo(b) < 0 ? new Pair(a,b) : new Pair(b,a); }
        @Override public int compareTo(Pair p) { int n = first.compareTo(p.first); return n != 0 ? n : second.compareTo(p.second); }
    }
    private final NavigableMap<Pair, Relation> relations = new TreeMap<>();
    public static boolean negotiable(Species a, Species b) {
        return sapient(a) && sapient(b);
    }
    private static boolean sapient(Species s) {
        return s == Species.GOBLIN || s == Species.ORC || s == Species.DRAGON || s == Species.DEMON;
    }
    public Optional<Relation> relation(UUID a, UUID b) { return Optional.ofNullable(relations.get(Pair.of(a,b))); }
    public int size() { return relations.size(); }
    public List<Relation> forFaction(UUID faction) {
        return relations.values().stream().filter(r -> r.first.equals(faction) || r.second.equals(faction)).toList();
    }
    /** One actual weekly border meeting per faction pair, even with several shared borders. */
    Relation meet(MonsterSocietyState state, Colony a, Colony b, long day) {
        UUID first = state.strategy(a.region()).orElseThrow().faction();
        UUID second = state.strategy(b.region()).orElseThrow().faction();
        Pair key = Pair.of(first, second);
        if (first.equals(second) || !negotiable(a.species(), b.species())) throw new IllegalArgumentException("Not a negotiable border");
        Relation prior = relations.get(key);
        if (prior != null && prior.lastDay == day) return prior;
        if (prior == null && relations.size() >= MAX_RELATIONS) return null;
        int trust = prior == null ? 0 : prior.trust;
        boolean scarcity = a.stock() < a.population() * 2 || b.stock() < b.population() * 2;
        int shared = prior != null && prior.stance() == Stance.COOPERATIVE && scarcity && resource(a.species()) == resource(b.species()) ? state.shareSupplies(a,b) : 0;
        int change = !scarcity || shared > 0 ? 1 : -1;
        Relation next = new Relation(key.first, key.second, Math.max(-6, Math.min(6, trust + change)),
                prior == null ? day : prior.firstDay, day, prior == null ? 1 : prior.meetings + 1,
                prior == null ? shared : Math.min(Long.MAX_VALUE - shared, prior.suppliesShared) + shared);
        relations.put(key, next);
        if (next.stance()==Stance.COOPERATIVE) state.shareGroupKnowledge(a,b,day);
        return next;
    }
    void write(DataOutputStream out) throws IOException {
        out.writeInt(relations.size());
        for (Relation r : relations.values()) {
            writeUuid(out,r.first); writeUuid(out,r.second); out.writeInt(r.trust);
            out.writeLong(r.firstDay); out.writeLong(r.lastDay); out.writeLong(r.meetings); out.writeLong(r.suppliesShared);
        }
    }
    void read(DataInputStream in, MonsterSocietyState state, Map<UUID, Colony> identities, long latestDay) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_RELATIONS) throw new IllegalArgumentException("Invalid faction relation count");
        for (int i=0;i<count;i++) {
            Relation r = new Relation(readUuid(in),readUuid(in),in.readInt(),in.readLong(),in.readLong(),in.readLong(),in.readLong());
            Colony a = identities.get(r.first), b = identities.get(r.second);
            if (a == null || b == null || !negotiable(a.species(),b.species()) || a.founded() >= r.firstDay || b.founded() >= r.firstDay
                    || !state.strategy(a.region()).orElseThrow().faction().equals(a.id())
                    || !state.strategy(b.region()).orElseThrow().faction().equals(b.id()) || r.lastDay > latestDay
                    || relations.putIfAbsent(Pair.of(r.first,r.second),r) != null)
                throw new IllegalArgumentException("Invalid faction relation ownership or chronology");
        }
    }
    private static void writeUuid(DataOutputStream out, UUID id) throws IOException { out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits()); }
    private static UUID readUuid(DataInputStream in) throws IOException { return new UUID(in.readLong(),in.readLong()); }
}
