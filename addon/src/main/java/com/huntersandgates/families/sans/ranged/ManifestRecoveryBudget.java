package com.huntersandgates.families.sans.ranged;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Non-spendable evidence counters for ONE live paid Manifestation source.
 * This class neither owns nor writes mana/fatigue. The native adapter must
 * authenticate every upkeep payment and natural-recovery observation, exclude
 * login/death/refunds/stage/Manifestation bonuses from base recovery, and apply
 * at most the permitted additional gain through the original native owner.
 * Ending the source discards unused rounding; no refund or future cash exists. */
public final class ManifestRecoveryBudget {
    public enum Resource { PLAYER_MANA,NATIVE_NPC_FATIGUE }
    private static final BigDecimal HALF=new BigDecimal("0.5");
    private final Resource resource;
    private long paidUpkeep,lastUpkeep,lastNatural;
    private BigDecimal granted=BigDecimal.ZERO,rounding=BigDecimal.ZERO;
    private Permit pending;
    private boolean ended;
    public ManifestRecoveryBudget(Resource resource){this.resource=Objects.requireNonNull(resource);}

    /** Native adapter supplies a strictly increasing identity for an actual,
     * source-bound upkeep debit. Entry/attack costs are NOT upkeep credit. */
    public boolean upkeepPaid(long nativeEvent,int actualPaid){
        if(ended||nativeEvent<=lastUpkeep||actualPaid<=0)return false;
        long next;
        try{next=Math.addExact(paidUpkeep,actualPaid);}catch(ArithmeticException overflow){return false;}
        paidUpkeep=next;lastUpkeep=nativeEvent;return true;
    }
    private static BigDecimal exact(double value){
        if(!Double.isFinite(value)||value<0)throw new IllegalArgumentException("Actual finite native recovery required");
        return new BigDecimal(value);
    }
    private static double down(BigDecimal exact){
        double result=exact.doubleValue();
        if(!Double.isFinite(result))throw new IllegalArgumentException("Unrepresentable additional native recovery");
        if(new BigDecimal(result).compareTo(exact)>0)result=Math.nextDown(result);
        return Math.max(0,result);
    }
    /** One real natural-recovery callback, after existing stage recovery has
     * been handled separately. Room is the actual current native headroom.
     * NPC integer rounding can carry only a sub-point fraction across events. */
    public Permit naturalRecovery(long nativeEvent,double baseActuallyRecovered,double room){
        if(ended||pending!=null||nativeEvent<=lastNatural)throw new IllegalStateException("Stale, nested or ended native recovery");
        var base=exact(baseActuallyRecovered).multiply(HALF);var headroom=exact(room);
        lastNatural=nativeEvent;
        if(resource==Resource.NATIVE_NPC_FATIGUE)base=base.add(rounding);
        var costLimit=BigDecimal.valueOf(paidUpkeep).multiply(HALF).subtract(granted).max(BigDecimal.ZERO);
        var allowed=base.min(costLimit).min(headroom);
        if(resource==Resource.NATIVE_NPC_FATIGUE){
            allowed=allowed.setScale(0,RoundingMode.FLOOR);
            // Unused whole recovery is discarded, rather than banked for a burst.
            rounding=base.remainder(BigDecimal.ONE);
        }else rounding=BigDecimal.ZERO;
        pending=new Permit(this,down(allowed));return pending;
    }
    public static final class Permit implements AutoCloseable {
        private final ManifestRecoveryBudget owner;
        private final double maximum;
        private boolean closed;
        private Permit(ManifestRecoveryBudget owner,double maximum){this.owner=owner;this.maximum=maximum;}
        public double maximumAdditional(){return maximum;}
        /** Round the actual representable bank down when addition rounds up.
         * Decline the increment if even one ulp would exceed this permit. */
        public double playerBankAfter(double bank,double limit){
            if(owner.resource!=Resource.PLAYER_MANA||!permits(0)||!Double.isFinite(bank)||bank<0
                    ||!Double.isFinite(limit)||limit<bank)throw new IllegalArgumentException("Current player permit and finite bank required");
            double result=Math.min(limit,bank+maximum);
            if(result>bank&&!permits(result-bank))result=Math.nextDown(result);
            return result>bank&&permits(result-bank)?result:bank;
        }
        /** Check the actual representable native before/after delta BEFORE
         * applying it. Large double banks may permit no positive safe gain. */
        public boolean permits(double actual){
            return !closed&&!owner.ended&&owner.pending==this&&Double.isFinite(actual)&&actual>=0&&actual<=maximum
                    &&(owner.resource!=Resource.NATIVE_NPC_FATIGUE||Math.floor(actual)==actual);
        }
        /** Record only the increment actually applied by the native owner.
         * The adapter never reports a requested or hypothetical gain as paid. */
        public void committed(double actual){
            if(!permits(actual))throw new IllegalArgumentException("Additional native recovery exceeds its evidence bound");
            owner.granted=owner.granted.add(exact(actual));close();
        }
        @Override public void close(){if(!closed){closed=true;if(owner.pending==this)owner.pending=null;}}
    }
    public void end(){ended=true;rounding=BigDecimal.ZERO;if(pending!=null)pending.close();}
    public boolean withinPaidBound(){return granted.compareTo(BigDecimal.valueOf(paidUpkeep).multiply(HALF))<=0;}
}
