package com.huntersandgates.society.raid;

import java.util.*;

/** Three tactical pressure stages inside a single native abstract resolution. No second resource or reward owner. */
public final class AbstractRaidPressure {
    public static final long MAX_NATIVE_POWER = 1_000_000_000L;
    public static final int MAX_MEMBERS = 50;
    public static final int MIN_PRESSURE = 80, MAX_PRESSURE = 160;

    public enum Phase {
        APPROACH(15,25,60,4,105), ATTRITION(35,55,10,6,110), OBJECTIVE(60,30,10,8,115);
        final int offense, endurance, reach, exertion, redPressure;
        Phase(int offense,int endurance,int reach,int exertion,int redPressure) {
            this.offense=offense;this.endurance=endurance;this.reach=reach;
            this.exertion=exertion;this.redPressure=redPressure;
        }
    }
    /** Capabilities derive from the actual registered combat role; native power already includes gear. */
    public record Member(UUID id,long nativePower,int offense,int endurance,int reach,int fatigue,
                         int discipline,int reliability,boolean injured) {
        public Member {
            Objects.requireNonNull(id);
            if(nativePower<0||nativePower>MAX_NATIVE_POWER||offense<1||offense>200
                    ||endurance<1||endurance>200||reach<1||reach>200||fatigue<0||fatigue>100
                    ||discipline<0||discipline>100||reliability<0||reliability>100)
                throw new IllegalArgumentException("Invalid native abstract combat capability");
        }
    }
    public record Stage(Phase phase,long effectivePower,long requiredPower,int forecastFatigue) {}
    public record Result(int pressurePercent,long adjustedRequirement,List<Stage> stages) {
        public Result { stages=List.copyOf(stages); }
    }
    private AbstractRaidPressure() {}

    /** The phases forecast attrition; they do not spend native fatigue, reroll outcomes or spawn enemies. */
    public static Result assess(List<Member> roster,long baseRequirement,boolean redGate) {
        Objects.requireNonNull(roster);
        if(roster.isEmpty()||roster.size()>MAX_MEMBERS||baseRequirement<1||baseRequirement>MAX_NATIVE_POWER)
            throw new IllegalArgumentException("Invalid native abstract encounter");
        long total=0;var ids=new HashSet<UUID>();
        int[] fatigue=new int[roster.size()];
        for(int i=0;i<roster.size();i++) {
            var member=Objects.requireNonNull(roster.get(i));
            if(!ids.add(member.id()))throw new IllegalArgumentException("Duplicate raid participant");
            total+=member.nativePower();fatigue[i]=member.fatigue();
        }
        var stages=new ArrayList<Stage>(Phase.values().length);
        long totalSuitability=0,worstSuitability=Long.MAX_VALUE;
        for(var phase:Phase.values()) {
            long effective=0;
            int pressure=redGate?phase.redPressure:100;
            long required=(baseRequirement*pressure+99)/100;
            for(int i=0;i<roster.size();i++) {
                var m=roster.get(i);
                int role=(m.offense()*phase.offense+m.endurance()*phase.endurance+m.reach()*phase.reach)/100;
                int cohesion=90+(m.discipline()+m.reliability())/10;
                long contribution=m.nativePower()*role/100;
                contribution=contribution*(100-fatigue[i]/4)/100;
                if(m.injured())contribution=contribution*75/100;
                effective+=contribution*cohesion/100;
            }
            // An underprepared squad is predicted to exert more effort in the next stage.
            int exertion=phase.exertion+(effective<required?6:0)+(redGate?2:0);
            int fatigueSum=0;
            for(int i=0;i<fatigue.length;i++){fatigue[i]=Math.min(100,fatigue[i]+exertion);fatigueSum+=fatigue[i];}
            stages.add(new Stage(phase,effective,required,fatigueSum/fatigue.length));
            long suitability=total==0?0:(effective*10_000/total)/pressure;
            totalSuitability+=suitability;worstSuitability=Math.min(worstSuitability,suitability);
        }
        long combined=(worstSuitability+totalSuitability/Phase.values().length)/2;
        int pressure=(int)Math.clamp((10_000+Math.max(1,combined)-1)/Math.max(1,combined),MIN_PRESSURE,MAX_PRESSURE);
        return new Result(pressure,(baseRequirement*pressure+99)/100,stages);
    }
}
