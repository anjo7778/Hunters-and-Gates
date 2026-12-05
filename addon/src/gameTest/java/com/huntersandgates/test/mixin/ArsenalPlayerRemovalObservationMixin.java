package com.huntersandgates.test.mixin;

import com.huntersandgates.families.spirit_arsenal.gametest.ArsenalPlayerLifecycleObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Records the original supplied reason and actual field outcome without replaying its native guard. */
@Mixin(Entity.class)
public abstract class ArsenalPlayerRemovalObservationMixin {
    @Shadow private Entity.RemovalReason removalReason;

    @WrapMethod(method="setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V",require=1,allow=1)
    private void huntersgates$arsenalRemoval(Entity.RemovalReason reason,Operation<Void> original){
        Object token=null;
        try{token=ArsenalPlayerLifecycleObservation.beginRemoval((Entity)(Object)this,reason,this.removalReason);}catch(Throwable ignored){}
        boolean returned=false;
        try{original.call(reason);returned=true;}
        finally{try{ArsenalPlayerLifecycleObservation.endRemoval(token,this.removalReason,returned);}catch(Throwable ignored){}}
    }
}
