package com.huntersandgates.mixin;

import com.huntersandgates.progression.CheckedNativeMana;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve native type/rank/level pricing without saturating the final int. */
@Mixin(targets="net.solocraft.util.ShadowMonarchManager",remap=false)
public abstract class NativeShadowManaQuoteMixin {
    @WrapMethod(method="summonManaCost(Lnet/minecraft/nbt/CompoundTag;)I")
    private static int hg$checkedSummonQuote(CompoundTag shadow,Operation<Integer> original){
        if(!NativeStatProjectionConfig.enabled())return original.call(shadow);
        if(shadow==null||shadow.getInt("level")<0)return CheckedNativeMana.rejected();
        return CheckedNativeMana.checkedQuote(()->original.call(shadow));
    }
    @WrapOperation(method="summonManaCost(Lnet/minecraft/nbt/CompoundTag;)I",
            at=@At(value="INVOKE",target="Ljava/lang/Math;ceil(D)D"),require=1,allow=1)
    private static double hg$checkBeforeNativeNarrowing(double raw,Operation<Double> original){
        if(NativeStatProjectionConfig.enabled())CheckedNativeMana.checkedCeil(raw);
        return original.call(raw);
    }
}
