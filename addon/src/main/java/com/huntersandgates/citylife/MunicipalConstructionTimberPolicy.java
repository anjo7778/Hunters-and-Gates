package com.huntersandgates.citylife;

/** A conservative four-log reserve covers ordinary table and lectern wood
 * before construction consumes regional oak. No stock is granted by this
 * policy; harvest and freight always operate on the original live barrel. */
final class MunicipalConstructionTimberPolicy {
    static final int HARDWARE_RESERVE=4;
    private MunicipalConstructionTimberPolicy(){}
    static int surplus(int held){return Math.max(0,held-HARDWARE_RESERVE);}
    static boolean needsHarvest(int held,int shortage){
        return shortage>0&&shortage<=16&&surplus(held)<shortage;
    }
    static int offer(int totalHeld,int slotHeld,int requested){
        return Math.max(0,Math.min(Math.min(16,requested),Math.min(slotHeld,surplus(totalHeld))));
    }
}
