package com.huntersandgates.monster;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.huntersandgates.monster.MonsterSocietyState.Colony;
import com.huntersandgates.monster.MonsterSocietyState.Region;
import com.huntersandgates.monster.MonsterSocietyState.Species;

/** Bounded provenance and crisis history. Every origin is an observed native gate escape.
 * Absence, unloading and a successful raid are never evidence that a territory is empty. */
public final class MonsterDisasters {
    public static final int MAX_INCIDENTS = 128, MAX_MEMBERS = 2048, MAX_MEMBERS_PER_INCIDENT = 128;
    public static final int MAX_EVENTS = 24, MAX_RESPONDERS = 32, MAX_LOSSES = 2048;
    public static final int ESTABLISHMENT_DAYS = 2, RECOVERY_DAYS = 3;
    public enum Phase { BREACH, INFESTATION, EVACUATION, DISASTER, CONTAINMENT, RECLAMATION, RECOVERY, RESOLVED }
    public enum MemberStatus { TRACKED, TRANSFERRED, DEAD }
    public enum EventKind { ESCAPE, ESTABLISHED, DETECTED, RESPONSE, LOSS, EXPANSION, ESCALATION, CONTAINED,
        BREAKOUT, RECLAIMED, RECOVERY, RECOVERED }
    public record BlockAnchor(int x, int y, int z) {
        public BlockAnchor {
            if (Math.abs((long)x) > 30_000_000 || Math.abs((long)z) > 30_000_000 || y < -2048 || y > 2048)
                throw new IllegalArgumentException("Invalid outbreak position");
        }
        public Region region() { return Region.atBlock(x,z); }
    }
    /** Native attributes observed during actual transfer, averaged per species; gate grade is not a new power curve. */
    public record CombatProfile(double health, double damage, double speed, double armor) {
        public CombatProfile {
            if (!Double.isFinite(health) || !Double.isFinite(damage) || !Double.isFinite(speed) || !Double.isFinite(armor)
                    || health < 1 || health > 1_000_000 || damage < 0 || damage > 1_000_000
                    || speed < .01 || speed > 2 || armor < 0 || armor > 1000) throw new IllegalArgumentException("Invalid native combat sample");
        }
    }
    private record CombatSamples(int count, double health, double damage, double speed, double armor) {
        CombatSamples add(CombatProfile next) { return new CombatSamples(count+1,health+next.health,damage+next.damage,speed+next.speed,armor+next.armor); }
        CombatProfile average() { return new CombatProfile(health/count,damage/count,speed/count,armor/count); }
    }
    public record Member(UUID id, Species species, long observedDay, MemberStatus status, Region home) {
        public Member {
            Objects.requireNonNull(id); Objects.requireNonNull(species); Objects.requireNonNull(status);
            if (observedDay < 0 || (status == MemberStatus.TRANSFERRED) != (home != null))
                throw new IllegalArgumentException("Invalid escaped creature");
        }
    }
    public record Event(UUID id, long sequence, long day, EventKind kind, Phase phase, int territoryCount,
                        int population, int confirmedLosses) {}
    public static final class Incident {
        private final UUID id;
        private final int rank;
        private final String name;
        private final BlockAnchor anchor;
        private final long startedDay;
        private long detectedDay = -1, changedDay, lastExpansionDay, clearedDay = -1, sequence, latestExternalDay;
        private Phase phase = Phase.BREACH;
        private int peakPopulation, population, territories, severity = 1, setbacks, civilEpisode;
        private boolean nativeResolved;
        private final NavigableMap<UUID,Member> members = new TreeMap<>();
        private final EnumMap<Species,CombatSamples> combat = new EnumMap<>(Species.class);
        private final NavigableSet<UUID> responders = new TreeSet<>();
        private final NavigableMap<UUID,Long> losses = new TreeMap<>();
        private final ArrayDeque<Event> events = new ArrayDeque<>();
        private Incident(UUID id, int rank, String name, BlockAnchor anchor, long day) {
            this.id = Objects.requireNonNull(id); this.rank = rank; this.name = safeName(name);
            this.anchor = Objects.requireNonNull(anchor); this.startedDay = day;
            this.changedDay = day; this.lastExpansionDay = day; this.latestExternalDay = day;
            if (rank < 0 || rank > 20 || day < 0) throw new IllegalArgumentException("Invalid native outbreak");
        }
        public UUID id() { return id; }
        public int rank() { return rank; }
        public String name() { return name; }
        public BlockAnchor anchor() { return anchor; }
        public long startedDay() { return startedDay; }
        public long detectedDay() { return detectedDay; }
        public long changedDay() { return changedDay; }
        public long latestExternalDay() { return latestExternalDay; }
        public long lastExpansionDay() { return lastExpansionDay; }
        public long clearedDay() { return clearedDay; }
        public Phase phase() { return phase; }
        public int severity() { return severity; }
        public int population() { return population; }
        public int territories() { return territories; }
        public int peakPopulation() { return peakPopulation; }
        public int setbacks() { return setbacks; }
        /** A new civilian incident is needed only after actual clearance, never for a containment setback. */
        public int civilEpisode() { return civilEpisode; }
        public boolean nativeResolved() { return nativeResolved; }
        public boolean detected() { return detectedDay >= 0; }
        public int confirmedLosses() { return losses.size(); }
        /** Exact committed casualty receipt; never inferred from disappearance. */
        public boolean hasConfirmedLoss(UUID creature) { return losses.containsKey(creature); }
        public List<Member> members() { return List.copyOf(members.values()); }
        public List<UUID> responders() { return List.copyOf(responders); }
        public List<Event> events() { return List.copyOf(events); }
        public int tracked() { return (int)members.values().stream().filter(m -> m.status == MemberStatus.TRACKED).count(); }
    }
    private final NavigableMap<UUID,Incident> incidents = new TreeMap<>();
    private final NavigableMap<Region,UUID> links = new TreeMap<>();
    private final Map<Region,Species> regionSpecies = new HashMap<>();
    private final NavigableMap<Region,Long> observedTerritories = new TreeMap<>();
    private long evaluatedDay = -1;
    public List<Incident> incidents() { return List.copyOf(incidents.values()); }
    public Optional<Incident> incident(UUID id) { return Optional.ofNullable(incidents.get(id)); }
    public Optional<Incident> incidentFor(Region home) { UUID id = links.get(home); return id == null ? Optional.empty() : Optional.ofNullable(incidents.get(id)); }
    public Optional<CombatProfile> combatProfile(Region home) {
        return incidentFor(home).map(i -> i.combat.get(regionSpecies.get(home))).map(CombatSamples::average);
    }
    public List<Region> territories(UUID incident) { return links.entrySet().stream().filter(e -> e.getValue().equals(incident)).map(Map.Entry::getKey).toList(); }
    public List<Region> knownTerritories(UUID incident) { return territories(incident).stream().filter(observedTerritories::containsKey).toList(); }
    public boolean observeTerritory(Region home, long day) {
        var i = incidentFor(home).orElse(null); if (i == null || day < i.startedDay) return false;
        boolean changed = witness(i.id,day);
        if (!observedTerritories.containsKey(home)) { observedTerritories.put(home,day); changed = true; }
        return changed;
    }
    public Phase reportedPhase(UUID incident) {
        var i = incidents.get(incident); if (i == null || !i.detected()) return Phase.BREACH;
        if (i.phase == Phase.RECLAMATION || i.phase == Phase.RECOVERY || i.phase == Phase.RESOLVED) return i.phase;
        int known = knownTerritories(incident).size();
        if (i.phase == Phase.CONTAINMENT && (known > 0 || i.confirmedLosses() > 0)) return Phase.CONTAINMENT;
        if (known >= 3 || i.members.size() >= 96) return Phase.DISASTER;
        if (known >= 2 || i.members.size() >= 32) return Phase.EVACUATION;
        return known > 0 ? Phase.INFESTATION : Phase.BREACH;
    }
    public int reportedSeverity(UUID incident) {
        var i = incidents.get(incident); if (i == null) return 1;
        return Math.clamp(1 + (i.rank >= 5 ? 1 : 0) + (i.rank >= 7 ? 1 : 0)
                + (i.members.size() >= 32 ? 1 : 0) + (knownTerritories(incident).size() >= 3 ? 1 : 0)
                + (knownTerritories(incident).size() >= 8 ? 1 : 0),1,6);
    }
    public boolean hasBreach(Region home) { return links.containsKey(home); }
    public Optional<BlockAnchor> anchor(Region home) {
        return incidentFor(home).map(i -> i.anchor.region().equals(home) ? i.anchor
                : new BlockAnchor(home.x() * MonsterSocietyState.REGION_SIZE + 128, i.anchor.y(), home.z() * MonsterSocietyState.REGION_SIZE + 128));
    }
    public boolean transferred(UUID incident, UUID creature) {
        Incident i = incidents.get(incident); Member m = i == null ? null : i.members.get(creature);
        return m != null && m.status == MemberStatus.TRANSFERRED;
    }
    public boolean contains(UUID incident, UUID creature) {
        Incident i = incidents.get(incident); return i != null && i.members.containsKey(creature);
    }
    public boolean observeEscape(UUID incident, UUID creature, Species species, int rank, String name, BlockAnchor anchor, long day) {
        if (incident == null || creature == null || species == null || anchor == null || day < 0 || rank < 0 || rank > 20) return false;
        Incident i = incidents.get(incident);
        if (i != null && (!i.anchor.equals(anchor) || i.rank != rank || day < i.startedDay)) return false;
        if (i != null && i.members.containsKey(creature)) return false;
        // One source UUID is globally owned exactly once, including its historical transfer/death tombstone.
        if (incidents.values().stream().anyMatch(v -> v.members.containsKey(creature))) return false;
        if (incidents.values().stream().mapToInt(v -> v.members.size()).sum() >= MAX_MEMBERS
                || i == null && incidents.size() >= MAX_INCIDENTS
                || i != null && i.members.size() >= MAX_MEMBERS_PER_INCIDENT) return false;
        if (i == null) { i = new Incident(incident,rank,name,anchor,day); incidents.put(incident,i); }
        i.latestExternalDay = Math.max(i.latestExternalDay,day);
        if (i.clearedDay >= 0) i.civilEpisode++;
        i.members.put(creature,new Member(creature,species,day,MemberStatus.TRACKED,null));
        i.nativeResolved = false; i.clearedDay = -1;
        if (i.phase == Phase.RESOLVED || i.phase == Phase.RECOVERY || i.phase == Phase.RECLAMATION) transition(i,Phase.BREACH,day,EventKind.BREAKOUT);
        i.population++; i.peakPopulation = Math.max(i.peakPopulation,i.population);
        emit(i,day,EventKind.ESCAPE); return true;
    }
    /** Called only after the native adapter has verified this exact loaded, alive, idle mob can be retired. */
    public boolean transfer(MonsterSocietyState state, UUID incident, UUID creature, Region home, long day) {
        return transfer(state,incident,creature,home,day,null);
    }
    public boolean transfer(MonsterSocietyState state, UUID incident, UUID creature, Region home, long day, CombatProfile profile) {
        Incident i = incidents.get(incident); Member m = i == null ? null : i.members.get(creature);
        if (m == null || m.status != MemberStatus.TRACKED || day - m.observedDay < ESTABLISHMENT_DAYS) return false;
        UUID prior = links.get(home);
        if (prior != null && !prior.equals(incident) || prior == null && state.colony(home).isPresent()) return false;
        if (!state.admitEscape(home,m.species,day,1)) return false;
        links.put(home,incident); regionSpecies.put(home,m.species);
        if (profile != null) i.combat.put(m.species,i.combat.getOrDefault(m.species,new CombatSamples(0,0,0,0,0)).add(profile));
        i.members.put(creature,new Member(creature,m.species,m.observedDay,MemberStatus.TRANSFERRED,home));
        i.lastExpansionDay = Math.max(i.lastExpansionDay,day); i.latestExternalDay = Math.max(i.latestExternalDay,day);
        emit(i,day,EventKind.ESTABLISHED);
        refresh(state,day); return true;
    }
    /** Death is accepted only from the real entity's completed lethal damage/removal, never from unload. */
    public boolean confirmDeath(UUID incident, UUID creature, long day) {
        Incident i = incidents.get(incident); Member m = i == null ? null : i.members.get(creature);
        if (m == null || m.status != MemberStatus.TRACKED || day < m.observedDay) return false;
        i.latestExternalDay = Math.max(i.latestExternalDay,day);
        i.members.put(creature,new Member(creature,m.species,m.observedDay,MemberStatus.DEAD,null));
        recordLoss(i,creature,day); return true;
    }
    /** First-party representatives already occupy colony slots; this is evidence only, never another debit. */
    public boolean combatLoss(UUID incident, UUID creature, long day) {
        Incident i = incidents.get(incident);
        if (i == null || creature == null || day < i.startedDay || i.members.containsKey(creature)) return false;
        return recordLoss(i,creature,day);
    }
    private boolean recordLoss(Incident i, UUID creature, long day) {
        if (incidents.values().stream().anyMatch(v -> v.losses.containsKey(creature) || v != i && v.members.containsKey(creature))
                || incidents.values().stream().mapToInt(v -> v.losses.size()).sum() >= MAX_LOSSES) return false;
        i.latestExternalDay = Math.max(i.latestExternalDay,day);
        i.losses.put(creature,day); emit(i,day,EventKind.LOSS); return true;
    }
    public boolean witness(UUID incident, long day) {
        Incident i = incidents.get(incident); if (i == null || i.detected() || day < i.startedDay) return false;
        i.latestExternalDay = Math.max(i.latestExternalDay,day); i.detectedDay = day; emit(i,day,EventKind.DETECTED); return true;
    }
    /** Existing native Hunter identities only. This ledger does not create dispatches, injuries or rewards. */
    public boolean response(UUID incident, Collection<UUID> responders, boolean resolved, long day) {
        Incident i = incidents.get(incident); if (i == null || day < i.startedDay || responders == null) return false;
        boolean changed = false;
        for (UUID responder : responders.stream().filter(Objects::nonNull).sorted().toList()) if (i.responders.size() < MAX_RESPONDERS) changed |= i.responders.add(responder);
        if (changed) { witness(incident,day); emit(i,day,EventKind.RESPONSE); }
        // Late witnesses remain useful, but a present-day population check cannot prove an earlier clear.
        if (resolved && !i.nativeResolved && currentSnapshot(i, day)) { i.nativeResolved = true; changed = true; }
        if (changed) i.latestExternalDay = Math.max(i.latestExternalDay,day);
        return changed;
    }
    /** Bind real descendant colonies to their founding incident; debug colonies never acquire a fabricated origin. */
    public void step(MonsterSocietyState state, Colony colony, long day) {
        if (colony == null || links.containsKey(colony.region())) return;
        UUID faction = state.strategy(colony.region()).orElseThrow().faction();
        for (var entry : links.entrySet()) {
            Colony origin = state.colony(entry.getKey()).orElse(null);
            if (origin != null && origin.id().equals(faction)) {
                links.put(colony.region(),entry.getValue()); regionSpecies.put(colony.region(),colony.species());
                Incident i = incidents.get(entry.getValue()); i.lastExpansionDay = Math.max(i.lastExpansionDay,day);
                emit(i,day,EventKind.EXPANSION); return;
            }
        }
    }
    public boolean canResolve(MonsterSocietyState state, UUID incident) {
        Incident i = incidents.get(incident); if (i == null) return true;
        if (i.tracked() > 0) return false;
        for (var entry : links.entrySet()) if (entry.getValue().equals(incident) && state.totalRegionPopulation(entry.getKey()) > 0) return false;
        return true;
    }
    public boolean advance(MonsterSocietyState state, long day) {
        if (day <= evaluatedDay) return false;
        evaluatedDay = day; return refresh(state,day);
    }
    private boolean currentSnapshot(Incident i, long day) {
        return day >= evaluatedDay && day >= i.latestExternalDay && day >= i.lastExpansionDay
                && day >= i.changedDay && day >= i.clearedDay;
    }
    /** Metrics are evaluated from a single committed domain snapshot, never by summing an independent roster. */
    public boolean refresh(MonsterSocietyState state, long day) {
        Map<UUID,int[]> totals = new HashMap<>();
        for (Incident i : incidents.values()) totals.put(i.id,new int[]{i.tracked(),0});
        for (var link : links.entrySet()) {
            int count = state.totalRegionPopulation(link.getKey());
            if (count > 0) { int[] total = totals.get(link.getValue()); total[0] += count; total[1]++; }
        }
        boolean changed = false;
        for (Incident i : incidents.values()) {
            if (!currentSnapshot(i, day)) continue;
            int[] total = totals.get(i.id);
            int oldPop = i.population, oldTerritories = i.territories, oldSeverity = i.severity;
            i.population = total[0]; i.territories = total[1]; i.peakPopulation = Math.max(i.peakPopulation,i.population);
            i.severity = Math.clamp(1 + (i.rank >= 5 ? 1 : 0) + (i.rank >= 7 ? 1 : 0)
                    + (i.population >= 32 ? 1 : 0) + (i.territories >= 3 || i.population >= 96 ? 1 : 0)
                    + (i.territories >= 8 || i.population >= 512 ? 1 : 0),1,6);
            changed |= oldPop != i.population || oldTerritories != i.territories || oldSeverity != i.severity;
            Phase next;
            if (i.population == 0) {
                if (i.clearedDay < 0) { i.clearedDay = day; changed = true; }
                next = !i.nativeResolved ? Phase.RECLAMATION
                        : day - i.clearedDay >= RECOVERY_DAYS ? Phase.RESOLVED : Phase.RECOVERY;
            } else {
                if (i.clearedDay >= 0 || i.nativeResolved) changed = true;
                i.clearedDay = -1; i.nativeResolved = false;
                boolean sustained = day - i.lastExpansionDay >= 3 && i.confirmedLosses() > 0
                        && !i.responders.isEmpty() && i.population * 4L <= i.peakPopulation * 3L;
                if (sustained) next = Phase.CONTAINMENT;
                else if (i.territories >= 3 || i.population >= 96 && day - i.startedDay >= 7) next = Phase.DISASTER;
                else if (i.territories >= 2 || i.population >= 32) next = Phase.EVACUATION;
                else if (i.territories > 0) next = Phase.INFESTATION;
                else next = Phase.BREACH;
            }
            if (next != i.phase) {
                EventKind kind = switch (next) {
                    case CONTAINMENT -> EventKind.CONTAINED; case RECLAMATION -> EventKind.RECLAIMED;
                    case RECOVERY -> EventKind.RECOVERY; case RESOLVED -> EventKind.RECOVERED;
                    default -> i.phase == Phase.CONTAINMENT || i.phase == Phase.RECOVERY || i.phase == Phase.RESOLVED ? EventKind.BREAKOUT : EventKind.ESCALATION;
                };
                if (kind == EventKind.BREAKOUT) i.setbacks = Math.min(Integer.MAX_VALUE,i.setbacks + 1);
                transition(i,next,day,kind); changed = true;
            }
        }
        return changed;
    }
    private static void transition(Incident i, Phase phase, long day, EventKind kind) { i.phase = phase; i.changedDay = day; emit(i,day,kind); }
    private static void emit(Incident i, long day, EventKind kind) {
        if (i.sequence == Long.MAX_VALUE) return;
        long sequence = ++i.sequence;
        UUID id = UUID.nameUUIDFromBytes(("hg-crisis-event-1:" + i.id + ":" + sequence).getBytes(StandardCharsets.UTF_8));
        i.events.addLast(new Event(id,sequence,day,kind,i.phase,i.territories,i.population,i.confirmedLosses()));
        while (i.events.size() > MAX_EVENTS) i.events.removeFirst();
    }
    private static String safeName(String name) {
        if (name == null || name.isBlank()) return "Unidentified gate";
        String safe = name.codePoints().filter(c -> !Character.isISOControl(c) && c != 0x00a7).limit(64)
                .collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString().strip();
        return safe.isEmpty() ? "Unidentified gate" : safe;
    }
    public void write(DataOutputStream out) throws IOException {
        out.writeLong(evaluatedDay); out.writeInt(incidents.size());
        for (Incident i : incidents.values()) {
            uuid(out,i.id); out.writeInt(i.rank); out.writeUTF(i.name); out.writeInt(i.anchor.x); out.writeInt(i.anchor.y); out.writeInt(i.anchor.z);
            out.writeLong(i.startedDay); out.writeLong(i.detectedDay); out.writeLong(i.changedDay); out.writeLong(i.lastExpansionDay); out.writeLong(i.clearedDay);
            out.writeLong(i.sequence); out.writeLong(i.latestExternalDay); out.writeInt(i.phase.ordinal()); out.writeInt(i.peakPopulation); out.writeInt(i.population); out.writeInt(i.territories); out.writeInt(i.severity); out.writeInt(i.setbacks); out.writeInt(i.civilEpisode); out.writeBoolean(i.nativeResolved);
            out.writeInt(i.members.size());
            for (Member m : i.members.values()) { uuid(out,m.id); out.writeInt(m.species.ordinal()); out.writeLong(m.observedDay); out.writeInt(m.status.ordinal()); if (m.home != null) region(out,m.home); }
            out.writeInt(i.combat.size());
            for (var entry : i.combat.entrySet()) {
                out.writeInt(entry.getKey().ordinal()); CombatSamples sample = entry.getValue(); out.writeInt(sample.count);
                out.writeDouble(sample.health); out.writeDouble(sample.damage); out.writeDouble(sample.speed); out.writeDouble(sample.armor);
            }
            out.writeInt(i.responders.size()); for (UUID responder : i.responders) uuid(out,responder);
            out.writeInt(i.losses.size()); for (var loss : i.losses.entrySet()) { uuid(out,loss.getKey()); out.writeLong(loss.getValue()); }
            out.writeInt(i.events.size());
            for (Event e : i.events) { uuid(out,e.id); out.writeLong(e.sequence); out.writeLong(e.day); out.writeInt(e.kind.ordinal()); out.writeInt(e.phase.ordinal()); out.writeInt(e.territoryCount); out.writeInt(e.population); out.writeInt(e.confirmedLosses); }
        }
        out.writeInt(links.size()); for (var link : links.entrySet()) { region(out,link.getKey()); uuid(out,link.getValue()); }
        out.writeInt(observedTerritories.size()); for (var seen : observedTerritories.entrySet()) { region(out,seen.getKey()); out.writeLong(seen.getValue()); }
    }
    public static MonsterDisasters read(DataInputStream in, MonsterSocietyState state) throws IOException {
        MonsterDisasters result = new MonsterDisasters(); result.evaluatedDay = in.readLong();
        if (result.evaluatedDay < -1 || result.evaluatedDay > state.completedDay()) throw new IllegalArgumentException("Invalid disaster clock");
        int count = count(in,MAX_INCIDENTS), members = 0, losses = 0;
        Set<UUID> creatureIds = new HashSet<>(), lossIds = new HashSet<>();
        for (int n = 0; n < count; n++) {
            UUID id = uuid(in); int rank = in.readInt(); String name = in.readUTF();
            Incident i = new Incident(id,rank,name,new BlockAnchor(in.readInt(),in.readInt(),in.readInt()),in.readLong());
            if (!i.name.equals(name)) throw new IllegalArgumentException("Invalid disaster name");
            i.detectedDay = in.readLong(); i.changedDay = in.readLong(); i.lastExpansionDay = in.readLong(); i.clearedDay = in.readLong();
            i.sequence = in.readLong(); i.latestExternalDay = in.readLong(); i.phase = value(Phase.values(),in.readInt()); i.peakPopulation = in.readInt(); i.population = in.readInt(); i.territories = in.readInt(); i.severity = in.readInt(); i.setbacks = in.readInt(); i.civilEpisode = in.readInt(); i.nativeResolved = in.readBoolean();
            if (i.detectedDay != -1 && i.detectedDay < i.startedDay || i.changedDay < i.startedDay || i.lastExpansionDay < i.startedDay
                    || i.clearedDay != -1 && i.clearedDay < i.startedDay || i.sequence < 1 || i.latestExternalDay < i.startedDay || i.population < 0 || i.peakPopulation < i.population
                    || i.peakPopulation > 300_000 || i.territories < 0 || i.territories > MonsterSocietyState.MAX_COLONIES || i.severity < 1 || i.severity > 6 || i.setbacks < 0
                    || i.phase == Phase.RESOLVED && (!i.nativeResolved || i.clearedDay < 0 || i.population != 0))
                throw new IllegalArgumentException("Invalid disaster history");
            int memberCount = count(in,MAX_MEMBERS_PER_INCIDENT); members += memberCount;
            if (memberCount == 0 || members > MAX_MEMBERS || i.civilEpisode < 0 || i.civilEpisode >= memberCount)
                throw new IllegalArgumentException("Invalid outbreak member capacity or civil episode");
            for (int k = 0; k < memberCount; k++) {
                UUID creature = uuid(in); Species species = value(Species.values(),in.readInt()); long day = in.readLong(); MemberStatus status = value(MemberStatus.values(),in.readInt());
                Member m = new Member(creature,species,day,status,status == MemberStatus.TRANSFERRED ? region(in) : null);
                if (day < i.startedDay || !creatureIds.add(creature) || i.members.put(creature,m) != null) throw new IllegalArgumentException("Duplicate or invalid escaped creature");
            }
            for (int k = count(in,Species.values().length); k > 0; k--) {
                Species species = value(Species.values(),in.readInt());
                CombatSamples sample = new CombatSamples(in.readInt(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                if (sample.count < 1 || sample.count > i.members.values().stream().filter(m -> m.species == species && m.status == MemberStatus.TRANSFERRED).count()
                        || i.combat.put(species,sample) != null) throw new IllegalArgumentException("Unowned native combat sample");
                sample.average(); // validate finite, bounded actual attributes
            }
            for (int k = count(in,MAX_RESPONDERS); k > 0; k--) if (!i.responders.add(uuid(in))) throw new IllegalArgumentException("Duplicate native responder");
            int lost = count(in,MAX_LOSSES); losses += lost; if (losses > MAX_LOSSES) throw new IllegalArgumentException("Outbreak loss history exceeds cap");
            for (int k = 0; k < lost; k++) { UUID creature = uuid(in); long day = in.readLong(); if (day < i.startedDay || !lossIds.add(creature) || i.losses.put(creature,day) != null) throw new IllegalArgumentException("Invalid confirmed loss"); }
            long sequence = 0, day = -1;
            for (int k = count(in,MAX_EVENTS); k > 0; k--) {
                Event e = new Event(uuid(in),in.readLong(),in.readLong(),value(EventKind.values(),in.readInt()),value(Phase.values(),in.readInt()),in.readInt(),in.readInt(),in.readInt());
                UUID expected = UUID.nameUUIDFromBytes(("hg-crisis-event-1:" + i.id + ":" + e.sequence).getBytes(StandardCharsets.UTF_8));
                if (!expected.equals(e.id) || e.sequence <= sequence || e.sequence > i.sequence || e.day < i.startedDay
                        || e.territoryCount < 0 || e.territoryCount > MonsterSocietyState.MAX_COLONIES || e.population < 0 || e.population > 300_000 || e.confirmedLosses < 0 || e.confirmedLosses > MAX_LOSSES)
                    throw new IllegalArgumentException("Invalid outbreak event");
                i.events.add(e); sequence = e.sequence; day = e.day;
            }
            if (i.events.isEmpty() || sequence != i.sequence || result.incidents.put(id,i) != null) throw new IllegalArgumentException("Invalid outbreak event tail");
        }
        for (int k = count(in,MonsterSocietyState.MAX_COLONIES); k > 0; k--) {
            Region home = region(in); UUID incident = uuid(in);
            if (!result.incidents.containsKey(incident) || state.colony(home).isEmpty() || result.links.put(home,incident) != null) throw new IllegalArgumentException("Invalid outbreak territory");
            result.regionSpecies.put(home,state.colony(home).orElseThrow().species());
        }
        for (int k = count(in,MonsterSocietyState.MAX_COLONIES); k > 0; k--) {
            Region home = region(in); long observed = in.readLong(); var owner = result.incidentFor(home).orElse(null);
            if (owner == null || observed < owner.startedDay || !owner.detected() || result.observedTerritories.put(home,observed) != null)
                throw new IllegalArgumentException("Invalid witnessed territory");
        }
        for (var link : result.links.entrySet()) {
            UUID faction = state.strategy(link.getKey()).orElseThrow().faction();
            Incident owner = result.incidents.get(link.getValue());
            boolean grounded = owner.members.values().stream().filter(m -> m.status == MemberStatus.TRANSFERRED)
                    .anyMatch(m -> state.colony(m.home).filter(c -> c.id().equals(faction)).isPresent());
            if (!grounded) throw new IllegalArgumentException("Outbreak territory lacks a transferred founder");
        }
        for (Incident i : result.incidents.values()) for (Member m : i.members.values()) {
            if (m.status == MemberStatus.TRANSFERRED && (!i.id.equals(result.links.get(m.home)) || state.colony(m.home).orElseThrow().species() != m.species))
                throw new IllegalArgumentException("Unowned escaped creature transfer");
            if (m.status != MemberStatus.DEAD && lossIds.contains(m.id)) throw new IllegalArgumentException("Living source has contradictory death record");
            if (m.status == MemberStatus.DEAD && !i.losses.containsKey(m.id) && losses < MAX_LOSSES) throw new IllegalArgumentException("Missing escaped creature death evidence");
        }
        return result;
    }
    private static int count(DataInputStream in, int max) throws IOException { int value = in.readInt(); if (value < 0 || value > max) throw new IllegalArgumentException("Disaster collection exceeds bound"); return value; }
    private static <T> T value(T[] values, int ordinal) { if (ordinal < 0 || ordinal >= values.length) throw new IllegalArgumentException("Unknown disaster value"); return values[ordinal]; }
    private static void uuid(DataOutputStream out, UUID id) throws IOException { out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits()); }
    private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(),in.readLong()); }
    private static void region(DataOutputStream out, Region home) throws IOException { out.writeInt(home.x()); out.writeInt(home.z()); }
    private static Region region(DataInputStream in) throws IOException { return new Region(in.readInt(),in.readInt()); }
}
