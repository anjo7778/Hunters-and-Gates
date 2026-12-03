package com.huntersandgates.society.raid;

import java.util.*;
import static com.huntersandgates.society.raid.ExpeditionProgress.*;

/** Local forecast only: no native evacuation, resurrection, outcome or resource authority. */
public final class ForecastWithdrawal {
    public enum Reason { CONTINUE, ALREADY_WITHDRAWING, CASUALTY, CRITICAL_CONDITION, EXHAUSTION, EXIT_WINDOW }
    public record Carry(UUID carrier,UUID casualty) {}
    public record Result(Step step,Reason reason,List<Carry> attempted,boolean rescueNeeded) {
        public Result { attempted=List.copyOf(attempted); }
    }
    private ForecastWithdrawal(){}

    /** Conservative provisional decision; no claim that a real exit route is known. */
    public static Reason reason(State state,long now){
        Objects.requireNonNull(state);
        if(state.terminal()||now<=state.tick()||now>=state.plan().deadline()
                ||now-state.tick()<state.plan().cadence())return Reason.CONTINUE;
        if(state.phase()==Phase.WITHDRAWING)return Reason.ALREADY_WITHDRAWING;
        int critical=0,exhausted=0;
        for(var member:state.members()){
            if(member.condition()==0)return Reason.CASUALTY;
            if(member.condition()<25)critical++;
            if(member.fatigue()>=85)exhausted++;
        }
        int count=state.members().size();
        if(critical*2>=count)return Reason.CRITICAL_CONDITION;
        if(exhausted*2>=count)return Reason.EXHAUSTION;
        // Count only possible observations strictly before the native deadline.
        long remaining=1+(state.plan().deadline()-1-now)/state.plan().cadence();
        return remaining<=state.plan().exitTurns()?Reason.EXIT_WINDOW:Reason.CONTINUE;
    }

    /** One modeled casualty per capable living carrier. Stable order, no extra Hunter identities. */
    public static List<Carry> carriers(List<Member> roster){
        if(roster==null||roster.isEmpty()||roster.size()>MAX_MEMBERS)throw new IllegalArgumentException("Invalid withdrawal roster");
        var seen=new HashSet<UUID>();
        var patients=new ArrayList<UUID>();var available=new ArrayList<Member>();
        for(var member:roster){
            if(member==null||!seen.add(member.id()))throw new IllegalArgumentException("Duplicate or absent withdrawal participant");
            if(member.condition()==0)patients.add(member.id());
            else if(member.condition()>=25&&member.fatigue()<=85)available.add(member);
        }
        patients.sort(Comparator.naturalOrder());
        available.sort(Comparator.comparingInt(Member::condition).reversed()
                .thenComparingInt(Member::fatigue).thenComparing(Comparator.comparingInt(Member::guard).reversed())
                .thenComparing(Member::id));
        var result=new ArrayList<Carry>();
        for(int i=0;i<Math.min(patients.size(),available.size());i++)
            result.add(new Carry(available.get(i).id(),patients.get(i)));
        return List.copyOf(result);
    }

    public static Result advance(State old,long now){
        var reason=reason(old,now);
        var base=ExpeditionProgress.advance(old,now,reason==Reason.CONTINUE?Order.CONTINUE:Order.WITHDRAW);
        if(base.decisions().isEmpty())return new Result(base,reason,List.of(),false);
        var next=base.state();
        boolean withdrawing=old.phase()==Phase.WITHDRAWING||reason!=Reason.CONTINUE;
        if(!withdrawing)return new Result(base,reason,List.of(),false);
        var attempted=carriers(old.members());
        var carried=new HashMap<UUID,UUID>();var lifting=new HashSet<UUID>();
        for(var pair:attempted){carried.put(pair.casualty(),pair.carrier());lifting.add(pair.carrier());}
        var survivors=new HashSet<UUID>();
        var members=new ArrayList<Member>();var decisions=new ArrayList<Decision>();
        for(int i=0;i<next.members().size();i++){
            var member=next.members().get(i);var prior=old.members().get(i);var decision=base.decisions().get(i);
            if(member.condition()>0)survivors.add(member.id());
            // Carrying takes this same withdrawal action and three extra local fatigue units.
            // Capacity was checked before the turn; a newly incapacitated carrier cannot move cargo.
            if(lifting.contains(member.id())){
                int fatigue=Math.min(100,member.fatigue()+3);
                member=new Member(member.id(),member.offense(),member.guard(),member.reach(),member.condition(),fatigue,member.loadout());
                decision=new Decision(decision.member(),decision.action(),decision.work(),decision.conditionLoss(),
                        fatigue-prior.fatigue(),decision.technique(),decision.recipient(),decision.healed());
            }
            members.add(member);decisions.add(decision);
        }
        boolean rescue=false;
        for(var member:members)if(member.condition()==0&&!survivors.contains(carried.get(member.id())))rescue=true;
        // An incomplete transport step cannot progress the whole roster's shared exit.
        // Do not mark a modeled casualty as healed, dead or safely extracted.
        int exit=rescue?old.exitProgress():next.exitProgress();
        var phase=rescue&&next.phase()!=Phase.INCAPACITATED?Phase.WITHDRAWING:next.phase();
        var state=new State(next.plan(),phase,next.tick(),next.turn(),next.objective(),next.work(),exit,members);
        return new Result(new Step(state,decisions),reason,attempted,rescue);
    }
}
