package com.huntersandgates.monster.intelligence.group;

import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.*;

/** Bounded communicated knowledge, owned by the existing colony save rather than a second population. */
public final class ColonyIntelligence {
    public static final int MAX_GROUPS = 1024, MAX_FACTS = 6, MAX_RECEIPTS = 16;
    public enum Origin { LIVE_WITNESS, SCOUT_DEBRIEF, RAID_DEBRIEF, BORDER_CONTACT, SHARED_CONTACT, ESCAPE_DEBRIEF }

    /** Independent authoritative clocks: elapsed ticks never inherit the solar/calendar rate. */
    public record Clock(long elapsedTick, long ecologyDay) {
        public Clock {
            if (elapsedTick < 0 || ecologyDay < 0) throw new IllegalArgumentException("Invalid intelligence clock sample");
        }
    }

    /** The witness and original event stay unchanged when a survivor or messenger reports a fact. */
    public record Report(UUID eventId, UUID sourceId, UUID opponentId, String cue,
                         long observedTick, int confidence, boolean harmful) {
        public Report {
            Objects.requireNonNull(eventId); Objects.requireNonNull(sourceId); Objects.requireNonNull(opponentId);
            validateCue(cue);
            if (observedTick < 0 || confidence < 1 || confidence > 100)
                throw new IllegalArgumentException("Invalid colony observation");
        }
        public static Optional<Report> direct(Observation observation) {
            if (observation.opponentId() == null || observation.sense() == Observation.Sense.ALLY_REPORT
                    || !validCue(observation.cue())) return Optional.empty();
            boolean harmful = switch (observation.outcome()) {
                case HIT, FAILED_COUNTER, ALLY_LOST -> true;
                default -> false;
            };
            return Optional.of(new Report(observation.eventId(), observation.sourceId(), observation.opponentId(),
                    observation.cue(), observation.observedTick(), Math.max(1,(int)Math.round(observation.confidence()*100)), harmful));
        }
    }

    public record Knowledge(UUID eventId, UUID sourceId, UUID messengerId, UUID opponentId, String cue,
                            long observedTick, long deliveredDay, long deliveredTick, int confidence, int exposures,
                            int harmfulExposures, boolean lastHarmful, Origin origin) {
        public Knowledge {
            Objects.requireNonNull(eventId); Objects.requireNonNull(sourceId); Objects.requireNonNull(messengerId);
            Objects.requireNonNull(opponentId); Objects.requireNonNull(origin); validateCue(cue);
            if (observedTick < 0 || deliveredDay < 0 || deliveredTick < observedTick
                    || confidence < 1 || confidence > 100 || exposures < 1 || exposures > 255
                    || harmfulExposures < 0 || harmfulExposures > exposures
                    || lastHarmful && harmfulExposures == 0)
                throw new IllegalArgumentException("Invalid group knowledge");
        }
        public Report report() { return new Report(eventId,sourceId,opponentId,cue,observedTick,confidence,lastHarmful); }
    }

    private record Key(UUID opponent, String cue) implements Comparable<Key> {
        @Override public int compareTo(Key other) {
            int first=opponent.compareTo(other.opponent); return first!=0?first:cue.compareTo(other.cue);
        }
    }
    private static final class Group {
        final NavigableMap<Key,Knowledge> facts=new TreeMap<>();
        final LinkedHashMap<UUID,Long> receipts=new LinkedHashMap<>();
        long discardedThrough=-1;
        long checkpointTick=-1;
    }
    private final NavigableMap<UUID,Group> groups=new TreeMap<>();

    /** Callers authenticate the existing witness, operation or real social meeting before recording. */
    public boolean record(UUID colonyId, Report report, UUID messengerId, Origin origin,
                          Clock delivery, IntelligenceSettings settings) {
        Objects.requireNonNull(colonyId); Objects.requireNonNull(report); Objects.requireNonNull(messengerId);
        Objects.requireNonNull(origin); Objects.requireNonNull(settings); Objects.requireNonNull(delivery);
        if (report.observedTick()>delivery.elapsedTick()
                || settings.retention().expired(report.observedTick(),delivery.elapsedTick())) return false;
        Group group=groups.get(colonyId);
        if (group!=null && delivery.elapsedTick()<group.checkpointTick) return false;
        if (group==null) {
            if (groups.size()>=MAX_GROUPS) return false;
            group=new Group(); groups.put(colonyId,group);
        }
        if (report.observedTick()<=group.discardedThrough || group.receipts.containsKey(report.eventId())) return false;
        Key key=new Key(report.opponentId(),report.cue());
        Knowledge previous=group.facts.get(key);
        // A late report may add information, but cannot displace a newer belief or inflate its exposure count.
        if (previous!=null && report.observedTick()<previous.observedTick()) return false;
        if (previous!=null && settings.retention().expired(previous.observedTick(),report.observedTick())) previous=null;
        if (previous==null && group.facts.size()>=MAX_FACTS) {
            var eviction=group.facts.entrySet().stream().min(Comparator
                    .comparingLong((Map.Entry<Key,Knowledge> e)->e.getValue().observedTick())
                    .thenComparing(Map.Entry::getKey)).orElseThrow();
            group.facts.remove(eviction.getKey());
        }
        int exposures=previous==null?1:Math.min(255,previous.exposures()+1);
        int harms=previous==null?(report.harmful()?1:0):Math.min(exposures,previous.harmfulExposures()+(report.harmful()?1:0));
        // A contradicted defensive expectation loses confidence; counts themselves are not a damage modifier.
        int confidence=previous==null?report.confidence():Math.min(100,(previous.confidence()+report.confidence())/2);
        group.facts.put(key,new Knowledge(report.eventId(),report.sourceId(),messengerId,report.opponentId(),
                report.cue(),report.observedTick(),delivery.ecologyDay(),delivery.elapsedTick(),confidence,exposures,harms,report.harmful(),origin));
        group.checkpointTick=delivery.elapsedTick();
        group.receipts.put(report.eventId(),report.observedTick());
        while (group.receipts.size()>MAX_RECEIPTS) {
            var first=group.receipts.entrySet().iterator(); var oldest=first.next();
            group.discardedThrough=Math.max(group.discardedThrough,oldest.getValue()); first.remove();
        }
        return true;
    }

