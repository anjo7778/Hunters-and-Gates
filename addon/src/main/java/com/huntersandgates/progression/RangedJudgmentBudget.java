package com.huntersandgates.progression;

import java.util.Optional;

/** Pure, immutable admission quote for the redesigned kit. NOT a payment, spawn, or authority grant.
 * One snapshot drives output, price and capacity; native ownership must commit before activation. */
public final class RangedJudgmentBudget {
    private RangedJudgmentBudget() {}
    public static final int STANDARD_WEIGHT = 1, TITAN_WEIGHT = 3;
    public record Snapshot(double rawIntelligence, double availableMana, double dodgeReserve,
                           int capacity, int occupied, double regenPerSecond) {
        public Snapshot {
            if (!Double.isFinite(rawIntelligence) || rawIntelligence < 0 || rawIntelligence > UncappedProgressionRules.MAX_EXACT_INTEGER_STAT
                    || !Double.isFinite(availableMana) || availableMana < 0 || !Double.isFinite(dodgeReserve) || dodgeReserve < 0
                    || !Double.isFinite(regenPerSecond) || regenPerSecond < 0 || capacity < 0 || occupied < 0 || occupied > capacity)
                throw new IllegalArgumentException("Invalid combat snapshot");
        }
    }
    public record Plan(int standard, int titan, int capacityUsed, double outputRawIntelligence, int nativeManaCost) {}
    /** Pure selected-output price, shared by the kit's actual node/utility
     * work. It creates no resource balance, reservation, native debit or effect. */
    public record WorkPlan(int capacityUsed,double outputRawIntelligence,int nativeManaCost) {}
    public static Optional<WorkPlan> quoteWorkload(Snapshot s,int weight,double outputRawIntelligence,
                                                  double firingLoad,UncappedProgressionRules.Band band){
        if(s==null||weight<1||weight>s.capacity()-s.occupied()||band==null
                ||!Double.isFinite(outputRawIntelligence)||outputRawIntelligence<0||outputRawIntelligence>s.rawIntelligence()
                ||!Double.isFinite(firingLoad)||firingLoad<1)return Optional.empty();
        double availableOutput=UncappedStatChannels.linearChannel(s.rawIntelligence());
        double actualOutput=UncappedStatChannels.linearChannel(outputRawIntelligence);
        var cost=UncappedProgressionRules.quote(band,availableOutput,actualOutput,weight*firingLoad);
        if(cost.isEmpty()||cost.getAsInt()>s.availableMana())return Optional.empty();
        double remaining=s.availableMana()-cost.getAsInt();
        if(remaining<s.dodgeReserve()||!(remaining<s.availableMana())
                ||Math.abs((s.availableMana()-remaining)-cost.getAsInt())>1e-6)return Optional.empty();
        return Optional.of(new WorkPlan(weight,outputRawIntelligence,cost.getAsInt()));
    }
    /** No promise of a specific cast rate: native cooldown/charge still apply. */
    public static Optional<Plan> quoteBlasters(Snapshot s,int standard,int titan,double outputRawIntelligence,
                                              double firingLoad,UncappedProgressionRules.Band band){
        if(s==null||standard<0||titan<0||standard+(long)titan<1)return Optional.empty();
        long weight=standard+TITAN_WEIGHT*(long)titan;if(weight>Integer.MAX_VALUE)return Optional.empty();
        return quoteWorkload(s,(int)weight,outputRawIntelligence,firingLoad,band)
                .map(q->new Plan(standard,titan,q.capacityUsed(),q.outputRawIntelligence(),q.nativeManaCost()));
    }
    /** New source output may not use full caster Intelligence after a lower-output quote.
     * The plan contains effective INT after selection, before the damage square root. */
    public static float beamDamage(Plan plan, double base, boolean titan) {
        if (plan == null || (titan ? plan.titan() : plan.standard()) <= 0) throw new IllegalArgumentException("No such paid planned node");
        if(base!=12||plan.nativeManaCost()<1)throw new IllegalArgumentException("Original priced Gaster required");
        return gasterPulse(plan.outputRawIntelligence(),titan,1);
    }

    /** One pre-defense shot. This is neither a debit nor permission to fire.
     * Preserve ordinary float rounding at the Standard boundary. At the native
     * exact stat limit even a charged Titan stays below 3.1e8 per pulse.
     * 72 nodes times three such pulses fit in a finite native damage event. */
    public static float gasterPulse(double selected,boolean titan,double share){
        if(!Double.isFinite(selected)||selected<0||selected>UncappedProgressionRules.MAX_EXACT_INTEGER_STAT
                ||!Double.isFinite(share)||share<=0||share>2)
            throw new IllegalArgumentException("Invalid Gaster output or share");
        float standard=(float)(12.0+.65*Math.sqrt(selected));
        double amount=standard*(titan?2.5:1.0)*share;
        if(!Double.isFinite(amount)||amount>Float.MAX_VALUE||(float)amount<=0)
            throw new IllegalArgumentException("Unrepresentable Gaster pulse");
        return (float)amount;
    }
    public enum Spending { EMERGENCY, CONSERVATIVE, BALANCED, AGGRESSIVE, OVERWHELMING }
    /** Read-only recommendation using actual permitted rolling regeneration and existing commitments.
     * High regeneration is not future cash: a new cast still needs an immediate native payment. */
    public static Spending strategy(Snapshot s, double committedPerSecond) {
        if (s == null || !Double.isFinite(committedPerSecond) || committedPerSecond < 0) throw new IllegalArgumentException("Invalid load");
        if (s.availableMana() <= s.dodgeReserve()) return Spending.EMERGENCY;
        if (committedPerSecond == 0) return s.regenPerSecond() == 0 ? Spending.BALANCED : Spending.AGGRESSIVE;
        double ratio = s.regenPerSecond() / committedPerSecond;
        if (ratio < .4) return Spending.CONSERVATIVE;
        if (ratio < 1) return Spending.BALANCED;
        return ratio >= 1.5 ? Spending.OVERWHELMING : Spending.AGGRESSIVE;
    }
}
