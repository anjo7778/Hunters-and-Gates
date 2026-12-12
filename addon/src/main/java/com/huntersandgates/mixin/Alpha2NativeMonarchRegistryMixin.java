package com.huntersandgates.mixin;

import com.huntersandgates.monarch.Alpha2NativeMonarchClaims;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=VesselRegistry.class,remap=false)
abstract class Alpha2NativeMonarchRegistryMixin {
    @WrapMethod(method="assign(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/vessel/Vessel;)Z")
    private static boolean huntersgates$noDirectBuiltInAward(Entity actor,Vessel vessel,Operation<Boolean> original){
        return Alpha2NativeMonarchClaims.assignRegistered(actor,vessel,()->original.call(actor,vessel));
    }
}
