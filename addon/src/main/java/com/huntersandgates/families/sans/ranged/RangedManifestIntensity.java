package com.huntersandgates.families.sans.ranged;

final class RangedManifestIntensity {
    private RangedManifestIntensity(){}
    // Provisional, bounded passive and powered reductions. No immunity.
    static double receivedFraction(int tier){
        return switch(tier){case 0->.90;case 1->.85;case 2->.80;case 3->.75;
            default->throw new IllegalArgumentException("Unknown paid Manifestation intensity");};
    }
}
