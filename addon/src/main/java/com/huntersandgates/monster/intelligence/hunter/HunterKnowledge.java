package com.huntersandgates.monster.intelligence.hunter;

import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.MonsterMind;
import com.huntersandgates.monster.intelligence.model.Observation;
import java.io.*;
import java.util.*;

/** Factual field notes owned by one existing native Hunter profile, never another progression ledger. */
public final class HunterKnowledge {
    public static final int MAX_FACTS=24,MAX_RECEIPTS=64,MAX_BYTES=16_384;
    private static final int MAGIC=0x4847484b,SCHEMA=1;
    public enum Origin { FIELD,SURVIVOR,ACADEMY }
    public record Fact(Observation observation,UUID operation,UUID messenger,Origin origin,boolean debriefed) {
        public Fact {
            Objects.requireNonNull(observation);Objects.requireNonNull(messenger);Objects.requireNonNull(origin);
            if(origin==Origin.FIELD&&debriefed||origin!=Origin.FIELD&&!debriefed
                    ||origin==Origin.ACADEMY&&observation.sense()!=Observation.Sense.ALLY_REPORT
                    ||origin!=Origin.ACADEMY&&observation.sense()==Observation.Sense.ALLY_REPORT)
                throw new IllegalArgumentException("Inconsistent Hunter field note");
        }
    }
    public record Risk(int observations,int harmful,double confidence,boolean reportedOnly) {
        public static final Risk UNKNOWN=new Risk(0,0,0,false);
    }
    private final UUID hunter;
    private final LinkedHashMap<UUID,Fact> facts=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Long> receipts=new LinkedHashMap<>();
    private long clock,replayFloor=-1,directObservations;
    private UUID pendingOperation;
    private long pendingBaseline=-1,settledAt=-1;
    public HunterKnowledge(UUID hunter){this.hunter=Objects.requireNonNull(hunter);}
    public UUID hunter(){return hunter;}
    public long clock(){return clock;}
    public long directObservations(){return directObservations;}
    public Optional<UUID> pendingOperation(){return Optional.ofNullable(pendingOperation);}
    public int receiptCount(){return receipts.size();}

