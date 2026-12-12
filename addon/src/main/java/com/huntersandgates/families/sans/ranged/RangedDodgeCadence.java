package com.huntersandgates.families.sans.ranged;

/** Session-local actual movement fatigue, never a spendable energy/resource.
 * Native saved alias clocks own recovery; native payment owns every maneuver. */
final class RangedDodgeCadence {
    private int lastMovement=-1,heat,decayAt=-1;
    private void decay(int tick){
        if(tick<0||decayAt>tick)throw new IllegalArgumentException("Monotonic native tick required");
        if(decayAt<0){decayAt=tick;return;}
        int steps=(tick-decayAt)/20;heat=Math.max(0,heat-steps);decayAt+=steps*20;
    }
    int weightMultiplier(int tick){decay(tick);return 1+heat/4;}
    boolean available(int tick){return tick>=0&&tick>lastMovement;}
    void moved(int tick){
        if(!available(tick))throw new IllegalStateException("One actual maneuver per native tick");
        decay(tick);lastMovement=tick;heat=Math.min(8,heat+1);decayAt=tick;
    }
}
