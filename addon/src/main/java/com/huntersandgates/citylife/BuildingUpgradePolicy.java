package com.huntersandgates.citylife;

import java.util.Map;

/** Versioned, additive single-cell shop improvements. These are policy
 * coordinates, not proof of ownership, attendance, native stock or payment. */
enum BuildingUpgradePolicy {
    LIGHTING("shop_lighting_v1","minecraft:sea_lantern","ceiling lighting",256,1,6,4,6,1,Map.of()),
    STORAGE("shop_storage_v1","minecraft:barrel","additional storage",512,2,3,1,10,-1,
            Map.of("facing","east","open","false"));
    final String id,material,label;
    final long sales;
    final int bit,x,y,z,support;
    final Map<String,String> properties;
    BuildingUpgradePolicy(String id,String material,String label,long sales,int bit,int x,int y,int z,int support,
                          Map<String,String> properties){
        this.id=id;this.material=material;this.label=label;this.sales=sales;this.bit=bit;
        this.x=x;this.y=y;this.z=z;this.support=support;this.properties=Map.copyOf(properties);
    }
    static BuildingUpgradePolicy find(String id){
        for(var p:values())if(p.id.equals(id))return p;
        return null;
    }
    static boolean validMask(int mask){return mask>0&&(mask&~(LIGHTING.bit|STORAGE.bit))==0;}
    boolean recorded(int mask){return (mask&bit)!=0;}
    int record(int previous){return previous|bit;}
}