    /** The adapter supplies the already owned operation identity; a new mission never verifies an older one. */
    public boolean observeOperation(UUID operation,long nativeRaids,long now){
        if(operation==null||nativeRaids<0||now<clock)return false;
        if(operation.equals(pendingOperation))return false;
        pendingOperation=operation;pendingBaseline=nativeRaids;settledAt=-1;clock=now;return true;
    }
    public boolean observe(Observation observation,UUID operation,long now,IntelligenceSettings settings){
        Objects.requireNonNull(observation);Objects.requireNonNull(settings);
        if(observation.sense()==Observation.Sense.ALLY_REPORT||!hunter.equals(observation.sourceId()))return false;
        return accept(new Fact(observation,operation,hunter,Origin.FIELD,false),now,settings);
    }
    /** Only an authenticated completed native raid callback may confirm this exact pending operation. */
    public boolean nativeOutcome(UUID operation,long before,long after,long now,boolean survived){
        if(operation==null||!operation.equals(pendingOperation)||before<pendingBaseline||after<=before
                ||now<clock)return false;
        // A terminal native status can cancel a pending return even after settlement.
        if(!survived){
            pendingOperation=null;pendingBaseline=-1;settledAt=-1;clock=now;return true;
        }
        // The same group can persist across raids. Only its exact next commit proves this trip.
        if(settledAt>=0||before!=pendingBaseline||after-before!=1)return false;
        clock=now;settledAt=now;return true;
    }
    /** Native idle/recovery with released operation ownership proves return; settlement alone does not. */
    public boolean returned(UUID operation,long now){
        if(operation==null||!operation.equals(pendingOperation)||settledAt<0||now<settledAt||now<clock)return false;
        for(var entry:facts.entrySet()){
            var fact=entry.getValue();
            if(!fact.debriefed()&&operation.equals(fact.operation())&&fact.observation().observedTick()<=settledAt)
                entry.setValue(new Fact(fact.observation(),fact.operation(),hunter,Origin.SURVIVOR,true));
        }
        pendingOperation=null;pendingBaseline=-1;settledAt=-1;clock=now;return true;
    }
    /** A completed paid lesson is an actual surviving instructor's debrief of local, non-mission observations. */
    public boolean localDebrief(long now){
        if(now<clock)return false;boolean changed=false;
        for(var entry:facts.entrySet()){
            var fact=entry.getValue();
            if(!fact.debriefed()&&fact.operation()==null&&fact.observation().observedTick()<=now){
                entry.setValue(new Fact(fact.observation(),null,hunter,Origin.SURVIVOR,true));changed=true;
            }
        }
        if(changed)clock=now;return changed;
    }
    /** Native paid mentorship supplies the messenger; original event, witness, time and uncertainty survive. */
    public boolean learn(Fact fact,UUID teacher,double trust,long now,IntelligenceSettings settings){
        if(fact==null||teacher==null||teacher.equals(hunter)||!fact.debriefed()
                ||fact.observation().opponentId()==null||fact.observation().sourceId().equals(hunter))return false;
        return accept(new Fact(fact.observation().asReport(trust),fact.operation(),teacher,Origin.ACADEMY,true),now,settings);
    }
    private boolean accept(Fact fact,long now,IntelligenceSettings settings){
        var observation=fact.observation();
        if(now<clock||observation.observedTick()>now||observation.observedTick()<=replayFloor
                ||hunter.equals(observation.opponentId())||receipts.containsKey(observation.eventId())
                ||settings.retention().expired(observation.observedTick(),now))return false;
        clock=now;receipts.put(observation.eventId(),observation.observedTick());
        while(receipts.size()>MAX_RECEIPTS){var oldest=receipts.entrySet().iterator();var removed=oldest.next();
            replayFloor=Math.max(replayFloor,removed.getValue());oldest.remove();}
        facts.values().removeIf(f->settings.retention().expired(f.observation().observedTick(),now));
        facts.put(observation.eventId(),fact);while(facts.size()>MAX_FACTS)facts.remove(facts.keySet().iterator().next());
        if(observation.sense()!=Observation.Sense.ALLY_REPORT)directObservations=Math.min(1_000_000_000L,directObservations+1);
        return true;
    }
    public List<Fact> facts(long now,IntelligenceSettings settings){
        return facts.values().stream().filter(f->f.observation().observedTick()<=now
                &&!settings.retention().expired(f.observation().observedTick(),now)).toList();
    }
    public List<Fact> reports(long now,IntelligenceSettings settings){
        return facts(now,settings).stream().filter(f->f.debriefed()&&f.observation().opponentId()!=null)
                .sorted(Comparator.comparingLong((Fact f)->f.observation().observedTick()).reversed())
                .limit(Math.min(4,settings.maxReports())).toList();
    }
    public Risk risk(UUID opponent,long now,IntelligenceSettings settings){
        if(opponent==null)return Risk.UNKNOWN;
        var known=facts(now,settings).stream().filter(f->opponent.equals(f.observation().opponentId())).toList();
        if(known.isEmpty())return Risk.UNKNOWN;
        int harm=(int)known.stream().filter(f->switch(f.observation().outcome()){
            case HIT,FAILED_COUNTER,ALLY_LOST -> true;default -> false;}).count();
        return new Risk(known.size(),harm,known.stream().mapToDouble(f->f.observation().confidence()).average().orElse(0),
                known.stream().allMatch(f->f.observation().sense()==Observation.Sense.ALLY_REPORT));
    }
    public byte[] encode(){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(MAGIC);out.writeInt(SCHEMA);uuid(out,hunter);out.writeLong(clock);out.writeLong(replayFloor);out.writeLong(directObservations);
            out.writeBoolean(pendingOperation!=null);if(pendingOperation!=null){uuid(out,pendingOperation);out.writeLong(pendingBaseline);out.writeLong(settledAt);}
            out.writeInt(receipts.size());for(var e:receipts.entrySet()){uuid(out,e.getKey());out.writeLong(e.getValue());}
            out.writeInt(facts.size());for(var fact:facts.values()){
                MonsterMind.writeObservation(out,fact.observation());out.writeBoolean(fact.operation()!=null);if(fact.operation()!=null)uuid(out,fact.operation());
                uuid(out,fact.messenger());out.writeByte(fact.origin().ordinal());out.writeBoolean(fact.debriefed());
            }
            out.flush();byte[] result=bytes.toByteArray();if(result.length>MAX_BYTES)throw new IllegalStateException("Hunter knowledge exceeds budget");return result;
        }catch(IOException impossible){throw new IllegalStateException(impossible);}
    }
    public static HunterKnowledge decode(byte[] bytes,UUID expected){
        if(bytes==null||bytes.length==0||bytes.length>MAX_BYTES)throw new IllegalArgumentException("Invalid Hunter knowledge size");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            require(in.readInt()==MAGIC&&in.readInt()==SCHEMA);var result=new HunterKnowledge(uuid(in));require(result.hunter.equals(expected));
            result.clock=in.readLong();result.replayFloor=in.readLong();result.directObservations=in.readLong();
            require(result.clock>=0&&result.replayFloor>=-1&&result.replayFloor<=result.clock&&result.directObservations>=0&&result.directObservations<=1_000_000_000L);
            if(bool(in)){result.pendingOperation=uuid(in);result.pendingBaseline=in.readLong();result.settledAt=in.readLong();
                require(result.pendingBaseline>=0&&result.settledAt>=-1&&result.settledAt<=result.clock);}
            int receipts=bounded(in.readInt(),MAX_RECEIPTS);for(int n=0;n<receipts;n++){
                UUID id=uuid(in);long tick=in.readLong();require(tick>=0&&tick<=result.clock&&result.receipts.put(id,tick)==null);}
            int count=bounded(in.readInt(),MAX_FACTS);for(int n=0;n<count;n++){
                var observation=MonsterMind.readObservation(in);UUID operation=bool(in)?uuid(in):null;UUID messenger=uuid(in);
                int ordinal=in.readUnsignedByte();require(ordinal<Origin.values().length);
                var fact=new Fact(observation,operation,messenger,Origin.values()[ordinal],bool(in));
                require(observation.observedTick()<=result.clock&&!result.hunter.equals(observation.opponentId())
                        &&(observation.sense()==Observation.Sense.ALLY_REPORT?!result.hunter.equals(observation.sourceId()):result.hunter.equals(observation.sourceId()))
                        &&(fact.origin()==Origin.ACADEMY?!messenger.equals(result.hunter):messenger.equals(result.hunter))
                        &&Objects.equals(result.receipts.get(observation.eventId()),observation.observedTick())
                        &&result.facts.put(observation.eventId(),fact)==null);
            }
            require(in.available()==0);return result;
        }catch(IOException invalid){throw new IllegalArgumentException("Invalid Hunter knowledge",invalid);}
    }
    private static int bounded(int value,int max){require(value>=0&&value<=max);return value;}
    private static boolean bool(DataInput in)throws IOException{int value=in.readUnsignedByte();require(value<=1);return value==1;}
    private static void uuid(DataOutput out,UUID value)throws IOException{out.writeLong(value.getMostSignificantBits());out.writeLong(value.getLeastSignificantBits());}
    private static UUID uuid(DataInput in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Invalid Hunter knowledge");}
}
