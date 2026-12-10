package com.huntersandgates.test.mixin;

import com.huntersandgates.test.CreationFatigueObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CompoundTag.class)
public abstract class CreationFatigueObservationMixin {
    @WrapMethod(method="putInt",require=1)
    private void hg$observeCompletedFatigue(String key,int value,Operation<Void> original){
        var tag=(CompoundTag)(Object)this;
        boolean observed="hs_ai_fatigue".equals(key);
        int before=observed?tag.getInt(key):0;
        original.call(key,value);
        if(observed)CreationFatigueObservation.completed(tag,before,tag.getInt(key));
    }
}
