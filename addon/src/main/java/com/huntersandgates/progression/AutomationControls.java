package com.huntersandgates.progression;

import java.util.Objects;

/** Character-owned preferences for an acquired family's supported autonomous mechanics. */
public record AutomationControls(boolean offense,boolean defense,boolean protectAllies,boolean counters,
        boolean bones,boolean emergency,boolean reposition,int range,int maximumConstructs,int reservePercent,
        Priority priority,TargetPreference targets){
    public enum Priority { DEFENSE,BALANCED,OFFENSE }
    public enum TargetPreference { THREATS_TO_ALLIES,CLOSEST,STRONGEST }
    public static final AutomationControls DEFAULT=new AutomationControls(true,true,true,true,true,true,true,
            16,8,25,Priority.DEFENSE,TargetPreference.THREATS_TO_ALLIES);
    public AutomationControls{
        Objects.requireNonNull(priority);Objects.requireNonNull(targets);
        if(range<6||range>32||maximumConstructs<1||maximumConstructs>16||reservePercent<0||reservePercent>90)
            throw new IllegalArgumentException("Autonomous range, allocation or native resource reserve is out of bounds");
    }
    public AutomationControls toggle(String option,boolean enabled){
        if(!java.util.Set.of("offense","defense","allies","counters","bones","emergency","reposition").contains(option))throw new IllegalArgumentException("Unknown family control");
        return new AutomationControls(option.equals("offense")?enabled:offense,option.equals("defense")?enabled:defense,
                option.equals("allies")?enabled:protectAllies,option.equals("counters")?enabled:counters,
                option.equals("bones")?enabled:bones,option.equals("emergency")?enabled:emergency,
                option.equals("reposition")?enabled:reposition,range,maximumConstructs,reservePercent,priority,targets);
    }
    public AutomationControls limits(int range,int constructs,int reserve){return new AutomationControls(offense,defense,protectAllies,counters,bones,emergency,reposition,range,constructs,reserve,priority,targets);}
    public AutomationControls priorities(Priority priority,TargetPreference targets){return new AutomationControls(offense,defense,protectAllies,counters,bones,emergency,reposition,range,maximumConstructs,reservePercent,priority,targets);}
}
