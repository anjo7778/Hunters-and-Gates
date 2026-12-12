package com.huntersandgates.families.sans.ranged;

import net.minecraft.world.phys.Vec3;

/** A bounded client prediction window for already paid neutral support only.
 * It cannot authorize a source, server movement, payment or new direction. */
public final class RangedNeutralSupport {
    private RangedNeutralSupport(){}
    public record Snapshot(int nativeTick,int receivedClientTick,long throughClientTick,int appliedClientTick,boolean active){}
    public static final class Window {
        private int nativeTick=-1,received=-1,applied=-1;private long through=-1;private double gravity;private boolean active;
        private double initialRise;
        public boolean accept(int actualNativeTick,int actualClientTick,int paidTicks,double actualGravity){
            return accept(actualNativeTick,actualClientTick,paidTicks,actualGravity,0);
        }
        public boolean accept(int actualNativeTick,int actualClientTick,int paidTicks,double actualGravity,int wireRise){
            if(wireRise!=0&&(wireRise<24||wireRise>320||wireRise/8000.0>=actualGravity))return false;
            if(actualNativeTick<0||actualNativeTick<=nativeTick||actualClientTick<0||paidTicks<1||paidTicks>2
                    ||!Double.isFinite(actualGravity)||actualGravity<=0||actualGravity>1)return false;
            initialRise=wireRise/8000.0;nativeTick=actualNativeTick;received=actualClientTick;through=(long)actualClientTick+paidTicks;gravity=actualGravity;active=true;return true;
        }
        public void expire(){active=false;}
        public boolean permit(int actualClientTick,double actualGravity,Vec3 actualVelocity,boolean ordinaryContext,boolean neutralInput){
            if(!ordinaryContext||!neutralInput){expire();return false;}
            if(actualClientTick>through)expire();
            if(!active||actualClientTick<=received||actualClientTick<=applied)return false;
            if(Double.compare(gravity,actualGravity)!=0||actualVelocity==null||!Double.isFinite(actualVelocity.lengthSqr())||Math.abs(actualVelocity.x)>1e-6||Math.abs(actualVelocity.z)>1e-6){expire();return false;}
            // Do not cancel or replay the server's small upward correction.
            // Only arrest its exact first post-travel gravity step. The next
            // service, if still paid, again requires ordinary zero support.
            if(initialRise>0){
                if(Math.abs(actualVelocity.y-initialRise)<=1e-6)return false;
                if(Math.abs(actualVelocity.y-(initialRise-gravity)*.98)>1e-6){expire();return false;}
                initialRise=0;applied=actualClientTick;return true;
            }
            // Stronger fall/knockback and unrelated motion pass through.
            if(Math.abs(actualVelocity.y)>1e-6&&Math.abs(actualVelocity.y+gravity*.98)>1e-6){expire();return false;}
            applied=actualClientTick;return true;
        }
        public Snapshot snapshot(){return new Snapshot(nativeTick,received,through,applied,active);}
    }
}
