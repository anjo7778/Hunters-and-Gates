package com.huntersandgates.progression;

/** Checked arithmetic for the existing integer native quote and double MP bank.
 * DENIED is accepted only together with the native affordability/payment guards.
 * It must never be passed to the unguarded SLR negative-is-free implementation. */
public final class CheckedNativeMana {
    public static final int DENIED = -1;
    private CheckedNativeMana() {}
    private static final ThreadLocal<QuoteFrame> QUOTES=new ThreadLocal<>();
    private static final class QuoteFrame { final QuoteFrame parent; boolean denied;
        QuoteFrame(QuoteFrame parent){this.parent=parent;} }

    /** Scope only arithmetic: a caller's minimum floor must not hide a rejected
     * nested native conversion. This grants no payment or effect permission. */
    public static int checkedQuote(java.util.function.IntSupplier original){
        var previous=QUOTES.get();var frame=new QuoteFrame(previous);QUOTES.set(frame);
        try {int value=original.getAsInt();return frame.denied?DENIED:value;}
        finally {if(previous==null)QUOTES.remove();else QUOTES.set(previous);}
    }
    public static int rejected(){
        for(var frame=QUOTES.get();frame!=null;frame=frame.parent)frame.denied=true;
        return DENIED;
    }
    public static int checkedCeil(double value){
        double rounded=Math.ceil(value);
        return !Double.isFinite(value)||value<0||rounded>Integer.MAX_VALUE?rejected():(int)rounded;
    }
    /** Preserve the native insufficient-funds path, including partial drains.
     * Reject malformed inputs and affordable debits that cannot change MP. */
    public static boolean safeAttempt(double balance,double amount,double tolerance){
        if(!finiteNonnegative(balance)||!finiteNonnegative(amount)||!finiteNonnegative(tolerance))return false;
        if(amount==0||balance+tolerance<amount)return true;
        double after=Math.max(0,balance-amount);
        return after<balance&&Math.abs((balance-after)-amount)<=tolerance;
    }

    public static int quote(double basis, double fraction, int floor, double stageLoad,
                            double targetLoad, double modifier) {
        if (!finiteNonnegative(basis) || !Double.isFinite(fraction) || fraction <= 0 || floor <= 0
                || !Double.isFinite(stageLoad) || stageLoad < 1
                || !Double.isFinite(targetLoad) || targetLoad < 1
                || !Double.isFinite(modifier) || modifier <= 0) return rejected();
        double value = Math.ceil(Math.max(floor, basis * fraction) * stageLoad * targetLoad * modifier);
        return !Double.isFinite(value) || value < 1 || value > Integer.MAX_VALUE ? rejected() : (int)value;
    }

    public static boolean payable(double balance, int amount) {
        if (amount < 0 || !finiteNonnegative(balance) || balance < amount) return false;
        if (amount == 0) return true;
        double after = balance - amount;
        // Match native rounding only within its ordinary fractional-stat tolerance.
        // A huge bank that cannot represent this actual debit is never a free cast.
        return after < balance && after >= 0 && Math.abs((balance - after) - amount) <= 1e-6;
    }

    private static boolean finiteNonnegative(double value) { return Double.isFinite(value) && value >= 0; }
}
