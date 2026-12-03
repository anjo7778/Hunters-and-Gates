package com.huntersandgates.immersion;

/** Pure native material processing bounds; no Minecraft runtime link. */
public final class IndustrialMaterialPolicy {
    private IndustrialMaterialPolicy(){}
    public static long budget(long wallet){
        if(wallet<=100)return 0;
        return Math.min(500,Math.min(wallet/10,wallet-100));
    }
    public static int batches(int count,int inputSize,int outputCount,int outputLimit){
        if(count<=0||count>64||inputSize<=0||inputSize>9||count%inputSize!=0
                ||outputCount<=0||outputLimit<=0||outputLimit>64)return 0;
        int batches=count/inputSize;
        return (long)batches*outputCount<=outputLimit?batches:0;
    }

}
