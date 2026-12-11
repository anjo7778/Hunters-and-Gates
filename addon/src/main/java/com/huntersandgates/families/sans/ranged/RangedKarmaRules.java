package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedStatChannels;

/** Finite combat marks. These quantities are neither mana nor progression. */
public final class RangedKarmaRules {
    public static final int WINDOW_TICKS=20,HALF_LIFE_TICKS=200,MAX_IDLE_TICKS=1200;
    public static final double MAX_FRACTION=.25,WINDOW_FRACTION=.05,DAMAGE_FRACTION=.20;
    private RangedKarmaRules(){}
    private static void finite(double value){if(!Double.isFinite(value)||value<0||value>Float.MAX_VALUE)throw new IllegalArgumentException("Finite nonnegative native combat quantity required");}
    public static double maximum(double nativeHealth){finite(nativeHealth);return nativeHealth*MAX_FRACTION;}
    public static double decayed(double marks,int elapsed){
        finite(marks);if(elapsed<0)throw new IllegalArgumentException("Forward native interval required");
        return elapsed>MAX_IDLE_TICKS?0:marks*Math.pow(.5,elapsed/(double)HALF_LIFE_TICKS);
    }
    public static double gain(double actualLoss,double maximumHealth,double gainedInWindow,double paidDomainMultiplier,boolean actualRetaliation){
        finite(actualLoss);finite(maximumHealth);finite(gainedInWindow);
        if(!Double.isFinite(paidDomainMultiplier)||paidDomainMultiplier<1||paidDomainMultiplier>1.35)
            throw new IllegalArgumentException("Bounded current paid Domain contribution required");
        double remaining=Math.max(0,maximumHealth*WINDOW_FRACTION-gainedInWindow);
        return Math.min(remaining,actualLoss*DAMAGE_FRACTION*paidDomainMultiplier*(actualRetaliation?1.25:1));
    }
    public static double verdict(double marks,double selectedRawOutput,double opposingSoul){
        finite(marks);finite(selectedRawOutput);finite(opposingSoul);
        double resistance=selectedRawOutput/(selectedRawOutput+20+opposingSoul);
        return Math.min(marks,UncappedStatChannels.legacyMagic(24,selectedRawOutput))*resistance;
    }
}
