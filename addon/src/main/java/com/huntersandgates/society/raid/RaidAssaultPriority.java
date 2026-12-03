package com.huntersandgates.society.raid;

import java.util.*;

/** Conservative shared assault target preference within the native eligible candidate list. */
public final class RaidAssaultPriority {
    public static final int MAX_CANDIDATES=16, MAX_ASSAULT=6;
    public record Target(UUID id,double distanceSquared,boolean reviewed,int urgency,int focus,
                         int healthPercent,int nativeThreatPercent){
        public Target{
            Objects.requireNonNull(id);
            if(!Double.isFinite(distanceSquared)||distanceSquared<0||urgency<0||urgency>2
                    ||focus<0||focus>MAX_ASSAULT||healthPercent<1||healthPercent>100
                    ||nativeThreatPercent<100||nativeThreatPercent>189)throw new IllegalArgumentException("Invalid assault target evidence");
        }
    }
    private RaidAssaultPriority(){}
    private static int score(Target t){
        if(t.urgency()==0&&t.focus()==0)return 0;
        // Threats to the player or a vulnerable squad member take precedence.
        // Finish a wounded enemy already engaged; never infer a boss phase.
        return 200*t.urgency()+10*t.focus()+(t.healthPercent()<=20?15:0)
                +(t.urgency()>0?(t.nativeThreatPercent()-100)/5:0);
    }
    /** Null means preserve the original native nearest-target selection unchanged. */
    public static UUID prefer(List<Target> targets,UUID nativeNearest){
        if(targets==null||targets.isEmpty()||targets.size()>MAX_CANDIDATES||nativeNearest==null)return null;
        var ids=new HashSet<UUID>();Target baseline=null;
        for(var t:targets){
            if(t==null||!ids.add(t.id()))return null;
            if(t.id().equals(nativeNearest))baseline=t;
        }
        if(baseline==null||!baseline.reviewed())return null;
        Target best=baseline;
        for(var t:targets){
            if(!t.reviewed()||t.id().equals(nativeNearest)||score(t)<score(baseline)+15)continue;
            if(score(t)>score(best)||score(t)==score(best)&&(t.distanceSquared()<best.distanceSquared()
                    ||t.distanceSquared()==best.distanceSquared()&&t.id().compareTo(best.id())<0))best=t;
        }
        return best==baseline?null:best.id();
    }
}
