package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeCoreCollectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;

/** Opt-in passive setter-attempt observation for the one armed original raid body. */
@Mixin(Mob.class)
public abstract class NativeSocietyCoreTargetObservationGameTests {
    @WrapMethod(method="setTarget(Lnet/minecraft/world/entity/LivingEntity;)V",require=1)
    private void huntersgates$observeTargetAssignment(LivingEntity target,Operation<Void> original){
        var assignment=NativeCoreCollectionObservation.beginTargetAssignment((Mob)(Object)this,target);
        boolean returned=false;
        try{original.call(target);returned=true;}
        finally{NativeCoreCollectionObservation.endTargetAssignment(assignment,returned);}
    }
}
