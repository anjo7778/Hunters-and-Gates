package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.List;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

/** Conservative planning across explicit hypothetical matchups, not discovered dungeon content. */
public final class RaidContingency {
    public record Scenario(Context context,Risk risk) {}
    public record Report(TacticalRaidAssessment.Report baseline,Risk worst,List<Scenario> scenarios) {
        public Report { scenarios=List.copyOf(scenarios); }
        public boolean allReady(){return baseline.ready()==baseline.rosterSize()&&baseline.ready()>0;}
    }
    private RaidContingency(){}

    public static Report assessUnscouted(List<Member> roster,long required){
        var baseline=assess(roster,required,Context.UNKNOWN);
        var worst=baseline.risk();
        var scenarios=new ArrayList<Scenario>();
        for(var context:Context.values()){
            if(context==Context.UNKNOWN)continue;
            var risk=assess(roster,required,context).risk();
            if(risk.ordinal()>worst.ordinal())worst=risk;
            scenarios.add(new Scenario(context,risk));
        }
        return new Report(baseline,worst,scenarios);
    }
}
