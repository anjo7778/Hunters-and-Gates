package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.ranged.RangedHostileDamageObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.ICancellableEvent;
import net.solocraft.procedures.BeforePlayerHurtProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve both original SLR hurt calls, arguments and return values. Only
 * observe their exact cancelled-event custody for the native Karma wrapper. */
@Mixin(value=BeforePlayerHurtProcedure.class,remap=false)
public abstract class RangedNativeDamageConversionMixin {
    @WrapOperation(method="execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;D)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            remap=false,require=2,expect=2,allow=2)
    private static boolean huntersgates$originalConversion(Entity actual,DamageSource converted,float amount,Operation<Boolean> original,
            @Local(argsOnly=true) ICancellableEvent event,@Local(argsOnly=true) LevelAccessor world,@Local(argsOnly=true) DamageSource incoming,
            @Local(argsOnly=true,ordinal=0) Entity victim,@Local(argsOnly=true,ordinal=1) Entity attacker){
        RangedHostileDamageObservation.Conversion scope=null;
        try{if(actual==victim)scope=RangedHostileDamageObservation.beginNativeConversion(event,world,incoming,victim,attacker,converted,amount);}
        catch(RuntimeException failure){System.getLogger("SansHostileKarma").log(System.Logger.Level.ERROR,"Original conversion observation unavailable; native damage proceeds unchanged",failure);}
        try{return original.call(actual,converted,amount);}finally{if(scope!=null)scope.close();}
    }
}
