package com.huntersandgates.platform.extensions;

/** Pure bounds for the native integer mana API. No balances or regeneration are stored here. */
public final class NativePercentRules {
    private NativePercentRules(){}
    public static int quote(double maximum,double percent){
        if(!Double.isFinite(maximum)||maximum<=0||!Double.isFinite(percent)||percent<=0||percent>100)return -1;
        double amount=Math.ceil(maximum*(percent/100.0));
        return amount>=1&&amount<=Integer.MAX_VALUE?(int)amount:-1;
    }
    public static boolean affordable(double current,double maximum,int quote,int reservePercent){
        return Double.isFinite(current)&&Double.isFinite(maximum)&&maximum>0&&quote>0
                &&reservePercent>=0&&reservePercent<=90&&current>=quote
                &&com.huntersandgates.power.NativeManaArithmetic.debit(current,quote).supported()
                &&current-quote>=maximum*(reservePercent/100.0);
    }
}
