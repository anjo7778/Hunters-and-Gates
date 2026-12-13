package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.monarch.input.MonarchControlStatePacket;
import java.util.Objects;
import java.util.UUID;

/** Bounded owner-only display values. No target identity, current MP,
 * writable preference, cast permission or progression receipt crosses here. */
public record RangedHudSnapshot(UUID owner,UUID session,String world,long nativeTick,boolean available,
        int blasters,int blasterLimit,int bones,int boneLimit,int pending,
        String formation,String firing,String type,String bonePattern,String gravity,String spending,
        String actualFormation,String actualFiring,String actualType,int actualQuantity,
        boolean netObserved,double netMana,boolean recoveryObserved,double baseRecovery,double stageRecovery,
        String dodge,int dodgeTicks,boolean automaticDodge,boolean focusVisible,double karma,
        String manifestation,UUID manifestationSource,String domain,String gate,String verdict,UUID trial,double nativeMaximum) {
    public RangedHudSnapshot {
        Objects.requireNonNull(owner);Objects.requireNonNull(session);
        if(!finite(nativeMaximum)||available!=(nativeMaximum>0)
                ||world==null||world.length()>160||!world.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")||nativeTick<0
                ||blasters<0||blasters>144||blasterLimit<0||blasterLimit>72||bones<0||bones>768
                ||boneLimit<0||boneLimit>384||pending<0||pending>64||actualQuantity<0||actualQuantity>144||dodgeTicks<0
                ||!Double.isFinite(netMana)||!finite(baseRecovery)||!finite(stageRecovery)||!finite(karma))
            throw new IllegalArgumentException("Invalid bounded owner presentation");
        for(String value:new String[]{formation,firing,type,bonePattern,gravity,spending,actualFormation,actualFiring,actualType,dodge,manifestation,domain,gate,verdict})
            if(value==null||value.length()>32||!value.matches("[A-Z][A-Z_]*"))throw new IllegalArgumentException("Invalid display state");
        if(!netObserved&&netMana!=0||!recoveryObserved&&(baseRecovery!=0||stageRecovery!=0)
                ||!focusVisible&&karma!=0||manifestationSource==null&&!java.util.Set.of("IDLE","LOCKED","UNOBSERVED",
                    "JOB_REQUIRED","SKILL_REQUIRED","UNAVAILABLE").contains(manifestation))throw new IllegalArgumentException("Unobserved display values");
    }
    private static boolean finite(double value){return Double.isFinite(value)&&value>=0;}
    public boolean activity(){
        return available&&(blasters>0||bones>0||pending>0||actualQuantity>0||dodgeTicks>0||focusVisible
                ||manifestationSource!=null||trial!=null||domain.startsWith("ACTIVE")||gate.equals("ACTIVE")
                ||verdict.equals("COOLDOWN")||netObserved&&netMana<0);
    }
    public boolean belongsTo(MonarchControlStatePacket.State controls){
        return controls!=null&&controls.status()==MonarchControlStatePacket.Status.READY
                &&"sans".equals(controls.family())&&owner.equals(controls.owner())&&session.equals(controls.session());
    }
    /** A late live packet cannot undo an equal-tick withdrawal. */
    public boolean follows(RangedHudSnapshot prior){
        return prior==null||!session.equals(prior.session)||nativeTick>prior.nativeTick
                ||nativeTick==prior.nativeTick&&!available&&prior.available;
    }
    public RangedHudSnapshot unavailable(long tick,String dimension){
        return new RangedHudSnapshot(owner,session,dimension,tick,false,0,0,0,0,0,"AUTO","AUTO","AUTO","ADAPTIVE","WELL","UNOBSERVED",
                "UNOBSERVED","UNOBSERVED","UNOBSERVED",0,
                false,0,false,0,0,"UNOBSERVED",0,false,false,0,"UNOBSERVED",null,"UNOBSERVED","UNOBSERVED","UNOBSERVED",null,0);
    }
}