    public List<Knowledge> knowledge(UUID colonyId,long now,IntelligenceSettings settings) {
        if (now<0) throw new IllegalArgumentException("Invalid knowledge clock");
        Group group=groups.get(colonyId); if (group==null) return List.of();
        return group.facts.values().stream().filter(k->k.observedTick()<=now&&k.deliveredTick()<=now
                && !settings.retention().expired(k.observedTick(),now)).toList();
    }

    /** Only witnessed repeated harm justifies a prepared posture; it grants no stats or free defenses. */
    public boolean preparingDefense(UUID colonyId,long now,IntelligenceSettings settings) {
        return settings.sophistication()!=IntelligenceSettings.Sophistication.BASIC
                && knowledge(colonyId,now,settings).stream().anyMatch(k->k.confidence()>=60 && k.harmfulExposures()>=2);
    }

    public boolean cautiousAbout(UUID colonyId,UUID opponent,long now,IntelligenceSettings settings) {
        return settings.sophistication()!=IntelligenceSettings.Sophistication.BASIC
                && knowledge(colonyId,now,settings).stream().anyMatch(k->k.opponentId().equals(opponent)
                    && k.confidence()>=60 && k.harmfulExposures()>=2);
    }

    /** A real local meeting delivers a bounded number of facts; kinship or faction alone never calls this. */
    public int share(UUID sourceColony,UUID recipientColony,Clock delivery,IntelligenceSettings settings) {
        return share(sourceColony,recipientColony,delivery,delivery.ecologyDay(),delivery.elapsedTick(),settings);
    }
    /** A traveling messenger can carry only information its origin had before the recorded departure. */
    public int share(UUID sourceColony,UUID recipientColony,Clock delivery,long knownByDay,long knownByTick,IntelligenceSettings settings) {
        if (knownByDay<0||knownByDay>delivery.ecologyDay()||knownByTick<0||knownByTick>delivery.elapsedTick())
            throw new IllegalArgumentException("Invalid messenger chronology");
        if (sourceColony.equals(recipientColony) || settings.sophistication()==IntelligenceSettings.Sophistication.BASIC) return 0;
        List<Knowledge> available=knowledge(sourceColony,delivery.elapsedTick(),settings).stream()
                .filter(k->k.deliveredDay()<=knownByDay&&k.deliveredTick()<=knownByTick).toList();
        int delivered=0;
        for (Knowledge k:available.stream().sorted(Comparator.comparingLong(Knowledge::observedTick).reversed()
                .thenComparing(Knowledge::cue)).limit(Math.min(2,settings.maxReports())).toList()) {
            // Relays preserve source/event/time and lose confidence, never launder reports into firsthand evidence.
            Report report=new Report(k.eventId(),k.sourceId(),k.opponentId(),k.cue(),k.observedTick(),
                    Math.max(1,k.confidence()*3/4),k.lastHarmful());
            if (record(recipientColony,report,sourceColony,Origin.SHARED_CONTACT,delivery,settings)) delivered++;
        }
        return delivered;
    }

    public int groups() { return groups.size(); }
    public static long dayTick(long day) {
        if (day<0) throw new IllegalArgumentException("Negative ecology day");
        return day>Long.MAX_VALUE/24_000L?Long.MAX_VALUE:day*24_000L;
    }

