package com.huntersandgates.formation;

import com.huntersandgates.progression.AutomationControls;
import java.util.*;

/** A persistent stance has its own small allocation, independent of manually cast walls. */
public final class JudgmentAllocation {
    public static final int MAXIMUM=16;
    public enum Role { GUARD,BLASTER,BONE }
    private JudgmentAllocation(){}
    public static List<Role> plan(AutomationControls controls,int threats,double strongestHealth,boolean counter){
        int limit=Math.min(MAXIMUM,controls.maximumConstructs());
        if(threats<=0)return controls.defense()?List.of(Role.GUARD):List.of();
        int desired=Math.min(limit,Math.min(16,1+Math.min(6,threats)*2+(strongestHealth>80?3:0)));
        var result=new ArrayList<Role>();
        boolean offense=controls.offense()||counter;
        if(controls.priority()==AutomationControls.Priority.OFFENSE&&offense)result.add(Role.BLASTER);
        if(controls.defense()&&result.size()<desired)result.add(Role.GUARD);
        if(offense&&result.size()<desired)result.add(Role.BLASTER);
        if(controls.offense()&&controls.bones()&&result.size()<desired)result.add(Role.BONE);
        if(controls.priority()==AutomationControls.Priority.DEFENSE&&controls.defense()&&result.size()<desired)result.add(Role.GUARD);
        while(result.size()<desired){
            if(offense)result.add(Role.BLASTER);
            else break;
        }
        return List.copyOf(result);
    }
}
