package com.huntersandgates.citylife;

/** Construction may use surplus finite ore. Leave a full replacement
 * tool's raw iron, one coal and enough tool uses for ordinary recovery.
 * These counts authorize no stock or world mutation. */
final class MunicipalConstructionOrePolicy {
    static final int IRON_RESERVE=3, COAL_RESERVE=1, STONE_RESERVE=8;
    private MunicipalConstructionOrePolicy(){}
    static int reserve(boolean coal){return coal?COAL_RESERVE:IRON_RESERVE;}
    static int surplus(boolean coal,int held){return Math.max(0,held-reserve(coal));}
    static boolean needsExtraction(boolean coal,int held,int shortage){
        return shortage>0&&shortage<=16&&surplus(coal,held)<shortage;
    }
    static int offer(boolean coal,int totalHeld,int slotHeld,int requested){
        return Math.max(0,Math.min(Math.min(16,requested),Math.min(slotHeld,surplus(coal,totalHeld))));
    }
    static int toolReserve(int cobble,int iron,int coal){
        return Math.max(0,STONE_RESERVE-cobble)+Math.max(0,IRON_RESERVE-iron)+Math.max(0,COAL_RESERVE-coal);
    }
}
