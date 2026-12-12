package com.huntersandgates.families.sans.ranged;

final class RangedManifestIntensity {
    private RangedManifestIntensity(){}
    // Round the discount down, leaving every real maneuver positively priced.
    static int dodgePrice(int nativePrice,int tier){
        if(nativePrice<1||tier<0||tier>3)throw new IllegalArgumentException("Invalid defensive quote");
        return nativePrice-(int)((long)nativePrice*tier/12);
    }
    static double soulReceived(int tier){
        if(tier<0||tier>3)throw new IllegalArgumentException("Invalid soul tier");
        return switch(tier){case 0->.90;case 1->.75;case 2->.50;default->.25;};
    }
    // Commit only a bounded acceleration to the initial wind-up. A paid
    // sequence keeps its original spacing, even after a later tier change.
    static int chargeTicks(int ordinary,int tier){
        if(tier<0||tier>3||ordinary<1||ordinary>1024)throw new IllegalArgumentException("Invalid charge");
        return ordinary-ordinary*tier/12;
    }
    static int capacity(int base,int tier){
        if(base<1||base>256||tier<0||tier>3)throw new IllegalArgumentException("Invalid capacity");
        // Fractional points cannot admit another node. Always start from
        // earned limits, never from an already boosted ledger or HUD value.
        return base+base*tier/6;
    }
    static double outputFactor(int tier){
        if(tier<0||tier>3)throw new IllegalArgumentException("Invalid output tier");
        return 1+tier/6.0;
    }
    // Provisional, bounded passive and powered reductions. No immunity.
    static double receivedFraction(int tier){
        return switch(tier){case 0->.90;case 1->.85;case 2->.80;case 3->.75;
            default->throw new IllegalArgumentException("Unknown paid Manifestation intensity");};
    }
}
