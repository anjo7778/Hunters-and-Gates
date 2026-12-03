package com.huntersandgates.society.raid;

import java.io.*;
import java.util.*;

/** Isolated deterministic encounter model. Requires a reviewed content plan and native ownership
 * before use in gameplay. Condition and actions are local encounter state, not native rewards,
 * inventory, mana, injury or death commits. A completed objective is NOT a gate clear. */
public final class ExpeditionProgress {
    public static final int MAX_MEMBERS=50, MAX_OBJECTIVES=32, MAX_BYTES=24576;
    private static final int LEGACY_VERSION=1, TECHNIQUE_VERSION=2, VERSION=3, LEGACY_MAX_BYTES=8192, TECHNIQUE_MAX_BYTES=16384;
    public enum Phase { ACTIVE, WITHDRAWING, OBJECTIVES_COMPLETE, WITHDRAWN, INCAPACITATED, DEADLINE }
    public enum Action { ATTACK, COVER, WITHDRAW, INCAPACITATED, HEAL }
    public enum Order { CONTINUE, WITHDRAW }
    public record Objective(int work,int pressure,int reach) {
        public Objective { if(work<1||work>100_000||pressure<1||pressure>1000||reach<0||reach>100)
            throw new IllegalArgumentException("Invalid objective"); }
    }
    public record Member(UUID id,int offense,int guard,int reach,int condition,int fatigue,ForecastTechnique.Loadout loadout) {
        public Member(UUID id,int offense,int guard,int reach,int condition,int fatigue){
            this(id,offense,guard,reach,condition,fatigue,ForecastTechnique.Loadout.EMPTY);
        }
        public Member {
            Objects.requireNonNull(id);Objects.requireNonNull(loadout);
            if(offense<1||offense>1000||guard<1||guard>1000||reach<0||reach>100
                    ||condition<0||condition>100||fatigue<0||fatigue>100)
                throw new IllegalArgumentException("Invalid member");
        }
    }
    public record Plan(UUID operation,long seed,long start,long deadline,int cadence,int exitTurns,List<Objective> objectives) {
        public Plan {
            Objects.requireNonNull(operation); objectives=List.copyOf(objectives);
            if(start<0||deadline<=start||cadence<1||cadence>1200||exitTurns<1||exitTurns>100
                    ||objectives.isEmpty()||objectives.size()>MAX_OBJECTIVES)
                throw new IllegalArgumentException("Invalid encounter plan");
        }
    }
    public record State(Plan plan,Phase phase,long tick,long turn,int objective,int work,int exitProgress,List<Member> members) {
        public State {
            Objects.requireNonNull(plan);Objects.requireNonNull(phase);
            members=List.copyOf(members);
            if(members.isEmpty()||members.size()>MAX_MEMBERS||tick<plan.start()||tick>plan.deadline()
                    ||turn<0||turn>(tick-plan.start())/plan.cadence()||objective<0||objective>plan.objectives().size()
                    ||work<0||exitProgress<0||exitProgress>plan.exitTurns())throw new IllegalArgumentException("Invalid checkpoint");
            UUID last=null;boolean alive=false;
            for(var m:members){if(last!=null&&last.compareTo(m.id())>=0)throw new IllegalArgumentException("Unsorted or duplicate roster");
                last=m.id();alive|=m.condition()>0;}
            if((objective==plan.objectives().size())!=(phase==Phase.OBJECTIVES_COMPLETE)
                    ||objective==plan.objectives().size()&&work!=0
                    ||objective<plan.objectives().size()&&work>=plan.objectives().get(objective).work()
                    ||(phase==Phase.WITHDRAWN)!=(exitProgress==plan.exitTurns())
                    ||phase==Phase.ACTIVE&&exitProgress!=0
                    ||(phase==Phase.INCAPACITATED)==alive
                    ||(phase==Phase.DEADLINE)!=(tick==plan.deadline()))throw new IllegalArgumentException("Inconsistent checkpoint");
        }
        public boolean terminal(){return phase!=Phase.ACTIVE&&phase!=Phase.WITHDRAWING;}
    }
    public record Decision(UUID member,Action action,int work,int conditionLoss,int fatigueCost,String technique,UUID recipient,int healed) {
        public Decision(UUID member,Action action,int work,int conditionLoss,int fatigueCost,String technique){
            this(member,action,work,conditionLoss,fatigueCost,technique,null,0);
        }
        public Decision(UUID member,Action action,int work,int conditionLoss,int fatigueCost){
            this(member,action,work,conditionLoss,fatigueCost,"");
        }
    }
    public record Step(State state,List<Decision> decisions) { public Step{decisions=List.copyOf(decisions);} }
    private ExpeditionProgress(){}

