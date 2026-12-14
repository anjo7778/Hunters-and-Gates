package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NationalFeatureOrder;
import com.yucareux.tellus.worldgen.EarthBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value=EarthBiomeSource.class,remap=false)
public abstract class NationalTellusSourceMixin implements NationalFeatureOrder.Source {
    @Unique private volatile boolean hg$orderedNationalSource;
    @Override public void hg$bindFeatureOrder(){hg$orderedNationalSource=true;}
    @Override public boolean hg$orderedFeatures(){return hg$orderedNationalSource;}
}