    public void write(DataOutput out) throws IOException {
        out.writeInt(groups.size());
        for (var entry:groups.entrySet()) {
            uuid(out,entry.getKey()); Group group=entry.getValue(); out.writeLong(group.discardedThrough);out.writeLong(group.checkpointTick);
            out.writeByte(group.receipts.size());
            for (var receipt:group.receipts.entrySet()) { uuid(out,receipt.getKey());out.writeLong(receipt.getValue()); }
            out.writeByte(group.facts.size());
            for (Knowledge k:group.facts.values()) {
                uuid(out,k.eventId());uuid(out,k.sourceId());uuid(out,k.messengerId());uuid(out,k.opponentId());
                out.writeUTF(k.cue());out.writeLong(k.observedTick());out.writeLong(k.deliveredDay());out.writeLong(k.deliveredTick());
                out.writeByte(k.confidence());out.writeByte(k.exposures());out.writeByte(k.harmfulExposures());
                out.writeBoolean(k.lastHarmful());out.writeByte(k.origin().ordinal());
            }
        }
    }

    public void read(DataInput in,Map<UUID,Long> colonyDays) throws IOException {
        read(in,colonyDays,false);
    }
    /** Schema 10/11 chronology is validated in its original domain before migration. */
    public void read(DataInput in,Map<UUID,Long> colonyDays,boolean legacy) throws IOException {
        if (!groups.isEmpty()) throw new IllegalStateException("Group knowledge must decode into empty owner");
        int count=in.readInt(); if (count<0 || count>MAX_GROUPS) throw new IllegalArgumentException("Invalid group count");
        for (int i=0;i<count;i++) {
            UUID colony=uuid(in); Long latestDay=colonyDays.get(colony);
            if (latestDay==null || groups.containsKey(colony)) throw new IllegalArgumentException("Unknown or duplicate intelligence colony");
            Group group=new Group(); group.discardedThrough=in.readLong();
            long latestTick=legacy ? dayTick(latestDay)==Long.MAX_VALUE?Long.MAX_VALUE:Math.min(Long.MAX_VALUE-23_999,dayTick(latestDay))+23_999
                    : in.readLong();
            if (latestTick<0) throw new IllegalArgumentException("Invalid elapsed knowledge checkpoint");
            group.checkpointTick=legacy?-1:latestTick;
            if (group.discardedThrough< -1 || group.discardedThrough>latestTick) throw new IllegalArgumentException("Invalid group replay watermark");
            int receipts=in.readUnsignedByte(); if (receipts>MAX_RECEIPTS) throw new IllegalArgumentException("Too many group receipts");
            for (int r=0;r<receipts;r++) {
                UUID event=uuid(in); long tick=in.readLong();
                if (tick<0 || tick>latestTick || group.receipts.putIfAbsent(event,tick)!=null)
                    throw new IllegalArgumentException("Invalid group receipt");
                if (legacy) group.checkpointTick=Math.max(group.checkpointTick,tick);
            }
            int facts=in.readUnsignedByte(); if (facts>MAX_FACTS) throw new IllegalArgumentException("Too many group facts");
            for (int f=0;f<facts;f++) {
                UUID event=uuid(in),source=uuid(in),messenger=uuid(in),opponent=uuid(in);
                String cue=in.readUTF();long tick=in.readLong(),day=in.readLong();
                // This is exactly the earliest visibility allowed by the old two predicates;
                // no original observation/event is retimestamped and no later receipt is invented.
                long delivered=legacy?Math.max(tick,dayTick(day)):in.readLong();
                int confidence=in.readUnsignedByte(),exposures=in.readUnsignedByte(),harms=in.readUnsignedByte();
                int harmful=in.readUnsignedByte(),origin=in.readUnsignedByte();
                if (harmful>1 || origin>=Origin.values().length) throw new IllegalArgumentException("Invalid group fact enum");
                Knowledge k=new Knowledge(event,source,messenger,opponent,cue,tick,day,delivered,confidence,exposures,harms,harmful==1,Origin.values()[origin]);
                if (legacy&&tick/24_000L>day || day>latestDay || delivered>latestTick || group.facts.putIfAbsent(new Key(opponent,cue),k)!=null
                        || !Objects.equals(group.receipts.get(event),tick) && tick>group.discardedThrough)
                    throw new IllegalArgumentException("Invalid group fact ownership or chronology");
                if (legacy) group.checkpointTick=Math.max(group.checkpointTick,delivered);
            }
            if (facts==0 && receipts==0) throw new IllegalArgumentException("Empty group record");
            if (legacy) group.checkpointTick=Math.max(group.checkpointTick,group.discardedThrough);
            long evidenceTick=Math.max(group.discardedThrough,Math.max(
                    group.receipts.values().stream().mapToLong(Long::longValue).max().orElse(-1),
                    group.facts.values().stream().mapToLong(Knowledge::deliveredTick).max().orElse(-1)));
            if(group.checkpointTick!=evidenceTick)throw new IllegalArgumentException("Unsubstantiated elapsed knowledge checkpoint");
            groups.put(colony,group);
        }
    }

    private static boolean validCue(String cue) {
        return cue!=null&&!cue.isBlank()&&cue.length()<=128&&cue.chars().allMatch(c->c>=32&&c<=126);
    }
    private static void validateCue(String cue) { if (!validCue(cue)) throw new IllegalArgumentException("Invalid bounded group cue"); }
    private static void uuid(DataOutput out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(DataInput in)throws IOException{return new UUID(in.readLong(),in.readLong());}
}