    public static State start(Plan plan,List<Member> roster){
        var sorted=new ArrayList<>(roster);sorted.sort(Comparator.comparing(Member::id));
        return new State(plan,Phase.ACTIVE,plan.start(),0,0,0,0,sorted);
    }

    /** At most one turn per admitted observation. No wall-clock catch-up, no replays,
     * no free recovery; withdrawal consumes real observed ticks and hostile pressure. */
    public static Step advance(State old,long now,Order order){
        Objects.requireNonNull(old);Objects.requireNonNull(order);
        if(old.terminal()||now<=old.tick())return new Step(old,List.of());
        var plan=old.plan();
        if(now>=plan.deadline())return new Step(new State(plan,Phase.DEADLINE,plan.deadline(),old.turn(),
                old.objective(),old.work(),old.exitProgress(),old.members()),List.of());
        if(now-old.tick()<plan.cadence())return new Step(old,List.of());
        var objective=plan.objectives().get(old.objective());
        boolean withdrawing=old.phase()==Phase.WITHDRAWING||order==Order.WITHDRAW;
        long turn=old.turn()+1;
        var next=new ArrayList<Member>();var decisions=new ArrayList<Decision>();
        int total=0,alive=0;
        var triage=withdrawing?Map.<UUID,ForecastTriage.Treatment>of():ForecastTriage.assign(old.members(),now);
        var recovery=new HashMap<UUID,Integer>();
        for(var t:triage.values())recovery.put(t.recipient(),t.amount());
        int cover=old.members().stream().filter(m->m.condition()>0&&m.guard()>m.offense()&&m.fatigue()<95&&!triage.containsKey(m.id()))
                .mapToInt(m->m.guard()/4).sum();
        for(var m:old.members()){
            if(m.condition()==0){next.add(m);decisions.add(new Decision(m.id(),Action.INCAPACITATED,0,0,0));continue;}
            var treatment=triage.get(m.id());
            Action action=withdrawing?Action.WITHDRAW:treatment!=null?Action.HEAL:
                    (m.condition()<25||m.fatigue()>=85||m.guard()>m.offense()?Action.COVER:Action.ATTACK);
            // Keyed per member and turn, independent of invocation order and reload.
            long key=plan.seed()^plan.operation().getMostSignificantBits()^plan.operation().getLeastSignificantBits()
                    ^m.id().getMostSignificantBits()^Long.rotateLeft(m.id().getLeastSignificantBits(),17)^turn*0x9e3779b97f4a7c15L;
            int variation=90+(int)Long.remainderUnsigned(mix(key),21);
            var skill=withdrawing?null:treatment!=null?treatment.skill():m.loadout().choose(action==Action.ATTACK?ForecastTechnique.Kind.ATTACK:
                    ForecastTechnique.Kind.PROTECTION,m.fatigue(),now);
            int reach=skill!=null&&action==Action.ATTACK?Math.max(m.reach(),skill.reach()):m.reach();
            int reachPenalty=Math.max(0,objective.reach()-reach);
            int impact=action==Action.ATTACK?Math.max(1,m.offense()*variation*(100-m.fatigue()/2)/10000*(100-reachPenalty/2)/100):0;
            if(skill!=null&&action==Action.ATTACK)impact=impact*125/100;
            int defense=m.guard()+cover+(action==Action.COVER?m.guard()/2:0);
            if(skill!=null&&action==Action.COVER)defense+=Math.max(1,m.guard()/3);
            int loss=Math.max(1,(objective.pressure()*variation/100+reachPenalty-defense)/20);
            if(action==Action.WITHDRAW)loss=Math.max(1,loss/2);
            int treated=m.condition()+recovery.getOrDefault(m.id(),0);
            int condition=Math.max(0,treated-loss);
            int cost=skill!=null?skill.cost():action==Action.ATTACK?7:action==Action.COVER?4:5;
            int fatigue=Math.min(100,m.fatigue()+cost);
            var loadout=skill==null?m.loadout():m.loadout().used(skill,m.fatigue(),now);
            next.add(new Member(m.id(),m.offense(),m.guard(),m.reach(),condition,fatigue,loadout));
            decisions.add(new Decision(m.id(),action,impact,treated-condition,fatigue-m.fatigue(),skill==null?"":skill.id(),
                    treatment==null?null:treatment.recipient(),treatment==null?0:treatment.amount()));
            total+=impact;if(condition>0)alive++;
        }
        int index=old.objective(),work=old.work(),exit=old.exitProgress();
        Phase phase=withdrawing?Phase.WITHDRAWING:Phase.ACTIVE;
        if(alive==0)phase=Phase.INCAPACITATED;
        else if(withdrawing){if(++exit==plan.exitTurns())phase=Phase.WITHDRAWN;}
        else if((work+=total)>=objective.work()){work=0;if(++index==plan.objectives().size())phase=Phase.OBJECTIVES_COMPLETE;}
        return new Step(new State(plan,phase,now,turn,index,work,exit,next),decisions);
    }

