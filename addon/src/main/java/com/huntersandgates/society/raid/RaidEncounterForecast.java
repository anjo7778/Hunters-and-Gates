package com.huntersandgates.society.raid;

import java.util.*;

/** Generic, unscouted encounter forecast. The native threat requirement and roster are inputs;
 * this is never a source of native kills, HP, injury, fatigue, XP, loot or gate completion. */
public final class RaidEncounterForecast {
    private RaidEncounterForecast(){}

    public static ExpeditionProgress.State begin(UUID gate,long worldSeed,long start,long due,int rank,
            long nativeRequirement,boolean red,int interval,List<AbstractRaidPressure.Member> roster){
        var plan=plan(gate,worldSeed,start,due,rank,red,interval);
        if(nativeRequirement<1||nativeRequirement>AbstractRaidPressure.MAX_NATIVE_POWER
                ||roster==null||roster.isEmpty()||roster.size()>ExpeditionProgress.MAX_MEMBERS)
            throw new IllegalArgumentException("Invalid forecast roster or native requirement");
        var members=new ArrayList<ExpeditionProgress.Member>();
        for(var m:roster){
            if(m.nativePower()<1)throw new IllegalArgumentException("Unmeasured member power");
            int cohesion=90+(m.discipline()+m.reliability())/10;
            int offense=capability(m.nativePower(),m.offense(),cohesion,nativeRequirement);
            int guard=capability(m.nativePower(),m.endurance(),cohesion,nativeRequirement);
            members.add(new ExpeditionProgress.Member(m.id(),offense,guard,(m.reach()+1)/2,
                    m.injured()?65:100,m.fatigue()));
        }
        return ExpeditionProgress.start(plan,members);
    }

    private static int capability(long power,int role,int cohesion,long requirement){
        // Normalize to the native team threshold; bounded local forecast units, not combat stats.
        return (int)Math.clamp(power*250L*role*cohesion/(10_000L*requirement),1,1000);
    }

    private static ExpeditionProgress.Plan plan(UUID gate,long worldSeed,long start,long due,int rank,
            boolean red,int interval){
        if(gate==null||start<0||due<=start||rank<1||rank>9||interval<1||interval>1200
                ||due-start<=interval)throw new IllegalArgumentException("Invalid forecast window");
        int cadence=(int)Math.clamp((due-start)/12,interval,1200);
        int pressure=80+rank*10+(red?30:0);
        // Generic workload hypotheses, never claims about actual rooms or enemy types.
        var objectives=List.of(new ExpeditionProgress.Objective(red?360:300,pressure,50),
                new ExpeditionProgress.Objective(red?600:500,pressure+50,50),
                new ExpeditionProgress.Objective(red?840:700,pressure+100,50));
        long seed=worldSeed^gate.getMostSignificantBits()^Long.rotateLeft(gate.getLeastSignificantBits(),17)^start^Long.rotateLeft(due,11);
        return new ExpeditionProgress.Plan(gate,seed,start,due,cadence,3,objectives);
    }

    /** Validate the frozen scenario and exact participant identity against the current occupation.
     * Current native power/fatigue may evolve; the initial forecast capabilities are not native state. */
    public static boolean matches(ExpeditionProgress.State state,UUID gate,long worldSeed,long due,int rank,
            boolean red,int interval,List<AbstractRaidPressure.Member> roster){
        if(state==null||roster==null||roster.size()!=state.members().size())return false;
        try{
            if(!state.plan().equals(plan(gate,worldSeed,state.plan().start(),due,rank,red,interval)))return false;
            var ids=new TreeSet<UUID>();
            for(var member:roster)if(member==null||!ids.add(member.id()))return false;
            return List.copyOf(ids).equals(state.members().stream().map(ExpeditionProgress.Member::id).toList());
        }catch(IllegalArgumentException ex){return false;}
    }
}
