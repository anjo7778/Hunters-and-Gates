package com.huntersandgates.worldgen.provider;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

final class CityProviderSavedData extends SavedData {
    static final String NAME="huntersgates_city_provider";
    final CityProviderBinding binding;
    private final CompoundTag preserved;
    private CityProviderSavedData(CityProviderBinding binding,CompoundTag preserved){this.binding=binding;this.preserved=preserved;}
    static CityProviderSavedData create(CityProviderBinding binding){var data=new CityProviderSavedData(binding,null);data.setDirty();return data;}
    static CityProviderSavedData unreadable(){return new CityProviderSavedData(null,null);}
    static CityProviderSavedData load(CompoundTag nbt,HolderLookup.Provider registries){
        try{return new CityProviderSavedData(CityProviderBinding.load(nbt),null);}
        catch(RuntimeException bad){return new CityProviderSavedData(null,nbt.copy());}
    }
    @Override public CompoundTag save(CompoundTag target,HolderLookup.Provider registries){
        if(preserved!=null)return preserved.copy();
        if(binding==null)throw new IllegalStateException("Unreadable city provider data must not be overwritten");
        target.merge(binding.save());return target;
    }
}
