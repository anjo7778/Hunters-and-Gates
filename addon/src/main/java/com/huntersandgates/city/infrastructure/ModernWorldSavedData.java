package com.huntersandgates.city.infrastructure;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Separate activation boundary: installing a newer addon never authorizes retroactive construction. */
public final class ModernWorldSavedData extends SavedData {
    public static final String NAME="huntersgates_modern_world",POLICY="modern_world_v3_ordered_feature_inputs";
    private static final String LEGACY_POLICY="modern_world_v1",ORDER_ONLY_POLICY="modern_world_v2_ordered_features";
    private final int schema;
    private final boolean enabled;
    private final String cities,roads,facilities,construction,rail;
    private final CompoundTag preserved;
    private final boolean unreadable;
    private ModernWorldSavedData(int schema,boolean enabled,String cities,String roads,String facilities,String construction,String rail,CompoundTag preserved,boolean unreadable){this.schema=schema;this.enabled=enabled;this.cities=cities;this.roads=roads;this.facilities=facilities;this.construction=construction;this.rail=rail;this.preserved=preserved;this.unreadable=unreadable;}
    public static ModernWorldSavedData create(boolean enabled,String cities,String roads,String facilities,String construction,String rail){
        if(enabled&&(!InfrastructurePlan.digest(cities)||!InfrastructurePlan.digest(roads)||!InfrastructurePlan.digest(facilities)||!InfrastructurePlan.digest(construction)||!InfrastructurePlan.digest(rail)))throw new IllegalArgumentException("Invalid modern-world components");
        var data=new ModernWorldSavedData(3,enabled,cities,roads,facilities,construction,rail,null,false);data.setDirty();return data;
    }
    public static ModernWorldSavedData disabled(){return create(false,"","","","","");}
    public static ModernWorldSavedData createAwakening(String cities,String roads,String facilities,String construction){
        for(String value:new String[]{cities,roads,facilities,construction})if(!InfrastructurePlan.digest(value))throw new IllegalArgumentException("Invalid Alpha 1 component identity");
        var data=new ModernWorldSavedData(4,true,cities,roads,facilities,construction,"",null,false);data.setDirty();return data;
    }
    public static ModernWorldSavedData unreadableFile(){return new ModernWorldSavedData(3,false,"","","","","",null,true);}
    public boolean healthy(){return preserved==null&&!unreadable;}
    public boolean enabled(){return healthy()&&enabled;}
    public boolean usesCanonicalFeatures(){return enabled()&&schema>=2;}
    public boolean usesCanonicalFeatureLight(){return enabled()&&schema>=3;}
    public boolean awakening(){return enabled()&&schema==4;}
    public boolean matches(String c,String r,String f,String p,String t){return enabled()&&cities.equals(c)&&roads.equals(r)&&facilities.equals(f)&&construction.equals(p)&&rail.equals(t);}
    public static ModernWorldSavedData load(CompoundTag tag,HolderLookup.Provider provider){
        try{
            InfrastructureSavedData.exact(tag,"schema","policy","enabled","cities","roads","facilities","construction","rail");
            int schema=InfrastructureSavedData.integer(tag,"schema");String policy=InfrastructureSavedData.string(tag,"policy",48);
            if(!(schema==1&&LEGACY_POLICY.equals(policy)||schema==2&&ORDER_ONLY_POLICY.equals(policy)||schema==3&&POLICY.equals(policy)
                    ||schema==4&&AwakeningSettlementPolicy.ID.equals(policy))
                    ||!tag.contains("enabled",Tag.TAG_BYTE)||tag.getByte("enabled")<0||tag.getByte("enabled")>1)throw new IllegalArgumentException("Unknown modern-world policy");
            boolean enabled=tag.getBoolean("enabled");String[] keys={"cities","roads","facilities","construction","rail"};String[] values=new String[5];
            for(int i=0;i<5;i++){
                if(!tag.contains(keys[i],Tag.TAG_STRING))throw new IllegalArgumentException("Invalid activation component");
                values[i]=tag.getString(keys[i]);
                boolean bound=enabled&&!(schema==4&&i==4);
                if(bound?!InfrastructurePlan.digest(values[i]):!values[i].isEmpty())throw new IllegalArgumentException("Invalid activation identity");
            }
            if(schema==4&&!enabled)throw new IllegalArgumentException("Inactive Alpha 1 activation has no supported policy");
            return new ModernWorldSavedData(schema,enabled,values[0],values[1],values[2],values[3],values[4],null,false);
        }catch(IllegalArgumentException invalid){return new ModernWorldSavedData(3,false,"","","","","",tag.copy(),false);}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        if(unreadable)throw new IllegalStateException("Unreadable modern-world activation cannot be overwritten");if(preserved!=null)return preserved.copy();
        tag.putInt("schema",schema);tag.putString("policy",schema==1?LEGACY_POLICY:schema==2?ORDER_ONLY_POLICY:schema==4?AwakeningSettlementPolicy.ID:POLICY);tag.putBoolean("enabled",enabled);tag.putString("cities",cities);tag.putString("roads",roads);tag.putString("facilities",facilities);tag.putString("construction",construction);tag.putString("rail",rail);return tag;
    }
}
