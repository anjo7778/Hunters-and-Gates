package com.huntersandgates.families.sans.ranged;

/** Bounded paid output. Prices are quoted from this permitted work by
 * the existing ranged budget, never from the size of the mana reservoir. */
public final class RangedManifestationRules {
    public static final String ROOT="sans_authority";
    public static final double LOW_OUTPUT=.15;
    public static final int WORK_WEIGHT=1, INTERVAL_TICKS=20;
    public enum Intensity {
        LOW(LOW_OUTPUT),MEDIUM(.30),FULL(.50);
        public final double output;
        Intensity(double output){this.output=output;}
    }
    private RangedManifestationRules(){}

    public static double enhancedDamage(double original){
        return enhancedDamage(original,Intensity.LOW);
    }
    public static double enhancedDamage(double original,Intensity intensity){
        if(!Double.isFinite(original)||original<=0||original>Float.MAX_VALUE)
            throw new IllegalArgumentException("Finite positive original native damage required");
        return Math.min(Float.MAX_VALUE,original*(1+java.util.Objects.requireNonNull(intensity).output));
    }
    /** ATTUNED and absent old lineage do not grant the redesigned fight. */
    public static Intensity maximum(com.huntersandgates.policy.AuthorityLedger.Stage actualEarnedAuthority){
        if(actualEarnedAuthority==com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE)return Intensity.FULL;
        if(actualEarnedAuthority==com.huntersandgates.policy.AuthorityLedger.Stage.PARTIAL)return Intensity.MEDIUM;
        return Intensity.LOW;
    }
    public static int enhancedCapacity(int original,int hardLimit,Intensity intensity){
        if(original<1||hardLimit<original||hardLimit>384)throw new IllegalArgumentException("Bounded original capacity required");
        return intensity==null?original:Math.min(hardLimit,original+(int)Math.floor(original*intensity.output));
    }
    public static double combinedGravity(Intensity manifestation,double domainMultiplier){
        if(!Double.isFinite(domainMultiplier)||domainMultiplier<1||domainMultiplier>1.35)
            throw new IllegalArgumentException("Bounded paid Domain contribution required");
        return 1+Math.min(.50,(manifestation==null?0:manifestation.output)+domainMultiplier-1);
    }
    public static int resistedControl(int originalTicks,Intensity manifestation){
        if(originalTicks<=0)return originalTicks;
        double reduction=manifestation==null?.15:Math.min(.75,Math.max(.15,manifestation.output*1.5));
        return Math.max(1,(int)Math.ceil(originalTicks*(1-reduction)));
    }
    /** A current paid source may reduce an already-positive native dodge
     * quote, never create a free request or replace the original MP owner.
     * Low/Medium/Full derive7.5/15/25 percent from their actual paid output. */
    public static int dodgeCost(int original,Intensity intensity){
        if(original<1)throw new IllegalArgumentException("Positive original native dodge price required");
        if(intensity==null)return original;
        return Math.max(1,(int)Math.ceil(original*(1-intensity.output*.5)));
    }
    /** Provisional15/30/50 percent charge acceleration. Explicit native
     * Standard/Titan floors remain4/12 ticks; manual firing offsets are not
     * part of the charge and must be added unchanged by the same planner. */
    public static int gasterCharge(int original,boolean titan,Intensity intensity){
        int floor=titan?12:4;
        if(original<floor||original>240)throw new IllegalArgumentException("Bounded original Gaster charge required");
        return intensity==null?original:Math.max(floor,(int)Math.ceil(original*(1-intensity.output)));
    }

    /** The paid source owns one current interval, not saved power or a mana
     * balance. A missed interval cannot be recovered as free elapsed output. */
    public static final class PaidWindow {
        private int paidTick,attemptTick=-1;
        private boolean ended;
        public PaidWindow(int nativeEntryTick){
            if(nativeEntryTick<0||nativeEntryTick>Integer.MAX_VALUE-INTERVAL_TICKS)
                throw new IllegalArgumentException("Representable native entry tick required");
            paidTick=nativeEntryTick;
        }
        public int paidTick(){return paidTick;}
        public int dueTick(){return paidTick+INTERVAL_TICKS;}
        public boolean active(int now){return !ended&&attemptTick<0&&now>=paidTick&&now<dueTick();}
        public boolean beginPayment(int now){
            if(ended||attemptTick>=0||now!=dueTick()||now>Integer.MAX_VALUE-INTERVAL_TICKS)return false;
            attemptTick=now;return true;
        }
        public boolean confirmPayment(int now){
            if(ended||attemptTick!=now||now!=dueTick())return false;
            paidTick=now;attemptTick=-1;return true;
        }
        public void end(){ended=true;attemptTick=-1;}
    }
}
