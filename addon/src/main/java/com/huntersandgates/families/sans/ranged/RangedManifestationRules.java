package com.huntersandgates.families.sans.ranged;

/** Provisional Low output only. Prices are quoted from this permitted work by
 * the existing ranged budget, never from the size of the mana reservoir. */
public final class RangedManifestationRules {
    public static final String ROOT="sans_authority";
    public static final double LOW_OUTPUT=.15;
    public static final int WORK_WEIGHT=1, INTERVAL_TICKS=20;
    private RangedManifestationRules(){}

    public static double enhancedDamage(double original){
        if(!Double.isFinite(original)||original<=0||original>Float.MAX_VALUE)
            throw new IllegalArgumentException("Finite positive original native damage required");
        return Math.min(Float.MAX_VALUE,original*(1+LOW_OUTPUT));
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
