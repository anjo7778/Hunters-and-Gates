package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Bounded strategic memory, paid settlements and finite recruitment. Rosters remain owned by the ecology. */
public final class MonsterCampaigns {
    public enum Objective { RECOVER, DEFEND, EXPLORE, EXPAND, CONQUER, OCCUPY, SUSTAIN, EXTINCT }
    public record Plan(Objective objective, Region target, long since, long assessed, int scarcityDays, long victories) {
        public Plan {
            Objects.requireNonNull(objective);
            if (since < 0 || assessed < since || scarcityDays < 0 || scarcityDays > 365 || victories < 0
                    || ((objective == Objective.CONQUER || objective == Objective.OCCUPY) && target == null))
                throw new IllegalArgumentException("Invalid strategic plan");
        }
    }
    /** Construction is the physical result of already paid development. Rebuilding spends a new finite stock. */
    public record Settlement(UUID id, Region home, int generation, long establishedDay,
                             int integrity, int maxIntegrity, long destroyedDay) {
        public Settlement {
            Objects.requireNonNull(id); Objects.requireNonNull(home);
            if (generation < 1 || generation > 1_000_000 || establishedDay < 0 || maxIntegrity < 40 || maxIntegrity > 300
                    || integrity < 0 || integrity > maxIntegrity || destroyedDay < -1
                    || (integrity == 0) != (destroyedDay >= 0) || destroyedDay >= 0 && destroyedDay < establishedDay)
                throw new IllegalArgumentException("Invalid monster settlement");
        }
        public boolean destroyed() { return integrity == 0; }
    }
    public record Survey(Habitat habitat, int fertility, long day) {
        public Survey {
            Objects.requireNonNull(habitat);
            if (fertility < 50 || fertility > 150 || day < 0) throw new IllegalArgumentException("Invalid terrain survey");
        }
    }
    /** Survivors explicitly left this managed region; departure is not a death or a new population. */
    public record Diaspora(Region home, Species species, UUID faction, int survivors, int carriedStock,
                          long firstDay, long lastDay, UUID exceptionalSurvivor) {
        public Diaspora {
            Objects.requireNonNull(home); Objects.requireNonNull(species); Objects.requireNonNull(faction);
            if (survivors < 1 || survivors > species.capacity || carriedStock < 0 || carriedStock > species.stockCapacity()
                    || firstDay < 0 || lastDay < firstDay) throw new IllegalArgumentException("Invalid dispersed survivors");
        }
    }
    /** gathered and recruited count finite remains gathered/spent, not the number of bodies created. */
    public record Recruitment(int remains, long gathered, long recruited) {
        public Recruitment {
            if (remains < 0 || remains > 64 || gathered < 0 || recruited < 0 || recruited > gathered
                    || remains > gathered - recruited) throw new IllegalArgumentException("Invalid finite recruitment");
        }
    }
    private final NavigableMap<Region, Diaspora> diaspora = new TreeMap<>();
    public List<Diaspora> diaspora() { return List.copyOf(diaspora.values()); }
    boolean departedElite(Region home) { Diaspora d = diaspora.get(home); return d != null && d.exceptionalSurvivor() != null; }
    void disperse(MonsterSocietyState state, Region home, int members, int stock, UUID elite, long day) {
        if (members <= 0) return;
        Colony c = state.colony(home).orElseThrow(); Diaspora old = diaspora.get(home);
        int survivors = (old == null ? 0 : old.survivors()) + members;
        if (survivors > c.species().capacity || day != c.lastDay()) throw new IllegalStateException("Invalid survivor transfer");
        diaspora.put(home,new Diaspora(home,c.species(),state.strategy(home).orElseThrow().faction(),survivors,
                Math.min(c.species().stockCapacity(),stock + (old == null ? 0 : old.carriedStock())),
                old == null ? day : old.firstDay(),day,elite != null ? elite : old == null ? null : old.exceptionalSurvivor()));
    }
    private final NavigableMap<Region, Plan> plans = new TreeMap<>();
    private final NavigableMap<Region, Settlement> settlements = new TreeMap<>();
    private final NavigableMap<Region, Double> damageFractions = new TreeMap<>();
    private final NavigableMap<Region, Survey> surveys = new TreeMap<>();
    private final NavigableMap<Region, Recruitment> recruitment = new TreeMap<>();
    public Optional<Plan> plan(Region home) { return Optional.ofNullable(plans.get(home)); }
    public Optional<Settlement> settlement(Region home) { return Optional.ofNullable(settlements.get(home)); }
    public double integrity(Region home) {
        Settlement s = settlements.get(home); return s == null ? 0 : s.integrity() - damageFractions.getOrDefault(home,0D);
    }
    public Optional<Survey> survey(Region home) { return Optional.ofNullable(surveys.get(home)); }
    public Recruitment recruitment(Region home) { return recruitment.getOrDefault(home, new Recruitment(0,0,0)); }
    public boolean ruined(Region home) { Settlement s = settlements.get(home); return s != null && s.destroyed(); }
    boolean survey(MonsterSocietyState state, Region home, Habitat habitat, int fertility, long day) {
        Colony c = state.colony(home).orElse(null);
        if (c == null || day != c.lastDay()) return false;
        Survey next = new Survey(habitat,fertility,day), old = surveys.get(home);
        if (old != null && (old.day() > day || old.equals(next))) return false;
        surveys.put(home,next); return true;
    }
    static UUID settlementId(Colony c, int generation, long day) {
        return UUID.nameUUIDFromBytes(("hg-settlement-1:" + c.id() + ":" + generation + ":" + day).getBytes(StandardCharsets.UTF_8));
    }
    static int settlementStrength(Species species) {
        return switch (species) {
            case INSECTOID -> 150; case GOBLIN -> 100; case ORC -> 160; case UNDEAD -> 120;
            case DRAGON -> 240; case FUNGAL -> 80; case DEMON -> 180; case BEAST -> 80;
        };
    }
    boolean damage(MonsterSocietyState state, Region home, UUID id, int amount, long day) {
        return damageFraction(state,home,id,amount,day);
    }
    /** Preserve sub-integrity native hits; high-health cores cannot lose a whole unit to every tiny hit. */
    boolean damageFraction(MonsterSocietyState state, Region home, UUID id, double amount, long day) {
        Settlement s = settlements.get(home); Colony c = state.colony(home).orElse(null);
        if (s == null || c == null || !s.id().equals(id) || s.destroyed() || !Double.isFinite(amount) || amount <= 0
                || day != c.lastDay() || day < s.establishedDay()) return false;
        double oldFraction = damageFractions.getOrDefault(home,0D), remaining = s.integrity() - oldFraction;
        boolean lethal = amount >= remaining;
        double totalDamage = oldFraction + Math.min(amount,remaining);
        int whole = lethal ? s.integrity() : (int)Math.floor(totalDamage);
        int integrity = s.integrity() - whole;
        double fraction = lethal ? 0 : totalDamage - whole;
        if (fraction < 1E-12) damageFractions.remove(home); else damageFractions.put(home,fraction);
        if (whole > 0) settlements.put(home,new Settlement(s.id(),home,s.generation(),s.establishedDay(),integrity,s.maxIntegrity(),lethal ? day : -1));
        state.raidAlert(home,(int)Math.min(40,Math.ceil(Math.min(amount,remaining))));
        if (lethal) state.collapseSettlement(home,day); // the physical core is the existing leader; other survivors flee
        return true;
    }
    /** Only actual hostile guard casualties call this; starvation/release/debug commands cannot mint remains. */
    void casualties(MonsterSocietyState state, Region winner, int lost) {
        if (lost <= 0) return;
        Colony c = state.colony(winner).orElse(null);
        if (c == null || c.extinct() || (c.species() != Species.UNDEAD && c.species() != Species.DEMON)) return;
        Recruitment old = recruitment(winner);
        int credited = (int)Math.min((long)lost,Long.MAX_VALUE-old.gathered());
        if (credited == 0) return;
        long gathered = old.gathered() + credited;
        recruitment.put(winner,new Recruitment(Math.min(64,old.remains() + credited),gathered,old.recruited()));
    }
    void victory(Region home) {
        Plan p = plans.get(home);
        if (p != null) plans.put(home,new Plan(p.objective(),p.target(),p.since(),p.assessed(),p.scarcityDays(),
                p.victories() == Long.MAX_VALUE ? Long.MAX_VALUE : p.victories() + 1));
    }
    void tick(MonsterSocietyState state, Region home, long day) {
        Colony c = state.colony(home).orElseThrow();
        Settlement settlement = settlements.get(home);
        if (!c.extinct() && c.stage() >= 1) {
            if (settlement == null && state.difficulty().natural()) {
                int strength = settlementStrength(c.species());
                settlements.put(home,new Settlement(settlementId(c,1,day),home,1,day,strength,strength,-1));
            } else if (settlement != null && state.difficulty().natural() && settlement.destroyed() && day - settlement.destroyedDay() >= 7 && settlement.generation() < 1_000_000
                    && c.stock() >= c.population() * 2 + 24 && !state.occupied(home)) {
                state.adjustExpeditionRoster(home,0,-24);
                int generation = settlement.generation() + 1;
                settlements.put(home,new Settlement(settlementId(c,generation,day),home,generation,day,
                        settlement.maxIntegrity(),settlement.maxIntegrity(),-1));
            } else if (settlement != null && !settlement.destroyed() && integrity(home) < settlement.maxIntegrity() && !state.occupied(home)
                    && c.stock() >= c.population() * 2 + 2) {
                state.adjustExpeditionRoster(home,0,-2);
                if (settlement.integrity()+4 > settlement.maxIntegrity()) damageFractions.remove(home);
                settlements.put(home,new Settlement(settlement.id(),home,settlement.generation(),settlement.establishedDay(),
                        Math.min(settlement.maxIntegrity(),settlement.integrity()+4),settlement.maxIntegrity(),-1));
            }
        }
        c = state.colony(home).orElseThrow();
        Recruitment available = recruitment(home);
        int remainsCost = c.species() == Species.DEMON ? 2 : 1, supplyCost = c.species() == Species.DEMON ? 12 : 8;
        int cadence = c.species() == Species.DEMON ? 14 : 7;
        if (state.difficulty().natural() && !c.extinct() && c.stage() >= 1 && !ruined(home) && !state.occupied(home) && available.remains() >= remainsCost
                && day % cadence == 0 && (c.species() == Species.UNDEAD || c.species() == Species.DEMON)
                && c.population() + state.reservedGuardSlots(home) < c.species().capacity
                && c.stock() >= c.population() * 2 + supplyCost) {
            state.recruitFromRemains(home,supplyCost);
            recruitment.put(home,new Recruitment(available.remains() - remainsCost,available.gathered(),available.recruited()+remainsCost));
            c = state.colony(home).orElseThrow();
        }
        Plan old = plans.get(home); int scarcity = c.stock() < c.population() * 2 ? Math.min(365,(old == null ? 0 : old.scarcityDays()) + 1) : 0;
        Objective objective; Region target = null;
        var mission = state.expedition(home).orElse(null);
        if (c.extinct()) objective = Objective.EXTINCT;
        else if (mission != null && mission.status() == MonsterExpeditions.Status.OCCUPYING) { objective = Objective.OCCUPY; target = mission.target(); }
        else if (state.occupied(home) || state.strategy(home).orElseThrow().alert() >= 50) objective = Objective.DEFEND;
        else if (ruined(home) || scarcity >= 3) objective = Objective.RECOVER;
        else if (mission != null && mission.kind() == MonsterExpeditions.Kind.RAID && mission.active()) { objective = Objective.CONQUER; target = mission.target(); }
        else if (state.difficulty().dynamic() && c.stage() >= 2 && c.species().colonizes && c.workers() >= 24) objective = Objective.EXPAND;
        else if (state.difficulty().dynamic() && c.stage() >= 2 && state.castes(home).scouts() > 0) objective = Objective.EXPLORE;
        else objective = Objective.SUSTAIN;
        boolean same = old != null && old.objective() == objective && Objects.equals(old.target(),target);
        plans.put(home,new Plan(objective,target,same ? old.since() : day,day,scarcity,old == null ? 0 : old.victories()));
    }
    void write(DataOutputStream out) throws IOException {
        out.writeInt(plans.size());
        for (var entry : plans.entrySet()) {
            region(out,entry.getKey()); Plan p = entry.getValue(); out.writeUTF(p.objective().name());
            out.writeBoolean(p.target() != null); if (p.target() != null) region(out,p.target());
            out.writeLong(p.since()); out.writeLong(p.assessed()); out.writeInt(p.scarcityDays()); out.writeLong(p.victories());
        }
        out.writeInt(settlements.size());
        for (Settlement s : settlements.values()) {
            region(out,s.home()); uuid(out,s.id()); out.writeInt(s.generation()); out.writeLong(s.establishedDay());
            out.writeInt(s.integrity()); out.writeInt(s.maxIntegrity()); out.writeLong(s.destroyedDay());
        }
        out.writeInt(surveys.size());
        for (var e : surveys.entrySet()) { region(out,e.getKey()); out.writeUTF(e.getValue().habitat().name()); out.writeInt(e.getValue().fertility()); out.writeLong(e.getValue().day()); }
        out.writeInt(diaspora.size());
        for (Diaspora d : diaspora.values()) {
            region(out,d.home()); out.writeUTF(d.species().name()); uuid(out,d.faction()); out.writeInt(d.survivors());
            out.writeInt(d.carriedStock()); out.writeLong(d.firstDay()); out.writeLong(d.lastDay());
            out.writeBoolean(d.exceptionalSurvivor() != null); if (d.exceptionalSurvivor() != null) uuid(out,d.exceptionalSurvivor());
        }
        out.writeInt(recruitment.size());
        for (var e : recruitment.entrySet()) { region(out,e.getKey()); out.writeInt(e.getValue().remains()); out.writeLong(e.getValue().gathered()); out.writeLong(e.getValue().recruited()); }
        out.writeInt(damageFractions.size());
        for (var e : damageFractions.entrySet()) { region(out,e.getKey()); out.writeDouble(e.getValue()); }
    }
    void read(DataInputStream in, MonsterSocietyState state) throws IOException {
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); Colony c = colony(state,home); Objective objective = Objective.valueOf(in.readUTF());
            int marker = in.readUnsignedByte(); if (marker > 1) throw new IllegalArgumentException("Invalid objective marker");
            Region target = marker == 1 ? region(in) : null;
            Plan p = new Plan(objective,target,in.readLong(),in.readLong(),in.readInt(),in.readLong());
            if (p.since() < c.founded() || p.assessed() > c.lastDay() || (target != null && distance(home,target) > 2)
                    || plans.putIfAbsent(home,p) != null) throw new IllegalArgumentException("Invalid strategic ownership");
        }
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); Colony c = colony(state,home);
            Settlement s = new Settlement(uuid(in),home,in.readInt(),in.readLong(),in.readInt(),in.readInt(),in.readLong());
            if (s.establishedDay() < c.founded() || s.establishedDay() > c.lastDay() || s.destroyedDay() > c.lastDay()
                    || c.stage() < 1 || s.maxIntegrity() != settlementStrength(c.species())
                    || !settlementId(c,s.generation(),s.establishedDay()).equals(s.id())
                    || settlements.putIfAbsent(home,s) != null) throw new IllegalArgumentException("Invalid settlement ownership");
        }
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); Colony c = colony(state,home); Survey s = new Survey(Habitat.valueOf(in.readUTF()),in.readInt(),in.readLong());
            if (s.day() < c.founded() || s.day() > c.lastDay() || surveys.putIfAbsent(home,s) != null) throw new IllegalArgumentException("Invalid survey ownership");
        }
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); Colony c = colony(state,home);
            Species species = Species.valueOf(in.readUTF()); UUID faction = uuid(in); int survivors = in.readInt(),stock = in.readInt();
            long firstDay = in.readLong(), lastDay = in.readLong(); int marker = in.readUnsignedByte();
            if (marker > 1) throw new IllegalArgumentException("Invalid diaspora marker");
            UUID elite = marker == 1 ? uuid(in) : null;
            Diaspora d = new Diaspora(home,species,faction,survivors,stock,firstDay,lastDay,elite);
            if (!c.extinct() || species != c.species() || !faction.equals(state.strategy(home).orElseThrow().faction())
                    || d.survivors() + state.reservedGuardSlots(home) > c.species().capacity
                    || firstDay < c.founded() || lastDay > c.lastDay()
                    || elite != null && (state.elite(home).filter(e -> e.alive() && e.id().equals(elite)).isEmpty()
                        || state.presence(home).filter(p -> p.role() == MonsterPresences.Role.EXCEPTIONAL).isPresent())
                    || diaspora.putIfAbsent(home,d) != null) throw new IllegalArgumentException("Invalid diaspora ownership");
        }
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); Colony c = colony(state,home); Recruitment r = new Recruitment(in.readInt(),in.readLong(),in.readLong());
            if ((c.species() != Species.UNDEAD && c.species() != Species.DEMON) || recruitment.putIfAbsent(home,r) != null)
                throw new IllegalArgumentException("Invalid recruitment ownership");
        }
        for (int n = count(in); n > 0; n--) {
            Region home = region(in); double fraction = in.readDouble(); Settlement s = settlements.get(home);
            if (s == null || s.destroyed() || !Double.isFinite(fraction) || fraction <= 0 || fraction >= 1
                    || damageFractions.putIfAbsent(home,fraction) != null)
                throw new IllegalArgumentException("Invalid fractional core damage");
        }
    }
    private static int distance(Region a, Region b) { return Math.abs(a.x()-b.x()) + Math.abs(a.z()-b.z()); }
    private static Colony colony(MonsterSocietyState state,Region home) { return state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing campaign home")); }
    private static int count(DataInputStream in) throws IOException { int count = in.readInt(); if (count < 0 || count > MAX_COLONIES) throw new IllegalArgumentException("Invalid campaign count"); return count; }
    private static void region(DataOutputStream out,Region r) throws IOException { out.writeInt(r.x()); out.writeInt(r.z()); }
    private static Region region(DataInputStream in) throws IOException { return new Region(in.readInt(),in.readInt()); }
    private static void uuid(DataOutputStream out,UUID id) throws IOException { out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits()); }
    private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(),in.readLong()); }
}
