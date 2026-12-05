package com.huntersandgates.test.mixin;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.test.NativeSocietySparringGameTests;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Isolated test-mod observation; no production witness fields are read or changed. */
@Mixin(value=PowerTargets.class,remap=false)
public abstract class NativeSparringHitObservationMixin {
    @WrapMethod(method="hit(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;FLcom/huntersandgates/platform/PowerCatalog$Step;Lcom/huntersandgates/platform/PowerEngine$StepLease;)Z")
    private static boolean hg$originalTypedHit(LivingEntity actor,LivingEntity target,float input,PowerCatalog.Step step,
                                             PowerEngine.StepLease lease,Operation<Boolean> original){
        var observation=NativeSocietySparringGameTests.beforeTypedHit(actor,target,input,step,lease);boolean result=false;
        try{result=original.call(actor,target,input,step,lease);return result;}
        finally{NativeSocietySparringGameTests.afterTypedHit(observation,result);}
    }
}
