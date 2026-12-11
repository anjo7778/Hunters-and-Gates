package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.RangedLegacyChanceDodge;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.ICancellableEvent;
import net.solocraft.procedures.SenseEffectProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retire ONLY the old free chance-dodge procedure for adopted Sans owners.
 * Returning here leaves the incoming damage event unchanged and uncanceled. */
@Mixin(value=SenseEffectProcedure.class,remap=false)
abstract class RangedLegacyChanceDodgeMixin {
    @Inject(method="execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/Entity;)V",
            at=@At("HEAD"),cancellable=true,require=1,expect=1,allow=1)
    private static void huntersgates$retireUnpaidChanceDodge(ICancellableEvent event,LevelAccessor world,double x,double y,double z,DamageSource damage,Entity actor,CallbackInfo callback){
        if(RangedLegacyChanceDodge.retireNative(actor))callback.cancel();
    }
}
