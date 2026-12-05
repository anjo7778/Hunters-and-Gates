package com.huntersandgates.test.mixin;

import com.huntersandgates.families.spirit_arsenal.gametest.ArsenalPlayerLifecycleObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Original method and event-dispatch call are forwarded once, including exceptional completion. */
@Mixin(ServerPlayer.class)
public abstract class ArsenalPlayerDeathObservationMixin {
    @WrapMethod(method="die(Lnet/minecraft/world/damagesource/DamageSource;)V",require=1,allow=1)
    private void huntersgates$arsenalDeath(DamageSource source,Operation<Void> original){
        Object token=null;
        try{token=ArsenalPlayerLifecycleObservation.beginDeath((ServerPlayer)(Object)this,source);}catch(Throwable ignored){}
        boolean returned=false;
        try{original.call(source);returned=true;}
        finally{try{ArsenalPlayerLifecycleObservation.endDeath(token,returned);}catch(Throwable ignored){}}
    }

    @WrapOperation(method="die(Lnet/minecraft/world/damagesource/DamageSource;)V",
            at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/CommonHooks;onLivingDeath(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)Z",remap=false),
            require=1,allow=1)
    private boolean huntersgates$arsenalDeathEvent(LivingEntity entity,DamageSource source,Operation<Boolean> original){
        Object token=null;
        try{token=ArsenalPlayerLifecycleObservation.beginDeathEvent(entity,source);}catch(Throwable ignored){}
        boolean returned=false,canceled=false;
        try{canceled=original.call(entity,source);returned=true;return canceled;}
        finally{try{ArsenalPlayerLifecycleObservation.endDeathEvent(token,returned,canceled);}catch(Throwable ignored){}}
    }
}