    private static long mix(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
    private static void uuid(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID uuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    public static byte[] save(State s){
        Objects.requireNonNull(s);
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            int version=s.members().stream().flatMap(m->m.loadout().skills().stream()).anyMatch(t->t.kind().heals())?VERSION:
                    s.members().stream().anyMatch(m->!m.loadout().skills().isEmpty())?TECHNIQUE_VERSION:LEGACY_VERSION;
            var p=s.plan();out.writeInt(version);uuid(out,p.operation());out.writeLong(p.seed());out.writeLong(p.start());out.writeLong(p.deadline());
            out.writeShort(p.cadence());out.writeByte(p.exitTurns());out.writeByte(p.objectives().size());
            for(var o:p.objectives()){out.writeInt(o.work());out.writeShort(o.pressure());out.writeByte(o.reach());}
            out.writeByte(s.phase().ordinal());out.writeLong(s.tick());out.writeLong(s.turn());out.writeByte(s.objective());out.writeInt(s.work());out.writeByte(s.exitProgress());
            out.writeByte(s.members().size());for(var m:s.members()){uuid(out,m.id());out.writeShort(m.offense());out.writeShort(m.guard());out.writeByte(m.reach());out.writeByte(m.condition());out.writeByte(m.fatigue());if(version>=TECHNIQUE_VERSION)ForecastTechnique.write(out,m.loadout(),version);}
            out.flush();return bytes.toByteArray();
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    /** Strict versioned decoder; caller must quarantine original bytes on refusal. */
    public static State load(byte[] bytes){
        Objects.requireNonNull(bytes);if(bytes.length>MAX_BYTES)throw new IllegalArgumentException("Oversized checkpoint");
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            int version=in.readInt();
            if(version!=VERSION&&version!=TECHNIQUE_VERSION&&version!=LEGACY_VERSION
                    ||version==LEGACY_VERSION&&bytes.length>LEGACY_MAX_BYTES||version==TECHNIQUE_VERSION&&bytes.length>TECHNIQUE_MAX_BYTES)
                throw new IllegalArgumentException("Unsupported checkpoint version or size");
            UUID id=uuid(in);long seed=in.readLong(),start=in.readLong(),deadline=in.readLong();int cadence=in.readUnsignedShort(),exit=in.readUnsignedByte();
            int count=in.readUnsignedByte();if(count<1||count>MAX_OBJECTIVES)throw new IllegalArgumentException("Invalid objective count");
            var objectives=new ArrayList<Objective>();for(int i=0;i<count;i++)objectives.add(new Objective(in.readInt(),in.readUnsignedShort(),in.readUnsignedByte()));
            var plan=new Plan(id,seed,start,deadline,cadence,exit,objectives);
            int mode=in.readUnsignedByte();if(mode>=Phase.values().length)throw new IllegalArgumentException("Invalid phase");
            long tick=in.readLong(),turn=in.readLong();int objective=in.readUnsignedByte(),work=in.readInt(),progress=in.readUnsignedByte();
            count=in.readUnsignedByte();if(count<1||count>MAX_MEMBERS)throw new IllegalArgumentException("Invalid member count");
            var members=new ArrayList<Member>();for(int i=0;i<count;i++){
                UUID member=uuid(in);int offense=in.readUnsignedShort(),guard=in.readUnsignedShort(),reach=in.readUnsignedByte(),
                        condition=in.readUnsignedByte(),fatigue=in.readUnsignedByte();
                members.add(new Member(member,offense,guard,reach,condition,fatigue,
                        version>=TECHNIQUE_VERSION?ForecastTechnique.read(in,version):ForecastTechnique.Loadout.EMPTY));
            }
            if(version==TECHNIQUE_VERSION&&members.stream().allMatch(m->m.loadout().skills().isEmpty())
                    ||version==VERSION&&members.stream().flatMap(m->m.loadout().skills().stream()).noneMatch(t->t.kind().heals()))
                throw new IllegalArgumentException("Noncanonical forecast version");
            if(in.available()!=0)throw new IllegalArgumentException("Trailing checkpoint bytes");
            return new State(plan,Phase.values()[mode],tick,turn,objective,work,progress,members);
        }catch(IOException malformed){throw new IllegalArgumentException("Truncated checkpoint",malformed);}
    }
}
