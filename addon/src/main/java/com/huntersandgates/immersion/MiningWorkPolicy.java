package com.huntersandgates.immersion;

/** Pure conservation checks over actual native mining and storage counters. */
public final class MiningWorkPolicy {
    public static final int MAX_BATCH=64;
    private MiningWorkPolicy(){}
    /** Provisional conservative daily shipment fare: retain 100 gold, spend at most 10%, capped at 500. */
    public static long freightBudget(long treasury){
        if(treasury<=100)return 0;
        return Math.min(500,Math.min(treasury/10,treasury-100));
    }
    public static int offer(int stored,int maxStack){
        if(stored<=0||maxStack<=0)return 0;
        return Math.min(stored,Math.min(MAX_BATCH,maxStack));
    }
    public static int delivered(int offered,int before,int after){
        if(offered<0||offered>MAX_BATCH||before<0||after<before||(long)after-before>offered)
            throw new IllegalStateException("Native storage transfer violated conservation");
        return after-before;
    }
    public static boolean extracted(int reserveBefore,int reserveAfter,int totalBefore,int totalAfter,long tickBefore,long tickAfter){
        long delta=(long)totalAfter-totalBefore;
        return reserveBefore>=0&&reserveAfter>=0&&totalBefore>=0&&delta>0
                &&(long)reserveBefore-reserveAfter>=delta&&tickAfter>tickBefore;
    }
}
