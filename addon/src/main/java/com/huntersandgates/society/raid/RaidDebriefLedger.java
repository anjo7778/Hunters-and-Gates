package com.huntersandgates.society.raid;

import java.nio.ByteBuffer;
import java.util.*;

/** Latest committed native raid evidence per existing Hunter; not an operation, reward or medical owner. */
public final class RaidDebriefLedger {
    public static final int MAX_HUNTERS = 16_384;
    private static final int MAGIC = 0x48475244; // HGRD
    private static final int LEGACY_VERSION = 1, VERSION = 2;
    private static final int ROW_BYTES = 64;
    private static final int HEADER_BYTES = 12;
    public static final int MAX_BYTES = HEADER_BYTES + MAX_HUNTERS * ROW_BYTES;

    public enum Condition { ACTIVE, INJURED, DECEASED, OTHER }
    public enum Outcome { SUCCESS, FAILURE }

    public record Counters(long raids, long wins, long losses) {
        public Counters {
            if (raids < 0 || wins < 0 || losses < 0) throw invalid();
        }
        public boolean committed(Counters after, Outcome outcome) {
            Objects.requireNonNull(after); Objects.requireNonNull(outcome);
            return after.raids > raids && after.raids - raids == 1
                    && after.wins >= wins && after.losses >= losses
                    && after.wins - wins == (outcome == Outcome.SUCCESS ? 1 : 0)
                    && after.losses - losses == (outcome == Outcome.FAILURE ? 1 : 0);
        }
    }

    /** A local model observation, NOT a physical casualty, resource charge, or successful clear. */
    public record Forecast(ExpeditionProgress.Phase phase, int turns, int condition, int fatigue) {
        public Forecast {
            Objects.requireNonNull(phase);
            if(turns<1||condition<0||condition>100||fatigue<0||fatigue>100
                    ||phase==ExpeditionProgress.Phase.INCAPACITATED&&condition!=0)throw invalid();
        }
        public static Forecast from(ExpeditionProgress.State state,ExpeditionProgress.Member member){
            if(state==null||member==null||state.turn()<1||state.turn()>Integer.MAX_VALUE
                    ||!state.members().contains(member))throw invalid();
            return new Forecast(state.phase(),(int)state.turn(),member.condition(),member.fatigue());
        }
    }
    public record Comparison(UUID hunter,UUID guild,Counters before,Counters after,Forecast forecast) {
        public Comparison {
            Objects.requireNonNull(hunter);Objects.requireNonNull(before);Objects.requireNonNull(after);
            Objects.requireNonNull(forecast);
        }
    }

    public record Debrief(UUID hunter, UUID guild, long cycle, long raidCounter, int threat,
                          Outcome outcome, Condition condition, int fatigue, int injuryDays, Forecast forecast) {
        public Debrief(UUID hunter,UUID guild,long cycle,long raidCounter,int threat,Outcome outcome,
                       Condition condition,int fatigue,int injuryDays){
            this(hunter,guild,cycle,raidCounter,threat,outcome,condition,fatigue,injuryDays,null);
        }
        public Debrief {
            Objects.requireNonNull(hunter); Objects.requireNonNull(outcome); Objects.requireNonNull(condition);
            if (cycle < 0 || raidCounter <= 0 || threat < 1 || threat > 9
                    || fatigue < 0 || fatigue > 100 || injuryDays < 0) throw invalid();
        }
        /** Recovery is an additional pre-commit raid preference, never a substitute for native injury checks. */
        public long restUntil() {
            int days = condition == Condition.INJURED || injuryDays > 0 || fatigue >= 85 ? 3
                    : outcome == Outcome.FAILURE || fatigue >= 65 ? 2 : 0;
            return cycle > Long.MAX_VALUE - days ? Long.MAX_VALUE : cycle + days;
        }
        public boolean needsRest(long now) {
            return now >= cycle && now < restUntil();
        }
        private Debrief compared(Forecast value){
            return new Debrief(hunter,guild,cycle,raidCounter,threat,outcome,condition,fatigue,injuryDays,value);
        }
    }

    private final Map<UUID, Debrief> latest = new LinkedHashMap<>();

    public Debrief last(UUID hunter) { return latest.get(hunter); }
    public List<Debrief> records() { return List.copyOf(latest.values()); }
    public int size() { return latest.size(); }

    /** Only a single changed native counter transaction can produce a new receipt. */
    public boolean record(UUID hunter, UUID guild, long cycle, int threat, Outcome outcome,
                          Counters before, Counters after, Condition condition, int fatigue, int injuryDays) {
        if (!before.committed(after,outcome)) return false;
        var next = new Debrief(hunter,guild,cycle,after.raids(),threat,outcome,condition,fatigue,injuryDays);
        var previous = latest.get(hunter);
        if (previous != null && (next.raidCounter() <= previous.raidCounter() || next.cycle() < previous.cycle())) return false;
        if (previous == null && latest.size() == MAX_HUNTERS) return false;
        latest.put(hunter,next);
        return true;
    }

