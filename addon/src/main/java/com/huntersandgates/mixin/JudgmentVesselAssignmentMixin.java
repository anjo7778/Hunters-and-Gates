package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=VesselRegistry.class,remap=false)
abstract class JudgmentVesselAssignmentMixin {
    @WrapMethod(method="assign(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/vessel/Vessel;)Z")
    private static boolean huntersgates$guardSoulWarden(Entity entity,Vessel vessel,Operation<Boolean> original){
        return JudgmentVesselClaim.assign(entity,vessel,()->original.call(entity,vessel));
    }
}
