package com.huntersandgates.society.mixin;

import com.huntersandgates.society.SocietyPowerAccess;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import org.spongepowered.asm.mixin.Mixin;

/** The SLR helper has distinct block, dodge and ward branches. Observe only a completed block. */
@Mixin(targets = "net.solocraft.procedures.HunterAIHelper", remap = false)
public abstract class HunterAIHelperMixin {
    @WrapMethod(method = "block(Lnet/neoforged/bus/api/ICancellableEvent;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;IZ)Z",
            remap = false, require = 1)
    private static boolean huntersgates$observeNativeBlock(ICancellableEvent event, LivingEntity defender,
                                                            Entity attacker, int rank, boolean tanker,
                                                            Operation<Boolean> original) {
        return SocietyPowerAccess.observeNativeBlock(event, defender, attacker, rank, tanker, original);
    }
}
