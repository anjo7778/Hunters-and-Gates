package com.huntersandgates.citylife;

/** Keep nine cane for an ordinary lectern's paper and a tenth as a
 * replacement seed. Construction can only export actual excess stock. */
final class MunicipalConstructionCanePolicy {
    static final int HARDWARE_AND_SEED_RESERVE=10;
    private MunicipalConstructionCanePolicy(){}
    static int surplus(int held){return Math.max(0,held-HARDWARE_AND_SEED_RESERVE);}
    static boolean needsHarvest(int held,int shortage){
        return shortage>0&&shortage<=16&&surplus(held)<shortage;
    }
    static int offer(int totalHeld,int slotHeld,int requested){
        return Math.max(0,Math.min(Math.min(16,requested),Math.min(slotHeld,surplus(totalHeld))));
    }
}
