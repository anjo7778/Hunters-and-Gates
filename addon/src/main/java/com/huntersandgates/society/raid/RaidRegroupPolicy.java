package com.huntersandgates.society.raid;

import java.util.*;

/** Decide whether the assault group should defer starting a new fight.
 * The native no-assault-target branch owns all movement. This is not an exit or safety permit. */
public final class RaidRegroupPolicy {
    public static final int MAX_ENEMIES=4;
    public record Hunter(UUID id,int healthPercent,int fatigue,boolean engaged){
        public Hunter{
            Objects.requireNonNull(id);
            if(healthPercent<1||healthPercent>100||fatigue<0||fatigue>100)
                throw new IllegalArgumentException("Invalid regroup condition");
        }
    }
    public record Enemy(UUID id,boolean reviewed,boolean immediate){
        public Enemy{Objects.requireNonNull(id);}
    }
    private RaidRegroupPolicy(){}

    /** No new pursuit when one assault Hunter is critical or at least half are strained.
     * Never interrupt an existing engagement or dismiss incomplete/immediate hostile evidence. */
    public static boolean defer(List<Hunter> assault,List<Enemy> enemies){
        return defer(assault,enemies,false);
    }

    /** A verified withdrawal order may defer another distant pursuit even before exhaustion. */
    public static boolean defer(List<Hunter> assault,List<Enemy> enemies,boolean withdraw){
        if(assault==null||assault.size()<2||assault.size()>6||enemies==null||enemies.isEmpty()
                ||enemies.size()>MAX_ENEMIES)return false;
        var seen=new HashSet<UUID>();int strained=0;boolean critical=false;
        for(var hunter:assault){
            if(hunter==null||!seen.add(hunter.id())||hunter.engaged())return false;
            critical|=hunter.healthPercent()<=20;
            if(hunter.healthPercent()<=35||hunter.fatigue()>=85)strained++;
        }
        if(!withdraw&&!critical&&2*strained<assault.size())return false;
        for(var enemy:enemies)
            if(enemy==null||!seen.add(enemy.id())||!enemy.reviewed()||enemy.immediate())return false;
        return true;
    }
}
