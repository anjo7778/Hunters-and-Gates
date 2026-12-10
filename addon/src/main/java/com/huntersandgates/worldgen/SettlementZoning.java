package com.huntersandgates.worldgen;

/** Effective settlement scale after terrain admission. Native platmaps remain 160 blocks and at most32 districts. */
public record SettlementZoning(Band band,int maximumFloors,int districts) {
    public enum Band {TOWN,CITY,LARGE_CITY}
    public static SettlementZoning forRadius(int radius){
        if(radius<16||radius>2048)throw new IllegalArgumentException("Unsupported admitted native city radius");
        int districts=Math.max(1,Math.min(32,(int)Math.ceil(radius/80.0)));
        if(radius<320)return new SettlementZoning(Band.TOWN,radius<160?4:6,districts);
        if(radius<640)return new SettlementZoning(Band.CITY,12,districts);
        return new SettlementZoning(Band.LARGE_CITY,24,districts);
    }
}
