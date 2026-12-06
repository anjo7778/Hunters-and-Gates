package com.huntersandgates.test.mixin;

import com.huntersandgates.families.gate_of_babylon.gametest.TreasuryDamageObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** All original hurt attempts on the exact fixture target, including ordinary rejected attacks. */
@Mixin(LivingEntity.class)
abstract class TreasuryTargetDamageObservationMixin {
    @Shadow protected float lastHurt;
    @WrapMethod(method="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",require=1)
    private boolean huntersgates$observeOriginalTargetHurt(DamageSource source,float amount,Operation<Boolean> original) {
        var call=TreasuryDamageObservation.beginHurt((LivingEntity)(Object)this,source,amount,lastHurt);
        boolean returned=false,result=false;Throwable thrown=null;
        try { result=original.call(source,amount);returned=true;return result; }
        catch(RuntimeException|Error failure){thrown=failure;throw failure;}
        finally { TreasuryDamageObservation.endHurt(call,lastHurt,returned,result,thrown); }
    }
}
