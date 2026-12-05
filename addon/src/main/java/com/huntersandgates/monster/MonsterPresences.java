package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Leases for existing guards; a surviving sentry retains its identity, assignment and wounds. */
public final class MonsterPresences {
    public static final int MAX_ACTIVE = 16;
    public enum Role { SCOUT, DEFENDER, STRIKER, EXCEPTIONAL }
    public record Lease(UUID id, Region home, Species species, Role role, long serial, long createdDay) {
        public Lease {
            Objects.requireNonNull(id); Objects.requireNonNull(home); Objects.requireNonNull(species); Objects.requireNonNull(role);
            if (serial <= 0 || createdDay < 0) throw new IllegalArgumentException("Invalid physical guard lease");
        }
    }
    /** One ordinary sentry and the real exceptional individual per colony; lease IDs reject stale callbacks. */
    public record Vitals(UUID individualId, Region home, Role role, long firstSerial, float healthFraction, long updatedDay) {
        public Vitals {
            Objects.requireNonNull(individualId); Objects.requireNonNull(home); Objects.requireNonNull(role);
            if (firstSerial <= 0 || !Float.isFinite(healthFraction) || healthFraction <= 0 || healthFraction > 1 || updatedDay < 0)
                throw new IllegalArgumentException("Invalid sentry vitals");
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
            case EXCEPTIONAL -> new Profile(health * 1.8, damage * 1.6, .30, 7);
        };
    }
    private final NavigableMap<Region, Lease> active = new TreeMap<>();
    private final NavigableMap<Region, Sighting> observed = new TreeMap<>();
    private final NavigableMap<Region, Vitals> vitals = new TreeMap<>();
    private final NavigableMap<Region, Vitals> exceptionalVitals = new TreeMap<>();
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
    List<Vitals> knownIndividuals(Region home) {
        var values = new ArrayList<Vitals>(2);
        if (vitals.containsKey(home)) values.add(vitals.get(home));
        if (exceptionalVitals.containsKey(home)) values.add(exceptionalVitals.get(home));
        return List.copyOf(values);
    }
    int size() { return active.size(); }
    private NavigableMap<Region,Vitals> profiles(Role role) { return role==Role.EXCEPTIONAL ? exceptionalVitals : vitals; }
    Optional<Vitals> vitals(Region home) {
        Lease lease=active.get(home);
        return Optional.ofNullable(lease==null ? vitals.getOrDefault(home,exceptionalVitals.get(home)) : profiles(lease.role).get(home));
    }
    float health(Region home) { return vitals(home).map(value->value.healthFraction).orElse(1F); }
    boolean updateHealth(MonsterSocietyState state, Region home, UUID leaseId, float fraction) {
        Lease lease = active.get(home); Vitals prior = lease==null ? null : profiles(lease.role).get(home);
        if (lease == null || prior == null || !lease.id.equals(leaseId) || !Float.isFinite(fraction)
                || fraction <= 0 || fraction > 1) return false;
        // Preserve native float precision; do not round a nearly defeated creature up to a fixed health quantum.
        float health=fraction;
        if (Math.abs(health-prior.healthFraction)<=Math.ulp(prior.healthFraction)*2) return false;
        profiles(lease.role).put(home, new Vitals(prior.individualId, home, prior.role, prior.firstSerial, health,
                state.colony(home).orElseThrow().lastDay()));
        return true;
    }
    /** A returned survivor heals only on a later ecological day and spends actual surplus supplies. */
    void tick(MonsterSocietyState state, Region home, long day) {
        Lease lease=active.get(home);Colony colony=state.colony(home).orElseThrow();
        // A real ongoing fight can outlast the normal lease. Pay its subsequent days once through the saved cursor.
        if(lease!=null&&day>lease.createdDay&&!colony.extinct()&&colony.stock()>0)state.adjustExpeditionRoster(home,0,-1);
        heal(state,home,day,false); heal(state,home,day,true);
    }
    private void heal(MonsterSocietyState state,Region home,long day,boolean exceptional) {
        var profiles=exceptional ? exceptionalVitals : vitals;
        Vitals prior=profiles.get(home); Lease lease=active.get(home);
        if (prior==null || lease!=null && (lease.role==Role.EXCEPTIONAL)==exceptional) return;
        Colony c = state.colony(home).orElseThrow();
        boolean exists=exceptional ? state.elite(home).filter(e->e.alive()&&e.id().equals(prior.individualId)).isPresent()
                : c.guards()>state.castes(home).exceptional();
        if (c.extinct() || !exists) { state.evolution().retire(prior.individualId); state.adaptation().retire(prior.individualId); profiles.remove(home); return; }
        if (prior.healthFraction >= 1 || day <= prior.updatedDay || c.stock() < c.population() * 2 + 1) return;
        state.adjustExpeditionRoster(home, 0, -1);
        profiles.put(home, new Vitals(prior.individualId, home, prior.role, prior.firstSerial,
                Math.min(1F, prior.healthFraction + .1F), day));
    }
    private static UUID id(Colony c, long serial) {
        return UUID.nameUUIDFromBytes(("hg-presence-1:" + c.id() + ":" + serial).getBytes(StandardCharsets.UTF_8));
    }
    Optional<Lease> reserve(MonsterSocietyState state, Region home) {
        Colony c = state.colony(home).orElse(null);
        if (c == null || c.extinct() || c.stock() < 1 || active.containsKey(home) || active.size() >= MAX_ACTIVE || serial == Long.MAX_VALUE) return Optional.empty();
        var roles = state.castes(home);
        if (roles.total()==0) {
            Vitals old = vitals.remove(home); if (old != null) { state.evolution().retire(old.individualId); state.adaptation().retire(old.individualId); }
            return Optional.empty();
        }
        boolean exceptional=roles.exceptional()>0 && (roles.total()==1 || serial%3==2);
        Vitals prior = (exceptional ? exceptionalVitals : vitals).get(home);
        if (exceptional && prior!=null && !state.elite(home).orElseThrow().id().equals(prior.individualId)) { exceptionalVitals.remove(home); prior=null; }
        Role[] preference = switch ((int)(serial % 3)) {
            case 0 -> new Role[] {Role.DEFENDER, Role.STRIKER, Role.SCOUT};
            case 1 -> new Role[] {Role.SCOUT, Role.STRIKER, Role.DEFENDER};
            default -> new Role[] {Role.STRIKER, Role.DEFENDER, Role.SCOUT};
        };
        Role role = exceptional ? Role.EXCEPTIONAL : prior == null ? null : prior.role;
        for (Role candidate : preference) {
            if (role != null) break;
            if (switch (candidate) { case SCOUT -> roles.scouts() > 0; case DEFENDER -> roles.defenders() > 0; case STRIKER -> roles.strikers() > 0; case EXCEPTIONAL -> roles.exceptional()>0; }) role = candidate;
        }
        if (role == null) return Optional.empty();
        long next = serial + 1;
        Lease lease = new Lease(id(c, next), home, c.species(), role, next, c.lastDay());
        // One supply pays for the bounded projection, including a crossed daily food tick.
        // Mark exceptional presence before the roster debit so it is no longer counted in home defenses.
        active.put(home,lease);
        try { state.adjustExpeditionRoster(home,-1,-1); }
        catch (RuntimeException failure) { active.remove(home); throw failure; }
        if (prior==null) profiles(role).put(home,new Vitals(exceptional ? state.elite(home).orElseThrow().id() : lease.id,home,role,next,1F,c.lastDay()));
        serial=next; return Optional.of(lease);
    }
    boolean settle(MonsterSocietyState state, Region home, UUID id, boolean survived) {
        Lease lease = active.get(home);
        if (lease == null || !lease.id.equals(id)) return false;
        if(lease.role==Role.EXCEPTIONAL&&survived)
            state.objectives().suspended(profiles(lease.role).get(home).individualId);
        Colony c = state.colony(home).orElseThrow();
        if (survived && !c.extinct()) state.adjustExpeditionRoster(home, 1, 0);
        if (survived && c.extinct()) {
            if (lease.role==Role.EXCEPTIONAL) state.recordExceptionalDispersal(home,1,profiles(lease.role).get(home).individualId,c.lastDay());
            else state.recordDispersal(home,1,c.lastDay());
        }
        if (!survived) state.raidAlert(home, 12);
        if (!survived && lease.role==Role.EXCEPTIONAL) state.physicalEliteDeath(home,profiles(lease.role).get(home).individualId,c.lastDay());
        if (!survived || c.extinct()) {
            state.evolution().retire(profiles(lease.role).get(home).individualId);
            state.adaptation().retire(profiles(lease.role).get(home).individualId);
            profiles(lease.role).remove(home);
        }
        Sighting seen = observed.get(home);
        if (seen != null && seen.guardId.equals(id)) {
            observed.put(home,new Sighting(home,seen.species,seen.guardId,seen.serial,seen.x,seen.z,
                    seen.firstDay,seen.lastDay,c.lastDay(),seen.sightings,seen.defeats+(survived ? 0 : 1),
                    survived ? SeenOutcome.RETURNED : SeenOutcome.DEFEATED));
        }
        active.remove(home); return true;
    }
    /** Admission failed before a live entity existed; refund its prepaid maintenance and only its exact slot. */
    boolean cancel(MonsterSocietyState state, Region home, UUID id) {
        Lease lease=active.get(home); Colony c=state.colony(home).orElse(null);
        if (lease==null || !lease.id.equals(id) || c==null || c.extinct() || c.stock()>=c.species().stockCapacity()) return false;
        if (!settle(state,home,id,true)) return false;
        state.adjustExpeditionRoster(home,0,1); return true;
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
        List<Vitals> profiles=new ArrayList<>(vitals.values());profiles.addAll(exceptionalVitals.values());
        profiles.sort(Comparator.comparing(Vitals::home).thenComparing(Vitals::role));
        out.writeInt(profiles.size());
        for (Vitals value : profiles) {
            out.writeInt(value.home.x()); out.writeInt(value.home.z());
            out.writeLong(value.individualId.getMostSignificantBits()); out.writeLong(value.individualId.getLeastSignificantBits());
            out.writeUTF(value.role.name()); out.writeLong(value.firstSerial); out.writeFloat(value.healthFraction); out.writeLong(value.updatedDay);
        }
    }
    void read(DataInputStream in, MonsterSocietyState state, int schema) throws IOException {
        serial = in.readLong(); int count = in.readInt();
        if (serial < 0 || count < 0 || count > MAX_ACTIVE || count > serial) throw new IllegalArgumentException("Invalid physical guard count");
        Set<Long> used = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Region home = new Region(in.readInt(), in.readInt()); UUID uuid = new UUID(in.readLong(), in.readLong());
            Lease lease = new Lease(uuid, home, Species.valueOf(in.readUTF()), Role.valueOf(in.readUTF()), in.readLong(), in.readLong());
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing physical guard home"));
            if (lease.serial > serial || !used.add(lease.serial) || !uuid.equals(id(c, lease.serial)) || lease.species != c.species()
                    || lease.createdDay < c.founded() || lease.createdDay > c.lastDay()
                    || lease.role==Role.EXCEPTIONAL && (schema<9 || state.elite(home).filter(Elite::alive).isEmpty())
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
        if (schema < 9) {
            for (Lease lease : active.values()) vitals.put(lease.home,new Vitals(lease.id,lease.home,lease.role,lease.serial,1F,lease.createdDay));
            return;
        }
        int profiles = in.readInt();
        if (profiles < 0 || profiles > MAX_COLONIES*2) throw new IllegalArgumentException("Invalid sentry profile count");
        Set<Long> individuals = new HashSet<>();
        for (int i=0;i<profiles;i++) {
            Region home = new Region(in.readInt(),in.readInt()); UUID individual = new UUID(in.readLong(),in.readLong());
            Vitals value = new Vitals(individual,home,Role.valueOf(in.readUTF()),in.readLong(),in.readFloat(),in.readLong());
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing sentry home"));
            Lease lease = active.get(home);
            boolean identity=value.role==Role.EXCEPTIONAL ? state.elite(home).filter(e->e.id().equals(individual)).isPresent() : individual.equals(id(c,value.firstSerial));
            if (value.firstSerial > serial || !individuals.add(value.firstSerial) || !identity
                    || value.updatedDay < c.founded() || value.updatedDay > c.lastDay()
                    || lease!=null && (lease.role==Role.EXCEPTIONAL)==(value.role==Role.EXCEPTIONAL) && (lease.role!=value.role || lease.serial<value.firstSerial)
                    || profiles(value.role).putIfAbsent(home,value)!=null) throw new IllegalArgumentException("Invalid sentry ownership or chronology");
        }
        for (Lease lease : active.values()) if (!profiles(lease.role).containsKey(lease.home)) throw new IllegalArgumentException("Physical guard has no saved vitals");
    }
}
