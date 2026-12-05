package com.huntersandgates.worldgen;

import java.util.function.BooleanSupplier;

/** A finite native queue pass; it never completes generation or releases claims. */
public final class CityGenerationNativeBudget {
    private CityGenerationNativeBudget(){}
    public static BooleanSupplier limit(BooleanSupplier nativeBudget,int allowance){
        if(nativeBudget==null||allowance<=0)throw new IllegalArgumentException("A native budget and positive allowance are required");
        return new BooleanSupplier(){
            private int remaining=allowance;
            @Override public boolean getAsBoolean(){
                if(remaining==0)return false;
                remaining--;
                return nativeBudget.getAsBoolean();
            }
        };
    }
}
