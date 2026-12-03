package com.huntersandgates.society.raid;

import java.util.*;

/** Generic, unscouted encounter forecast. The native threat requirement and roster are inputs;
 * this is never a source of native kills, HP, injury, fatigue, XP, loot or gate completion. */
public final class RaidEncounterForecast {
    private RaidEncounterForecast(){}

    public static ExpeditionProgress.State begin(UUID gate,long worldSeed,long start,long due,int rank,
            long nativeRequirement,boolean red,int interval,List<AbstractRaidPressure.Member> roster){
        return begin(gate,worldSeed,start,due,rank,nativeRequirement,red,interval,roster,RaidDungeonProfile.unknown(rank));
    }

    public static ExpeditionProgress.State begin(UUID gate,long worldSeed,long start,long due,int rank,
            long nativeRequirement,boolean red,int interval,List<AbstractRaidPressure.Member> roster,RaidDungeonProfile content){
        var plan=plan(gate,worldSeed,start,due,rank,red,interval,content);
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
            boolean red,int interval,RaidDungeonProfile content){
        if(content==null||content.rank()!=rank||gate==null||start<0||due<=start||rank<1||rank>9||interval<1||interval>1200
                ||due-start<=interval)throw new IllegalArgumentException("Invalid forecast window");
        int cadence=(int)Math.clamp((due-start)/12,interval,1200);
        // Definition red status can inform this local forecast, never the independent native resolver.
        boolean modeledRed=red||content.reviewed()&&content.red();
        int pressure=80+rank*10+(modeledRed?30:0);
        // Broad modeled work stages, not actual room count, spawn count, enemy resistance or boss phases.
        var objectives=List.of(new ExpeditionProgress.Objective(work(modeledRed?360:300,content.approachPercent()),pressure,50),
                new ExpeditionProgress.Objective(work(modeledRed?600:500,content.attritionPercent()),pressure+50,50),
                new ExpeditionProgress.Objective(work(modeledRed?840:700,content.objectivePercent()),pressure+100,50));
        long seed=worldSeed^gate.getMostSignificantBits()^Long.rotateLeft(gate.getLeastSignificantBits(),17)^start^Long.rotateLeft(due,11)^content.seedSalt();
        return new ExpeditionProgress.Plan(gate,seed,start,due,cadence,3,objectives);
    }

    private static int work(int base,int percent){return (base*percent+99)/100;}

    /** Validate the frozen scenario and exact participant identity against the current occupation.
     * Current native power/fatigue may evolve; the initial forecast capabilities are not native state. */
    public static boolean matches(ExpeditionProgress.State state,UUID gate,long worldSeed,long due,int rank,
            boolean red,int interval,List<AbstractRaidPressure.Member> roster){
        if(rank<1||rank>9)return false;
        return matches(state,gate,worldSeed,due,rank,red,interval,roster,RaidDungeonProfile.unknown(rank));
    }

    public static boolean matches(ExpeditionProgress.State state,UUID gate,long worldSeed,long due,int rank,
            boolean red,int interval,List<AbstractRaidPressure.Member> roster,RaidDungeonProfile content){
        if(state==null||roster==null||roster.size()!=state.members().size())return false;
        try{
            if(!state.plan().equals(plan(gate,worldSeed,state.plan().start(),due,rank,red,interval,content)))return false;
            var ids=new TreeSet<UUID>();
            for(var member:roster)if(member==null||!ids.add(member.id()))return false;
            return List.copyOf(ids).equals(state.members().stream().map(ExpeditionProgress.Member::id).toList());
        }catch(IllegalArgumentException ex){return false;}
    }
}
