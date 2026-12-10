package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Bounded abstract scouting and allied reinforcement. The home roster excludes traveling guards. */
public final class MonsterExpeditions {
    public static final int MEMBERS = 2, RAID_MEMBERS = 4;
    public enum Kind { SCOUT, REINFORCE, RAID }
    public enum Status { OUTBOUND, RETURNING, SCOUTED, REINFORCED, ABORTED, DISPERSED, ENGAGING, RAIDED, OCCUPYING, WITHDRAWING }
    public enum RaidOutcome { NONE, CANCELLED, REPELLED, DISRUPTED, CONQUERED }
    public enum Observation { UNKNOWN, EMPTY, EXTINCT, ALLY, RIVAL }
    public record Mission(UUID id, Region target, Kind kind, Status status, long departed, long due,
                          Observation observation, long observedDay, long intelDay,
                          RaidOutcome raidOutcome, int attackerLosses, int defenderLosses, int stockDisrupted,
                          long departureElapsedTick) {
        public Mission(UUID id,Region target,Kind kind,Status status,long departed,long due,Observation observation,
                long observedDay,long intelDay,RaidOutcome raidOutcome,int attackerLosses,int defenderLosses,int stockDisrupted) {
            this(id,target,kind,status,departed,due,observation,observedDay,intelDay,raidOutcome,attackerLosses,defenderLosses,stockDisrupted,-1);
        }
        public Mission(UUID id, Region target, Kind kind, Status status, long departed, long due,
                       Observation observation, long observedDay) {
            this(id, target, kind, status, departed, due, observation, observedDay, -1, RaidOutcome.NONE, 0, 0, 0);
        }
        public Mission {
            Objects.requireNonNull(id); Objects.requireNonNull(target); Objects.requireNonNull(kind);
            Objects.requireNonNull(status); Objects.requireNonNull(observation); Objects.requireNonNull(raidOutcome);
            if (attackerLosses < 0 || attackerLosses > 2 || defenderLosses < 0 || defenderLosses > 2
                    || attackerLosses + defenderLosses > 3 || stockDisrupted < 0 || stockDisrupted > 6
                    || (kind != Kind.RAID && (intelDay != -1 || raidOutcome != RaidOutcome.NONE))
                    || (kind == Kind.RAID && (intelDay < 0 || intelDay >= departed || departed - intelDay > 28))
                    || ((raidOutcome == RaidOutcome.NONE || raidOutcome == RaidOutcome.CANCELLED)
                        && (attackerLosses != 0 || defenderLosses != 0 || stockDisrupted != 0))
                    || (raidOutcome != RaidOutcome.DISRUPTED && raidOutcome != RaidOutcome.CONQUERED && stockDisrupted != 0)
                    || ((raidOutcome == RaidOutcome.DISRUPTED || raidOutcome == RaidOutcome.REPELLED || raidOutcome == RaidOutcome.CONQUERED) && observation != Observation.RIVAL))
                throw new IllegalArgumentException("Invalid raid outcome");
            if (departureElapsedTick < -1 || departed < 0 || due <= departed || (observation == Observation.UNKNOWN) != (observedDay == -1)
                    || (observedDay != -1 && (observedDay <= departed || observedDay > due)))
                throw new IllegalArgumentException("Invalid expedition chronology");
        }
        public boolean active() { return status == Status.OUTBOUND || status == Status.RETURNING || status == Status.ENGAGING || status == Status.OCCUPYING || status == Status.WITHDRAWING; }
        public int survivors() { return (kind == Kind.RAID ? RAID_MEMBERS : MEMBERS) - attackerLosses; }
        Mission transition(Status next, long nextDue, Observation seen, long seenDay) {
            return new Mission(id, target, kind, next, departed, nextDue, seen, seenDay,
                    intelDay, raidOutcome, attackerLosses, defenderLosses, stockDisrupted,departureElapsedTick);
        }
        Mission departedAt(long tick) {
            return new Mission(id,target,kind,status,departed,due,observation,observedDay,intelDay,raidOutcome,
                    attackerLosses,defenderLosses,stockDisrupted,tick);
        }
    }
    private final NavigableMap<Region, Mission> missions = new TreeMap<>();
    private final NavigableMap<Region, Mission> lastRaids = new TreeMap<>();
    public Optional<Mission> lastRaid(Region home) { return Optional.ofNullable(lastRaids.get(home)); }
    public Optional<Mission> mission(Region home) { return Optional.ofNullable(missions.get(home)); }
    public Optional<Region> occupier(Region target) {
        for (Region home : candidates(target,1)) {
            Mission m = missions.get(home);
            if (m != null && m.status() == Status.OCCUPYING && m.target().equals(target)) return Optional.of(home);
        }
        return Optional.empty();
    }
    public int away(Region home) { Mission m = missions.get(home); return m != null && m.active() ? m.survivors() : 0; }
    public int traveling() { return missions.values().stream().filter(Mission::active).mapToInt(Mission::survivors).sum(); }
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
        return state.controller(home).equals(state.controller(target)) ? Observation.ALLY : Observation.RIVAL;
    }
    private boolean needsAid(MonsterSocietyState state, Region home, Region target, long day) {
        var c = state.colony(target).orElse(null);
        if (c == null || c.founded() >= day || c.extinct() || state.occupied(home) || state.occupied(target) || observe(state, home, target, day) != Observation.ALLY) return false;
        int alert = state.strategy(target).orElseThrow().alert();
        return c.population() + state.reservedGuardSlots(target) + MEMBERS <= c.species().capacity
                && (c.guards() < Math.max(3, c.population() / 6) || (alert >= 35 && c.guards() < c.population() / 3));
    }
    static boolean raidHostile(MonsterSocietyState state, Colony home, Colony target) {
        var own = state.strategy(home.region()).orElseThrow();
        var other = state.strategy(target.region()).orElseThrow();
        if (state.occupied(home.region()) || state.occupied(target.region()) || own.faction().equals(other.faction())) return false;
        if (MonsterDiplomacy.negotiable(home.species(), target.species()))
            return state.relation(own.faction(), other.faction()).map(r -> r.stance() == MonsterDiplomacy.Stance.HOSTILE).orElse(false);
        return home.species() != target.species() && (inherentlyHostile(home.species(), target.species()) || other.faction().equals(own.lastRival()));
    }
    /** A raid may wait for a later-coordinate target to finish its own ecology. Only adjacent origins can be pending. */
    void resolveIncoming(MonsterSocietyState state, Region target, long day) {
        for (Region home : candidates(target, 2)) {
            Mission mission = missions.get(home);
            if (mission != null && mission.status() == Status.ENGAGING && mission.target().equals(target) && mission.due() == day)
                resolveRaid(state, home, mission, day);
            // A later-coordinate recipient commits after the sender delivered its actual guards.
            // The existing completed mission is the persisted pending-delivery receipt; no new queue is needed.
            if (mission != null && mission.kind()==Kind.REINFORCE && mission.status()==Status.REINFORCED
                    && mission.target().equals(target) && mission.observedDay()==day)
                state.deliverReinforcementKnowledge(home,target,day,mission.departed(),mission.departureElapsedTick());
        }
    }
    private void resolveRaid(MonsterSocietyState state, Region home, Mission m, long day) {
        Colony source = state.colony(home).orElseThrow();
        Colony target = state.colony(m.target()).orElse(null);
        Observation seen = observe(state, home, m.target(), day);
        RaidOutcome result = RaidOutcome.CANCELLED;
        int attackLost = 0, defenseLost = 0, disrupted = 0;
        if (!source.extinct() && target != null && !target.extinct() && target.founded() < day
                && seen == Observation.RIVAL && raidHostile(state, source, target)) {
            if (source.lastDay() != day || target.lastDay() != day) throw new IllegalStateException("Raid requires both committed daily rosters");
            // Three bounded tactical exchanges: defenders have local terrain, specialization and alert advantages.
            for (int round = 0; round < 3 && attackLost < 2 && defenseLost < 2; round++) {
                target = state.colony(m.target()).orElseThrow();
                if (target.guards() == 0) break;
                var roles = state.castes(m.target());
                int attack = (RAID_MEMBERS - attackLost) * 4 + source.stage();
                int defense = target.guards() * 3 + roles.defenders() + roles.exceptional() * 3
                        + target.stage() + state.strategy(m.target()).orElseThrow().alert() / 20
                        + state.suitability(m.target(), target.species()) / 50;
                long salt = (round + 1L) * 0x9E3779B97F4A7C15L;
                int roll = Math.floorMod(Long.hashCode(state.seed() ^ m.id().getLeastSignificantBits() ^ day ^ salt), attack + defense);
                if (roll < attack) {
                    state.raidGuardLoss(m.target(), day, new UUID(m.id().getMostSignificantBits(), m.id().getLeastSignificantBits() ^ salt));
                    state.campaigns().casualties(state,home,1); defenseLost++;
                } else { state.campaigns().casualties(state,m.target(),1); attackLost++; }
            }
            target = state.colony(m.target()).orElseThrow();
            result = attackLost < 2 && (target.guards() == 0 || defenseLost == 2) ? RaidOutcome.DISRUPTED : RaidOutcome.REPELLED;
            if (result == RaidOutcome.DISRUPTED) {
                disrupted = state.raidDisruptStock(m.target(), 6);
                if (target.guards() == 0 && state.presence(m.target()).isEmpty()
                        && !state.occupied(m.target()) && !state.occupied(home)) {
                    result = RaidOutcome.CONQUERED;
                    state.campaigns().victory(home);
                }
            }
            state.raidAlert(home, 12 + attackLost * 8);
            state.raidAlert(m.target(), 24 + defenseLost * 8);
        }
        missions.put(home, new Mission(m.id(), m.target(), Kind.RAID, result == RaidOutcome.CONQUERED ? Status.OCCUPYING : Status.RETURNING, m.departed(), day + 1,
                seen, day, m.intelDay(), result, attackLost, defenseLost, disrupted,m.departureElapsedTick()));
    }
    /** Called once, after this home's daily ecology update. Delivery uses current committed target state. */
    void tick(MonsterSocietyState state, Region home, long day) {
        Colony c = state.colony(home).orElseThrow();
        Mission m = missions.get(home);
        if (m != null && m.active()) {
            if (day < m.due()) return;
            int distance = distance(home, m.target());
            if (m.status() == Status.OCCUPYING) {
                Colony occupied = state.colony(m.target()).orElseThrow();
                // A real garrison stays committed. No offscreen instant return or duplicate home defenders.
                if (c.extinct() || occupied.extinct() || state.occupied(home) || c.stock() < c.population() + m.survivors()
                        || occupied.guards() >= m.survivors() * 2 || state.campaigns().ruined(home)) {
                    missions.put(home,m.transition(Status.WITHDRAWING,day + distance,m.observation(),m.observedDay()));
                } else {
                    state.adjustExpeditionRoster(home,0,-m.survivors());
                    c = state.colony(home).orElseThrow();
                    // Tribute transfers only compatible surplus after local feeding.
                    if (resource(c.species()) == resource(occupied.species())) {
                        int tribute = Math.min(4,Math.min(Math.max(0,occupied.stock()-occupied.population()*2),c.species().stockCapacity()-c.stock()));
                        if (tribute > 0) {
                            state.adjustExpeditionRoster(m.target(),0,-tribute); state.adjustExpeditionRoster(home,0,tribute);
                        }
                    }
                    missions.put(home,m.transition(Status.OCCUPYING,day + 1,m.observation(),m.observedDay()));
                }
                return;
            }
            if (m.status() == Status.OUTBOUND) {
                if (m.kind() == Kind.RAID) {
                    Colony target = state.colony(m.target()).orElse(null);
                    if (target != null && target.lastDay() < day && target.founded() < day) {
                        missions.put(home, m.transition(Status.ENGAGING, day, Observation.UNKNOWN, -1));
                    } else resolveRaid(state, home, m, day);
                    return;
                }
                Observation sighting = observe(state, home, m.target(), day);
                if (m.kind() == Kind.REINFORCE && needsAid(state, home, m.target(), day)) {
                    state.adjustExpeditionRoster(m.target(), MEMBERS, 0);
                    state.deliverReinforcementKnowledge(home,m.target(),day,m.departed(),m.departureElapsedTick());
                    missions.put(home, new Mission(m.id(), m.target(), m.kind(), Status.REINFORCED, m.departed(), day, sighting, day).departedAt(m.departureElapsedTick()));
                } else {
                    missions.put(home, new Mission(m.id(), m.target(), m.kind(), Status.RETURNING, m.departed(), day + distance, sighting, day).departedAt(m.departureElapsedTick()));
                }
            } else if (m.status() == Status.RETURNING || m.status() == Status.WITHDRAWING) {
                Status result;
                if (c.extinct()) { state.recordDispersal(home,m.survivors(),day); result = Status.DISPERSED; }
                else {
                    state.adjustExpeditionRoster(home, m.survivors(), 0);
                    result = switch (m.kind()) { case SCOUT -> Status.SCOUTED; case REINFORCE -> Status.ABORTED;
                        case RAID -> m.raidOutcome() == RaidOutcome.CANCELLED ? Status.ABORTED : Status.RAIDED; };
                }
                Mission completed = m.transition(result, day, m.observation(), m.observedDay());
                missions.put(home, completed);
                if (m.kind() == Kind.RAID) lastRaids.put(home, completed);
                state.debriefExpedition(home,completed,day);
            } else throw new IllegalStateException("Unresolved raid from earlier day");
            return;
        }
        // One small group at a time; leave the champion and a home defense reserve behind.
        if (state.occupied(home) || state.campaigns().ruined(home) || day % 14 != 3 || day > Long.MAX_VALUE - 4 || c.extinct() || c.stage() < 2 || day - c.founded() < 28
                || c.guards() - state.castes(home).exceptional() < 6 || state.strategy(home).orElseThrow().alert() >= 50
                || state.preparingDefense(home,day)) return;
        Region target = null; Kind kind = Kind.REINFORCE;
        for (Region candidate : candidates(home, 2)) {
            if (needsAid(state, home, candidate, day)) { target = candidate; break; }
        }
        long intelDay = -1;
        if (target == null && c.stage() >= 3 && c.guards() - state.castes(home).exceptional() >= 12
                && m != null && m.kind() == Kind.SCOUT && m.status() == Status.SCOUTED
                && m.observation() == Observation.RIVAL && day - m.observedDay() <= 28) {
            Colony rival = state.colony(m.target()).orElse(null);
            if (rival != null && rival.founded() <= m.observedDay() && raidHostile(state, c, rival)
                    && !state.cautiousExpedition(home,m.target(),day)) {
                target = m.target(); kind = Kind.RAID; intelDay = m.observedDay();
            }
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
        int members = kind == Kind.RAID ? RAID_MEMBERS : MEMBERS;
        int distance = distance(home, target), cost = members * 2 * distance;
        if (c.stock() < c.population() * 2 + cost) return;
        state.adjustExpeditionRoster(home, -members, -cost);
        missions.put(home, new Mission(id(c, target, kind, day), target, kind, Status.OUTBOUND, day, day + distance,
                Observation.UNKNOWN, -1, intelDay, RaidOutcome.NONE, 0, 0, 0,state.intelligenceElapsedTick(day)));
    }
    /** Latest observation is deliberately not omniscient or permanent. */
    boolean recentlyScoutedEmpty(Region home, Region target, long day) {
        Mission m = missions.get(home);
        return m != null && m.kind() == Kind.SCOUT && m.status() == Status.SCOUTED && m.target().equals(target)
                && m.observation() == Observation.EMPTY && day - m.observedDay() <= 14;
    }
    void write(DataOutputStream out) throws IOException {
        writeRecords(out, missions);
        writeRecords(out, lastRaids);
    }
    private static void writeRecords(DataOutputStream out, NavigableMap<Region, Mission> records) throws IOException {
        out.writeInt(records.size());
        for (var entry : records.entrySet()) {
            Region home = entry.getKey(); Mission m = entry.getValue();
            out.writeInt(home.x()); out.writeInt(home.z());
            out.writeInt(m.target().x()); out.writeInt(m.target().z());
            out.writeLong(m.id().getMostSignificantBits()); out.writeLong(m.id().getLeastSignificantBits());
            out.writeUTF(m.kind().name()); out.writeUTF(m.status().name());
            out.writeLong(m.departed()); out.writeLong(m.due()); out.writeUTF(m.observation().name()); out.writeLong(m.observedDay());
            out.writeLong(m.intelDay()); out.writeUTF(m.raidOutcome().name()); out.writeByte(m.attackerLosses());
            out.writeByte(m.defenderLosses()); out.writeByte(m.stockDisrupted());
            out.writeLong(m.departureElapsedTick());
        }
    }
    void read(DataInputStream in, MonsterSocietyState state, int schema) throws IOException {
        readRecords(in, state, schema, missions, false);
        if (schema >= 6) readRecords(in, state, schema, lastRaids, true);
        for (var entry : lastRaids.entrySet()) {
            Mission latest = missions.get(entry.getKey()), report = entry.getValue();
            if (latest == null || (!latest.equals(report) && report.due() >= latest.departed()))
                throw new IllegalArgumentException("Invalid raid archive chronology");
        }
        Set<Region> occupied = new HashSet<>();
        for (var entry : missions.entrySet()) {
            Mission m = entry.getValue();
            if (m.status() == Status.OCCUPYING && !occupied.add(m.target())) throw new IllegalArgumentException("Duplicate occupation");
            if (m.kind() == Kind.RAID && !m.active() && !m.equals(lastRaids.get(entry.getKey())))
                throw new IllegalArgumentException("Completed raid is missing its report");
        }
    }
    private static void readRecords(DataInputStream in, MonsterSocietyState state, int schema,
                                    NavigableMap<Region, Mission> records, boolean archive) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_COLONIES) throw new IllegalArgumentException("Invalid expedition count");
        for (int i = 0; i < count; i++) {
            Region home = new Region(in.readInt(), in.readInt()); Region target = new Region(in.readInt(), in.readInt());
            UUID uuid = new UUID(in.readLong(), in.readLong());
            Kind kind = Kind.valueOf(in.readUTF()); Status status = Status.valueOf(in.readUTF());
            long departed = in.readLong(), due = in.readLong(); Observation observation = Observation.valueOf(in.readUTF());
            long observedDay = in.readLong();
            Mission m = schema >= 6 ? new Mission(uuid, target, kind, status, departed, due, observation, observedDay,
                    in.readLong(), RaidOutcome.valueOf(in.readUTF()), in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte())
                    : new Mission(uuid, target, kind, status, departed, due, observation, observedDay);
            // Legacy mission receipts used the original day-start cutoff. Preserve it;
            // new unknown departures remain -1 rather than borrowing today's clock.
            m=m.departedAt(schema>=12?in.readLong():com.huntersandgates.monster.intelligence.group.ColonyIntelligence.dayTick(departed));
            if (schema < 9 && (status == Status.OCCUPYING || status == Status.WITHDRAWING || m.raidOutcome() == RaidOutcome.CONQUERED))
                throw new IllegalArgumentException("Unknown legacy occupation");
            if (schema < 6 && (kind == Kind.RAID || status == Status.ENGAGING || status == Status.RAIDED))
                throw new IllegalArgumentException("Unknown legacy mission");
            Colony c = state.colony(home).orElseThrow(() -> new IllegalArgumentException("Missing expedition home"));
            int d = distance(home, target);
            if (!validRoute(home, target) || (m.kind() != Kind.REINFORCE && d != 1) || !id(c, target, m.kind(), m.departed()).equals(uuid)
                    || m.departed() < c.founded() || m.departed() - c.founded() < 28 || m.departed() % 14 != 3
                    || m.departed() > Long.MAX_VALUE - 4 || m.departed() > c.lastDay() || c.stage() < 2
                    || (m.status() == Status.ENGAGING ? m.due() != c.lastDay() : m.active() ? m.due() <= c.lastDay() : m.due() > c.lastDay())
                    || (m.active() && c.population() + m.survivors() > c.species().capacity))
                throw new IllegalArgumentException("Invalid expedition ownership or timing");
            if (m.kind() == Kind.REINFORCE) {
                Colony destination = state.colony(target).orElseThrow(() -> new IllegalArgumentException("Missing reinforcement destination"));
                if (destination.founded() >= m.departed() || !state.strategy(home).orElseThrow().faction().equals(state.strategy(target).orElseThrow().faction()))
                    throw new IllegalArgumentException("Invalid reinforcement faction");
            }
            if (m.kind() == Kind.RAID) {
                Colony rival = state.colony(target).orElseThrow(() -> new IllegalArgumentException("Missing raid target"));
                if (rival.founded() > m.intelDay() || c.founded() >= m.intelDay() || c.stage() < 3
                        || (schema < 9 && c.species() == rival.species()) || state.strategy(home).orElseThrow().faction().equals(state.strategy(target).orElseThrow().faction()))
                    throw new IllegalArgumentException("Invalid raid intelligence or target");
                if (m.status() == Status.ENGAGING && (rival.lastDay() != m.due() - 1 || target.compareTo(home) <= 0
                        || state.completedDay() != m.due() - 1)) throw new IllegalArgumentException("Invalid pending engagement");
            }
            long arrival = m.departed() + d, returnDay = arrival + d;
            boolean raid = m.kind() == Kind.RAID;
            boolean resolvedRaid = raid && m.raidOutcome() != RaidOutcome.NONE;
            boolean valid = switch (m.status()) {
                case OUTBOUND -> m.due() == arrival && m.observation() == Observation.UNKNOWN && !resolvedRaid;
                case ENGAGING -> raid && m.due() == arrival && m.observation() == Observation.UNKNOWN && !resolvedRaid;
                case OCCUPYING -> raid && m.raidOutcome() == RaidOutcome.CONQUERED && m.due() > arrival && m.observedDay() == arrival;
                case WITHDRAWING -> raid && m.raidOutcome() == RaidOutcome.CONQUERED && m.due() > arrival + 1 && m.observedDay() == arrival;
                case RETURNING -> m.due() == returnDay && m.observedDay() == arrival && (!raid || resolvedRaid);
                case SCOUTED -> m.kind() == Kind.SCOUT && m.due() == returnDay && m.observedDay() == arrival;
                case REINFORCED -> m.kind() == Kind.REINFORCE && m.due() == arrival && m.observedDay() == arrival && m.observation() == Observation.ALLY;
                case ABORTED -> (m.kind() == Kind.REINFORCE || raid && m.raidOutcome() == RaidOutcome.CANCELLED)
                        && m.due() == returnDay && m.observedDay() == arrival;
                case RAIDED -> resolvedRaid && m.raidOutcome() != RaidOutcome.CANCELLED && (m.raidOutcome() == RaidOutcome.CONQUERED ? m.due() > returnDay : m.due() == returnDay) && m.observedDay() == arrival;
                case DISPERSED -> (m.raidOutcome() == RaidOutcome.CONQUERED ? m.due() > returnDay : m.due() == returnDay) && m.observedDay() == arrival && c.extinct() && (!raid || resolvedRaid);
            };
            if (!valid || (archive && (!raid || m.active())) || records.putIfAbsent(home, m) != null)
                throw new IllegalArgumentException("Invalid expedition phase");
        }
    }
}
