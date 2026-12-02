package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Temporary physical representatives of existing ordinary guards, not an extra population. */
public final class MonsterPresences {
    public static final int MAX_ACTIVE = 16;
    public enum Role { SCOUT, DEFENDER, STRIKER }
    public record Lease(UUID id, Region home, Species species, Role role, long serial, long createdDay) {
        public Lease {
            Objects.requireNonNull(id); Objects.requireNonNull(home); Objects.requireNonNull(species); Objects.requireNonNull(role);
            if (serial <= 0 || createdDay < 0) throw new IllegalArgumentException("Invalid physical guard lease");
        }
    }
    public enum SeenOutcome { ACTIVE, RETURNED, DEFEATED }
    /** One latest observed ordinary guard per region, plus conserved historical counts. */
    public record Sighting(Region home, Species species, UUID guardId, long serial, int x, int z,
                           long firstDay, long lastDay, long outcomeDay, long sightings, long defeats, SeenOutcome outcome) {
        public Sighting {
            Objects.requireNonNull(home); Objects.requireNonNull(species); Objects.requireNonNull(guardId); Objects.requireNonNull(outcome);
            if (!Region.atBlock(x,z).equals(home) || serial <= 0 || firstDay < 0 || lastDay < firstDay || outcomeDay < lastDay
                    || sightings < 1 || sightings > serial || defeats < 0 || defeats > sightings
                    || (outcome == SeenOutcome.ACTIVE && outcomeDay != lastDay)
                    || (outcome != SeenOutcome.DEFEATED && defeats == sightings))
                throw new IllegalArgumentException("Invalid observed guard record");
        }
    }
    /** Provisional native combat attributes for the first physical test, not Hunter rank. */
    public record Profile(double health, double damage, double speed, double armor) {}
    public static Profile profile(Species species, Role role) {
        double health = switch (species) {
            case INSECTOID, BEAST -> 20; case GOBLIN -> 18; case ORC -> 32;
            case UNDEAD, FUNGAL -> 26; case DRAGON -> 40; case DEMON -> 34;
        };
        double damage = switch (species) {
            case GOBLIN, FUNGAL -> 3; case INSECTOID, UNDEAD, BEAST -> 4;
            case ORC, DEMON -> 5; case DRAGON -> 6;
        };
        return switch (role) {
            case SCOUT -> new Profile(health * .8, damage * .8, .32, 0);
            case DEFENDER -> new Profile(health * 1.25, damage, .23, 4);
            case STRIKER -> new Profile(health, damage * 1.25, .28, 1);
        };
    }
    private final NavigableMap<Region, Lease> active = new TreeMap<>();
    private final NavigableMap<Region, Sighting> observed = new TreeMap<>();
    private long serial;
    List<Sighting> sightings() { return List.copyOf(observed.values()); }
    /** Called only by the native server after it verifies actual line of sight. */
    boolean observe(MonsterSocietyState state, Region home, UUID id, int x, int z) {
        Lease lease = active.get(home);
        if (lease == null || !lease.id.equals(id) || !Region.atBlock(x,z).equals(home)) return false;
        Sighting prior = observed.get(home);
        if (prior != null && prior.serial >= lease.serial) return false;
        long day = state.colony(home).orElseThrow().lastDay();
        observed.put(home,new Sighting(home,lease.species,id,lease.serial,x,z,
                prior == null ? day : prior.firstDay,day,day,prior == null ? 1 : prior.sightings+1,
                prior == null ? 0 : prior.defeats,SeenOutcome.ACTIVE));
        return true;
    }
    Optional<Lease> lease(Region home) { return Optional.ofNullable(active.get(home)); }
    int size() { return active.size(); }
    private static UUID id(Colony c, long serial) {
        return UUID.nameUUIDFromBytes(("hg-presence-1:" + c.id() + ":" + serial).getBytes(StandardCharsets.UTF_8));
    }
    Optional<Lease> reserve(MonsterSocietyState state, Region home) {
        Colony c = state.colony(home).orElse(null);
        if (c == null || c.extinct() || active.containsKey(home) || active.size() >= MAX_ACTIVE || serial == Long.MAX_VALUE) return Optional.empty();
        var roles = state.castes(home);
        Role role = roles.defenders() > 0 ? Role.DEFENDER : roles.strikers() > 0 ? Role.STRIKER : roles.scouts() > 0 ? Role.SCOUT : null;
        if (role == null) return Optional.empty(); // never remove the tracked exceptional individual
        long next = serial + 1;
        Lease lease = new Lease(id(c, next), home, c.species(), role, next, c.lastDay());
        state.adjustExpeditionRoster(home, -1, 0);
        serial = next; active.put(home, lease); return Optional.of(lease);
    }
    boolean settle(MonsterSocietyState state, Region home, UUID id, boolean survived) {
        Lease lease = active.get(home);
        if (lease == null || !lease.id.equals(id)) return false;
        Colony c = state.colony(home).orElseThrow();
        if (survived && !c.extinct()) state.adjustExpeditionRoster(home, 1, 0);
        if (!survived) state.raidAlert(home, 12);
        Sighting seen = observed.get(home);
        if (seen != null && seen.guardId.equals(id)) {
            observed.put(home,new Sighting(home,seen.species,seen.guardId,seen.serial,seen.x,seen.z,
                    seen.firstDay,seen.lastDay,c.lastDay(),seen.sightings,seen.defeats+(survived ? 0 : 1),
                    survived ? SeenOutcome.RETURNED : SeenOutcome.DEFEATED));
        }
        active.remove(home); return true;
    }
    int recover(MonsterSocietyState state) {
        int count = active.size();
        for (Lease lease : List.copyOf(active.values())) settle(state, lease.home, lease.id, true);
        return count;
    }
    void write(DataOutputStream out) throws IOException {
        out.writeLong(serial); out.writeInt(active.size());
        for (Lease lease : active.values()) {
            out.writeInt(lease.home.x()); out.writeInt(lease.home.z());
            out.writeLong(lease.id.getMostSignificantBits()); out.writeLong(lease.id.getLeastSignificantBits());
            out.writeUTF(lease.species.name()); out.writeUTF(lease.role.name());
            out.writeLong(lease.serial); out.writeLong(lease.createdDay);
        }
        out.writeInt(observed.size());
        for (Sighting seen : observed.values()) {
            out.writeInt(seen.home.x()); out.writeInt(seen.home.z()); out.writeUTF(seen.species.name());
            out.writeLong(seen.guardId.getMostSignificantBits()); out.writeLong(seen.guardId.getLeastSignificantBits());
            out.writeLong(seen.serial); out.writeInt(seen.x); out.writeInt(seen.z);
            out.writeLong(seen.firstDay); out.writeLong(seen.lastDay); out.writeLong(seen.outcomeDay);
            out.writeLong(seen.sightings); out.writeLong(seen.defeats); out.writeUTF(seen.outcome.name());
        }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        serial = in.readLong(); int count = in.readInt();
        if (serial < 0 || count < 0 || count > MAX_ACTIVE || count > serial) throw new IllegalArgumentException("Invalid physical guard count");
        Set<Long> used = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Region home = new Region(in.readInt(), in.readInt()); UUID uuid = new UUID(in.readLong(), in.readLong());
            Lease lease = new Lease(uuid, home, Species.valueOf(in.readUTF()), Role.valueOf(in.readUTF()), in.readLong(), in.readLong());
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing physical guard home"));
            if (lease.serial > serial || !used.add(lease.serial) || !uuid.equals(id(c, lease.serial)) || lease.species != c.species()
                    || lease.createdDay < c.founded() || lease.createdDay > c.lastDay()
                    || c.population() + state.reservedGuardSlots(home) + 1 > c.species().capacity
                    || active.putIfAbsent(home, lease) != null) throw new IllegalArgumentException("Invalid physical guard ownership or chronology");
        }
        int reports = in.readInt();
        if (reports < 0 || reports > MAX_COLONIES) throw new IllegalArgumentException("Invalid observation count");
        Set<Long> reportedSerials = new HashSet<>();
        for (int i=0;i<reports;i++) {
            Region home = new Region(in.readInt(),in.readInt()); Species species = Species.valueOf(in.readUTF());
            UUID id = new UUID(in.readLong(),in.readLong()); long serial = in.readLong();
            Sighting seen = new Sighting(home,species,id,serial,in.readInt(),in.readInt(),in.readLong(),in.readLong(),
                    in.readLong(),in.readLong(),in.readLong(),SeenOutcome.valueOf(in.readUTF()));
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing observed colony"));
            Lease lease = active.get(home);
            if (serial > this.serial || !reportedSerials.add(serial) || !id.equals(id(c,serial)) || c.species() != species
                    || seen.firstDay < c.founded() || seen.outcomeDay > c.lastDay()
                    || (seen.outcome == SeenOutcome.ACTIVE ? lease == null || !lease.id.equals(id) || seen.lastDay < lease.createdDay
                        : lease != null && lease.serial <= serial)
                    || (used.contains(serial) && (lease == null || !lease.id.equals(id)))
                    || observed.putIfAbsent(home,seen) != null) throw new IllegalArgumentException("Invalid observed guard ownership or chronology");
        }
    }
}
