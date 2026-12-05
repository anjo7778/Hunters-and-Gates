package com.huntersandgates.test.mixin;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.test.NativeSocietySparringGameTests;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.BooleanSupplier;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Copies the original native resources on both sides of the unchanged real invocation. */
@Mixin(value=NativeCastCommits.class,remap=false)
public abstract class NativeSparringCastObservationMixin {
    @WrapMethod(method="managedCast")
    private static boolean hg$originalManagedCast(HunterEntity actor,PowerCatalog.Ability ability,Object owner,
                                                BooleanSupplier operation,Operation<Boolean> original){
        var observation=NativeSocietySparringGameTests.beforeManagedCast(actor,ability,owner);boolean result=false;
        try{result=original.call(actor,ability,owner,operation);return result;}
        finally{NativeSocietySparringGameTests.afterManagedCast(observation,result);}
    }
}
