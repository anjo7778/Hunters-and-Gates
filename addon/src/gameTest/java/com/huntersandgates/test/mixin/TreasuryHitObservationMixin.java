package com.huntersandgates.test.mixin;

import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.families.gate_of_babylon.gametest.TreasuryDamageObservation;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The original call and its throwable run once; observation has no replacement result. */
@Mixin(value=TreasuryController.class,remap=false)
abstract class TreasuryHitObservationMixin {
    @WrapOperation(method="serverTick(Lcom/huntersandgates/platform/extensions/FamilyExecution;I)V",
            at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/extensions/FamilyExecution;hit(Lnet/minecraft/world/entity/LivingEntity;D)Z",remap=false),
            require=1,allow=1,remap=false)
    private boolean huntersgates$observeTreasuryHit(FamilyExecution execution,LivingEntity target,double damage,Operation<Boolean> original) {
        var call=TreasuryDamageObservation.beginHit((TreasuryController)(Object)this,execution,target,damage);
        boolean returned=false,result=false;Throwable thrown=null;
        try { result=original.call(execution,target,damage);returned=true;return result; }
        catch(RuntimeException|Error failure){thrown=failure;throw failure;}
        finally { TreasuryDamageObservation.endHit(call,returned,result,thrown); }
    }
}
