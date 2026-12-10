package com.huntersandgates.mixin;

import com.huntersandgates.progression.CheckedNativeMana;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.solocraft.util.ShadowHealingRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ShadowHealingRules.class,remap=false)
public abstract class NativeShadowHealingManaQuoteMixin {
    @Inject(method="manaCost(D)I",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void hg$checkedHealingQuote(double missing,CallbackInfoReturnable<Integer> result){
        if(!NativeStatProjectionConfig.enabled())return;
        result.setReturnValue(Double.isFinite(missing)&&missing<=0?0:CheckedNativeMana.checkedCeil(missing/ShadowHealingRules.HEALTH_PER_MANA));
    }
}
