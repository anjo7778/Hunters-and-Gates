package com.huntersandgates.families.sans.ranged;

import net.minecraft.world.phys.Vec3;

/** A bounded client prediction window for already paid neutral support only.
 * It cannot authorize a source, server movement, payment or new direction. */
public final class RangedNeutralSupport {
    private RangedNeutralSupport(){}
    public record Snapshot(int nativeTick,int receivedClientTick,long throughClientTick,int appliedClientTick,boolean active){}
    public static final class Window {
        private int nativeTick=-1,received=-1,applied=-1;private long through=-1;private double gravity;private boolean active;
        public boolean accept(int actualNativeTick,int actualClientTick,int paidTicks,double actualGravity){
            if(actualNativeTick<0||actualNativeTick<=nativeTick||actualClientTick<0||paidTicks<1||paidTicks>2
                    ||!Double.isFinite(actualGravity)||actualGravity<=0||actualGravity>1)return false;
            nativeTick=actualNativeTick;received=actualClientTick;through=(long)actualClientTick+paidTicks;gravity=actualGravity;active=true;return true;
        }
        public void expire(){active=false;}
        public boolean permit(int actualClientTick,double actualGravity,Vec3 actualVelocity,boolean ordinaryContext,boolean neutralInput){
            if(!ordinaryContext||!neutralInput){expire();return false;}
            if(actualClientTick>through)expire();
            if(!active||actualClientTick<=received||actualClientTick<=applied)return false;
            if(Double.compare(gravity,actualGravity)!=0||actualVelocity==null||!Double.isFinite(actualVelocity.lengthSqr())||Math.abs(actualVelocity.x)>1e-6||Math.abs(actualVelocity.z)>1e-6){expire();return false;}
            // Accept only zero or the one ordinary gravity/drag step after
            // zero. Stronger fall/knockback and unrelated motion pass through.
            if(Math.abs(actualVelocity.y)>1e-6&&Math.abs(actualVelocity.y+gravity*.98)>1e-6){expire();return false;}
            applied=actualClientTick;return true;
        }
        public Snapshot snapshot(){return new Snapshot(nativeTick,received,through,applied,active);}
    }
}