    /** Annotate only an entire exact native counter transaction, never a missing/partial or replayed roster. */
    public boolean compare(long cycle,int threat,Outcome outcome,List<Comparison> batch){
        if(batch==null||batch.isEmpty()||batch.size()>ExpeditionProgress.MAX_MEMBERS||outcome==null)return false;
        var updates=new LinkedHashMap<UUID,Debrief>();
        var first=batch.getFirst();
        if(first==null)return false;
        for(var input:batch){
            if(input==null||updates.containsKey(input.hunter())||!input.before().committed(input.after(),outcome)
                    ||input.forecast().phase()!=first.forecast().phase()||input.forecast().turns()!=first.forecast().turns())return false;
            var row=latest.get(input.hunter());
            if(row==null||row.forecast()!=null||row.cycle()!=cycle||row.threat()!=threat||row.outcome()!=outcome
                    ||row.raidCounter()!=input.after().raids()||!Objects.equals(row.guild(),input.guild()))return false;
            updates.put(input.hunter(),row.compared(input.forecast()));
        }
        latest.putAll(updates);
        return true;
    }

    public byte[] encode() {
        int version=latest.values().stream().anyMatch(row->row.forecast()!=null)?VERSION:LEGACY_VERSION;
        ByteBuffer out = ByteBuffer.allocate(HEADER_BYTES + latest.size() * ROW_BYTES);
        out.putInt(MAGIC).putInt(version).putInt(latest.size());
        for (var row : latest.values().stream().sorted(Comparator.comparing(Debrief::hunter)).toList()) {
            putId(out,row.hunter()); out.put((byte)(row.guild() == null ? 0 : 1));
            putId(out,row.guild() == null ? new UUID(0,0) : row.guild());
            out.putLong(row.cycle()).putLong(row.raidCounter()).put((byte)row.threat());
            out.put((byte)row.outcome().ordinal()).put((byte)row.condition().ordinal());
            out.put((byte)row.fatigue()).putInt(row.injuryDays());
            var forecast=row.forecast();
            if(forecast==null)out.putInt(0).putShort((short)0).put((byte)0);
            else out.put((byte)(forecast.phase().ordinal()+1)).putInt(forecast.turns())
                    .put((byte)forecast.condition()).put((byte)forecast.fatigue());
        }
        return out.array();
    }

    public static RaidDebriefLedger decode(byte[] bytes) {
        if (bytes == null || bytes.length < HEADER_BYTES || bytes.length > MAX_BYTES) throw invalid();
        ByteBuffer in = ByteBuffer.wrap(bytes);
        if (in.getInt() != MAGIC) throw invalid();
        int version=in.getInt();
        if(version!=VERSION&&version!=LEGACY_VERSION)throw invalid();
        int count = in.getInt();
        if (count < 0 || count > MAX_HUNTERS || bytes.length != HEADER_BYTES + count * ROW_BYTES) throw invalid();
        var result = new RaidDebriefLedger();
        for (int i = 0; i < count; i++) {
            UUID hunter = getId(in); int hasGuild = Byte.toUnsignedInt(in.get()); UUID guild = getId(in);
            if (hasGuild > 1 || hasGuild == 0 && (guild.getMostSignificantBits()!=0 || guild.getLeastSignificantBits()!=0)) throw invalid();
            long cycle=in.getLong(), raids=in.getLong(); int threat=Byte.toUnsignedInt(in.get());
            int outcome=Byte.toUnsignedInt(in.get()), condition=Byte.toUnsignedInt(in.get()), fatigue=Byte.toUnsignedInt(in.get());
            int injury=in.getInt();
            if (outcome>=Outcome.values().length || condition>=Condition.values().length)throw invalid();
            int phase=Byte.toUnsignedInt(in.get()),turns=in.getInt(),predictedCondition=Byte.toUnsignedInt(in.get()),predictedFatigue=Byte.toUnsignedInt(in.get());
            Forecast forecast=null;
            if(phase==0){if(turns!=0||predictedCondition!=0||predictedFatigue!=0)throw invalid();}
            else{
                if(version==LEGACY_VERSION||phase>ExpeditionProgress.Phase.values().length)throw invalid();
                forecast=new Forecast(ExpeditionProgress.Phase.values()[phase-1],turns,predictedCondition,predictedFatigue);
            }
            var row = new Debrief(hunter,hasGuild==1?guild:null,cycle,raids,threat,Outcome.values()[outcome],Condition.values()[condition],fatigue,injury,forecast);
            if(result.latest.putIfAbsent(hunter,row)!=null)throw invalid();
        }
        if(in.hasRemaining()||!Arrays.equals(bytes,result.encode()))throw invalid();
        return result;
    }

    private static void putId(ByteBuffer out,UUID id){out.putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits());}
    private static UUID getId(ByteBuffer in){return new UUID(in.getLong(),in.getLong());}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid native raid debrief checkpoint");}
}
